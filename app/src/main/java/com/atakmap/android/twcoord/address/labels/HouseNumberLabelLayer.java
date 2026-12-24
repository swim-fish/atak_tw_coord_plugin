package com.atakmap.android.twcoord.address.labels;

import com.atakmap.android.maps.MapView;
import com.atakmap.android.twcoord.address.ActiveDatasetRegistry;
import com.atakmap.android.twcoord.address.CountyActiveDataset;
import com.atakmap.android.twcoord.address.HouseNumberPoint;
import com.atakmap.coremap.log.Log;
import com.atakmap.coremap.maps.coords.GeoPoint;
import com.atakmap.map.AtakMapView;
import com.atakmap.map.layer.opengl.GLLayerFactory;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

/**
 * Prototype that shows house numbers on the map once it is zoomed in close enough.
 *
 * <p>Public methods run on the UI thread. Database reads run on one worker thread, which hands the
 * finished label list to {@link HouseNumberOverlay} for the render thread to draw.
 */
public final class HouseNumberLabelLayer {

  private static final String TAG = "HouseNumberLabelLayer";

  /** Labels appear at this ground resolution (metres per pixel) and closer. */
  static final double MAX_METRES_PER_PIXEL = 0.25;

  /**
   * ATAK's own resolution is measured at sea level, so over high ground it is much coarser than
   * what is on screen (about 3.5 m/px reported for 0.25 m/px at 4,000 m). Beyond this value the
   * view cannot be close, and the terrain ray casts are skipped.
   */
  private static final double MAX_NOMINAL_METRES_PER_PIXEL = 4.0;

  /** Half the distance between the two screen points used to measure the ground scale. */
  private static final float SCALE_PROBE_PX = 100f;

  /** Safety bound for one load; dense city blocks at the threshold need about 5,000 rows. */
  private static final int MAX_ROWS = 10_000;

  /**
   * Delay before a load, and so the shortest time between loads while the map keeps moving. The
   * timer is not restarted by further movement: following a moving target would otherwise postpone
   * the load for ever.
   */
  private static final long LOAD_DELAY_MS = 200L;

  private static final double CELL_WIDTH_DP = 48.0;
  private static final double CELL_HEIGHT_DP = 18.0;
  private static final float TAP_SLOP_DP = 8f;

  private final MapView mapView;
  private final ActiveDatasetRegistry registry;
  private final float density;
  private final ScheduledExecutorService worker;

  // UI thread only.
  private boolean enabled;
  private boolean showing;
  private volatile boolean closed;
  private ScheduledFuture<?> pending;

  // Written on the UI thread, read on the worker: the newest view when a load starts.
  private volatile LabelArea wantedArea;

  /**
   * True from scheduling a load until it starts. The worker clears it before reading {@link
   * #wantedArea}, so a movement during a load always gets its own load afterwards.
   */
  private volatile boolean loadQueued;

  // Written on the worker, read on the UI thread.
  private volatile LabelArea loadedArea;
  private volatile long loadedRevision = -1L;

  private final HouseNumberOverlay overlay;

  public HouseNumberLabelLayer(MapView mapView, ActiveDatasetRegistry registry) {
    this(
        mapView,
        registry,
        Executors.newSingleThreadScheduledExecutor(
            r -> {
              Thread t = new Thread(r, "twcoord-house-number-labels");
              t.setDaemon(true);
              return t;
            }));
  }

  /** Package-private test seam accepting a deterministic scheduler. */
  HouseNumberLabelLayer(
      MapView mapView, ActiveDatasetRegistry registry, ScheduledExecutorService worker) {
    this.mapView = mapView;
    this.registry = registry;
    this.density = mapView.getResources().getDisplayMetrics().density;
    this.worker = worker;
    this.overlay = new HouseNumberOverlay(density);
    GLLayerFactory.register(GLHouseNumberOverlay.SPI);
    // Below markers, so house numbers never cover them.
    mapView.addLayer(MapView.RenderStack.VECTOR_OVERLAYS, overlay);
  }

  HouseNumberOverlay overlayForTest() {
    return overlay;
  }

  public void setEnabled(boolean enabled) {
    if (closed || this.enabled == enabled) return;
    this.enabled = enabled;
    if (!enabled) hide();
  }

  public void setEdgeColor(HouseNumberEdgeColor color) {
    if (closed || overlay.edgeColor == color.argb) return;
    overlay.edgeColor = color.argb;
    requestRedraw();
  }

  /**
   * Full addresses behind the label at a map-view pixel; empty when no label is there. Plates that
   * share one position are all returned.
   */
  public List<String> addressesAt(float x, float y) {
    if (closed || !showing) return Collections.emptyList();
    HouseNumberLabelPlanner.Label label =
        overlay.drawn.hit(x, mapView.getHeight() - y, TAP_SLOP_DP * density);
    return label == null ? Collections.emptyList() : label.addresses;
  }

