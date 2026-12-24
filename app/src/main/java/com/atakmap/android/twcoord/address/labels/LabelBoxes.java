package com.atakmap.android.twcoord.address.labels;

import java.util.ArrayList;
import java.util.List;

/**
 * Label boxes placed in one frame, in GL pixels (origin at the bottom left). Earlier boxes win, so
 * callers must place labels in a fixed order to keep the result stable while panning.
 */
final class LabelBoxes {

  /**
   * Shared empty instance reused on idle frames to avoid per-frame allocations on the GL thread.
   */
  static final LabelBoxes EMPTY = new LabelBoxes();

  private static final class Box {
    final HouseNumberLabelPlanner.Label label;
    final float left;
    final float bottom;
    final float right;
    final float top;

    Box(HouseNumberLabelPlanner.Label label, float left, float bottom, float right, float top) {
      this.label = label;
      this.left = left;
      this.bottom = bottom;
      this.right = right;
      this.top = top;
    }
  }

  private final List<Box> boxes = new ArrayList<>();

  /** Reserves the box and returns true, or returns false when it overlaps an earlier one. */
  boolean place(
      HouseNumberLabelPlanner.Label label, float left, float bottom, float right, float top) {
    if (this == EMPTY) throw new UnsupportedOperationException("EMPTY is immutable");
    for (Box box : boxes) {
      if (left < box.right && right > box.left && bottom < box.top && top > box.bottom) {
        return false;
      }
    }
    boxes.add(new Box(label, left, bottom, right, top));
    return true;
  }

  /** The label whose box is nearest to the point and at most {@code slop} away, or null. */
  HouseNumberLabelPlanner.Label hit(float x, float y, float slop) {
    HouseNumberLabelPlanner.Label best = null;
    double bestDistance = slop;
    for (Box box : boxes) {
      float dx = Math.max(0f, Math.max(box.left - x, x - box.right));
      float dy = Math.max(0f, Math.max(box.bottom - y, y - box.top));
      double distance = Math.hypot(dx, dy);
      if (distance <= bestDistance) {
        best = box.label;
        bestDistance = distance;
      }
    }
    return best;
  }
}
