package com.atakmap.android.twcoord.address.labels;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;
import com.atakmap.android.twcoord.plugin.R;
import com.atakmap.android.twcoord.prefs.PreferenceStore;
import com.atakmap.coremap.log.Log;

/**
 * House-number switch and outline-colour swatches on the Tools page. Reads and writes the same
 * preferences as the settings screen; the map follows through the preference listener.
 */
public final class HouseNumberControls {

  private static final String TAG = "HouseNumberControls";
  private static final int SWATCH_HEIGHT_DP = 48;
  private static final int SWATCH_INSET_DP = 5;

  private final Context context;
  private final PreferenceStore prefs;
  private final Switch toggle;
  private final View colorGroup;
  private final TextView colorName;
  private final LinearLayout swatches;
  private final String[] names;

  /**
   * @param page inflated {@code offline_address_page}
   * @param context localised plugin context the page was inflated with
   */
  public HouseNumberControls(View page, Context context, PreferenceStore prefs) {
    this.context = context;
    this.prefs = prefs;
    this.toggle = page.findViewById(R.id.house_number_switch);
    this.colorGroup = page.findViewById(R.id.house_number_color_group);
    this.colorName = page.findViewById(R.id.house_number_color_name);
    this.swatches = page.findViewById(R.id.house_number_swatches);
    this.names = context.getResources().getStringArray(R.array.house_number_edge_entries);
    addSwatches();
    toggle.setOnClickListener(
        v -> safeRun(() -> prefs.setHouseNumberLabelsEnabled(toggle.isChecked())));
    page.findViewById(R.id.house_number_card).setVisibility(View.VISIBLE);
    refresh();
  }

  /** Shows the stored values. Call whenever the page opens. */
  public void refresh() {
    boolean enabled = prefs.isHouseNumberLabelsEnabled();
    HouseNumberEdgeColor current = prefs.getHouseNumberEdgeColor();
    toggle.setChecked(enabled);
    colorGroup.setVisibility(enabled ? View.VISIBLE : View.GONE);
    colorName.setText(names[current.ordinal()]);
    for (HouseNumberEdgeColor color : HouseNumberEdgeColor.values()) {
      TextView swatch = (TextView) swatches.getChildAt(color.ordinal());
      boolean selected = color == current;
      swatch.setSelected(selected);
      swatch.setText(selected ? "✓" : "");
    }
  }

  private void addSwatches() {
    float density = context.getResources().getDisplayMetrics().density;
    for (HouseNumberEdgeColor color : HouseNumberEdgeColor.values()) {
      TextView swatch = new TextView(context);
      GradientDrawable fill = new GradientDrawable();
      fill.setColor(color.argb);
      fill.setCornerRadius(8 * density);
      fill.setStroke(Math.round(density), 0xFF7C7C7C);
      swatch.setBackground(new InsetDrawable(fill, Math.round(SWATCH_INSET_DP * density)));
      swatch.setGravity(Gravity.CENTER);
      swatch.setTextSize(20);
      swatch.setTextColor(color == HouseNumberEdgeColor.BLACK ? Color.WHITE : Color.BLACK);
      // Entries follow the enum order.
      swatch.setContentDescription(names[color.ordinal()]);
      swatch.setFocusable(true);
      swatch.setOnClickListener(v -> safeRun(() -> prefs.setHouseNumberEdgeColor(color)));
      swatches.addView(
          swatch, new LinearLayout.LayoutParams(0, Math.round(SWATCH_HEIGHT_DP * density), 1f));
    }
  }

  /** Applies a change, then shows what was actually stored. Must not throw into ATAK. */
  private void safeRun(Runnable change) {
    try {
      change.run();
      refresh();
    } catch (RuntimeException e) {
      Log.w(TAG, "house-number control failed", e);
    }
  }
}
