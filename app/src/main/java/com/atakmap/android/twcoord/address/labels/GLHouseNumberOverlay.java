package com.atakmap.android.twcoord.address.labels;

import android.opengl.GLES30;
import android.util.Pair;
import com.atakmap.android.maps.MapView;
import com.atakmap.coremap.maps.coords.GeoPoint;
import com.atakmap.map.MapRenderer;
import com.atakmap.map.layer.Layer;
import com.atakmap.map.layer.opengl.GLAbstractLayer2;
import com.atakmap.map.layer.opengl.GLLayer2;
import com.atakmap.map.layer.opengl.GLLayerSpi2;
import com.atakmap.map.opengl.GLMapView;
import com.atakmap.math.PointD;
import com.atakmap.opengl.GLES20FixedPipeline;
import com.atakmap.opengl.GLRenderBatch2;
import com.atakmap.opengl.GLText;
import java.util.List;

/**
 * Draws house numbers as bare text with a coloured outline, so the map stays visible around them.
 * ATAK's label manager cannot do this: it picks black or white for the outline itself. All methods
 * run on the render thread.
 */
final class GLHouseNumberOverlay extends GLAbstractLayer2 {

  static final GLLayerSpi2 SPI =
      new GLLayerSpi2() {
        @Override
        public int getPriority() {
          return 1;
        }

        @Override
        public GLLayer2 create(Pair<MapRenderer, Layer> object) {
          if (!(object.second instanceof HouseNumberOverlay)) return null;
          return new GLHouseNumberOverlay(object.first, (HouseNumberOverlay) object.second);
        }
      };

  /** Terrain height reads per frame, so a burst of terrain updates cannot stall the map. */
  private static final int MAX_ELEVATION_READS = 200;

  private static final Item[] EMPTY_ITEMS = new Item[0];

  private static final float EDGE_DP = 1f;
  private static final float GAP_DP = 1f;

  /** Directions in which the text is repeated to form its outline; offsets are whole pixels. */
  private static final float[][] OUTLINE = {
    {-1f, 0f},
    {1f, 0f},
    {0f, -1f},
    {0f, 1f},
    {-0.7f, -0.7f},
    {-0.7f, 0.7f},
    {0.7f, -0.7f},
    {0.7f, 0.7f}
  };

  /** Label plus the values that only the render thread can work out. */
  private static final class Item {
    final HouseNumberLabelPlanner.Label label;
    final float textWidth;
    double elevation = Double.NaN;
    int terrainVersion;

    Item(HouseNumberLabelPlanner.Label label, float textWidth) {
      this.label = label;
      this.textWidth = textWidth;
    }
  }

  private final HouseNumberOverlay overlay;
  private final GeoPoint geo = GeoPoint.createMutable();
  private final PointD xyz = new PointD(0d, 0d, 0d);
  private List<HouseNumberLabelPlanner.Label> source;
  private Item[] items = EMPTY_ITEMS;
  private GLRenderBatch2 batch;
  private GLText text;

  private GLHouseNumberOverlay(MapRenderer renderer, HouseNumberOverlay overlay) {
    super(renderer, overlay, GLMapView.RENDER_PASS_SPRITES);
    this.overlay = overlay;
  }

  @Override
  protected void drawImpl(GLMapView view, int renderPass) {
    if ((renderPass & GLMapView.RENDER_PASS_SPRITES) == 0) return;
    loadItems();
    if (items.length > 0) {
      LabelBoxes boxes = new LabelBoxes();
      drawItems(view, boxes);
      overlay.drawn = boxes;
    } else {
      overlay.drawn = LabelBoxes.EMPTY;
    }
  }

  @Override
  public void release() {
    if (batch != null) {
      batch.release();
      batch.dispose();
      batch = null;
    }
    text = null;
    source = null;
    items = EMPTY_ITEMS;
    overlay.drawn = LabelBoxes.EMPTY;
    super.release();
  }

