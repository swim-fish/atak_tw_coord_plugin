package com.atakmap.android.twcoord;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.atakmap.android.twcoord.address.AddressSubsystem;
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
