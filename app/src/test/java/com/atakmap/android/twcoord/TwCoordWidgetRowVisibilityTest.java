package com.atakmap.android.twcoord;

import static org.assertj.core.api.Assertions.assertThat;

import com.atakmap.android.twcoord.address.AddressRowState;
import com.atakmap.android.twcoord.coord.DisplayLine;
import com.atakmap.android.widgets.TextWidget;
import java.lang.reflect.Field;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** Master readout switch + per-location coordinate-row switches. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35)
public final class TwCoordWidgetRowVisibilityTest {

  private TwCoordWidget widget;
  private TextWidget mapRow;
  private TextWidget meRow;
  private TextWidget targetRow;
  private TextWidget mapAddressRow;
  private TextWidget meAddressRow;
  private TextWidget targetAddressRow;

  @Before
  public void setUp() throws Exception {
    widget = new TwCoordWidget(null);
    mapRow = row();
    meRow = row();
    targetRow = row();
    mapAddressRow = row();
    meAddressRow = row();
    targetAddressRow = row();
    set(widget, "mapRow", mapRow);
    set(widget, "meRow", meRow);
    set(widget, "targetRow", targetRow);
    set(widget, "mapAddrRow", mapAddressRow);
    set(widget, "meAddrRow", meAddressRow);
    set(widget, "targetAddrRow", targetAddressRow);
  }

  @Test
  public void meCoordinateSwitchOff_hidesOnlyMeRow() {
    widget.setRowVisibility(true, true, false, true);
    widget.render(line("MAP", "map"), line("ME", "me"), line("TGT", "target"));

    assertThat(mapRow.isVisible()).isTrue();
    assertThat(meRow.isVisible()).isFalse();
    assertThat(targetRow.isVisible()).isTrue();
  }

  @Test
  public void meCoordinateRowStaysHiddenAcrossFixUpdates() {
    widget.setRowVisibility(true, true, false, false);
    widget.render(line("MAP", "map"), line("ME", "no fix"), null);
    widget.render(line("MAP", "map"), line("ME", "fix 1"), null);
    widget.render(line("MAP", "map"), line("ME", "fix 2"), null);

    assertThat(meRow.isVisible()).isFalse();
    assertThat(meRow.getText()).contains("fix 2");
  }

  @Test
  public void targetCoordinateSwitchOff_keepsTargetRowHiddenWhenSelected() {
    widget.setRowVisibility(true, true, true, false);
    widget.render(null, null, line("TGT", "target"));

    assertThat(targetRow.isVisible()).isFalse();
  }

  @Test
  public void coordinateRowSwitchesDoNotHideAddressRows() {
    widget.setRowVisibility(true, false, false, false);
    widget.render(line("MAP", "map"), line("ME", "me"), line("TGT", "target"));
    widget.renderAddresses(
        AddressRowState.text("map address"),
        AddressRowState.text("me address"),
        AddressRowState.text("target address"));

    assertThat(mapRow.isVisible()).isFalse();
    assertThat(meRow.isVisible()).isFalse();
    assertThat(mapAddressRow.isVisible()).isTrue();
    assertThat(meAddressRow.isVisible()).isTrue();
    assertThat(targetAddressRow.isVisible()).isTrue();
  }

  @Test
  public void masterSwitchOff_addressUpdateDoesNotReshowAddressRow() {
    widget.setRowVisibility(true, true, true, true);
    widget.render(line("MAP", "map"), line("ME", "me"), null);
    widget.renderAddresses(
        AddressRowState.text("old map address"), AddressRowState.text("old me address"), null);

    widget.setVisible(false);
    widget.renderAddresses(
        AddressRowState.text("new map address"), AddressRowState.text("new me address"), null);

    assertThat(mapRow.isVisible()).isFalse();
    assertThat(meRow.isVisible()).isFalse();
    assertThat(mapAddressRow.isVisible()).isFalse();
    assertThat(meAddressRow.isVisible()).isFalse();
    // Text stays current so re-enabling shows the latest address.
    assertThat(mapAddressRow.getText()).isEqualTo("new map address");

    widget.setVisible(true);

    assertThat(mapAddressRow.isVisible()).isTrue();
    assertThat(meAddressRow.isVisible()).isTrue();
    assertThat(meAddressRow.getText()).isEqualTo("new me address");
  }

  @Test
  public void masterSwitchOff_targetSelectionDoesNotShowTargetRows() {
    widget.setRowVisibility(false, true, true, true);
    widget.render(null, null, line("TGT", "target"));
    widget.renderAddresses(null, null, AddressRowState.text("target address"));

    assertThat(targetRow.isVisible()).isFalse();
    assertThat(targetAddressRow.isVisible()).isFalse();
  }

  @Test
  public void targetSelectedWhileHidden_appearsWhenMasterSwitchReturns() {
    widget.setRowVisibility(false, true, true, true);
    widget.render(null, null, line("TGT", "target"));
    widget.renderAddresses(null, null, AddressRowState.text("target address"));

    widget.setVisible(true);

    assertThat(targetRow.isVisible()).isTrue();
    assertThat(targetAddressRow.isVisible()).isTrue();
  }

  @Test
  public void clearTargetWhileHidden_keepsTargetRowsHiddenAfterMasterSwitchReturns() {
    widget.setRowVisibility(false, true, true, true);
    widget.render(null, null, line("TGT", "target"));
    widget.renderAddresses(null, null, AddressRowState.text("target address"));

    widget.clearTarget();
    widget.setVisible(true);

    assertThat(targetRow.isVisible()).isFalse();
    assertThat(targetAddressRow.isVisible()).isFalse();
  }

  @Test
  public void defaultsShowOnlyMapCoordinateRow() {
    TwCoordWidget fresh = new TwCoordWidget(null);
    assertThat(fresh.isVisible()).isTrue();
    assertThat(fresh.isMapCoordShown()).isTrue();
    assertThat(fresh.isMeCoordShown()).isFalse();
  }

  private static TextWidget row() {
    return new TextWidget("", 2);
  }

  private static DisplayLine line(String label, String value) {
    return new DisplayLine(label, "TPC", value, "", DisplayLine.State.OK);
  }

  private static void set(Object target, String fieldName, Object value) throws Exception {
    Field field = target.getClass().getDeclaredField(fieldName);
    field.setAccessible(true);
    field.set(target, value);
  }
}
