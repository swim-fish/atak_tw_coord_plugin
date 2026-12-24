package com.atakmap.android.twcoord.address.labels;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import android.content.res.Resources;
import android.util.DisplayMetrics;
import android.util.Pair;
import com.atakmap.android.maps.MapView;
import com.atakmap.android.twcoord.address.ActiveDatasetRegistry;
import com.atakmap.android.twcoord.address.AddressBundleImporter;
import com.atakmap.android.twcoord.address.AddressDatabaseFacade;
import com.atakmap.android.twcoord.address.AddressDataset;
import com.atakmap.android.twcoord.address.CountyActiveDataset;
import com.atakmap.android.twcoord.address.FileSystem;
import com.atakmap.android.twcoord.address.GeneratorMetadata;
import com.atakmap.android.twcoord.address.HouseNumberPoint;
import com.atakmap.android.twcoord.address.ImportedManifest;
import com.atakmap.android.twcoord.address.MessageDigestShaCalculator;
import com.atakmap.coremap.maps.coords.GeoPoint;
import com.atakmap.coremap.maps.coords.GeoPointMetaData;
import com.atakmap.map.AtakMapView;
import com.atakmap.map.MapRenderer;
import com.atakmap.map.layer.opengl.GLLayerFactory;
import com.atakmap.map.opengl.GLMapView;
import com.atakmap.opengl.GLRenderBatch2;
import java.io.File;
import java.lang.reflect.Field;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Collections;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.AbstractExecutorService;
import java.util.concurrent.Callable;
import java.util.concurrent.Delayed;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.MockedStatic;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Lifecycle, scale-gating, pan-reuse, and memory-hygiene tests for {@link HouseNumberLabelLayer}
 * and {@link GLHouseNumberOverlay}.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public final class HouseNumberLabelLayerTest {

  private static final double LAT = 24.1447;
  private static final double LON = 120.6777;

  private MapView mapView;
  private ActiveDatasetRegistry registry;
  private AddressDatabaseFacade facade;
  private ManualScheduler scheduler;

  @Before
  public void setUp() {
    mapView = mock(MapView.class);
    Resources resources = mock(Resources.class);
    DisplayMetrics metrics = new DisplayMetrics();
    metrics.density = 2.0f;
    when(resources.getDisplayMetrics()).thenReturn(metrics);
    when(mapView.getResources()).thenReturn(resources);
    when(mapView.getWidth()).thenReturn(1080);
    when(mapView.getHeight()).thenReturn(1920);

    FileSystem fs = mock(FileSystem.class);
    AddressBundleImporter importer =
        new AddressBundleImporter(fs, new MessageDigestShaCalculator(), 3);
    registry = new ActiveDatasetRegistry(importer, ignored -> null, () -> ignored -> null, fs);
    facade = mock(AddressDatabaseFacade.class);
    when(facade.houseNumbersIn(anyDouble(), anyDouble(), anyDouble(), anyDouble(), anyInt()))
        .thenReturn(Collections.singletonList(new HouseNumberPoint(LAT, LON, "１號", "台中市西區大誠街１號")));
    GeneratorMetadata gen =
        new GeneratorMetadata(
            3, "tgos", "台中市", "115-01", null, null, null, 1L, Collections.emptyMap());
    ImportedManifest manifest = new ImportedManifest(Instant.now(), "0".repeat(64), false, 3);
    AddressDataset dataset =
        new AddressDataset(
            new File("/tmp/fake/taichung"),
            new File("/tmp/fake/taichung/places.sqlite"),
            gen,
            manifest);
    registry.add(new CountyActiveDataset("台中市", dataset, facade));
    scheduler = new ManualScheduler();
  }

  @After
  public void tearDown() {
    if (registry != null) registry.close();
  }

  @Test
  public void coarseNominalResolution_skipsRayCastAndSchedulesNoLoad() {
    when(mapView.getMapResolution()).thenReturn(10.0);
    try (MockedStatic<GLLayerFactory> factory = mockStatic(GLLayerFactory.class)) {
      HouseNumberLabelLayer layer = new HouseNumberLabelLayer(mapView, registry, scheduler);
      layer.setEnabled(true);

      layer.onViewChanged();

      verify(mapView, never()).inverse(anyFloat(), anyFloat(), any());
      assertThat(scheduler.pendingCount()).isZero();
      layer.close();
    }
  }

  @Test
  public void closeZoom_loadsLabelsReusesAreaOnShortPanAndClearsOnDisable() {
    stubGroundScale(LAT, LON, 0.20); // <= 0.25 m/px threshold
    try (MockedStatic<GLLayerFactory> factory = mockStatic(GLLayerFactory.class)) {
      HouseNumberLabelLayer layer = new HouseNumberLabelLayer(mapView, registry, scheduler);
      layer.setEnabled(true);

      layer.onViewChanged();
      assertThat(scheduler.pendingCount()).isEqualTo(1);
      scheduler.runAll();

      assertThat(layer.overlayForTest().labels).hasSize(1);
      assertThat(layer.overlayForTest().labels.get(0).text).isEqualTo("1");
      verify(facade, times(1))
          .houseNumbersIn(anyDouble(), anyDouble(), anyDouble(), anyDouble(), anyInt());

      // Short 5 m pan stays inside the padded LabelArea — must not schedule a second SQLite query.
      stubGroundScale(LAT + 5.0 / LabelArea.metresPerDegreeLat(), LON, 0.20);
      layer.onViewChanged();
      assertThat(scheduler.pendingCount()).isZero();
      verify(facade, times(1))
          .houseNumbersIn(anyDouble(), anyDouble(), anyDouble(), anyDouble(), anyInt());

      // Disabling clears both labels and drawn hit-boxes cleanly.
      layer.setEnabled(false);
      scheduler.runAll();
      assertThat(layer.overlayForTest().labels).isEmpty();
      assertThat(layer.overlayForTest().drawn).isSameAs(LabelBoxes.EMPTY);
      layer.close();
    }
  }

  @Test
  public void close_clearsStateUnregistersLayerAndIgnoresSubsequentEvents() {
    stubGroundScale(LAT, LON, 0.20);
    try (MockedStatic<GLLayerFactory> factory = mockStatic(GLLayerFactory.class)) {
      HouseNumberLabelLayer layer = new HouseNumberLabelLayer(mapView, registry, scheduler);
      layer.setEnabled(true);
      layer.onViewChanged();
      scheduler.runAll();
      assertThat(layer.overlayForTest().labels).hasSize(1);

      // Simulate missing GL surface during host teardown: close and setEdgeColor must stay safe.
      when(mapView.getGLSurface()).thenReturn(null);
      layer.close();

      assertThat(scheduler.isShutdown()).isTrue();
      assertThat(layer.overlayForTest().labels).isEmpty();
      assertThat(layer.overlayForTest().drawn).isSameAs(LabelBoxes.EMPTY);
      assertThat(layer.addressesAt(100f, 100f)).isEmpty();
      verify(mapView).removeLayer(MapView.RenderStack.VECTOR_OVERLAYS, layer.overlayForTest());
      factory.verify(() -> GLLayerFactory.unregister(GLHouseNumberOverlay.SPI));

      assertThatCode(
              () -> {
                layer.setEnabled(true);
                layer.setEdgeColor(HouseNumberEdgeColor.WHITE);
                layer.onViewChanged();
              })
          .doesNotThrowAnyException();
    }
  }

  @Test
  public void glOverlay_idleFrameReusesEmptyBoxesAndReleaseDisposesBatch() throws Exception {
    HouseNumberOverlay overlay = new HouseNumberOverlay(2.0f);
    MapRenderer renderer = mock(MapRenderer.class);
    GLHouseNumberOverlay glLayer =
        (GLHouseNumberOverlay) GLHouseNumberOverlay.SPI.create(Pair.create(renderer, overlay));
    assertThat(glLayer).isNotNull();

    // Idle frame (items.length == 0) never touches the GLMapView parameter, so passing null avoids
    // triggering GLMapView's JNI static initializer on the JVM.
    glLayer.drawImpl(null, GLMapView.RENDER_PASS_SPRITES);
    assertThat(overlay.drawn).isSameAs(LabelBoxes.EMPTY);

    // Calling again on an idle frame keeps the exact same EMPTY sentinel (zero per-frame alloc).
    glLayer.drawImpl(null, GLMapView.RENDER_PASS_SPRITES);
    assertThat(overlay.drawn).isSameAs(LabelBoxes.EMPTY);

    // Verify release() disposes the GLRenderBatch2 and clears retained references.
    GLRenderBatch2 batch = mock(GLRenderBatch2.class);
    Field batchField = GLHouseNumberOverlay.class.getDeclaredField("batch");
    batchField.setAccessible(true);
    batchField.set(glLayer, batch);

    glLayer.release();

    verify(batch).release();
    verify(batch).dispose();
    assertThat(batchField.get(glLayer)).isNull();
    assertThat(overlay.drawn).isSameAs(LabelBoxes.EMPTY);
  }

  @Test
  public void emptyLabelBoxes_isImmutable() {
    HouseNumberLabelPlanner.Label label =
        new HouseNumberLabelPlanner.Label(LAT, LON, "1", Collections.emptyList());
    assertThatThrownBy(() -> LabelBoxes.EMPTY.place(label, 0, 0, 10, 10))
        .isInstanceOf(UnsupportedOperationException.class);
  }

  private void stubGroundScale(double centreLat, double centreLon, double metresPerPixel) {
    when(mapView.getMapResolution()).thenReturn(metresPerPixel);
    double halfSpanLon = (100.0 * metresPerPixel) / LabelArea.metresPerDegreeLon(centreLat);
    GeoPointMetaData left = GeoPointMetaData.wrap(new GeoPoint(centreLat, centreLon - halfSpanLon));
    GeoPointMetaData right =
        GeoPointMetaData.wrap(new GeoPoint(centreLat, centreLon + halfSpanLon));
    when(mapView.inverse(1080 / 2f - 100f, 1920 / 2f, AtakMapView.InverseMode.RayCast))
        .thenReturn(left);
    when(mapView.inverse(1080 / 2f + 100f, 1920 / 2f, AtakMapView.InverseMode.RayCast))
        .thenReturn(right);
  }

  /** Minimal deterministic scheduler for single-threaded JVM testing. */
  private static final class ManualScheduler extends AbstractExecutorService
      implements ScheduledExecutorService {

    private final Deque<Task> tasks = new ArrayDeque<>();
    private boolean shutdown;

    int pendingCount() {
      int count = 0;
      for (Task task : tasks) {
        if (!task.cancelled) count++;
      }
      return count;
    }

    void runAll() {
      while (!tasks.isEmpty()) {
        Task task = tasks.pollFirst();
        if (!task.cancelled) task.runnable.run();
      }
    }

    @Override
    public ScheduledFuture<?> schedule(Runnable command, long delay, TimeUnit unit) {
      Task task = new Task(command);
      if (!shutdown) tasks.addLast(task);
      return task;
    }

    @Override
    public void execute(Runnable command) {
      if (!shutdown) tasks.addLast(new Task(command));
    }

    @Override
    public void shutdown() {
      shutdown = true;
    }

    @Override
    public List<Runnable> shutdownNow() {
      shutdown = true;
      tasks.clear();
      return Collections.emptyList();
    }

    @Override
    public boolean isShutdown() {
      return shutdown;
    }

    @Override
    public boolean isTerminated() {
      return shutdown && tasks.isEmpty();
    }

    @Override
    public boolean awaitTermination(long timeout, TimeUnit unit) {
      return isTerminated();
    }

    @Override
    public <V> ScheduledFuture<V> schedule(Callable<V> callable, long delay, TimeUnit unit) {
      throw new UnsupportedOperationException();
    }

    @Override
    public ScheduledFuture<?> scheduleAtFixedRate(
        Runnable command, long initialDelay, long period, TimeUnit unit) {
      throw new UnsupportedOperationException();
    }

    @Override
    public ScheduledFuture<?> scheduleWithFixedDelay(
        Runnable command, long initialDelay, long delay, TimeUnit unit) {
      throw new UnsupportedOperationException();
    }

    private static final class Task implements ScheduledFuture<Object> {
      final Runnable runnable;
      boolean cancelled;

      Task(Runnable runnable) {
        this.runnable = runnable;
      }

      @Override
      public long getDelay(TimeUnit unit) {
        return 0;
      }

      @Override
      public int compareTo(Delayed o) {
        return 0;
      }

      @Override
      public boolean cancel(boolean mayInterruptIfRunning) {
        cancelled = true;
        return true;
      }

      @Override
      public boolean isCancelled() {
        return cancelled;
      }

      @Override
      public boolean isDone() {
        return cancelled;
      }

      @Override
      public Object get() {
        return null;
      }

      @Override
      public Object get(long timeout, TimeUnit unit) {
        return null;
      }
    }
  }
}