  private void loadItems() {
    List<HouseNumberLabelPlanner.Label> current = overlay.labels;
    if (current == source) return;
    if (current.isEmpty()) {
      items = EMPTY_ITEMS;
      source = current;
      return;
    }
    if (text == null) text = GLText.getInstance(MapView.getDefaultTextFormat());
    Item[] next = new Item[current.size()];
    for (int i = 0; i < next.length; i++) {
      HouseNumberLabelPlanner.Label label = current.get(i);
      next[i] = new Item(label, text.getStringWidth(label.text));
    }
    items = next;
    source = current;
  }

  private void drawItems(GLMapView view, LabelBoxes boxes) {
    int color = overlay.edgeColor;
    // Glyphs must sit on whole pixels. Between pixels, texture filtering picks up the neighbouring
    // glyph in the font atlas and draws it as a hairline beside the text.
    float edge = Math.max(1, Math.round(EDGE_DP * overlay.density));
    float gap = GAP_DP * overlay.density;
    float height = text.getStringHeight() + 2 * edge;
    float textGrey = color == HouseNumberEdgeColor.BLACK.argb ? 1f : 0f;
    float edgeRed = (color >> 16 & 0xFF) / 255f;
    float edgeGreen = (color >> 8 & 0xFF) / 255f;
    float edgeBlue = (color & 0xFF) / 255f;

    if (batch == null) batch = new GLRenderBatch2();
    boolean depthTest = GLES30.glIsEnabled(GLES30.GL_DEPTH_TEST);
    if (depthTest) GLES30.glDisable(GLES30.GL_DEPTH_TEST);
    GLES20FixedPipeline.glGetFloatv(GLES20FixedPipeline.GL_PROJECTION, view.scratch.matrixF, 0);
    batch.setMatrix(GLES20FixedPipeline.GL_PROJECTION, view.scratch.matrixF, 0);
    GLES20FixedPipeline.glGetFloatv(GLES20FixedPipeline.GL_MODELVIEW, view.scratch.matrixF, 0);
    batch.setMatrix(GLES20FixedPipeline.GL_MODELVIEW, view.scratch.matrixF, 0);
    batch.begin(GLRenderBatch2.HINT_TWO_DIMENSION);
    try {
      int terrainVersion = view.getTerrainVersion();
      int reads = 0;
      for (Item item : items) {
        boolean stale = Double.isNaN(item.elevation) || item.terrainVersion != terrainVersion;
        if (stale && reads < MAX_ELEVATION_READS) {
          double elevation = view.getTerrainMeshElevation(item.label.lat, item.label.lon);
          item.elevation = Double.isNaN(elevation) ? 0d : elevation;
          item.terrainVersion = terrainVersion;
          reads++;
        }
        if (Double.isNaN(item.elevation)) continue;

        geo.set(
            item.label.lat,
            item.label.lon,
            (item.elevation + GLMapView.elevationOffset) * view.elevationScaleFactor);
        view.currentPass.scene.forward(geo, xyz);
        if (xyz.z > 1d) continue; // behind the camera

        float width = item.textWidth + 2 * edge;
        float left = Math.round(xyz.x - width / 2d);
        float bottom = Math.round(xyz.y - height / 2d);
        if (left > view.currentPass.right
            || left + width < view.currentPass.left
            || bottom > view.currentPass.top
            || bottom + height < view.currentPass.bottom) {
          continue;
        }
        if (!boxes.place(
            item.label, left - gap, bottom - gap, left + width + gap, bottom + height + gap)) {
          continue;
        }
        float textX = left + edge;
        float textY = Math.round(bottom + edge + text.getDescent());
        for (float[] offset : OUTLINE) {
          text.batch(
              batch,
              item.label.text,
              textX + Math.round(offset[0] * edge),
              textY + Math.round(offset[1] * edge),
              0f,
              edgeRed,
              edgeGreen,
              edgeBlue,
              1f);
        }
        text.batch(batch, item.label.text, textX, textY, 0f, textGrey, textGrey, textGrey, 1f);
      }
      if (reads == MAX_ELEVATION_READS) view.requestRefresh();
    } finally {
      batch.end();
      if (depthTest) GLES30.glEnable(GLES30.GL_DEPTH_TEST);
    }
  }
}
