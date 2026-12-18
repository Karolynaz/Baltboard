package lt.klaviatura.advanced;

import android.content.Context;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.ScrollView;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import com.menny.android.anysoftkeyboard.R;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;
import net.evendanan.pixel.MainChild;

/** Non-focusable IME panel: opening a preview must never change the editor selection. */
public final class AdvancedLtRewriteView extends LinearLayout implements MainChild {

  /** Selectable option shown in the panel's right-aligned header dropdown. */
  public static final class ModeOption {
    @NonNull public final String id;
    @NonNull public final String menuLabel;
    @NonNull public final String headerTitle;

    public ModeOption(
        @NonNull String id, @NonNull String menuLabel, @NonNull String headerTitle) {
      this.id = id;
      this.menuLabel = menuLabel;
      this.headerTitle = headerTitle;
    }
  }

  private final ImageButton mKeyboardButton;
  private final View mDivider;
  private final LinearLayout mModePicker;
  private final TextView mTitle;
  private final ImageView mDropdownIcon;
  private final LinearLayout mCard;
  private final TextView body;
  private final Button cancel, copy, replace;
  private final boolean lt;
  private final Runnable close;
  private final boolean translate;
  private boolean mIsErrorState;
  @Nullable private String mOriginalText;
  @Nullable private String mRewrittenText;
  private boolean mShowingDiff;
  @NonNull private List<ModeOption> mModeOptions = Collections.emptyList();
  @NonNull private String mActiveOptionId = "";
  @Nullable private Consumer<String> mOnModeSelected;
  @Nullable private PopupMenu mModeMenu;

  public AdvancedLtRewriteView(Context context, Runnable close) {
    this(context, close, false, null);
  }

  public AdvancedLtRewriteView(Context context, Runnable close, boolean translate) {
    this(context, close, translate, null);
  }

  public AdvancedLtRewriteView(
      Context context, Runnable close, boolean translate, @Nullable String customTitle) {
    super(context);
    this.translate = translate;
    this.close = close;
    lt = AdvancedLtTheme.isLithuanian(context);
    setOrientation(VERTICAL);

    LinearLayout toolbar = new LinearLayout(context);
    toolbar.setGravity(Gravity.CENTER_VERTICAL);
    mKeyboardButton = new ImageButton(context);
    mKeyboardButton.setImageResource(R.drawable.advanced_lt_ic_keyboard);
    mKeyboardButton.setBackgroundColor(android.graphics.Color.TRANSPARENT);
    mKeyboardButton.setPadding(dp(10), dp(10), dp(10), dp(10));
    mKeyboardButton.setContentDescription(tr("Grįžti į klaviatūrą", "Back to keyboard"));
    mKeyboardButton.setOnClickListener(v -> close.run());
    toolbar.addView(mKeyboardButton, new LayoutParams(dp(48), dp(48)));

    mDivider = new View(context);
    LayoutParams dividerParams = new LayoutParams(dp(1), dp(30));
    dividerParams.setMargins(dp(8), 0, dp(8), 0);
    toolbar.addView(mDivider, dividerParams);

    View spacer = new View(context);
    toolbar.addView(spacer, new LayoutParams(0, 1, 1f));

    mModePicker = new LinearLayout(context);
    mModePicker.setId(R.id.advanced_lt_rewrite_mode_picker);
    mModePicker.setOrientation(HORIZONTAL);
    mModePicker.setGravity(Gravity.CENTER_VERTICAL | Gravity.END);
    mModePicker.setPadding(dp(10), dp(6), dp(12), dp(6));
    mModePicker.setClickable(false);

    mTitle = new TextView(context);
    mTitle.setId(R.id.advanced_lt_rewrite_title);
    if (customTitle != null && !customTitle.isBlank()) {
      mTitle.setText(customTitle);
    } else {
      mTitle.setText(
          translate
              ? tr("Vertimas į anglų kalbą", "Translate to English")
              : tr("Taisyti klaidas", "Fix errors"));
    }
    mTitle.setTextSize(17);
    mTitle.setSingleLine(true);
    mTitle.setEllipsize(TextUtils.TruncateAt.END);
    mTitle.setTypeface(null, android.graphics.Typeface.BOLD);
    mTitle.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
    mModePicker.addView(
        mTitle, new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));

