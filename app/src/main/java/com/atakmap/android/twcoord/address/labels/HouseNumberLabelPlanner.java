package com.atakmap.android.twcoord.address.labels;

import com.atakmap.android.twcoord.address.HouseNumberPoint;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * Turns raw door-plate rows into map labels: merges plates that share one position, then keeps at
 * most one label per screen-sized cell. The renderer hides the overlaps that remain.
 */
final class HouseNumberLabelPlanner {

  /** One label, with the full address of every plate it stands for. */
  static final class Label {
    final double lat;
    final double lon;
    final String text;
    final List<String> addresses;

    Label(double lat, double lon, String text, List<String> addresses) {
      this.lat = lat;
      this.lon = lon;
      this.text = text;
      this.addresses = addresses;
    }

    String key() {
      return positionKey(lat, lon) + '|' + text;
    }
  }

  private static final class Stack {
    final HouseNumberPoint first;
    final Map<String, String> addresses = new TreeMap<>(HouseNumberLabelPlanner::compareNumbers);
    final Set<String> numbers = new TreeSet<>(HouseNumberLabelPlanner::compareNumbers);

    Stack(HouseNumberPoint first) {
      this.first = first;
    }
  }

  private HouseNumberLabelPlanner() {}

  static List<Label> plan(
      List<HouseNumberPoint> points,
      double metresPerPixel,
      double cellWidthPx,
      double cellHeightPx) {
    if (points.isEmpty()) return new ArrayList<>();
    Map<String, Stack> stacks = new LinkedHashMap<>();
    for (HouseNumberPoint p : points) {
      String number = shortNumber(p.number());
      if (number.isEmpty()) continue;
      String key = positionKey(p.lat(), p.lon());
      Stack stack = stacks.get(key);
      if (stack == null) {
        stack = new Stack(p);
        stacks.put(key, stack);
      }
      stack.numbers.add(number);
      // Keyed by the compact form, so spelling variants of one address are listed once.
      stack.addresses.putIfAbsent(shortNumber(p.address()), p.address());
    }

    // Cells are anchored to the ground, not the view, so panning keeps the same labels. Rounding
    // the latitude keeps the cell width constant during a pan.
    double cellLat = cellHeightPx * metresPerPixel / LabelArea.metresPerDegreeLat();
    double roundedLat = Math.rint(points.get(0).lat() * 2.0) / 2.0;
    double cellLon = cellWidthPx * metresPerPixel / LabelArea.metresPerDegreeLon(roundedLat);

    Map<String, Label> cells = new HashMap<>();
    for (Stack stack : stacks.values()) {
      String text = stack.numbers.iterator().next();
      // Only a plus sign: a count beside the number would read as part of the address.
      if (stack.numbers.size() > 1) text = text + "+";
      Label label =
          new Label(
              stack.first.lat(),
              stack.first.lon(),
              text,
              new ArrayList<>(stack.addresses.values()));
      String cell =
          (long) Math.floor(label.lat / cellLat) + ":" + (long) Math.floor(label.lon / cellLon);
      Label current = cells.get(cell);
      if (current == null || isPreferred(label, current)) cells.put(cell, label);
    }
    // A fixed order, because the renderer lets earlier labels win when two overlap.
    List<Label> labels = new ArrayList<>(cells.values());
    labels.sort((a, b) -> a == b ? 0 : isPreferred(a, b) ? -1 : 1);
    return labels;
  }

  /** Halfwidth digits, "-" for "之" and no "號", to keep labels narrow. */
  static String shortNumber(String raw) {
    StringBuilder out = new StringBuilder(raw.length());
    for (int i = 0; i < raw.length(); i++) {
      char c = raw.charAt(i);
      if (c == '之') {
        out.append('-');
      } else if (c == '號') {
        continue;
      } else if (c >= '！' && c <= '～') {
        out.append((char) (c - 0xFEE0));
      } else if (!Character.isWhitespace(c)) {
        out.append(c);
      }
    }
    return out.toString();
  }

  private static boolean isPreferred(Label candidate, Label current) {
    int byText = compareNumbers(candidate.text, current.text);
    if (byText != 0) return byText < 0;
    return candidate.key().compareTo(current.key()) < 0;
  }

  /** Shorter numbers first: the base plate ("822") represents its sub-numbers ("822-100"). */
  private static int compareNumbers(String a, String b) {
    if (a.length() != b.length()) return Integer.compare(a.length(), b.length());
    return a.compareTo(b);
  }

  /** About 0.1 m, which only merges plates recorded at the same position. */
  private static String positionKey(double lat, double lon) {
    return Math.round(lat * 1e6) + "," + Math.round(lon * 1e6);
  }
}
