# AquaTriage Module 5 — Flood Server (Firebase, free tier)

Cloud Functions that score zone flood risk and dispatch high-priority FCM alerts
within 30 s of a critical threshold breach (PRD FR-7 / NFR-3).

## What's here

| File | Purpose |
|---|---|
| `functions/index.js` | `floodRiskSync` (HTTP) + `dispatchFloodAlert` (Firestore trigger → FCM) |
| `functions/package.json` | Node 20 deps: firebase-admin, firebase-functions |
| `../firebase.json` | Points the Firebase CLI at `server/functions` |
| `firestore.rules` | Zone docs + alert log: server-written, world-readable |

## One-time setup (~10 minutes, your part)

1. **Create the Firebase project** (free Spark plan):
   https://console.firebase.google.com → *Add project* → name it (e.g. `aquatriage`).
   Don't enable Analytics.

2. **Enable Firestore**: Console → *Build → Firestore Database* → *Create database* →
   production mode, region `asia-southeast1` (closest to Malaysia).

3. **Register the Android app**: Console → *Project settings → Your apps → Android* →
   package name `com.aquatriage` → download **`google-services.json`** → place it at
   `app/google-services.json` in this repo.

4. **Install the CLI** and log in:
   ```bash
   npm install -g firebase-tools
   firebase login
   firebase use --add   # pick your project, alias it "default"
   ```

5. **Deploy the server**:
   ```bash
   cd server/functions && npm install && cd ../..
   firebase deploy --only functions,firestore:rules
   ```

6. **Tell the app it's live** — see "Enabling FCM in the app" below.

### Cost note (free tier)
Cloud Functions **requires the Blaze plan**, but the free allowances (2M
invocations/month, 1GB Firestore, FCM free) comfortably cover a class demo.
Set a **budget alert at $0** in the console billing page so you're emailed
before anything is ever charged. Firestore reads/writes here are a few docs
per weather refresh — nowhere near the quotas.

## API

### `POST /floodRiskSync`
```json
{
  "client": "device-uuid",
  "zones": [
    {
      "id": "zone-01",
      "name": "Jalan Lingkungan Budi",
      "lowLying": true,
      "nearbyTags": 4,
      "forecast": { "worstRainfallMmPerHour": 38, "worstProbabilityPercent": 90 },
      "notes": "Avoid the low-lying road stretch near FSKTM junction."
    }
  ]
}
```
Response: `{ "ok": true, "zones": [{ "id": "zone-01", "score": 60.5, "level": "CRITICAL" }] }`
Rate limit: 10 requests/min per client (PRD §5 anti-farming).

When any zone lands at `CRITICAL`, the Firestore trigger pushes an FCM
high-priority notification to topic `zone-<id>` and logs
`latencyMillis` to the `floodAlertLog` collection (NFR-3 evidence).

## Enabling FCM in the app

The app's FCM client code is **guarded by the presence of
`app/google-services.json`** — without it, the app uses the local
notification dispatcher (current behaviour, everything still works).

After step 3 above:
1. I add the `google-services` gradle plugin + `firebase-messaging` dependency
   (needs your go-ahead per repo policy — ask me when you're ready).
2. `./gradlew :app:assembleDebug` picks up the JSON and `FloodFcmService`
   starts receiving real pushes; `FloodZoneDetailActivity` subscribes to the
   zone topic on open.

## Local testing (optional)

```bash
cd server/functions && npm install
firebase emulators:start --only functions
# then in another terminal:
curl -X POST http://localhost:5001/<project-id>/us-central1/floodRiskSync \
  -H "Content-Type: application/json" \
  -d '{"client":"test","zones":[{"id":"zone-01","name":"Test","lowLying":true,"nearbyTags":4,"forecast":{"worstRainfallMmPerHour":38,"worstProbabilityPercent":90},"notes":"x"}]}'
```
