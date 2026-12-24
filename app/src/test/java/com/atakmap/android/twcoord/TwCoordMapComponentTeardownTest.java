package com.atakmap.android.twcoord;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import android.app.AlertDialog;
import com.atakmap.android.ipc.AtakBroadcast;
import com.atakmap.android.twcoord.address.ActiveDatasetRegistry;
import com.atakmap.android.twcoord.address.AddressBundleImporter;
import com.atakmap.android.twcoord.address.AddressSubsystem;
import com.atakmap.android.twcoord.address.AtakFileSystem;
import com.atakmap.android.twcoord.address.BatchImportCoordinator;
import com.atakmap.android.twcoord.address.boundary.TownshipBoundaryFacade;
import com.atakmap.android.twcoord.address.labels.HouseNumberLabelLayer;
import com.atakmap.android.twcoord.address.lookup.AddressLookupService;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Path;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.InOrder;
import org.mockito.MockedStatic;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

/**
 * Verifies {@link TwCoordMapComponent#onDestroyImpl} teardown order, dialog cleanup, static-holder
 * clearing, and that destroyed components never remount a leaked boundary database handle.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35)
public final class TwCoordMapComponentTeardownTest {

  @Test
  public void onDestroyImpl_closesWorkersBeforeBoundaryFacadeAndClearsStatics() throws Exception {
    TwCoordMapComponent component = new TwCoordMapComponent();
    AddressSubsystem subsystem = mock(AddressSubsystem.class);
    AddressLookupService lookupService = mock(AddressLookupService.class);
    HouseNumberLabelLayer labelLayer = mock(HouseNumberLabelLayer.class);
    TownshipBoundaryFacade boundaryFacade = mock(TownshipBoundaryFacade.class);
    ActiveDatasetRegistry registry = mock(ActiveDatasetRegistry.class);
    AddressBundleImporter importer = mock(AddressBundleImporter.class);
    BatchImportCoordinator coordinator = mock(BatchImportCoordinator.class);

    set(component, "addressSubsystem", subsystem);
    set(component, "addressLookupService", lookupService);
    set(component, "houseNumberLabels", labelLayer);
    set(component, "addressBoundaryFacade", boundaryFacade);
    set(component, "addressRegistry", registry);
    set(component, "addressImporter", importer);
    set(component, "addressCoordinator", coordinator);
    setStatic(TwCoordMapComponent.class, "staticAddressImporter", importer);
    setStatic(TwCoordMapComponent.class, "staticAddressRegistry", registry);
    setStatic(TwCoordMapComponent.class, "staticAddressCoordinator", coordinator);
    setStatic(
        TwCoordPreferenceFragment.class, "pluginContext", RuntimeEnvironment.getApplication());

    try (MockedStatic<AtakBroadcast> broadcast = mockStatic(AtakBroadcast.class)) {
      broadcast.when(AtakBroadcast::getInstance).thenReturn(mock(AtakBroadcast.class));
      component.onDestroyImpl(null, null);
    }

    InOrder order = inOrder(subsystem, lookupService, labelLayer, boundaryFacade, registry);
    order.verify(subsystem).close();
    order.verify(lookupService).close();
    order.verify(labelLayer).close();
    order.verify(boundaryFacade).close();
    order.verify(registry).close();

    assertThat(TwCoordMapComponent.getAddressImporter()).isNull();
    assertThat(TwCoordMapComponent.getAddressRegistry()).isNull();
    assertThat(TwCoordMapComponent.getAddressCoordinator()).isNull();
    assertThat(getStatic(TwCoordPreferenceFragment.class, "pluginContext")).isNull();
    assertThat(get(component, "addressBoundaryFacade")).isNull();
  }

  @Test
  public void boundaryFacadeOrRemount_returnsNullAfterDestroyWithoutOpeningFile() throws Exception {
    TwCoordMapComponent component = new TwCoordMapComponent();
    AtakFileSystem fs = mock(AtakFileSystem.class);
    Path fakePath = mock(Path.class);
    when(fs.boundaryDbFile()).thenReturn(fakePath);
    set(component, "addressFileSystem", fs);

    try (MockedStatic<AtakBroadcast> broadcast = mockStatic(AtakBroadcast.class)) {
      broadcast.when(AtakBroadcast::getInstance).thenReturn(mock(AtakBroadcast.class));
      component.onDestroyImpl(null, null);
    }

    // Re-inject fs to prove the destroyed guard itself prevents remounting, not just null fs.
    set(component, "addressFileSystem", fs);
    Method remount = TwCoordMapComponent.class.getDeclaredMethod("boundaryFacadeOrRemount");
    remount.setAccessible(true);
    Object result = remount.invoke(component);

    assertThat(result).isNull();
    verify(fs, never()).boundaryDbFile();
  }

  @Test
  public void onDestroyImpl_dismissesActiveHouseNumberDialogAndClearsReference() throws Exception {
    TwCoordMapComponent component = new TwCoordMapComponent();
    AlertDialog dialog = mock(AlertDialog.class);
    when(dialog.isShowing()).thenReturn(true);
    set(component, "activeHouseNumberDialog", dialog);

    try (MockedStatic<AtakBroadcast> broadcast = mockStatic(AtakBroadcast.class)) {
      broadcast.when(AtakBroadcast::getInstance).thenReturn(mock(AtakBroadcast.class));
      component.onDestroyImpl(null, null);
    }

    verify(dialog).dismiss();
    assertThat(get(component, "activeHouseNumberDialog")).isNull();
  }

  private static Object get(Object target, String fieldName) throws Exception {
    Field field = target.getClass().getDeclaredField(fieldName);
    field.setAccessible(true);
    return field.get(target);
  }

  private static void set(Object target, String fieldName, Object value) throws Exception {
    Field field = target.getClass().getDeclaredField(fieldName);
    field.setAccessible(true);
    field.set(target, value);
  }

  private static Object getStatic(Class<?> type, String fieldName) throws Exception {
    Field field = type.getDeclaredField(fieldName);
    field.setAccessible(true);
    return field.get(null);
  }

  private static void setStatic(Class<?> type, String fieldName, Object value) throws Exception {
    Field field = type.getDeclaredField(fieldName);
    field.setAccessible(true);
    field.set(null, value);
  }
}
