package com.example.map;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Recommendation logic for UTAR Smart Parking.
 * Supports three ranking modes:
 *  - SMART       : weighted score combining walking proximity (70%) and availability (30%)
 *  - NEAREST     : closest parking lot with available spaces
 *  - MOST_SPACES : parking lot with the highest number of free bays
 */
public class ParkingRecommender {

    private static final double WALKING_METERS_PER_MINUTE = 80.0;
    private static final double WEIGHT_DISTANCE = 0.70;
    private static final double WEIGHT_AVAILABILITY = 0.30;

    public enum Mode {
        SMART,
        NEAREST,
        MOST_SPACES
    }

    public static class Option {

        public final DatabaseHelper.ParkingLot lot;
        public final double distanceMeters;
        public final int matchScore;

        Option(DatabaseHelper.ParkingLot lot, double distanceMeters, int matchScore) {
            this.lot = lot;
            this.distanceMeters = distanceMeters;
            this.matchScore = matchScore;
        }

        public int walkMinutes() {
            return ParkingRecommender.walkMinutes(distanceMeters);
        }

        public String distanceText() {
            return Math.round(distanceMeters) + " m walk  |  about " + walkMinutes() + " min";
        }

        public String spacesText() {
            return lot.freeSpaces + " of " + lot.totalSpaces + " spaces available";
        }

        public int availabilityPercent() {
            if (lot.totalSpaces <= 0) {
                return 0;
            }
            return (int) Math.round((lot.freeSpaces * 100.0) / lot.totalSpaces);
        }

        public String statusLabel() {
            if (lot.freeSpaces <= 0) {
                return "Full";
            }
            if (lot.freeSpaces <= 10 || availabilityPercent() <= 20) {
                return "Limited";
            }
            return "Available";
        }
    }

    /** Walking time in minutes (at least 1). */
    public static int walkMinutes(double meters) {
        return Math.max(1, (int) Math.ceil(meters / WALKING_METERS_PER_MINUTE));
    }

