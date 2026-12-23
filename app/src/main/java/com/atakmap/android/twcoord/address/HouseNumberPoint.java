package com.atakmap.android.twcoord.address;

import java.util.Objects;

/** One door plate: its position, house-number tail and full address. */
public final class HouseNumberPoint {

  private final double lat;
  private final double lon;
  private final String number;
  private final String address;

  public HouseNumberPoint(double lat, double lon, String number, String address) {
    this.lat = lat;
    this.lon = lon;
    this.number = Objects.requireNonNull(number, "number");
    this.address = Objects.requireNonNull(address, "address");
  }

  public double lat() {
    return lat;
  }

  public double lon() {
    return lon;
  }

  /** Number exactly as stored in {@code places.number}, usually with fullwidth digits. */
  public String number() {
    return number;
  }

  /** Full address as stored in {@code places.display_name}. */
  public String address() {
    return address;
  }
}
