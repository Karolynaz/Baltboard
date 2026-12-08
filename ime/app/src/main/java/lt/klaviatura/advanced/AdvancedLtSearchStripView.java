package lt.klaviatura.advanced;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.HorizontalScrollView;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.annotation.NonNull;
import com.menny.android.anysoftkeyboard.R;
import java.util.List;
import java.util.function.Consumer;

/** Non-focusable in-IME search bar & results strip shown above the alphabet keyboard. */
public final class AdvancedLtSearchStripView extends LinearLayout {

  private final ImageButton mCloseButton;
  private final LinearLayout mQueryBox;
  private final TextView mQueryText;
  private final ImageButton mClearButton;
  private final TextView mEmptyText;
  private final LinearLayout mResultsRow;
  private final HorizontalScrollView mResultsScroller;
  private String mHint = "";

  public AdvancedLtSearchStripView(@NonNull Context context, @NonNull Runnable onClose, @NonNull Runnable onClear) {
    super(context);
    setOrientation(VERTICAL);

    final LinearLayout bar = new LinearLayout(context);
    bar.setGravity(Gravity.CENTER_VERTICAL);
    bar.setPadding(dp(6), dp(4), dp(8), dp(4));

    mCloseButton = new ImageButton(context);
    mCloseButton.setImageResource(R.drawable.advanced_lt_ic_arrow_back);
    mCloseButton.setBackgroundColor(Color.TRANSPARENT);
    mCloseButton.setPadding(dp(10), dp(10), dp(10), dp(10));
    mCloseButton.setContentDescription(context.getString(R.string.advanced_lt_clipboard_back_to_keyboard));
    mCloseButton.setOnClickListener(ignored -> onClose.run());
    bar.addView(mCloseButton, new LayoutParams(dp(42), dp(42)));

    mQueryBox = new LinearLayout(context);
    mQueryBox.setGravity(Gravity.CENTER_VERTICAL);
    mQueryBox.setPadding(dp(12), dp(6), dp(8), dp(6));

    mQueryText = new TextView(context);
    mQueryText.setSingleLine(true);
    mQueryText.setEllipsize(TextUtils.TruncateAt.START);
    mQueryText.setTextSize(15f);
    mQueryBox.addView(mQueryText, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));

    mClearButton = new ImageButton(context);
    mClearButton.setImageResource(R.drawable.advanced_lt_ic_close);
    mClearButton.setBackgroundColor(Color.TRANSPARENT);
    mClearButton.setPadding(dp(6), dp(6), dp(6), dp(6));
    mClearButton.setVisibility(GONE);
    mClearButton.setOnClickListener(ignored -> onClear.run());
    mQueryBox.addView(mClearButton, new LayoutParams(dp(30), dp(30)));

    final LayoutParams boxParams = new LayoutParams(0, dp(38), 1f);
    boxParams.setMarginStart(dp(4));
    bar.addView(mQueryBox, boxParams);
    addView(bar, new LayoutParams(LayoutParams.MATCH_PARENT, dp(48)));

    final LinearLayout resultsContainer = new LinearLayout(context);
    resultsContainer.setGravity(Gravity.CENTER_VERTICAL);
    resultsContainer.setMinimumHeight(dp(48));

    mResultsScroller = new HorizontalScrollView(context);
    mResultsScroller.setHorizontalScrollBarEnabled(false);
    mResultsScroller.setOverScrollMode(OVER_SCROLL_NEVER);
    mResultsRow = new LinearLayout(context);
    mResultsRow.setOrientation(HORIZONTAL);
    mResultsRow.setGravity(Gravity.CENTER_VERTICAL);
    mResultsRow.setPadding(dp(8), dp(2), dp(8), dp(6));
    mResultsScroller.addView(mResultsRow, new ViewGroup.LayoutParams(LayoutParams.WRAP_CONTENT, dp(48)));
    resultsContainer.addView(mResultsScroller, new LayoutParams(LayoutParams.MATCH_PARENT, dp(48)));

    mEmptyText = new TextView(context);
    mEmptyText.setGravity(Gravity.CENTER);
    mEmptyText.setTextSize(14f);
    mEmptyText.setVisibility(GONE);
    addView(resultsContainer, new LayoutParams(LayoutParams.MATCH_PARENT, dp(48)));
    addView(mEmptyText, new LayoutParams(LayoutParams.MATCH_PARENT, dp(48)));

    refreshTheme();
  }

  public void setQuery(@NonNull String query, @NonNull String hint) {
    mHint = hint;
    final boolean empty = query.isEmpty();
    mQueryText.setText(empty ? hint : query + "│");
    mClearButton.setVisibility(empty ? GONE : VISIBLE);
    refreshQueryColors();
  }

  public void setClipboardResults(
      @NonNull List<String> entries,
      @NonNull String emptyMessage,
      @NonNull Consumer<String> onEntryClick) {
    mResultsRow.removeAllViews();
    if (entries.isEmpty()) {
      mResultsScroller.setVisibility(GONE);
      mEmptyText.setText(emptyMessage);
      mEmptyText.setVisibility(VISIBLE);
      return;
    }
    mResultsScroller.setVisibility(VISIBLE);
    mEmptyText.setVisibility(GONE);
    final int textColor = AdvancedLtTheme.text(getContext());
    for (String entry : entries) {
      final TextView chip = new TextView(getContext());
      final String preview = entry.replace('\n', ' ').replace('\r', ' ');
      chip.setText(preview);
      chip.setSingleLine(true);
      chip.setMaxWidth(dp(180));
      chip.setEllipsize(TextUtils.TruncateAt.END);
      chip.setTextSize(14f);
      chip.setTextColor(textColor);
      chip.setTypeface(null, Typeface.NORMAL);
      chip.setGravity(Gravity.CENTER_VERTICAL);
      chip.setPadding(dp(12), dp(6), dp(12), dp(6));
      final GradientDrawable bg = new GradientDrawable();
      bg.setCornerRadius(dp(16));
      bg.setColor(AdvancedLtTheme.card(getContext()));
      chip.setBackground(bg);
      chip.setOnClickListener(ignored -> onEntryClick.accept(entry));
      final LayoutParams params = new LayoutParams(LayoutParams.WRAP_CONTENT, dp(36));
      params.setMarginEnd(dp(8));
      mResultsRow.addView(chip, params);
    }
    mResultsScroller.scrollTo(0, 0);
  }

  public void refreshTheme() {
    final Context context = getContext();
    setBackgroundColor(AdvancedLtTheme.panelSurface(context));
    final int textColor = AdvancedLtTheme.text(context);
    mCloseButton.setImageTintList(ColorStateList.valueOf(textColor));
    mClearButton.setImageTintList(ColorStateList.valueOf(textColor));
    mEmptyText.setTextColor(Color.argb(170, Color.red(textColor), Color.green(textColor), Color.blue(textColor)));
    final GradientDrawable boxBg = new GradientDrawable();
    boxBg.setCornerRadius(dp(18));
    boxBg.setColor(AdvancedLtTheme.card(context));
    mQueryBox.setBackground(boxBg);
    refreshQueryColors();
  }

  private void refreshQueryColors() {
    final int textColor = AdvancedLtTheme.text(getContext());
    final boolean showingHint = mClearButton.getVisibility() != VISIBLE && !mHint.isEmpty();
    mQueryText.setTextColor(
        showingHint
            ? Color.argb(150, Color.red(textColor), Color.green(textColor), Color.blue(textColor))
            : textColor);
  }

  private int dp(int value) {
    return Math.round(value * getResources().getDisplayMetrics().density);
  }
}
