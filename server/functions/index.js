/**
 * AquaTriage Module 5 — Flood risk server (Firebase Cloud Functions, free tier).
 *
 * Pipeline (PRD §5 Phases 3–6, FR-7, NFR-3):
 *   1. POST /floodRiskSync — the app (or a scheduled job) pushes each zone's
 *      weather forecast + observation counts. The function computes the hybrid
 *      warning score (low-lying zones boosted) and writes zone risk docs.
 *   2. Firestore trigger on zone risk docs — when a zone crosses CRITICAL,
 *      dispatches a high-priority FCM message to that zone's topic subscribers
 *      and records the dispatch latency (NFR-3: <= 30 s evidence).
 */

const { onRequest } = require("firebase-functions/v2/https");
const { onSchedule } = require("firebase-functions/v2/scheduler");
const { onDocumentWritten } = require("firebase-functions/v2/firestore");
const { logger } = require("firebase-functions");
const admin = require("firebase-admin");

admin.initializeApp();

const db = admin.firestore();
const messaging = admin.messaging();

// Mirrors app/src/main/java/.../FloodRiskCalculator.java — keep in sync.
const RAINFALL_WEIGHT = 1.0;
const REPORT_WEIGHT = 1.0;
const LOW_LYING_MULTIPLIER = 1.5;
const ELEVATED_THRESHOLD = 15.0;
const CRITICAL_THRESHOLD = 30.0;

// PRD §5 anti-farming: 10 requests/min per client on the sync endpoint.
const RATE_LIMIT_PER_MINUTE = 10;
const recentRequestsByClient = new Map();

/** Sliding-window rate limiter (in-memory; fine for the prototype tier). */
function rateLimited(clientId) {
  const now = Date.now();
  const windowStart = now - 60_000;
  const timestamps = (recentRequestsByClient.get(clientId) || [])
    .filter((time) => time > windowStart);
  timestamps.push(now);
  recentRequestsByClient.set(clientId, timestamps);
  return timestamps.length > RATE_LIMIT_PER_MINUTE;
}

/** Hybrid warning score for one zone. */
function warningScore(zone) {
  const forecast = zone.forecast || {};
  const rainfall = Math.max(
    Number(forecast.worstRainfallMmPerHour) || 0,
    (Number(forecast.worstProbabilityPercent) || 0) / 100
  );
  const multiplier = zone.lowLying ? LOW_LYING_MULTIPLIER : 1.0;
  return RAINFALL_WEIGHT * multiplier * rainfall + REPORT_WEIGHT * (Number(zone.nearbyTags) || 0);
}

function riskLevelFor(score) {
  if (score >= CRITICAL_THRESHOLD) return "CRITICAL";
  if (score >= ELEVATED_THRESHOLD) return "ELEVATED";
  return "LOW";
}

/**
 * POST /floodRiskSync
 * Body: { client: "device-id", zones: [{ id, name, lowLying, nearbyTags,
 *          forecast: { worstRainfallMmPerHour, worstProbabilityPercent }, notes }] }
 * Writes floodZones/{id} risk docs; the Firestore trigger below dispatches FCM.
 */
exports.floodRiskSync = onRequest({ cors: true }, async (request, response) => {
  if (request.method !== "POST") {
    response.set("Allow", "POST").status(405).json({ error: "Use POST." });
    return;
  }

  const client = (request.body && request.body.client) || "unknown";
  if (rateLimited(client)) {
    response.status(429).json({ error: "Rate limit exceeded (10/min)." });
    return;
  }

  const zones = request.body && request.body.zones;
  if (!Array.isArray(zones) || zones.length === 0) {
    response.status(400).json({ error: "Body must contain a non-empty zones array." });
    return;
  }

  const batch = db.batch();
  const evaluatedAt = admin.firestore.FieldValue.serverTimestamp();
  const results = [];
  for (const zone of zones) {
    if (!zone.id) continue;
    const score = warningScore(zone);
    const level = riskLevelFor(score);
    const doc = {
      zoneId: zone.id,
      name: zone.name || zone.id,
      lowLying: Boolean(zone.lowLying),
      nearbyTags: Number(zone.nearbyTags) || 0,
      worstRainfallMmPerHour: Number(zone.forecast && zone.forecast.worstRainfallMmPerHour) || 0,
      worstProbabilityPercent: Number(zone.forecast && zone.forecast.worstProbabilityPercent) || 0,
      notes: zone.notes || "",
      score: Number(score.toFixed(2)),
      level,
      evaluatedAt,
    };
    batch.set(db.collection("floodZones").doc(zone.id), doc, { merge: true });
    results.push({ id: zone.id, score: doc.score, level });
  }
  await batch.commit();
  logger.info("floodRiskSync evaluated", { zones: results.length, client });
  response.json({ ok: true, evaluatedAt: Date.now(), zones: results });
});

/**
 * Firestore trigger: a zone doc crossing into CRITICAL dispatches a
 * high-priority FCM message to that zone's topic (`zone-<id>`), so everyone
 * subscribed nearby is warned. Dispatch latency is logged (NFR-3).
 */
