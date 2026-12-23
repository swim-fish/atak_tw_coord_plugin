package com.atakmap.android.twcoord.address;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import android.app.AlertDialog;
import androidx.fragment.app.FragmentActivity;
import com.atakmap.android.maps.MapView;
import com.atakmap.android.twcoord.address.AddressBundleImporterTest.TempFileSystem;
import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Collections;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.junit.runner.RunWith;
import org.mockito.MockedStatic;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

/** Verifies single-pass directory size scans and dialog cleanup on dispose. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public final class OfflineAddressReceiverPerformanceTest {

  @Rule public final TemporaryFolder tmp = new TemporaryFolder();

  private ExecutorService executor;
  private OfflineAddressReceiver receiver;

  @Before
  public void setUp() {
    executor = Executors.newSingleThreadExecutor();
  }

  @After
  public void tearDown() {
    if (receiver != null) receiver.disposeImpl();
    if (executor != null) executor.shutdownNow();
  }

  @Test
  public void bindStateBMultiCounty_scansEachCountyDirectoryOnce() throws Exception {
    TempFileSystem delegate = new TempFileSystem(tmp.getRoot().toPath());
    CountingFileSystem countingFs = new CountingFileSystem(delegate);
    AddressBundleImporter importer =
        new AddressBundleImporter(countingFs, new MessageDigestShaCalculator(), 3);
    ActiveDatasetRegistry registry =
        new ActiveDatasetRegistry(importer, ignored -> null, () -> ignored -> null, countingFs);
    registry.add(fakeDataset("台中市"));
    registry.add(fakeDataset("彰化縣"));

    FragmentActivity activity = Robolectric.buildActivity(FragmentActivity.class).create().get();
    MapView mapView = mock(MapView.class, RETURNS_DEEP_STUBS);
    when(mapView.getContext()).thenReturn(activity);
    try (MockedStatic<MapView> staticMapView = mockStatic(MapView.class)) {
      staticMapView.when(MapView::getMapView).thenReturn(mapView);
      receiver =
          new OfflineAddressReceiver(
              mapView, RuntimeEnvironment::getApplication, importer, executor, () -> {});
      receiver.setRegistry(registry);
      receiver.setFileSystem(countingFs);

      Method bind = OfflineAddressReceiver.class.getDeclaredMethod("bindFromActiveDataset");
      bind.setAccessible(true);
      bind.invoke(receiver);
    }

    assertThat(countingFs.countFor(countingFs.activeCountyDir("台中市"))).isEqualTo(1);
    assertThat(countingFs.countFor(countingFs.activeCountyDir("彰化縣"))).isEqualTo(1);
    registry.close();
  }

  @Test
  public void disposeImpl_dismissesShowingDialogAndClearsReference() throws Exception {
    TempFileSystem fs = new TempFileSystem(tmp.getRoot().toPath());
    AddressBundleImporter importer =
        new AddressBundleImporter(fs, new MessageDigestShaCalculator(), 3);
    FragmentActivity activity = Robolectric.buildActivity(FragmentActivity.class).create().get();
    MapView mapView = mock(MapView.class, RETURNS_DEEP_STUBS);
    when(mapView.getContext()).thenReturn(activity);
    try (MockedStatic<MapView> staticMapView = mockStatic(MapView.class)) {
      staticMapView.when(MapView::getMapView).thenReturn(mapView);
      receiver =
          new OfflineAddressReceiver(
              mapView, RuntimeEnvironment::getApplication, importer, executor, () -> {});

      AlertDialog dialog = mock(AlertDialog.class);
      when(dialog.isShowing()).thenReturn(true);
      Field activeDialog = OfflineAddressReceiver.class.getDeclaredField("activeDialog");
      activeDialog.setAccessible(true);
      activeDialog.set(receiver, dialog);

      receiver.disposeImpl();

      verify(dialog).dismiss();
      assertThat(activeDialog.get(receiver)).isNull();
      receiver = null;
    }
  }

  private static CountyActiveDataset fakeDataset(String county) {
    GeneratorMetadata gen =
        new GeneratorMetadata(
            3, "tgos", county, "115-01", null, null, null, 100L, Collections.emptyMap());
    ImportedManifest manifest = new ImportedManifest(Instant.now(), "0".repeat(64), false, 3);
    AddressDataset dataset =
        new AddressDataset(
            new File("/tmp/fake/" + county),
            new File("/tmp/fake/" + county + "/places.sqlite"),
            gen,
            manifest);
    AddressDatabaseFacade facade = mock(AddressDatabaseFacade.class);
    return new CountyActiveDataset(county, dataset, facade);
  }

  private static final class CountingFileSystem implements FileSystem {
    private final FileSystem delegate;
    private final Map<Path, AtomicInteger> sizeCalls = new ConcurrentHashMap<>();

    CountingFileSystem(FileSystem delegate) {
      this.delegate = delegate;
    }

    int countFor(Path dir) {
      AtomicInteger counter = sizeCalls.get(dir);
      return counter == null ? 0 : counter.get();
    }

    @Override
    public Path getActiveDir() {
      return delegate.getActiveDir();
    }

    @Override
    public Path createStagingDir() throws IOException {
      return delegate.createStagingDir();
    }

    @Override
    public OutputStream openWrite(Path path) throws IOException {
      return delegate.openWrite(path);
    }

    @Override
    public void atomicMove(Path src, Path dst) throws IOException {
      delegate.atomicMove(src, dst);
    }

    @Override
    public void deleteRecursively(Path path) {
      delegate.deleteRecursively(path);
    }

    @Override
    public boolean exists(Path path) {
      return delegate.exists(path);
    }

    @Override
    public long sizeOfDirectory(Path dir) {
      if (dir != null) {
        sizeCalls.computeIfAbsent(dir, ignored -> new AtomicInteger()).incrementAndGet();
      }
      return delegate.sizeOfDirectory(dir);
    }
  }
}
