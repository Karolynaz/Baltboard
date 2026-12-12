package lt.klaviatura.advanced;

import static androidx.test.core.app.ApplicationProvider.getApplicationContext;

import android.content.Context;
import android.graphics.Color;
import android.view.View;
import android.widget.Switch;
import com.anysoftkeyboard.AnySoftKeyboardRobolectricTestRunner;
import com.anysoftkeyboard.keyboards.CondenseType;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowNativePaint;

@RunWith(AnySoftKeyboardRobolectricTestRunner.class)
public class QuickSettingsViewTest {
  @Test
  @Config(sdk = 32, qualifiers = "lt", shadows = ShadowNativePaint.class)
  @GraphicsMode(GraphicsMode.Mode.NATIVE)
  public void longLabelsWrapAndSwitchesShareTheRightEdge() {
    Context context = getApplicationContext();
    QuickSettingsView panel = new QuickSettingsView(context, false, CondenseType.None,
        ignored -> {}, ignored -> {});
    int width = Math.round(280 * context.getResources().getDisplayMetrics().density);
    panel.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
        View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
    panel.layout(0, 0, width, panel.getMeasuredHeight());
    for (int i = 1; i <= 3; i++) {
      Switch row = (Switch) panel.getChildAt(i);
      Assert.assertEquals(panel.getPaddingLeft(), row.getLeft());
      Assert.assertEquals(width - panel.getPaddingRight(), row.getRight());
      Assert.assertTrue(row.getCompoundPaddingRight() > row.getCompoundPaddingLeft());
    }
    Switch split = (Switch) panel.getChildAt(1);
    Assert.assertTrue(split.getText().toString().startsWith("Padalyta"));
    Assert.assertTrue(split.getLineCount() > 1);
    Assert.assertEquals(split.getText().length(),
        split.getLayout().getLineEnd(split.getLineCount() - 1));
  }

  @Test
  public void handChoiceChangesOnceAndDoesNotAffectSplit() {
    List<CondenseType> hands = new ArrayList<>();
    List<Boolean> split = new ArrayList<>();
    QuickSettingsView panel = new QuickSettingsView(getApplicationContext(), true,
        CondenseType.CompactToLeft, split::add, hands::add);
    Switch wide = (Switch) panel.getChildAt(1);
    Switch left = (Switch) panel.getChildAt(2);
    Switch right = (Switch) panel.getChildAt(3);
    Assert.assertTrue(left.isChecked());
    right.performClick();
    Assert.assertFalse(left.isChecked());
    Assert.assertTrue(right.isChecked());
    Assert.assertTrue(wide.isChecked());
    wide.performClick();
    right.performClick();
    Assert.assertEquals(Arrays.asList(CondenseType.CompactToRight, CondenseType.None), hands);
    Assert.assertEquals(Arrays.asList(false), split);
  }

  @Test
  @Config(sdk = 32)
  public void fallbackHidesSharpContentWhileBlurredGlassLetsColorThrough() {
    Context context = getApplicationContext();
    for (int color : AdvancedLtTheme.glassBackground(context, false).getColors()) {
      Assert.assertEquals(255, Color.alpha(color));
    }
    for (int color : AdvancedLtTheme.glassBackground(context, true).getColors()) {
      Assert.assertTrue(Color.alpha(color) < 255);
    }
  }
}
