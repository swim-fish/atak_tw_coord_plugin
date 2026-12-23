package com.atakmap.android.twcoord.address;

/** Shared bounding-box SQL for close-zoom house-number labels. */
final class HouseNumberQuery {

  static final String SQL =
      "SELECT p.lat, p.lon, p.number, COALESCE(p.display_name, p.number)"
          + "  FROM places_rtree r JOIN places p ON r.id = p.id"
          + " WHERE r.min_lat <= ? AND r.max_lat >= ?"
          + "   AND r.min_lon <= ? AND r.max_lon >= ?"
          + "   AND p.number IS NOT NULL AND p.number <> ''"
          + " LIMIT ?";

  static String[] args(double south, double west, double north, double east, int limit) {
    return new String[] {
      Double.toString(north),
      Double.toString(south),
      Double.toString(east),
      Double.toString(west),
      Integer.toString(limit)
    };
  }

  private HouseNumberQuery() {}
}
