package com.atakmap.android.twcoord.nativeentry;

import android.content.Context;
import android.util.AttributeSet;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.widget.RelativeLayout;
import android.widget.ScrollView;
import androidx.annotation.Nullable;
import androidx.annotation.VisibleForTesting;
import com.atakmap.android.twcoord.plugin.R;

/**
 * Shrink-wraps compact coordinate panes while keeping tall content above ATAK-owned controls.
 *
 * <p>ATAK's Go To / Convert Coordinate dialog ({@code coordinate_panel.xml}, verified against the
 * ATAK-CIV 5.5.1.10 source) places the pane holder {@code currentCoordPane} as a {@code
 * match_parent} child of a {@link RelativeLayout} and overlays the elevation and marker rows on its
 * bottom edge with {@code layout_alignParentBottom}. The height offered to the pane therefore
 * includes space those host rows cover. This view reserves the measured height of every
 * bottom-aligned sibling of the holder, so tall content scrolls instead of drawing under (and
 * stealing taps from) Elevation / Pull Elevation. Only public Android view APIs are used; when the
 * host hierarchy does not match, the fixed {@code native_entry_pane_max_height} cap still applies.
 */
public final class BoundedPaneScrollView extends ScrollView {

  /** Never shrink below one 48 dp row, even if the host overlay is unexpectedly tall. */
  private static final float MIN_VIEWPORT_DP = 48f;

  private final View.OnLayoutChangeListener overlayListener =
      (v, l, t, r, b, ol, ot, or, ob) -> {
        if (b - t != ob - ot) requestLayout();
      };

  @Nullable private RelativeLayout observedHost;

  public BoundedPaneScrollView(Context context) {
    this(context, null);
  }

  public BoundedPaneScrollView(Context context, @Nullable AttributeSet attrs) {
    this(context, attrs, 0);
  }

  public BoundedPaneScrollView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
    super(context, attrs, defStyleAttr);
  }

  @Override
  protected void onAttachedToWindow() {
    super.onAttachedToWindow();
    observeHostOverlay();
  }

  @Override
  protected void onDetachedFromWindow() {
    stopObservingHostOverlay();
    super.onDetachedFromWindow();
  }

  @Override
  protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
    int maxHeight = getResources().getDimensionPixelSize(R.dimen.native_entry_pane_max_height);
    int heightMode = View.MeasureSpec.getMode(heightMeasureSpec);
    int availableHeight = View.MeasureSpec.getSize(heightMeasureSpec);

    if (heightMode != View.MeasureSpec.UNSPECIFIED) {
      int reserved = hostOverlayHeight();
      if (reserved > 0) {
        int minViewport = Math.round(MIN_VIEWPORT_DP * getResources().getDisplayMetrics().density);
        maxHeight = Math.min(maxHeight, Math.max(minViewport, availableHeight - reserved));
      }
    }
    if (heightMode == View.MeasureSpec.UNSPECIFIED || availableHeight > maxHeight) {
      heightMeasureSpec = View.MeasureSpec.makeMeasureSpec(maxHeight, View.MeasureSpec.AT_MOST);
    }
    super.onMeasure(widthMeasureSpec, heightMeasureSpec);
  }

  /**
   * Height of the host rows overlaid on the pane holder's bottom edge, or 0 when this view is not
   * hosted inside a {@link RelativeLayout} with bottom-aligned siblings.
   */
  @VisibleForTesting
  int hostOverlayHeight() {
    View holder = paneHolder();
    if (holder == null) return 0;
    RelativeLayout host = (RelativeLayout) holder.getParent();
    int reserved = 0;
    for (int i = 0; i < host.getChildCount(); i++) {
      View sibling = host.getChildAt(i);
      if (sibling == holder || sibling.getVisibility() == View.GONE) continue;
      ViewGroup.LayoutParams lp = sibling.getLayoutParams();
      if (!(lp instanceof RelativeLayout.LayoutParams)) continue;
      RelativeLayout.LayoutParams rlp = (RelativeLayout.LayoutParams) lp;
      if (rlp.getRules()[RelativeLayout.ALIGN_PARENT_BOTTOM] == 0) continue;
      int height = sibling.getMeasuredHeight();
      if (height <= 0) height = sibling.getHeight();
      reserved = Math.max(reserved, height + rlp.topMargin + rlp.bottomMargin);
    }
    return reserved;
  }

  /** The ancestor whose parent is a RelativeLayout, i.e. ATAK's pane holder; null otherwise. */
  @Nullable
  private View paneHolder() {
    View child = this;
    ViewParent parent = getParent();
    // The pane is added directly to the holder; allow one wrapper level for host variations.
    for (int depth = 0; depth < 3 && parent instanceof View; depth++) {
      if (parent instanceof RelativeLayout) return child;
      child = (View) parent;
      parent = parent.getParent();
    }
    return null;
  }

  private void observeHostOverlay() {
    View holder = paneHolder();
    if (holder == null) return;
    RelativeLayout host = (RelativeLayout) holder.getParent();
    stopObservingHostOverlay();
    observedHost = host;
    for (int i = 0; i < host.getChildCount(); i++) {
      View sibling = host.getChildAt(i);
      if (sibling != holder) sibling.addOnLayoutChangeListener(overlayListener);
    }
  }

  private void stopObservingHostOverlay() {
    RelativeLayout host = observedHost;
    observedHost = null;
    if (host == null) return;
    for (int i = 0; i < host.getChildCount(); i++) {
      host.getChildAt(i).removeOnLayoutChangeListener(overlayListener);
    }
  }
}
