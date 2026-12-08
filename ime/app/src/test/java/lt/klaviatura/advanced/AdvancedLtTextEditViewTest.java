package lt.klaviatura.advanced;

import static androidx.test.core.app.ApplicationProvider.getApplicationContext;

import android.content.Context;
import android.graphics.drawable.ColorDrawable;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import com.anysoftkeyboard.AnySoftKeyboardRobolectricTestRunner;
import com.menny.android.anysoftkeyboard.AnyApplication;
import java.util.ArrayList;
import java.util.List;
import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AnySoftKeyboardRobolectricTestRunner.class)
public class AdvancedLtTextEditViewTest {

  @Test
  public void directionalSelectClipboardAndCloseCallbacksWorkCorrectly() {
    final Context context = getApplicationContext();
    final List<String> events = new ArrayList<>();
    final AdvancedLtTextEditView view =
        new AdvancedLtTextEditView(
            context,
            new AdvancedLtTextEditView.Listener() {
              @Override
              public void onClose() {
                events.add("close");
              }

              @Override
              public void onMove(int keyEventCode, boolean selecting) {
                events.add("move:" + keyEventCode + ":" + selecting);
              }

              @Override
              public void onSelectAll() {
                events.add("select_all");
              }

              @Override
              public void onCopy() {
                events.add("copy");
              }

              @Override
              public void onCut() {
                events.add("cut");
              }

              @Override
              public void onPaste() {
                events.add("paste");
              }

              @Override
              public void onBackspace() {
                events.add("backspace");
              }

              @Override
              public void onForwardDelete() {
                events.add("forward_delete");
              }

              @Override
              public void onUndo() {
                events.add("undo");
              }

              @Override
              public void onRedo() {
                events.add("redo");
              }
            });

    Assert.assertFalse(view.isSelecting());

    findButton(view, "←").performClick();
    Assert.assertTrue(events.contains("move:" + KeyEvent.KEYCODE_DPAD_LEFT + ":false"));

    findButton(view, "Select").performClick();
    Assert.assertTrue(view.isSelecting());
    findButton(view, "→").performClick();
    Assert.assertTrue(events.contains("move:" + KeyEvent.KEYCODE_DPAD_RIGHT + ":true"));

    findButton(view, "↖").performClick();
    Assert.assertTrue(events.contains("move:" + KeyEvent.KEYCODE_MOVE_HOME + ":true"));
    findButton(view, "↘").performClick();
    Assert.assertTrue(events.contains("move:" + KeyEvent.KEYCODE_MOVE_END + ":true"));

    findButton(view, "Copy").performClick();
    Assert.assertFalse(view.isSelecting());
    Assert.assertTrue(events.contains("copy"));

    findButton(view, "Select all").performClick();
    findButton(view, "Cut").performClick();
    findButton(view, "Paste").performClick();
    findButton(view, "⌫").performClick();
    findButton(view, "⌦").performClick();

    final ViewGroup topBar = (ViewGroup) view.getChildAt(0);
    topBar.getChildAt(0).performClick(); // close
    topBar.getChildAt(3).performClick(); // undo
    topBar.getChildAt(4).performClick(); // redo

    Assert.assertTrue(events.contains("select_all"));
    Assert.assertTrue(events.contains("cut"));
    Assert.assertTrue(events.contains("paste"));
    Assert.assertTrue(events.contains("backspace"));
    Assert.assertTrue(events.contains("forward_delete"));
    Assert.assertTrue(events.contains("close"));
    Assert.assertTrue(events.contains("undo"));
    Assert.assertTrue(events.contains("redo"));
  }

  @Test
  public void refreshThemeAndBottomOffsetWorkCleanly() {
    final Context context = getApplicationContext();
    final var factory = AnyApplication.getKeyboardThemeFactory(context);
    factory.setAddOnEnabled(AdvancedLtTheme.NIGHT, true);
    final AdvancedLtTextEditView view =
        new AdvancedLtTextEditView(context, new NoopListener());

    final int baseBottom = view.getPaddingBottom();
    view.setBottomOffset(24);
    view.setBottomOffset(24);
    Assert.assertEquals(baseBottom + 24, view.getPaddingBottom());

    factory.setAddOnEnabled(AdvancedLtTheme.DAY, true);
    view.refreshTheme();
    Assert.assertEquals(
        AdvancedLtTheme.surface(context),
        ((ColorDrawable) view.getBackground()).getColor());
  }

  private static Button findButton(View root, String text) {
    final Button found = findButtonRecursive(root, text);
    if (found == null) throw new AssertionError("Button not found: " + text);
    return found;
  }

  private static Button findButtonRecursive(View root, String text) {
    if (root instanceof Button button && text.equals(button.getText().toString())) {
      return button;
    }
    if (root instanceof ViewGroup group) {
      for (int i = 0; i < group.getChildCount(); i++) {
        final Button found = findButtonRecursive(group.getChildAt(i), text);
        if (found != null) return found;
      }
    }
    return null;
  }

  private static final class NoopListener implements AdvancedLtTextEditView.Listener {
    @Override
    public void onClose() {}

    @Override
    public void onMove(int keyEventCode, boolean selecting) {}

    @Override
    public void onSelectAll() {}

    @Override
    public void onCopy() {}

    @Override
    public void onCut() {}

    @Override
    public void onPaste() {}

    @Override
    public void onBackspace() {}

    @Override
    public void onForwardDelete() {}

    @Override
    public void onUndo() {}

    @Override
    public void onRedo() {}
  }
}
