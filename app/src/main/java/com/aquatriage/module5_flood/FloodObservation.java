package com.aquatriage.module5_flood;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** A crowdsourced flood tag with FR-8 pending/confirmed reward state. */
public final class FloodObservation {
    public static final String TAG_WATER_POOLING = "WATER_POOLING";
    public static final String TAG_DRAIN_OVERFLOW = "DRAIN_OVERFLOW";

    /** AquaPoints credited per confirmed tag (PRD §5 Phase 5 reward entry). */
    public static final int POINTS_PER_TAG = 15;

    /** Reports within this distance of each other auto-confirm a tag (FR-8: 2+ nearby). */
    public static final double CONFIRM_RADIUS_METERS = 100.0;

    public enum Status { PENDING, CONFIRMED }

    public final String id;
    public final String zoneId;
    public final String tag;
    public final double latitude;
    public final double longitude;
    public final long createdAt;
    public final double reporterDistanceMeters;
    /** Account ID of the reporter; nearby reports from the same account don't confirm (FR-8). */
    public final String reporterId;
    /** Full name or username of the reporter for global display. */
    public final String reporterName;
    public final int confirmations;
    public final Status status;
    public final int pointsCredited;
    public final String confirmationSourceId;

    public FloodObservation(String id, String zoneId, String tag, double latitude,
                            double longitude, long createdAt, double reporterDistanceMeters,
                            String reporterId, int confirmations, Status status,
                            int pointsCredited) {
        this(id, zoneId, tag, latitude, longitude, createdAt, reporterDistanceMeters,
                reporterId, null, confirmations, status, pointsCredited, null);
    }

    public FloodObservation(String id, String zoneId, String tag, double latitude,
                            double longitude, long createdAt, double reporterDistanceMeters,
                            String reporterId, int confirmations, Status status,
                            int pointsCredited, String confirmationSourceId) {
        this(id, zoneId, tag, latitude, longitude, createdAt, reporterDistanceMeters,
                reporterId, null, confirmations, status, pointsCredited, confirmationSourceId);
    }

    public FloodObservation(String id, String zoneId, String tag, double latitude,
                            double longitude, long createdAt, double reporterDistanceMeters,
                            String reporterId, String reporterName, int confirmations,
                            Status status, int pointsCredited, String confirmationSourceId) {
        if (id == null || id.trim().isEmpty()
                || zoneId == null || zoneId.trim().isEmpty()
                || tag == null || tag.trim().isEmpty()) {
            throw new IllegalArgumentException("Observation fields are required.");
        }
        if (status == null) {
            throw new IllegalArgumentException("Observation status is required.");
        }
        this.id = id;
        this.zoneId = zoneId;
        this.tag = tag;
        this.latitude = latitude;
        this.longitude = longitude;
        this.createdAt = createdAt;
        this.reporterDistanceMeters = reporterDistanceMeters;
        this.reporterId = reporterId;
        this.reporterName = reporterName;
        this.confirmations = confirmations;
        this.status = status;
        this.pointsCredited = pointsCredited;
        this.confirmationSourceId = confirmationSourceId;
    }

    /** Creates a new PENDING tag reported from {@code reporterDistanceMeters} of the zone. */
    public static FloodObservation createPending(FloodZone zone, String tag, double latitude,
                                                 double longitude, long createdAt,
                                                 double reporterDistanceMeters, String reporterId,
                                                 String reporterName) {
        return new FloodObservation(UUID.randomUUID().toString(), zone.id, tag,
                latitude, longitude, createdAt, reporterDistanceMeters, reporterId,
                reporterName, 1, Status.PENDING, 0, null);
    }

    public static FloodObservation createPending(FloodZone zone, String tag, double latitude,
                                                 double longitude, long createdAt,
                                                 double reporterDistanceMeters, String reporterId) {
        return createPending(zone, tag, latitude, longitude, createdAt, reporterDistanceMeters,
                reporterId, null);
    }

    /**
     * Confirms the observation (admin validation or 2+ nearby reports, whichever first)
     * and credits its AquaPoints.
     */
    public FloodObservation asConfirmed(int confirmations) {
        return new FloodObservation(id, zoneId, tag, latitude, longitude, createdAt,
                reporterDistanceMeters, reporterId, reporterName, Math.max(confirmations, 2),
                Status.CONFIRMED, POINTS_PER_TAG, confirmationSourceId);
    }

    public FloodObservation asConfirmed(int confirmations, String sourceId) {
        return new FloodObservation(id, zoneId, tag, latitude, longitude, createdAt,
                reporterDistanceMeters, reporterId, reporterName, Math.max(confirmations, 2),
                Status.CONFIRMED, POINTS_PER_TAG, sourceId);
    }

    /**
     * Applies the FR-8 confirmation rule across a list: any PENDING observation with at
     * least one other report (tag or otherwise) from a different reporter within
     * {@link #CONFIRM_RADIUS_METERS} becomes confirmed and credited. Legacy observations
     * without a reporter id can still confirm each other. Returns the updated list;
     * input is not mutated.
     */
    public static List<FloodObservation> confirmNearby(List<FloodObservation> observations) {
        List<FloodObservation> result = new ArrayList<>(observations);
        for (int i = 0; i < result.size(); i++) {
            FloodObservation current = result.get(i);
            if (current.status == Status.CONFIRMED) {
                continue;
            }
            int nearby = 0;
            String sourceId = null;
            for (int j = 0; j < result.size(); j++) {
                if (i == j) {
                    continue;
                }
                FloodObservation other = result.get(j);
                if (!isSeed(current) && !isSeed(other)
                        && countsAsConfirmation(current, other)
                        && FloodRiskCalculator.distanceMeters(current.latitude,
                        current.longitude, other.latitude, other.longitude)
                        <= CONFIRM_RADIUS_METERS) {
                    nearby++;
                    if (sourceId == null) sourceId = other.id;
                }
            }
            if (nearby >= 1) { // 2+ reports total counting this one
                result.set(i, current.asConfirmed(nearby + 1, sourceId));
            }
        }
        return result;
    }

    private static boolean isSeed(FloodObservation observation) {
        return observation.id.startsWith("seed-obs-");
    }

    private static boolean countsAsConfirmation(FloodObservation current, FloodObservation other) {
        if (current.reporterId == null || other.reporterId == null) {
            return true; // legacy data has no reporter id
        }
        return !current.reporterId.equals(other.reporterId);
    }

    public boolean isConfirmed() {
        return status == Status.CONFIRMED;
    }
}
