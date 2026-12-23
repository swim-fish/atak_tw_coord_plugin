package com.atakmap.android.twcoord.address.labels;

/** Padded lat/lon box, in degrees, for which labels are loaded at one map resolution. */
final class LabelArea {

  private static final double METRES_PER_DEGREE = 111_320.0;

  /** Extra coverage so that short pans reuse the loaded labels. */
  private static final double PADDING = 1.25;

  /** Reload when the operator zooms by more than this factor, so label thinning is redone. */
  private static final double MAX_ZOOM_DRIFT = 1.25;

  final double south;
  final double west;
  final double north;
  final double east;
  final double resolution;

  private LabelArea(double lat, double lon, double halfMetres, double resolution) {
    double dLat = halfMetres / METRES_PER_DEGREE;
    double dLon = halfMetres / metresPerDegreeLon(lat);
    this.south = lat - dLat;
    this.north = lat + dLat;
    this.west = lon - dLon;
    this.east = lon + dLon;
    this.resolution = resolution;
  }

  /**
   * Uses the view diagonal so that any map rotation is covered. A tilted view shows more ground
   * than this; the far part intentionally gets no labels.
   */
  static LabelArea around(
      double lat, double lon, int viewWidthPx, int viewHeightPx, double metresPerPixel) {
    double halfDiagonal = Math.hypot(viewWidthPx, viewHeightPx) / 2.0 * metresPerPixel;
    return new LabelArea(lat, lon, halfDiagonal * PADDING, metresPerPixel);
  }

  /** Whether labels loaded for this area still serve a view at the given centre and zoom. */
  boolean serves(double lat, double lon, int viewWidthPx, int viewHeightPx, double metresPerPixel) {
    double drift = metresPerPixel / resolution;
    if (drift > MAX_ZOOM_DRIFT || drift < 1.0 / MAX_ZOOM_DRIFT) return false;
    double half = Math.hypot(viewWidthPx, viewHeightPx) / 2.0 * metresPerPixel;
    double dLat = half / METRES_PER_DEGREE;
    double dLon = half / metresPerDegreeLon(lat);
    return lat - dLat >= south && lat + dLat <= north && lon - dLon >= west && lon + dLon <= east;
  }

  /** Ground metres per pixel between two screen points {@code pixels} apart. */
  static double metresPerPixel(double lat1, double lon1, double lat2, double lon2, double pixels) {
    double north = (lat2 - lat1) * METRES_PER_DEGREE;
    double east = (lon2 - lon1) * metresPerDegreeLon((lat1 + lat2) / 2.0);
    return Math.hypot(north, east) / pixels;
  }

  static double metresPerDegreeLat() {
    return METRES_PER_DEGREE;
  }

  static double metresPerDegreeLon(double lat) {
    return METRES_PER_DEGREE * Math.max(0.01, Math.cos(Math.toRadians(lat)));
  }
}
