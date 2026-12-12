package lt.klaviatura.advanced;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;
import com.anysoftkeyboard.keyboards.CondenseType;
import com.menny.android.anysoftkeyboard.R;
import androidx.core.util.Consumer;

/** Full-width switch rows keep long translated labels separate from the controls. */
public final class QuickSettingsView extends LinearLayout {
  public QuickSettingsView(
      Context context, boolean split, CondenseType hand,
      Consumer<Boolean> changeSplit, Consumer<CondenseType> changeHand) {
    super(context);
    setOrientation(VERTICAL);
    setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
    setPadding(dp(16), dp(12), dp(16), dp(8));
    GradientDrawable background = new GradientDrawable();
    background.setColor(AdvancedLtTheme.card(context));
    background.setCornerRadius(dp(18));
    setBackground(background);

    TextView title = new TextView(context);
    title.setText(R.string.advanced_lt_quick_settings);
    title.setTextColor(AdvancedLtTheme.text(context));
    title.setTextSize(17);
    title.setTypeface(Typeface.DEFAULT_BOLD);
    title.setPadding(0, 0, 0, dp(6));
    addView(title);

    Switch wide = addSwitch(R.string.advanced_lt_quick_split_keyboard, split);
    Switch left = addSwitch(R.string.advanced_lt_quick_one_handed_left,
        hand == CondenseType.CompactToLeft);
    Switch right = addSwitch(R.string.advanced_lt_quick_one_handed_right,
        hand == CondenseType.CompactToRight);
    wide.setOnCheckedChangeListener((button, checked) -> changeSplit.accept(checked));
    bindHand(left, right, CondenseType.CompactToLeft, changeHand);
    bindHand(right, left, CondenseType.CompactToRight, changeHand);
  }

  private static void bindHand(Switch button, Switch other, CondenseType mode,
      Consumer<CondenseType> changeHand) {
    button.setOnCheckedChangeListener((view, checked) -> {
      if (checked) {
        other.setChecked(false);
        changeHand.accept(mode);
      } else if (!other.isChecked()) {
        changeHand.accept(CondenseType.None);
      }
    });
  }

  private Switch addSwitch(int label, boolean checked) {
    Switch row = new Switch(getContext());
    row.setText(label);
    row.setTextSize(15);
    row.setTextColor(AdvancedLtTheme.text(getContext()));
    row.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
    row.setSingleLine(false);
    row.setShowText(false);
    row.setMinHeight(dp(52));
    row.setSwitchPadding(dp(12));
    row.setPadding(0, dp(6), 0, dp(6));
    row.setChecked(checked);
    addView(row, LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
    return row;
  }

  private int dp(int value) {
    return Math.round(value * getResources().getDisplayMetrics().density);
  }
}
