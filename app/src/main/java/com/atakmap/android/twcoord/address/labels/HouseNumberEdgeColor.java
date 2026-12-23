package com.atakmap.android.twcoord.address.labels;

/**
 * Colour of the outline around house-number text. Names are stored in preferences; do not rename
 * them.
 */
public enum HouseNumberEdgeColor {
  YELLOW(0xFFFFD600),
  ORANGE(0xFFFF9100),
  GREEN(0xFF00E676),
  CYAN(0xFF00E5FF),
  WHITE(0xFFFFFFFF),
  BLACK(0xFF000000);

  public final int argb;

  HouseNumberEdgeColor(int argb) {
    this.argb = argb;
  }

  public static HouseNumberEdgeColor fromPrefValue(String value) {
    if (value == null) return YELLOW;
    try {
      return valueOf(value);
    } catch (IllegalArgumentException e) {
      return YELLOW;
    }
  }
}
