package com.tattle.transaction;

public record Place(String city, String country, double latitude, double longitude) {

    private static final double EARTH_RADIUS_KM = 6371;

    /** Great-circle distance, using the haversine formula. */
    public double distanceKmTo(Place other) {
        double latitudeGap = Math.toRadians(other.latitude - latitude);
        double longitudeGap = Math.toRadians(other.longitude - longitude);
        double a = Math.pow(Math.sin(latitudeGap / 2), 2)
                + Math.cos(Math.toRadians(latitude)) * Math.cos(Math.toRadians(other.latitude))
                * Math.pow(Math.sin(longitudeGap / 2), 2);
        // Rounding can push "a" a hair past 1 for opposite sides of the planet, which asin cannot handle
        return 2 * EARTH_RADIUS_KM * Math.asin(Math.sqrt(Math.min(1, a)));
    }
}
