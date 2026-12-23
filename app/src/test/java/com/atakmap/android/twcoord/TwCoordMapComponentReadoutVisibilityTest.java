package com.atakmap.android.twcoord;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.atakmap.android.maps.MapView;
import com.atakmap.android.twcoord.address.AddressSubsystem;
import com.atakmap.android.twcoord.coord.DisplayLine;
import com.atakmap.android.twcoord.coord.Formatter;
import com.atakmap.android.twcoord.coord.Wgs84;
import com.atakmap.android.twcoord.prefs.PreferenceStore;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

/** Master readout switch + coordinate-row switches applied by the map component. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35)
public final class TwCoordMapComponentReadoutVisibilityTest {

  private TwCoordMapComponent component;
  private TwCoordWidget widget;
  private AddressSubsystem subsystem;
  private PreferenceStore prefs;

  @Before
  public void setUp() throws Exception {
    component = new TwCoordMapComponent();
    widget = mock(TwCoordWidget.class);
    subsystem = mock(AddressSubsystem.class);
    prefs = new PreferenceStore(RuntimeEnvironment.getApplication());
    set(component, "widget", widget);
    set(component, "addressSubsystem", subsystem);
    set(component, "prefs", prefs);
  }

  @Test
  public void appliesStoredSwitchesToWidget() throws Exception {
    when(widget.isVisible()).thenReturn(true);
    prefs.setCoordRowMeVisible(true);

    applyReadoutVisibility();

    verify(widget).setRowVisibility(true, true, true, false);
  }

  @Test
  public void readoutTurnedBackOn_clearsAddressesResolvedBeforeHiding() throws Exception {
    when(widget.isVisible()).thenReturn(false);
    prefs.setReadoutVisible(true);

    applyReadoutVisibility();

    for (AddressSubsystem.Row r : AddressSubsystem.Row.values()) {
      verify(subsystem).clearRow(r);
    }
    verify(widget).setRowVisibility(true, true, false, false);
  }

  @Test
  public void readoutAlreadyVisible_keepsCurrentAddresses() throws Exception {
    when(widget.isVisible()).thenReturn(true);

    applyReadoutVisibility();

    verify(subsystem, never()).clearRow(any());
  }

  @Test
  public void readoutTurnedOff_keepsAddressStateForLaterRestore() throws Exception {
    when(widget.isVisible()).thenReturn(true);
    prefs.setReadoutVisible(false);

    applyReadoutVisibility();

    verify(subsystem, never()).clearRow(any());
    verify(widget).setRowVisibility(false, true, false, false);
  }

  @Test
  public void renderMapCentre_skipsProjectionAndLookupWhenHidden() throws Exception {
    MapView mapView = mock(MapView.class);
    set(component, "mapView", mapView);
    set(component, "strings", mock(Formatter.Strings.class));
    when(widget.isVisible()).thenReturn(false);
    when(widget.isMapCoordShown()).thenReturn(false);

    Method renderMapCentre = TwCoordMapComponent.class.getDeclaredMethod("renderMapCentre");
    renderMapCentre.setAccessible(true);
    renderMapCentre.invoke(component);

    verify(mapView, never()).getPoint();
    verify(widget, never()).render(any(), any(), any());
    verify(subsystem, never()).onCoord(any(), anyDouble(), anyDouble());
  }

  @Test
  public void scheduleMapCentreRefresh_coalescesBurstIntoSinglePost() throws Exception {
    MapView mapView = mock(MapView.class);
    set(component, "mapView", mapView);

    Method schedule = TwCoordMapComponent.class.getDeclaredMethod("scheduleMapCentreRefresh");
    schedule.setAccessible(true);
    schedule.invoke(component);
    schedule.invoke(component);
    schedule.invoke(component);

    verify(mapView, times(1)).post(any(Runnable.class));
  }

  @Test
  public void fixLostWhileMeRowHidden_isNotShownAsCurrentWhenRowReturns() throws Exception {
    set(component, "mapView", mock(MapView.class, RETURNS_DEEP_STUBS));
    Formatter.Strings strings = mock(Formatter.Strings.class);
    when(strings.labelMe()).thenReturn("ME");
    when(strings.stateNoFix()).thenReturn("no fix");
    when(strings.stateNoPermission()).thenReturn("no permission");
    set(component, "strings", strings);
    SelfMarkerSubscriber.Listener listener =
        (SelfMarkerSubscriber.Listener) get(component, "subListener");
    when(widget.isVisible()).thenReturn(true);

    when(widget.isMeCoordShown()).thenReturn(true);
    listener.onFreshFix(new Wgs84(24.14, 120.67, 1L, Wgs84.Source.DEVICE_LOCATION));
    assertThat(((DisplayLine) get(component, "lastMeLine")).state())
        .isEqualTo(DisplayLine.State.OK);

    when(widget.isMeCoordShown()).thenReturn(false);
    listener.onStale();
    verify(widget, times(1)).render(any(), any(), any()); // hidden row: recorded, not drawn

    when(widget.isMeCoordShown()).thenReturn(true);
    Method render = TwCoordMapComponent.class.getDeclaredMethod("renderMeFromLastKnown");
    render.setAccessible(true);
    render.invoke(component);

    assertThat(((DisplayLine) get(component, "lastMeLine")).state())
        .isIn(DisplayLine.State.NO_FIX, DisplayLine.State.NO_PERMISSION);
  }

  private static Object get(Object target, String fieldName) throws Exception {
    Field field = TwCoordMapComponent.class.getDeclaredField(fieldName);
    field.setAccessible(true);
    return field.get(target);
  }

  private void applyReadoutVisibility() throws Exception {
    Method m = TwCoordMapComponent.class.getDeclaredMethod("applyReadoutVisibility");
    m.setAccessible(true);
    m.invoke(component);
  }

  private static void set(Object target, String fieldName, Object value) throws Exception {
    Field field = TwCoordMapComponent.class.getDeclaredField(fieldName);
    field.setAccessible(true);
    field.set(target, value);
  }
}
