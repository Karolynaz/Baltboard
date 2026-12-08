package lt.klaviatura.advanced;

import static androidx.test.core.app.ApplicationProvider.getApplicationContext;

import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.ScrollView;
import android.widget.TextView;
import com.anysoftkeyboard.AnySoftKeyboardRobolectricTestRunner;
import com.menny.android.anysoftkeyboard.AnyApplication;
import com.menny.android.anysoftkeyboard.R;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowPopupMenu;

@RunWith(AnySoftKeyboardRobolectricTestRunner.class)
public class AdvancedLtRewriteViewTest {
  private List<Button> buttons(View view) {
    List<Button> all = new ArrayList<>();
    if (view instanceof Button) all.add((Button) view);
    if (view instanceof ViewGroup) {
      for (int i = 0; i < ((ViewGroup) view).getChildCount(); i++) {
        all.addAll(buttons(((ViewGroup) view).getChildAt(i)));
      }
    }
    return all;
  }

  @Test
  public void resultActionsAndCancelAreIndependent() {
    int[] calls = new int[3];
    AdvancedLtRewriteView panel =
        new AdvancedLtRewriteView(getApplicationContext(), () -> calls[0]++);
    panel.result("Corrected text", () -> calls[1]++, () -> calls[2]++);
    List<Button> actions = buttons(panel);
    for (Button button : actions) {
      Assert.assertEquals(View.VISIBLE, button.getVisibility());
      button.performClick();
    }
    Assert.assertArrayEquals(new int[] {1, 1, 1}, calls);
  }

  @Test
  public void errorOffersRetryWithoutStaleCopyOrReplace() {
    int[] calls = new int[2];
    AdvancedLtRewriteView panel =
        new AdvancedLtRewriteView(getApplicationContext(), () -> calls[0]++);
    panel.result("old", () -> Assert.fail(), () -> Assert.fail());
    panel.error("Offline", () -> calls[1]++);
    List<Button> actions = buttons(panel);
    Assert.assertEquals(View.GONE, actions.get(1).getVisibility());
    Assert.assertEquals(View.GONE, actions.get(2).getVisibility());
    actions.get(0).performClick();
    Assert.assertArrayEquals(new int[] {0, 1}, calls);
    panel.loading();
    actions.get(0).performClick();
    Assert.assertEquals(1, calls[0]);
  }

  @Test
  public void systemInsetsDoNotAccumulate() {
    AdvancedLtRewriteView panel = new AdvancedLtRewriteView(getApplicationContext(), () -> {});
    panel.setBottomOffset(0);
    int base = panel.getPaddingBottom();
    panel.setBottomOffset(40);
    panel.setBottomOffset(40);
    Assert.assertEquals(base + 40, panel.getPaddingBottom());
  }

  @Test
  public void refreshThemeUpdatesSurfaceCardAndTextColors() {
    var context = getApplicationContext();
    var factory = AnyApplication.getKeyboardThemeFactory(context);
    factory.setAddOnEnabled(AdvancedLtTheme.NIGHT, true);
    AdvancedLtRewriteView panel = new AdvancedLtRewriteView(context, () -> {});
    factory.setAddOnEnabled(AdvancedLtTheme.DAY, true);
    panel.refreshTheme();
    Assert.assertEquals(
        AdvancedLtTheme.surface(context),
        ((android.graphics.drawable.ColorDrawable) panel.getBackground()).getColor());
    LinearLayout card = (LinearLayout) panel.getChildAt(1);
    TextView body = (TextView) ((ScrollView) card.getChildAt(0)).getChildAt(0);
    Assert.assertEquals(AdvancedLtTheme.text(context), body.getCurrentTextColor());
    TextView title = panel.findViewById(R.id.advanced_lt_rewrite_title);
    Assert.assertEquals(AdvancedLtTheme.text(context), title.getCurrentTextColor());
  }

  @Test
  @Config(qualifiers = "lt")
  public void showsResultByDefaultAndTogglesDiffWhenTappingGrayArea() {
    AdvancedLtRewriteView panel = new AdvancedLtRewriteView(getApplicationContext(), () -> {});
    TextView title = panel.findViewById(R.id.advanced_lt_rewrite_title);
    Assert.assertEquals("Taisyti klaidas", title.getText().toString());
    Assert.assertEquals(Gravity.END, title.getGravity() & Gravity.END);
    LinearLayout toolbar = (LinearLayout) panel.getChildAt(0);
    Assert.assertSame(
        panel.findViewById(R.id.advanced_lt_rewrite_mode_picker),
        toolbar.getChildAt(toolbar.getChildCount() - 1));

    panel.result("labas rytas", "Labas rytas!", () -> {}, () -> {});
    TextView body = panel.findViewById(R.id.advanced_lt_rewrite_body);
    Assert.assertEquals("Labas rytas!", body.getText().toString());
    Assert.assertFalse(body.getText() instanceof android.text.Spanned);

    body.performClick();
    Assert.assertTrue(body.getText() instanceof android.text.Spanned);

    View grayCard = (View) panel.getChildAt(1);
    grayCard.performClick();
    Assert.assertEquals("Labas rytas!", body.getText().toString());
    Assert.assertFalse(body.getText() instanceof android.text.Spanned);
  }

  @Test
  public void modeDropdownIgnoresActiveOptionAndImmediatelyTriggersChangedOption() {
    AdvancedLtRewriteView panel = new AdvancedLtRewriteView(getApplicationContext(), () -> {});
    List<String> selected = new ArrayList<>();
    panel.setModeOptions(
        Arrays.asList(
            new AdvancedLtRewriteView.ModeOption("spelling", "Taisyti klaidas", "Taisyti klaidas"),
            new AdvancedLtRewriteView.ModeOption("shorten", "Sutrumpinti", "Sutrumpinti"),
            new AdvancedLtRewriteView.ModeOption("formal", "Formalus tonas", "Formalus tonas")),
        "spelling",
        selected::add);

    Assert.assertEquals(
        View.VISIBLE,
        panel.findViewById(R.id.advanced_lt_rewrite_dropdown_icon).getVisibility());

    View picker = panel.findViewById(R.id.advanced_lt_rewrite_mode_picker);
    picker.performClick();
    PopupMenu menu = ShadowPopupMenu.getLatestPopupMenu();
    Assert.assertNotNull(menu);
    Assert.assertEquals(3, menu.getMenu().size());

    Shadows.shadowOf(menu).getOnMenuItemClickListener().onMenuItemClick(menu.getMenu().getItem(0));
    Assert.assertTrue(selected.isEmpty());

    Shadows.shadowOf(menu).getOnMenuItemClickListener().onMenuItemClick(menu.getMenu().getItem(1));
    Assert.assertEquals(List.of("shorten"), selected);
    TextView title = panel.findViewById(R.id.advanced_lt_rewrite_title);
    Assert.assertEquals("Sutrumpinti", title.getText().toString());
  }
}
