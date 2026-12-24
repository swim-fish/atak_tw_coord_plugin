package com.atakmap.android.twcoord.address.labels;

import com.atakmap.map.layer.AbstractLayer;
import java.util.Collections;
import java.util.List;

/** Map layer holding the labels to draw. {@link GLHouseNumberOverlay} renders it. */
final class HouseNumberOverlay extends AbstractLayer {

  /** Replaced as a whole and never modified, so the render thread can read it without a lock. */
  volatile List<HouseNumberLabelPlanner.Label> labels = Collections.emptyList();

  volatile int edgeColor = HouseNumberEdgeColor.YELLOW.argb;

  /** What the last frame drew; the UI thread reads it to resolve taps. */
  volatile LabelBoxes drawn = LabelBoxes.EMPTY;

  final float density;

  HouseNumberOverlay(float density) {
    super("TW house numbers");
    this.density = density;
  }
}