    /** Distance in meters between two GPS points (Haversine formula). */
    public static double distanceMeters(double lat1, double lon1, double lat2, double lon2) {

        double earthRadius = 6371000.0;

        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);

        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLon / 2) * Math.sin(dLon / 2);

        return earthRadius * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }

    private static final Comparator<Option> BY_DISTANCE = new Comparator<Option>() {
        @Override
        public int compare(Option a, Option b) {
            return Double.compare(a.distanceMeters, b.distanceMeters);
        }
    };

    private static final Comparator<Option> BY_SMART_SCORE = new Comparator<Option>() {
        @Override
        public int compare(Option a, Option b) {
            int scoreCompare = Integer.compare(b.matchScore, a.matchScore);
            if (scoreCompare != 0) {
                return scoreCompare;
            }
            return Double.compare(a.distanceMeters, b.distanceMeters);
        }
    };

    private static final Comparator<Option> BY_MOST_SPACES = new Comparator<Option>() {
        @Override
        public int compare(Option a, Option b) {
            int spacesCompare = Integer.compare(b.lot.freeSpaces, a.lot.freeSpaces);
            if (spacesCompare != 0) {
                return spacesCompare;
            }
            return Double.compare(a.distanceMeters, b.distanceMeters);
        }
    };

    /** Computes a 0-100 suitability score combining distance and free-space ratio. */
    private static int computeSmartScore(double distanceMeters, double minDist, double maxDist,
                                         DatabaseHelper.ParkingLot lot) {

        if (lot.freeSpaces <= 0 || lot.totalSpaces <= 0) {
            return 0;
        }

        double distanceRatio;
        if (maxDist <= minDist) {
            distanceRatio = 1.0;
        } else {
            distanceRatio = 1.0 - ((distanceMeters - minDist) / (maxDist - minDist));
        }

        double availabilityRatio = Math.min(1.0, (double) lot.freeSpaces / lot.totalSpaces);

        double weighted = (WEIGHT_DISTANCE * distanceRatio)
                + (WEIGHT_AVAILABILITY * availabilityRatio);

        return Math.max(1, Math.min(100, (int) Math.round(weighted * 100.0)));
    }

    /** Builds scored options for all lots, sorted nearest first. */
    private static List<Option> buildAllNearestFirst(List<DatabaseHelper.ParkingLot> lots,
                                                     double latitude, double longitude) {

        List<Double> distances = new ArrayList<>();
        double minDist = Double.MAX_VALUE;
        double maxDist = 0.0;

        for (DatabaseHelper.ParkingLot lot : lots) {
            double d = distanceMeters(latitude, longitude, lot.latitude, lot.longitude);
            distances.add(d);
            if (d < minDist) {
                minDist = d;
            }
            if (d > maxDist) {
                maxDist = d;
            }
        }

        List<Option> options = new ArrayList<>();
        for (int i = 0; i < lots.size(); i++) {
            DatabaseHelper.ParkingLot lot = lots.get(i);
            double d = distances.get(i);
            int score = computeSmartScore(d, minDist, maxDist, lot);
            options.add(new Option(lot, d, score));
        }

        Collections.sort(options, BY_DISTANCE);
        return options;
    }

    /** Default rank (kept for compatibility with EventDetailActivity): nearest available first. */
    public static List<Option> rank(List<DatabaseHelper.ParkingLot> lots,
                                    double latitude, double longitude) {
        return rank(lots, latitude, longitude, Mode.NEAREST);
    }

    /** Ranks available parking lots according to the selected recommendation mode. */
    public static List<Option> rank(List<DatabaseHelper.ParkingLot> lots,
                                    double latitude, double longitude,
                                    Mode mode) {

        List<Option> available = new ArrayList<>();

        for (Option option : buildAllNearestFirst(lots, latitude, longitude)) {
            if (option.lot.freeSpaces > 0) {
                available.add(option);
            }
        }

        if (mode == Mode.SMART) {
            Collections.sort(available, BY_SMART_SCORE);
        } else if (mode == Mode.MOST_SPACES) {
            Collections.sort(available, BY_MOST_SPACES);
        } else {
            Collections.sort(available, BY_DISTANCE);
        }

        return available;
    }

    /** Returns full lots sorted by proximity (useful for showing skipped lots). */
    public static List<Option> getFullLots(List<DatabaseHelper.ParkingLot> lots,
                                           double latitude, double longitude) {

        List<Option> full = new ArrayList<>();

        for (Option option : buildAllNearestFirst(lots, latitude, longitude)) {
            if (option.lot.freeSpaces <= 0) {
                full.add(option);
            }
        }

        return full;
    }

    /** Default explanation (kept for compatibility with EventDetailActivity). */
    public static String explain(List<DatabaseHelper.ParkingLot> lots,
                                 double latitude, double longitude,
                                 String destinationName) {
        return explain(lots, latitude, longitude, destinationName, Mode.NEAREST);
    }

    /** Detailed explanation for the "Why this spot?" card based on the active mode. */
    public static String explain(List<DatabaseHelper.ParkingLot> lots,
                                 double latitude, double longitude,
                                 String destinationName,
                                 Mode mode) {

        List<Option> allNearest = buildAllNearestFirst(lots, latitude, longitude);
        List<Option> ranked = rank(lots, latitude, longitude, mode);

        if (ranked.isEmpty()) {
            return "All campus parking lots are currently full. Please check again shortly.";
        }

        Option best = ranked.get(0);
        Option nearestOverall = allNearest.get(0);

        StringBuilder explanation = new StringBuilder();

        if (mode == Mode.SMART) {
            explanation.append(best.lot.name)
                    .append(" achieved the highest smart match score (")
                    .append(best.matchScore)
                    .append("%) for ")
                    .append(destinationName)
                    .append(", balancing a ")
                    .append(best.walkMinutes())
                    .append("-minute walk (")
                    .append(Math.round(best.distanceMeters))
                    .append(" m) with ")
                    .append(best.lot.freeSpaces)
                    .append(" open bays (")
                    .append(best.availabilityPercent())
                    .append("% free).");
        } else if (mode == Mode.MOST_SPACES) {
            explanation.append(best.lot.name)
                    .append(" currently has the most available spaces on campus (")
                    .append(best.lot.freeSpaces)
                    .append(" of ")
                    .append(best.lot.totalSpaces)
                    .append(" free), about a ")
                    .append(best.walkMinutes())
                    .append("-minute walk to ")
                    .append(destinationName)
                    .append(".");
        } else {
            explanation.append(best.lot.name)
                    .append(" is the closest lot to ")
                    .append(destinationName)
                    .append(" with free spaces (")
                    .append(best.lot.freeSpaces)
                    .append(" of ")
                    .append(best.lot.totalSpaces)
                    .append(" free, ")
                    .append(Math.round(best.distanceMeters))
                    .append(" m walk).");
        }

        if (nearestOverall.lot.id != best.lot.id) {
            if (nearestOverall.lot.freeSpaces <= 0) {
                explanation.append(" ")
                        .append(nearestOverall.lot.name)
                        .append(" is closer, but it is currently full and was skipped to avoid circling.");
            } else if (mode == Mode.SMART) {
                explanation.append(" ")
                        .append(nearestOverall.lot.name)
                        .append(" is slightly nearer, but has fewer free spaces (")
                        .append(nearestOverall.lot.freeSpaces)
                        .append(" left).");
            }
        }

        return explanation.toString();
    }

    public static String formatMoney(double amount) {
        return String.format(Locale.US, "RM %.2f", amount);
    }
}