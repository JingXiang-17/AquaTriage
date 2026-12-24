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
    /** Device id of the reporter; nearby reports from the same reporter don't confirm (FR-8). */
    public final String reporterId;
    public final int confirmations;
    public final Status status;
    public final int pointsCredited;

    public FloodObservation(String id, String zoneId, String tag, double latitude,
                            double longitude, long createdAt, double reporterDistanceMeters,
                            String reporterId, int confirmations, Status status,
                            int pointsCredited) {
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
        this.confirmations = confirmations;
        this.status = status;
        this.pointsCredited = pointsCredited;
    }

    /** Creates a new PENDING tag reported from {@code reporterDistanceMeters} of the zone. */
    public static FloodObservation createPending(FloodZone zone, String tag, double latitude,
                                                 double longitude, long createdAt,
                                                 double reporterDistanceMeters, String reporterId) {
        return new FloodObservation(UUID.randomUUID().toString(), zone.id, tag,
                latitude, longitude, createdAt, reporterDistanceMeters, reporterId,
                1, Status.PENDING, 0);
    }

    /**
     * Confirms the observation (admin validation or 2+ nearby reports, whichever first)
     * and credits its AquaPoints.
     */
    public FloodObservation asConfirmed(int confirmations) {
        return new FloodObservation(id, zoneId, tag, latitude, longitude, createdAt,
                reporterDistanceMeters, reporterId, Math.max(confirmations, 2),
                Status.CONFIRMED, POINTS_PER_TAG);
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
            for (int j = 0; j < result.size(); j++) {
                if (i == j) {
                    continue;
                }
                FloodObservation other = result.get(j);
                if (countsAsConfirmation(current, other)
                        && FloodRiskCalculator.distanceMeters(current.latitude,
                        current.longitude, other.latitude, other.longitude)
                        <= CONFIRM_RADIUS_METERS) {
                    nearby++;
                }
            }
            if (nearby >= 1) { // 2+ reports total counting this one
                int confirmedCount = 0;
                for (FloodObservation other : result) {
                    if (countsAsConfirmation(current, other)
                            && FloodRiskCalculator.distanceMeters(current.latitude,
                            current.longitude, other.latitude, other.longitude)
                            <= CONFIRM_RADIUS_METERS) {
                        confirmedCount++;
                    }
                }
                result.set(i, current.asConfirmed(confirmedCount));
            }
        }
        return result;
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
