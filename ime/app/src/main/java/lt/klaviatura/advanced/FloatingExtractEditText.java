package lt.klaviatura.advanced;

import android.content.Context;
import android.inputmethodservice.ExtractEditText;
import android.util.AttributeSet;
import android.view.View;

/** Keeps Android's native editor and caret active in the non-focusable IME window. */
public final class FloatingExtractEditText extends ExtractEditText {
  public FloatingExtractEditText(Context context, AttributeSet attrs) {
    super(context, attrs);
  }

  @Override
  public void onWindowFocusChanged(boolean hasWindowFocus) {
    super.onWindowFocusChanged(hasWindowFocus || (isShown() && isEnabled()));
  }

  @Override
  protected void onVisibilityChanged(View changedView, int visibility) {
    super.onVisibilityChanged(changedView, visibility);
    if (isAttachedToWindow()) {
      super.onWindowFocusChanged(isShown() && isEnabled() && getWindowVisibility() == VISIBLE);
    }
  }

  @Override
  protected void onWindowVisibilityChanged(int visibility) {
    super.onWindowVisibilityChanged(visibility);
    super.onWindowFocusChanged(visibility == VISIBLE && isShown() && isEnabled());
  }
}