    mDropdownIcon = new ImageView(context);
    mDropdownIcon.setId(R.id.advanced_lt_rewrite_dropdown_icon);
    mDropdownIcon.setImageResource(R.drawable.advanced_lt_ic_dropdown);
    mDropdownIcon.setVisibility(GONE);
    LayoutParams iconParams = new LayoutParams(dp(22), dp(22));
    iconParams.setMarginStart(dp(4));
    mModePicker.addView(mDropdownIcon, iconParams);

    LayoutParams pickerParams = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
    pickerParams.setMarginEnd(dp(4));
    toolbar.addView(mModePicker, pickerParams);
    addView(toolbar, new LayoutParams(LayoutParams.MATCH_PARENT, dp(52)));

    mCard = new LinearLayout(context);
    mCard.setOrientation(VERTICAL);
    mCard.setPadding(dp(16), dp(16), dp(16), dp(8));
    LayoutParams cardParams = new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1);
    cardParams.setMargins(dp(12), dp(14), dp(12), dp(12));
    addView(mCard, cardParams);

    ScrollView scroll = new ScrollView(context);
    scroll.setFillViewport(true);
    body = new TextView(context);
    body.setId(R.id.advanced_lt_rewrite_body);
    body.setTextSize(18);
    body.setPadding(0, 0, 0, dp(16));
    scroll.addView(
        body, new FrameLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
    mCard.addView(scroll, new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1));

    final OnClickListener diffClickListener = v -> toggleDiff();
    body.setOnClickListener(diffClickListener);
    mCard.setOnClickListener(diffClickListener);

    LinearLayout actions = new LinearLayout(context);
    actions.setGravity(Gravity.CENTER_VERTICAL);
    cancel = button(tr("Atšaukti", "Cancel"));
    copy = button(tr("Kopijuoti", "Copy"));
    replace = button(tr("Pakeisti", "Replace"));
    actions.addView(cancel, new LayoutParams(0, dp(48), 1));
    actions.addView(copy, new LayoutParams(0, dp(48), 1));
    actions.addView(replace, new LayoutParams(0, dp(48), 1));
    mCard.addView(actions);
    loading();
    refreshTheme();
  }

  public void setModeOptions(
      @NonNull List<ModeOption> options,
      @NonNull String activeId,
      @NonNull Consumer<String> onModeSelected) {
    mModeOptions = options;
    mActiveOptionId = activeId;
    mOnModeSelected = onModeSelected;
    for (ModeOption option : options) {
      if (option.id.equals(activeId)) {
        mTitle.setText(option.headerTitle);
        break;
      }
    }
    if (options.isEmpty()) {
      mDropdownIcon.setVisibility(GONE);
      mModePicker.setClickable(false);
      mModePicker.setOnClickListener(null);
      return;
    }
    mDropdownIcon.setVisibility(VISIBLE);
    mModePicker.setClickable(true);
    mModePicker.setOnClickListener(v -> showModeMenu());
  }

  private void showModeMenu() {
    if (mModeOptions.isEmpty()) return;
    dismissModeMenu();
    final PopupMenu menu = new PopupMenu(mModePicker.getContext(), mModePicker, Gravity.END);
    for (int i = 0; i < mModeOptions.size(); i++) {
      final ModeOption option = mModeOptions.get(i);
      final boolean active = option.id.equals(mActiveOptionId);
      menu.getMenu().add(0, i, i, active ? "✓  " + option.menuLabel : option.menuLabel);
    }
    menu.setOnMenuItemClickListener(
        item -> {
          final int index = item.getItemId();
          if (index < 0 || index >= mModeOptions.size()) return false;
          final ModeOption chosen = mModeOptions.get(index);
          if (chosen.id.equals(mActiveOptionId)) {
            return true;
          }
          mActiveOptionId = chosen.id;
          mTitle.setText(chosen.headerTitle);
          if (mOnModeSelected != null) {
            mOnModeSelected.accept(chosen.id);
          }
          return true;
        });
    menu.setOnDismissListener(ignored -> {
      if (mModeMenu == menu) mModeMenu = null;
    });
    mModeMenu = menu;
    menu.show();
  }

  private void dismissModeMenu() {
    if (mModeMenu != null) {
      mModeMenu.dismiss();
      mModeMenu = null;
    }
  }

  @Override
  protected void onDetachedFromWindow() {
    dismissModeMenu();
    super.onDetachedFromWindow();
  }

  public void refreshTheme() {
    Context context = getContext();
    int textColor = AdvancedLtTheme.text(context);
    boolean day = AdvancedLtTheme.isDay(context);
    setBackgroundColor(AdvancedLtTheme.panelSurface(context));
    mKeyboardButton.setImageTintList(android.content.res.ColorStateList.valueOf(textColor));
    mDivider.setBackgroundColor(day ? 0x40333333 : 0x40ffffff);
    mTitle.setTextColor(textColor);
    mDropdownIcon.setImageTintList(android.content.res.ColorStateList.valueOf(textColor));
    mCard.setBackground(AdvancedLtTheme.rounded(context, false));
    body.setTextColor(textColor);
    copy.setTextColor(textColor);
    replace.setTextColor(textColor);
    if (mRewrittenText != null) {
      renderResultBody();
    }
    updateCancelColor();
  }

  private void updateCancelColor() {
    boolean day = AdvancedLtTheme.isDay(getContext());
    if (mIsErrorState) {
      cancel.setTextColor(day ? 0xff1565c0 : 0xff90caf9);
    } else {
      cancel.setTextColor(day ? 0xffb3261e : 0xffff7373);
    }
  }

  private Button button(String label) {
    Button button = new Button(getContext());
    button.setText(label);
    button.setTextSize(14);
    button.setAllCaps(false);
    button.setMinWidth(0);
    button.setMinimumWidth(0);
    button.setPadding(dp(2), 0, dp(2), 0);
    button.setTextColor(AdvancedLtTheme.text(getContext()));
    button.setBackgroundColor(android.graphics.Color.TRANSPARENT);
    return button;
  }

  private String tr(String lithuanian, String english) {
    return lt ? lithuanian : english;
  }

  private int dp(int value) {
    return Math.round(value * getResources().getDisplayMetrics().density);
  }

  private void reset() {
    mIsErrorState = false;
    mOriginalText = null;
    mRewrittenText = null;
    mShowingDiff = false;
    cancel.setText(tr("Atšaukti", "Cancel"));
    updateCancelColor();
    cancel.setOnClickListener(v -> close.run());
    copy.setText(tr("Kopijuoti", "Copy"));
    copy.setVisibility(GONE);
    replace.setVisibility(GONE);
    copy.setOnClickListener(null);
    replace.setOnClickListener(null);
  }

  public void loading() {
    reset();
    body.setText(translate ? tr("Verčiama…", "Translating…") : tr("Tikrinama…", "Checking…"));
  }

  public void message(String message) {
    reset();
    body.setText(message);
  }

  public void error(String message, Runnable retry) {
    reset();
    mIsErrorState = true;
    body.setText(message);
    cancel.setText(tr("Bandyti dar kartą", "Try again"));
    updateCancelColor();
    cancel.setOnClickListener(v -> retry.run());
  }

  public void result(String text, Runnable onCopy, Runnable onReplace) {
    result(null, text, onCopy, onReplace);
  }

  public void result(
      @Nullable String original, String text, Runnable onCopy, Runnable onReplace) {
    reset();
    mOriginalText = original;
    mRewrittenText = text;
    mShowingDiff = false;
    renderResultBody();
    copy.setVisibility(VISIBLE);
    replace.setVisibility(VISIBLE);
    copy.setOnClickListener(v -> onCopy.run());
    replace.setOnClickListener(v -> onReplace.run());
  }

  public void showCopyStatus(boolean copied) {
    copy.setText(copied ? tr("Nukopijuota", "Copied") : tr("Kartoti", "Retry"));
    if (!copied) {
      android.widget.Toast.makeText(getContext(),
          tr("Nepavyko patvirtinti kopijavimo.", "Could not verify clipboard contents."),
          android.widget.Toast.LENGTH_LONG).show();
    }
  }

  private boolean canToggleDiff() {
    return !translate
        && mOriginalText != null
        && mRewrittenText != null
        && !mOriginalText.equals(mRewrittenText);
  }

  private void toggleDiff() {
    if (!canToggleDiff()) return;
    mShowingDiff = !mShowingDiff;
    renderResultBody();
  }

  private void renderResultBody() {
    if (mRewrittenText == null) return;
    if (mShowingDiff && mOriginalText != null) {
      body.setText(
          TextDiffFormatter.formatDiff(
              mOriginalText, mRewrittenText, AdvancedLtTheme.isDay(getContext())));
    } else {
      body.setText(mRewrittenText);
    }
  }

  @Override
  public void setBottomOffset(int offset) {
    setPadding(0, 0, 0, Math.max(0, offset) + dp(48));
  }
}
