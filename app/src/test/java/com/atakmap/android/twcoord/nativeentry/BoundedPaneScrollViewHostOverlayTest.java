package com.atakmap.android.twcoord.nativeentry;

import static org.assertj.core.api.Assertions.assertThat;

import android.app.Activity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.RelativeLayout;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Mirrors ATAK's {@code coordinate_panel.xml}: the pane holder is a match_parent child of a
 * RelativeLayout whose elevation/marker rows overlay the holder's bottom edge.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35)
public final class BoundedPaneScrollViewHostOverlayTest {

  private Activity activity;
  private float density;

  @Before
  public void setUp() {
    activity = Robolectric.buildActivity(Activity.class).setup().get();
    density = activity.getResources().getDisplayMetrics().density;
  }

  @Test
  public void tallPaneStopsAboveHostOverlay() {
    Host host = buildHost(/* availableDp= */ 198, /* overlayDp= */ 87, /* contentDp= */ 175);

    layout(host);

    int paneBottom = host.holder.getTop() + host.pane.getBottom();
    assertThat(paneBottom).isLessThanOrEqualTo(host.overlay.getTop());
    assertThat(host.pane.getHeight()).isEqualTo(px(198 - 87));
  }

  @Test
  public void compactPaneKeepsItsNaturalHeight() {
    Host host = buildHost(198, 87, 60);

    layout(host);

    assertThat(host.pane.getHeight()).isEqualTo(px(60));
  }

  @Test
  public void withoutHostOverlayFixedCapStillApplies() {
    FrameLayout parent = new FrameLayout(activity);
    BoundedPaneScrollView pane = paneWithContent(400);
    parent.addView(pane);
    activity.setContentView(parent);
    parent.measure(
        View.MeasureSpec.makeMeasureSpec(px(600), View.MeasureSpec.EXACTLY),
        View.MeasureSpec.makeMeasureSpec(px(500), View.MeasureSpec.AT_MOST));

    assertThat(pane.hostOverlayHeight()).isZero();
    assertThat(pane.getMeasuredHeight()).isEqualTo(px(216));
  }

  @Test
  public void oversizedOverlayLeavesOneTouchRow() {
    Host host = buildHost(198, 190, 175);

    layout(host);

    assertThat(host.pane.getHeight()).isEqualTo(px(48));
  }

  private Host buildHost(int availableDp, int overlayDp, int contentDp) {
    RelativeLayout root = new RelativeLayout(activity);
    FrameLayout holder = new FrameLayout(activity);
    root.addView(
        holder,
        new RelativeLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    LinearLayout overlay = new LinearLayout(activity);
    overlay.addView(new View(activity), new LinearLayout.LayoutParams(px(100), px(overlayDp)));
    RelativeLayout.LayoutParams overlayLp =
        new RelativeLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    overlayLp.addRule(RelativeLayout.ALIGN_PARENT_BOTTOM);
    root.addView(overlay, overlayLp);
    BoundedPaneScrollView pane = paneWithContent(contentDp);
    holder.addView(pane);
    FrameLayout window = new FrameLayout(activity);
    window.addView(root, new FrameLayout.LayoutParams(px(600), px(availableDp)));
    activity.setContentView(window);
    return new Host(root, holder, overlay, pane);
  }

  private BoundedPaneScrollView paneWithContent(int contentDp) {
    BoundedPaneScrollView pane = new BoundedPaneScrollView(activity);
    LinearLayout content = new LinearLayout(activity);
    content.addView(new View(activity), new LinearLayout.LayoutParams(px(100), px(contentDp)));
    pane.addView(
        content,
        new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    pane.setLayoutParams(
        new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    return pane;
  }

  /** Two passes: the first sizes the overlay, its layout change requests the corrected pass. */
  private void layout(Host host) {
    View top = (View) host.root.getParent();
    for (int i = 0; i < 2; i++) {
      top.measure(
          View.MeasureSpec.makeMeasureSpec(px(600), View.MeasureSpec.EXACTLY),
          View.MeasureSpec.makeMeasureSpec(px(600), View.MeasureSpec.AT_MOST));
      top.layout(0, 0, top.getMeasuredWidth(), top.getMeasuredHeight());
    }
  }

  private int px(int dp) {
    return Math.round(dp * density);
  }

  private static final class Host {
    final RelativeLayout root;
    final FrameLayout holder;
    final LinearLayout overlay;
    final BoundedPaneScrollView pane;

    Host(
        RelativeLayout root, FrameLayout holder, LinearLayout overlay, BoundedPaneScrollView pane) {
      this.root = root;
      this.holder = holder;
      this.overlay = overlay;
      this.pane = pane;
    }
  }
}