exports.dispatchFloodAlert = onDocumentWritten("floodZones/{zoneId}", async (event) => {
  const after = event.data && event.data.after && event.data.after.data();
  if (!after) return; // deleted

  const beforeLevel =
    event.data.before && event.data.before.data() ? event.data.before.data().level : "LOW";
  const breachAt = Date.now();

  if (after.level !== "CRITICAL") return; // only critical breaches alert
  // Re-dispatch on every critical write is allowed: a score surge means new data.

  const zoneId = event.params.zoneId;
  const message = {
    topic: `zone-${zoneId}`,
    android: { priority: "high" },
    notification: {
      title: `Critical Flood Alert: ${after.name}`,
      body: after.notes || "Avoid the low-lying stretch until rainfall drops.",
    },
    data: {
      zoneId,
      level: after.level,
      score: String(after.score),
      rainfallMmPerHour: String(after.worstRainfallMmPerHour),
      breachAt: String(breachAt),
    },
  };

  try {
    const messageId = await messaging.send(message);
    const dispatchedAt = Date.now();
    const latencyMillis = dispatchedAt - breachAt;

    await db.collection("floodAlertLog").add({
      zoneId,
      zoneName: after.name,
      level: after.level,
      fcmMessageId: messageId,
      breachAt,
      dispatchedAt,
      latencyMillis,
      createdAt: admin.firestore.FieldValue.serverTimestamp(),
    });
    logger.info("FCM alert dispatched", { zoneId, messageId, latencyMillis });
  } catch (error) {
    logger.error("FCM dispatch failed", { zoneId, error: String(error) });
  }
});


// ---------------------------------------------------------------------------
// Scheduled weather poller: fetches Open-Meteo forecasts for the zone
// catalog every 15 minutes and writes risk docs, so critical alerts reach
// subscribed devices even when nobody has the app open. Zone catalog is
// seeded once (below) or by floodRiskSync callers.
// ---------------------------------------------------------------------------

/** Seeds the 6 campus zones into floodZoneCatalog on first run. */
async function ensureZoneCatalog() {
  const catalog = db.collection("floodZoneCatalog");
  const existing = await catalog.limit(1).get();
  if (!existing.empty) return;
  const zones = [
    { id: "zone-01", name: "Jalan Lingkungan Budi", lat: 3.1206, lng: 101.6538, lowLying: true, notes: "Avoid the low-lying road stretch near FSKTM junction. Use the elevated covered walkway until rainfall drops." },
    { id: "zone-02", name: "FSKTM Courtyard", lat: 3.1220, lng: 101.6546, lowLying: false, notes: "Water pools at the courtyard drain grates. Use the colonnade walkway on the upper level." },
    { id: "zone-03", name: "Kolej Kediaman KK10 Gate", lat: 3.1255, lng: 101.6510, lowLying: false, notes: "Avoid the gate underpass when rainfall exceeds 20 mm/hr. Use the pedestrian bridge." },
    { id: "zone-04", name: "Jalan Pantai Baharu", lat: 3.1178, lng: 101.6600, lowLying: false, notes: "Flash floods collect at the road dip near the bus stop. Move to higher ground on the shoulder." },
    { id: "zone-05", name: "Pusat Sukan Field", lat: 3.1200, lng: 101.6585, lowLying: true, notes: "Avoid the field track when pooling begins; the surface becomes slippery within minutes." },
    { id: "zone-06", name: "Perpustakaan Utbah Mohamad Ramp", lat: 3.1216, lng: 101.6570, lowLying: false, notes: "The library basement ramp floods quickly. Use the main entrance stairs instead." },
  ];
  const batch = db.batch();
  for (const zone of zones) {
    batch.set(catalog.doc(zone.id), {
      name: zone.name, latitude: zone.lat, longitude: zone.lng,
      lowLying: zone.lowLying, notes: zone.notes, nearbyTags: 0,
    });
  }
  await batch.commit();
  logger.info("floodZoneCatalog seeded with 6 campus zones");
}

/** Fetches the Open-Meteo 3-hour forecast for one zone (Node 20 fetch). */
async function fetchForecast(zone) {
  const url = "https://api.open-meteo.com/v1/forecast"
    + `?latitude=${zone.latitude}&longitude=${zone.longitude}`
    + "&current=precipitation&hourly=precipitation,precipitation_probability"
    + "&forecast_hours=3&timezone=auto";
  const response = await fetch(url);
  if (!response.ok) throw new Error(`Open-Meteo HTTP ${response.status}`);
  const body = await response.json();
  const mm = (body.hourly && body.hourly.precipitation) || [];
  const percent = (body.hourly && body.hourly.precipitation_probability) || [];
  const worstRainfallMmPerHour = mm.reduce((a, b) => Math.max(a, b), 0);
  const worstProbabilityPercent = percent.reduce((a, b) => Math.max(a, b), 0);
  return { worstRainfallMmPerHour, worstProbabilityPercent };
}

exports.pollZoneWeather = onSchedule("every 15 minutes", async () => {
  await ensureZoneCatalog();
  const snapshot = await db.collection("floodZoneCatalog").get();
  if (snapshot.empty) return;

  const evaluatedAt = admin.firestore.FieldValue.serverTimestamp();
  const batch = db.batch();
  let critical = 0;
  for (const doc of snapshot.docs) {
    const zone = { id: doc.id, ...doc.data() };
    let forecast = { worstRainfallMmPerHour: 0, worstProbabilityPercent: 0 };
    try {
      forecast = await fetchForecast(zone);
    } catch (error) {
      logger.warn("forecast fetch failed", { zone: doc.id, error: String(error) });
    }
    const score = warningScore({ ...zone, forecast });
    const level = riskLevelFor(score);
    if (level === "CRITICAL") critical++;
    batch.set(db.collection("floodZones").doc(doc.id), {
      zoneId: doc.id,
      name: zone.name,
      lowLying: Boolean(zone.lowLying),
      nearbyTags: Number(zone.nearbyTags) || 0,
      worstRainfallMmPerHour: forecast.worstRainfallMmPerHour,
      worstProbabilityPercent: forecast.worstProbabilityPercent,
      notes: zone.notes || "",
      score: Number(score.toFixed(2)),
      level,
      evaluatedAt,
    }, { merge: true });
  }
  await batch.commit();
  logger.info("pollZoneWeather evaluated zones", { zones: snapshot.size, critical });
});
