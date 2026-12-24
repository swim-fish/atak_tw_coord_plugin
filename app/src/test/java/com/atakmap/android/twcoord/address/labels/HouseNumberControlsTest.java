package com.atakmap.android.twcoord.address.labels;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;

import android.content.Context;
import android.preference.PreferenceManager;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Switch;
import android.widget.TextView;
import com.atakmap.android.twcoord.plugin.R;
import com.atakmap.android.twcoord.prefs.PreferenceStore;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, packageName = "com.atakmap.android.twcoord.plugin")
public final class HouseNumberControlsTest {

  private PreferenceStore prefs;
  private View page;
  private HouseNumberControls controls;

  @Before
  public void setUp() {
    Context context = RuntimeEnvironment.getApplication();
    PreferenceManager.getDefaultSharedPreferences(context).edit().clear().commit();
    prefs = new PreferenceStore(context);
    page = LayoutInflater.from(context).inflate(R.layout.offline_address_page, null);
    assertThat(page.findViewById(R.id.house_number_card).getVisibility()).isEqualTo(View.GONE);
    controls = new HouseNumberControls(page, context, prefs);
  }

  @After
  public void tearDown() {
    prefs.dispose();
  }

  @Test
  public void switchStoresTheSettingAndShowsTheColours() {
    Switch toggle = page.findViewById(R.id.house_number_switch);
    View colors = page.findViewById(R.id.house_number_color_group);
    assertThat(page.findViewById(R.id.house_number_card).getVisibility()).isEqualTo(View.VISIBLE);
    assertThat(toggle.isChecked()).isFalse();
    assertThat(colors.getVisibility()).isEqualTo(View.GONE);

    toggle.performClick();
    assertThat(prefs.isHouseNumberLabelsEnabled()).isTrue();
    assertThat(colors.getVisibility()).isEqualTo(View.VISIBLE);

    toggle.performClick();
    assertThat(prefs.isHouseNumberLabelsEnabled()).isFalse();
    assertThat(colors.getVisibility()).isEqualTo(View.GONE);
  }

  @Test
  public void eachSwatchStoresItsOwnColour() {
    ViewGroup swatches = page.findViewById(R.id.house_number_swatches);
    TextView name = page.findViewById(R.id.house_number_color_name);
    assertThat(swatches.getChildCount()).isEqualTo(HouseNumberEdgeColor.values().length);
    assertOnlySelected(swatches, HouseNumberEdgeColor.YELLOW);

    for (HouseNumberEdgeColor color : HouseNumberEdgeColor.values()) {
      View swatch = swatches.getChildAt(color.ordinal());
      swatch.performClick();
      assertThat(prefs.getHouseNumberEdgeColor()).isEqualTo(color);
      assertThat(name.getText().toString()).isEqualTo(swatch.getContentDescription().toString());
      assertOnlySelected(swatches, color);
    }
  }

  @Test
  public void refreshPicksUpChangesMadeInSettings() {
    prefs.setHouseNumberLabelsEnabled(true);
    prefs.setHouseNumberEdgeColor(HouseNumberEdgeColor.GREEN);

    controls.refresh();

    assertThat(((Switch) page.findViewById(R.id.house_number_switch)).isChecked()).isTrue();
    assertOnlySelected(page.findViewById(R.id.house_number_swatches), HouseNumberEdgeColor.GREEN);
  }

  @Test
  public void clickBoundary_containsRuntimeExceptionAndPropagatesFatalError() {
    Context context = RuntimeEnvironment.getApplication();
    View freshPage = LayoutInflater.from(context).inflate(R.layout.offline_address_page, null);
    PreferenceStore failingPrefs = mock(PreferenceStore.class);
    org.mockito.Mockito.when(failingPrefs.getHouseNumberEdgeColor())
        .thenReturn(HouseNumberEdgeColor.YELLOW);
    new HouseNumberControls(freshPage, context, failingPrefs);
    Switch toggle = freshPage.findViewById(R.id.house_number_switch);

    doThrow(new IllegalStateException("ordinary failure"))
        .when(failingPrefs)
        .setHouseNumberLabelsEnabled(true);
    assertThatCode(toggle::performClick).doesNotThrowAnyException();

    doThrow(new TestVirtualMachineError()).when(failingPrefs).setHouseNumberLabelsEnabled(false);
    assertThatThrownBy(toggle::performClick).isInstanceOf(TestVirtualMachineError.class);
  }

  private static final class TestVirtualMachineError extends VirtualMachineError {}

  private static void assertOnlySelected(ViewGroup swatches, HouseNumberEdgeColor expected) {
    for (HouseNumberEdgeColor color : HouseNumberEdgeColor.values()) {
      assertThat(swatches.getChildAt(color.ordinal()).isSelected())
          .as(color.name())
          .isEqualTo(color == expected);
    }
  }
}