  /** Call after every camera change. Cheap while disabled, zoomed out or already loaded. */
  public void onViewChanged() {
    if (closed || !enabled) return;
    int width = mapView.getWidth();
    int height = mapView.getHeight();
    GeoPoint left = null;
    GeoPoint right = null;
    double resolution = Double.NaN;
    if (width > 0 && height > 0 && mapView.getMapResolution() <= MAX_NOMINAL_METRES_PER_PIXEL) {
      left = groundAt(width / 2f - SCALE_PROBE_PX, height / 2f);
      right = groundAt(width / 2f + SCALE_PROBE_PX, height / 2f);
      if (left != null && right != null) {
        resolution =
            LabelArea.metresPerPixel(
                left.getLatitude(),
                left.getLongitude(),
                right.getLatitude(),
                right.getLongitude(),
                2 * SCALE_PROBE_PX);
      }
    }
    if (!(resolution > 0 && resolution <= MAX_METRES_PER_PIXEL)) {
      hide();
      return;
    }

    showing = true;
    double lat = (left.getLatitude() + right.getLatitude()) / 2.0;
    double lon = (left.getLongitude() + right.getLongitude()) / 2.0;
    LabelArea current = loadedArea;
    if (current != null
        && loadedRevision == registry.revision()
        && current.serves(lat, lon, width, height, resolution)) {
      cancelPending();
      return;
    }
    wantedArea = LabelArea.around(lat, lon, width, height, resolution);
    if (!loadQueued) {
      loadQueued = true;
      pending = worker.schedule(this::loadWanted, LOAD_DELAY_MS, TimeUnit.MILLISECONDS);
    }
  }

  /** Must run before the dataset registry closes. */
  public void close() {
    if (closed) return;
    closed = true;
    showing = false;
    cancelPending();
    loadedArea = null;
    overlay.labels = Collections.emptyList();
    overlay.drawn = LabelBoxes.EMPTY;
    worker.shutdown();
    mapView.removeLayer(MapView.RenderStack.VECTOR_OVERLAYS, overlay);
    GLLayerFactory.unregister(GLHouseNumberOverlay.SPI);
  }

  private void hide() {
    cancelPending();
    if (!showing) return;
    showing = false;
    worker.execute(this::removeAllLabels);
  }

  private void cancelPending() {
    if (pending != null) pending.cancel(false);
    pending = null;
    loadQueued = false;
  }

  private GeoPoint groundAt(float x, float y) {
    GeoPoint point = mapView.inverse(x, y, AtakMapView.InverseMode.RayCast).get();
    return point != null && point.isValid() ? point : null;
  }

  private void requestRedraw() {
    com.atakmap.map.opengl.GLMapSurface surface = mapView.getGLSurface();
    if (surface == null) return;
    com.atakmap.map.opengl.GLMapView glView = surface.getGLMapView();
    if (glView != null) glView.requestRefresh();
  }

  private void removeAllLabels() {
    if (closed) return;
    loadedArea = null;
    overlay.labels = Collections.emptyList();
    overlay.drawn = LabelBoxes.EMPTY;
    requestRedraw();
  }

  private void loadWanted() {
    loadQueued = false;
    if (closed) return;
    load(wantedArea);
  }

  private void load(LabelArea area) {
    if (closed || area == null) return;
    try {
      long startNs = System.nanoTime();
      List<HouseNumberPoint> points = new ArrayList<>();
      long revision;
      try (ActiveDatasetRegistry.ReadSession session = registry.openReadSession()) {
        revision = session.revision();
        for (CountyActiveDataset county : session.datasets().values()) {
          int room = MAX_ROWS - points.size();
          if (room <= 0) break;
          points.addAll(
              county.facade().houseNumbersIn(area.south, area.west, area.north, area.east, room));
        }
      }
      if (closed) return;
      long queriedNs = System.nanoTime();
      List<HouseNumberLabelPlanner.Label> labels =
          HouseNumberLabelPlanner.plan(
              points, area.resolution, CELL_WIDTH_DP * density, CELL_HEIGHT_DP * density);
      if (closed) return;
      overlay.labels = labels;
      requestRedraw();
      loadedArea = area;
      loadedRevision = revision;
      Log.d(
          TAG,
          String.format(
              java.util.Locale.ROOT,
              "res=%.3f rows=%d%s labels=%d query=%dms plan=%dms",
              area.resolution,
              points.size(),
              points.size() >= MAX_ROWS ? " (truncated)" : "",
              labels.size(),
              (queriedNs - startNs) / 1_000_000,
              (System.nanoTime() - queriedNs) / 1_000_000));
    } catch (RuntimeException e) {
      // Includes "registry is closed" during plugin unload.
      Log.w(TAG, "house-number label load failed", e);
    }
  }
}
