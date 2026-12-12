package com.menny.android.anysoftkeyboard;

import android.app.Dialog;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.drawable.ColorDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.view.WindowManager.LayoutParams;
import androidx.annotation.RequiresApi;
import com.anysoftkeyboard.keyboards.views.KeyboardViewContainerView;
import java.util.function.Consumer;
import lt.klaviatura.advanced.AdvancedLtTheme;

/** The IME window covers the display. Only blur a non-interactive child behind its keys. */
@RequiresApi(31)
final class KeyboardBackdrop implements View.OnAttachStateChangeListener {
  private final KeyboardViewContainerView container;
  private final WindowManager manager;
  private final int[] position = new int[2];
  private final Consumer<Boolean> blurChanged = enabled -> refresh();
  private final View.OnLayoutChangeListener layoutChanged =
      (view, l, t, r, b, oldL, oldT, oldR, oldB) -> updateBounds();
  private Dialog backdrop;
  private boolean listening;

  KeyboardBackdrop(KeyboardViewContainerView container, WindowManager manager) {
    this.container = container;
    this.manager = manager;
    container.addOnAttachStateChangeListener(this);
    if (container.isAttachedToWindow()) onViewAttachedToWindow(container);
  }

  @Override
  public void onViewAttachedToWindow(View view) {
    listening = true;
    container.addOnLayoutChangeListener(layoutChanged);
    manager.addCrossWindowBlurEnabledListener(blurChanged);
    refresh();
  }

  void refresh() {
    if (!listening) return;
    if (!manager.isCrossWindowBlurEnabled()) {
      hide();
    } else if (backdrop == null) {
      final Dialog dialog = new Dialog(container.getContext(), android.R.style.Theme_Translucent_NoTitleBar);
      final Window window = dialog.getWindow();
      window.setType(LayoutParams.TYPE_APPLICATION_MEDIA);
      window.setGravity(Gravity.TOP | Gravity.START);
      window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
      window.setFormat(PixelFormat.TRANSLUCENT);
      window.clearFlags(LayoutParams.FLAG_DIM_BEHIND);
      window.addFlags(LayoutParams.FLAG_NOT_FOCUSABLE | LayoutParams.FLAG_NOT_TOUCHABLE
          | LayoutParams.FLAG_HARDWARE_ACCELERATED);
      final LayoutParams params = window.getAttributes();
      params.token = container.getWindowToken();
      params.setFitInsetsTypes(0);
      window.setAttributes(params);
      window.setBackgroundBlurRadius(Math.min(120,
          Math.round(32 * container.getResources().getDisplayMetrics().density)));
      backdrop = dialog;
      updateBounds();
    }
    container.setGlassBackground(AdvancedLtTheme.glassBackground(container.getContext(),
        backdrop != null && backdrop.isShowing()));
  }

  private void updateBounds() {
    if (backdrop == null || container.getWidth() == 0 || container.getHeight() == 0) return;
    container.getLocationInWindow(position);
    final Window window = backdrop.getWindow();
    final LayoutParams params = window.getAttributes();
    params.x = position[0];
    params.y = position[1];
    params.width = container.getWidth();
    params.height = container.getHeight();
    window.setAttributes(params);
    if (!backdrop.isShowing()) {
      try {
        backdrop.show();
      } catch (WindowManager.BadTokenException | SecurityException unavailable) {
        hide();
      }
      container.setGlassBackground(AdvancedLtTheme.glassBackground(container.getContext(),
          backdrop != null));
    }
  }

  private void hide() {
    if (backdrop != null) backdrop.dismiss();
    backdrop = null;
  }

  @Override
  public void onViewDetachedFromWindow(View view) {
    if (listening) manager.removeCrossWindowBlurEnabledListener(blurChanged);
    listening = false;
    container.removeOnLayoutChangeListener(layoutChanged);
    hide();
  }

  void close() {
    container.removeOnAttachStateChangeListener(this);
    onViewDetachedFromWindow(container);
  }
}
