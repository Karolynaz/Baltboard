package lt.klaviatura.advanced;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import com.anysoftkeyboard.keyboards.views.KeyboardViewContainerView;
import com.anysoftkeyboard.theme.KeyboardThemeFactory;
import com.menny.android.anysoftkeyboard.R;
import io.reactivex.disposables.Disposable;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** The idle toolbar shown before the user starts typing a word. */
public final class AdvancedLtToolbarAction
    implements KeyboardViewContainerView.StripActionProvider {

  private final Runnable mAiAction;
  private final Runnable mTranslateAction;
  private View.OnLongClickListener mAiLongClickAction;
  private ImageButton mTranslateButton;
  private boolean mTranslateEnabled;
  private final Runnable mEmojiAction;
  private final Runnable mClipboardAction;
  private final Runnable mSettingsAction;
  private View.OnLongClickListener mQuickSettingsAction;
  private final Runnable mUndoAction;
  private Runnable mVoiceAction;
  private Runnable mRedoAction;
  private Runnable mIncognitoAction;
  private Runnable mOneHandedAction;
  private Runnable mTextEditAction;
  private View mRootView;
  private ImageButton mEmojiButton;
  private ImageButton mClipboardButton;
  private ImageButton mAiButton;
  private ImageButton mVoiceButton;
  private ImageButton mRedoButton;
  private ImageButton mIncognitoButton;
  private ImageButton mOneHandedButton;
  private ImageButton mTextEditButton;
  private ImageButton mUndoButton;
  private boolean mEmojiEnabled = true;
  private boolean mClipboardEnabled = true;
  private boolean mVoiceEnabled = false;
  private boolean mRedoEnabled = false;
  private boolean mIncognitoEnabled = false;
  private boolean mOneHandedEnabled = false;
  private boolean mTextEditEnabled = false;
  private boolean mUndoEnabled = true;
  private boolean mIncognitoActive = false;
  private boolean mOneHandedActive = false;
  private int mIconColor = Color.WHITE;
  private Disposable mThemeSubscription;
  private boolean mVisible = true;
  private boolean mObscured;
  private LinearLayout mLeftActions;
  private android.widget.TextView mClipboardHint;
  private FrameLayout mClipboardHintContainer;
  private ImageButton mDismissClipboardHint;
  private View mClipboardDivider;
  private String mClipboardText;
  @DrawableRes private int mClipboardIconRes;
  private Runnable mPasteAction;
  private Runnable mDismissAction;
  private List<String> mLastAppliedOrder;
  @Override public boolean isBalticboardNavigation() { return true; }
  @Override public void onOtherActionVisibilityChanged(boolean visible) {
    mObscured = visible;
    if (mRootView != null) mRootView.setVisibility(mVisible && !mObscured ? View.VISIBLE : View.GONE);
  }
  private boolean mAiEnabled = true;

  public AdvancedLtToolbarAction(
      Runnable aiAction,
      Runnable emojiAction,
      Runnable clipboardAction,
      Runnable settingsAction,
      Runnable undoAction) {
    this(aiAction, null, emojiAction, clipboardAction, settingsAction, undoAction);
  }

  public AdvancedLtToolbarAction(Runnable aiAction, Runnable translateAction,
      Runnable emojiAction, Runnable clipboardAction, Runnable settingsAction, Runnable undoAction) {
    mAiAction = aiAction;
    mTranslateAction = translateAction;
    mEmojiAction = emojiAction;
    mClipboardAction = clipboardAction;
    mSettingsAction = settingsAction;
    mUndoAction = undoAction;
  }

  public void setQuickSettingsAction(@NonNull View.OnLongClickListener listener) {
    mQuickSettingsAction = listener;
  }

  public void setAiLongClickAction(@Nullable View.OnLongClickListener listener) {
    mAiLongClickAction = listener;
    if (mAiButton != null) {
      mAiButton.setOnLongClickListener(listener);
    }
  }

  public void setExtraActions(
      @Nullable Runnable voiceAction,
      @Nullable Runnable redoAction,
      @Nullable Runnable incognitoAction,
      @Nullable Runnable oneHandedAction) {
    mVoiceAction = voiceAction;
    mRedoAction = redoAction;
    mIncognitoAction = incognitoAction;
    mOneHandedAction = oneHandedAction;
  }

  public void setTextEditAction(@Nullable Runnable textEditAction) {
    mTextEditAction = textEditAction;
  }

  public void setIncognitoActive(boolean active) {
    mIncognitoActive = active;
    updateToggleHighlights();
  }

  public void setOneHandedActive(boolean active) {
    mOneHandedActive = active;
    updateToggleHighlights();
  }

  public void applyConfig(@NonNull Context context) {
    mAiEnabled = AdvancedLtToolbarConfig.isEnabled(context, AdvancedLtToolbarConfig.ACTION_AI);
    mTranslateEnabled =
        mTranslateAction != null
            && AdvancedLtToolbarConfig.isEnabled(context, AdvancedLtToolbarConfig.ACTION_TRANSLATE);
    mEmojiEnabled = AdvancedLtToolbarConfig.isEnabled(context, AdvancedLtToolbarConfig.ACTION_EMOJI);
    mClipboardEnabled =
        AdvancedLtToolbarConfig.isEnabled(context, AdvancedLtToolbarConfig.ACTION_CLIPBOARD);
    mVoiceEnabled =
        mVoiceAction != null
            && AdvancedLtToolbarConfig.isEnabled(context, AdvancedLtToolbarConfig.ACTION_VOICE);
    mRedoEnabled =
        mRedoAction != null
            && AdvancedLtToolbarConfig.isEnabled(context, AdvancedLtToolbarConfig.ACTION_REDO);
    mIncognitoEnabled =
        mIncognitoAction != null
            && AdvancedLtToolbarConfig.isEnabled(context, AdvancedLtToolbarConfig.ACTION_INCOGNITO);
    mOneHandedEnabled =
        mOneHandedAction != null
            && AdvancedLtToolbarConfig.isEnabled(context, AdvancedLtToolbarConfig.ACTION_ONE_HANDED);
    mTextEditEnabled =
        mTextEditAction != null
            && AdvancedLtToolbarConfig.isEnabled(context, AdvancedLtToolbarConfig.ACTION_TEXT_EDIT);
    mUndoEnabled = AdvancedLtToolbarConfig.isEnabled(context, AdvancedLtToolbarConfig.ACTION_UNDO);

    if (mLeftActions != null) {
      final Map<String, ImageButton> byId = new HashMap<>();
      if (mAiButton != null) byId.put(AdvancedLtToolbarConfig.ACTION_AI, mAiButton);
      if (mTranslateButton != null) {
        byId.put(AdvancedLtToolbarConfig.ACTION_TRANSLATE, mTranslateButton);
      }
      if (mEmojiButton != null) byId.put(AdvancedLtToolbarConfig.ACTION_EMOJI, mEmojiButton);
      if (mClipboardButton != null) {
        byId.put(AdvancedLtToolbarConfig.ACTION_CLIPBOARD, mClipboardButton);
      }
      if (mVoiceButton != null) byId.put(AdvancedLtToolbarConfig.ACTION_VOICE, mVoiceButton);
      if (mRedoButton != null) byId.put(AdvancedLtToolbarConfig.ACTION_REDO, mRedoButton);
      if (mIncognitoButton != null) {
        byId.put(AdvancedLtToolbarConfig.ACTION_INCOGNITO, mIncognitoButton);
      }
      if (mOneHandedButton != null) {
        byId.put(AdvancedLtToolbarConfig.ACTION_ONE_HANDED, mOneHandedButton);
      }
      if (mTextEditButton != null) {
        byId.put(AdvancedLtToolbarConfig.ACTION_TEXT_EDIT, mTextEditButton);
      }

      final List<String> order = AdvancedLtToolbarConfig.getLeftOrder(context);
      if (!order.equals(mLastAppliedOrder)) {
        mLeftActions.removeAllViews();
        for (String id : order) {
          final ImageButton button = byId.remove(id);
          if (button == null) continue;
          mLeftActions.addView(button);
        }
        for (ImageButton leftover : byId.values()) {
          mLeftActions.addView(leftover);
        }
        mLastAppliedOrder = new java.util.ArrayList<>(order);
      }
      applyButtonVisibilities();
      updateClipboardHint();
      updateToggleHighlights();
    }
  }

  @Override
  public @NonNull View inflateActionView(@NonNull ViewGroup parent) {
    final FrameLayout toolbar = new FrameLayout(parent.getContext());
    toolbar.setLayoutParams(
        new ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            parent.getResources().getDimensionPixelSize(R.dimen.candidate_strip_height)));
    toolbar.setPadding(dp(parent, 8), 0, dp(parent, 8), 0);

    final LinearLayout leftActions = new LinearLayout(parent.getContext());
    mLeftActions = leftActions;
    leftActions.setOrientation(LinearLayout.HORIZONTAL);
    leftActions.setGravity(Gravity.CENTER_VERTICAL);
    toolbar.addView(
        leftActions,
        new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.MATCH_PARENT,
            Gravity.START | Gravity.CENTER_VERTICAL));

    mAiButton =
        addButton(
            leftActions,
            R.drawable.advanced_lt_ic_ai_check,
            R.string.advanced_lt_toolbar_ai,
            mAiAction);
    mAiButton.setOnLongClickListener(mAiLongClickAction);
    mAiButton.setVisibility(mAiEnabled ? View.VISIBLE : View.GONE);
    if (mTranslateAction != null) {
      mTranslateButton = addButton(leftActions, R.drawable.advanced_lt_ic_translate,
          R.string.advanced_lt_toolbar_translate, mTranslateAction);
      mTranslateButton.setVisibility(mTranslateEnabled ? View.VISIBLE : View.GONE);
    }
    mEmojiButton = addButton(
        leftActions,
        R.drawable.advanced_lt_ic_emoji,
        R.string.advanced_lt_toolbar_emoji,
        mEmojiAction);
    mClipboardButton = addButton(
        leftActions,
        R.drawable.advanced_lt_ic_clipboard,
        R.string.advanced_lt_toolbar_clipboard,
        mClipboardAction);
    if (mVoiceAction != null) {
      mVoiceButton =
          addButton(
              leftActions,
              R.drawable.advanced_lt_ic_mic,
              R.string.advanced_lt_toolbar_voice,
              mVoiceAction);
      mVoiceButton.setVisibility(mVoiceEnabled ? View.VISIBLE : View.GONE);
    }
    if (mRedoAction != null) {
      mRedoButton =
          addButton(
              leftActions,
              R.drawable.advanced_lt_ic_redo,
              R.string.advanced_lt_toolbar_redo,
              mRedoAction);
      mRedoButton.setVisibility(mRedoEnabled ? View.VISIBLE : View.GONE);
    }
    if (mIncognitoAction != null) {
      mIncognitoButton =
          addButton(
              leftActions,
              R.drawable.advanced_lt_ic_incognito,
              R.string.advanced_lt_toolbar_incognito,
              mIncognitoAction);
      mIncognitoButton.setVisibility(mIncognitoEnabled ? View.VISIBLE : View.GONE);
    }
    if (mOneHandedAction != null) {
      mOneHandedButton =
          addButton(
              leftActions,
              R.drawable.advanced_lt_ic_one_handed,
              R.string.advanced_lt_toolbar_one_handed,
              mOneHandedAction);
      mOneHandedButton.setVisibility(mOneHandedEnabled ? View.VISIBLE : View.GONE);
    }
    if (mTextEditAction != null) {
      mTextEditButton =
          addButton(
              leftActions,
              R.drawable.advanced_lt_ic_text_edit,
              R.string.advanced_lt_toolbar_text_edit,
              mTextEditAction);
      mTextEditButton.setVisibility(mTextEditEnabled ? View.VISIBLE : View.GONE);
    }

    final ImageButton settings =
        createButton(
            toolbar,
            R.drawable.advanced_lt_ic_settings,
            R.string.advanced_lt_toolbar_settings,
            mSettingsAction);
    settings.setOnLongClickListener(mQuickSettingsAction);
    final FrameLayout.LayoutParams settingsParams =
        new FrameLayout.LayoutParams(
            dp(parent, 44), dp(parent, 44), Gravity.END | Gravity.CENTER_VERTICAL);
    settingsParams.setMargins(dp(parent, 3), 0, dp(parent, 3), 0);
    toolbar.addView(settings, settingsParams);
    mUndoButton = createButton(
        toolbar, R.drawable.advanced_lt_ic_undo, R.string.advanced_lt_toolbar_undo, mUndoAction);
    mUndoButton.setVisibility(mUndoEnabled ? View.VISIBLE : View.GONE);
    final FrameLayout.LayoutParams undoParams = new FrameLayout.LayoutParams(
        dp(parent, 44), dp(parent, 44), Gravity.END | Gravity.CENTER_VERTICAL);
    undoParams.setMarginEnd(dp(parent, 53));
    toolbar.addView(mUndoButton, undoParams);

    mClipboardHint = new android.widget.TextView(parent.getContext());
    mClipboardHint.setSingleLine(true);
    mClipboardHint.setEllipsize(android.text.TextUtils.TruncateAt.END);
    mClipboardHint.setTextSize(15);
    mClipboardHint.setGravity(Gravity.CENTER_VERTICAL);
    mClipboardHint.setPadding(dp(parent, 12), dp(parent, 6), dp(parent, 44), dp(parent, 6));
    mClipboardHint.setOnClickListener(view -> { if (mPasteAction != null) mPasteAction.run(); });
    mClipboardHintContainer = new FrameLayout(parent.getContext());
    FrameLayout.LayoutParams hintParams = new FrameLayout.LayoutParams(
        ViewGroup.LayoutParams.WRAP_CONTENT, dp(parent, 40), Gravity.START | Gravity.CENTER_VERTICAL);
    hintParams.setMarginEnd(dp(parent, 104));
    hintParams.setMarginStart(dp(parent, hintStartMargin()));
    toolbar.addView(mClipboardHintContainer, hintParams);
    mClipboardHintContainer.addView(mClipboardHint, new FrameLayout.LayoutParams(
        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT));
    mDismissClipboardHint = createButton(
        toolbar,
        R.drawable.advanced_lt_ic_close,
        R.string.advanced_lt_toolbar_dismiss_paste,
        () -> { if (mDismissAction != null) mDismissAction.run(); });
    mDismissClipboardHint.setPadding(dp(parent, 8), dp(parent, 8), dp(parent, 8), dp(parent, 8));
    final FrameLayout.LayoutParams dismissParams =
        new FrameLayout.LayoutParams(dp(parent, 36), dp(parent, 40), Gravity.END | Gravity.CENTER_VERTICAL);
    mClipboardHintContainer.addView(mDismissClipboardHint, dismissParams);

    mClipboardDivider = new View(parent.getContext());
    final FrameLayout.LayoutParams dividerParams =
        new FrameLayout.LayoutParams(dp(parent, 1), dp(parent, 20), Gravity.END | Gravity.CENTER_VERTICAL);
    dividerParams.setMarginEnd(dp(parent, 36));
    mClipboardHintContainer.addView(mClipboardDivider, dividerParams);

    mRootView = toolbar;
    if (mThemeSubscription != null) mThemeSubscription.dispose();
    mThemeSubscription = KeyboardThemeFactory.observeCurrentTheme(parent.getContext())
        .subscribe(
            theme -> {
              mIconColor = AdvancedLtTheme.isLightTheme(theme.getId())
                  ? Color.rgb(51, 51, 51) : Color.WHITE;
              tintButtons(toolbar, mIconColor);
              styleClipboardHint();
              updateToggleHighlights();
            },
            com.anysoftkeyboard.rx.GenericOnError.onError("AdvancedLtToolbarAction theme"));
    applyButtonVisibilities();
    updateClipboardHint();
    styleClipboardHint();
    updateToggleHighlights();
    toolbar.setVisibility(mVisible && !mObscured ? View.VISIBLE : View.GONE);
    return toolbar;
  }

  public void setVisible(boolean visible) {
    mVisible = visible;
    if (mRootView != null) {
      mRootView.setVisibility(visible && !mObscured ? View.VISIBLE : View.GONE);
    }
  }

  public void setAiEnabled(boolean enabled) {
    mAiEnabled = enabled;
    if (mClipboardHint != null) {
      updateClipboardHint();
    } else {
      if (mAiButton != null) mAiButton.setVisibility(enabled ? View.VISIBLE : View.GONE);
      updateClipboardHintMargins();
    }
  }

  public void setTranslateEnabled(boolean enabled) {
    mTranslateEnabled = enabled;
    if (mClipboardHint != null) {
      updateClipboardHint();
    } else {
      if (mTranslateButton != null) mTranslateButton.setVisibility(enabled ? View.VISIBLE : View.GONE);
      updateClipboardHintMargins();
    }
  }

  private int hintStartMargin() {
    if (mLeftActions != null) {
      int visibleBeforeClipboard = 0;
      for (int i = 0; i < mLeftActions.getChildCount(); i++) {
        final View child = mLeftActions.getChildAt(i);
        if (child == mClipboardButton) break;
        if (child.getVisibility() == View.VISIBLE) visibleBeforeClipboard++;
      }
      return 11 + visibleBeforeClipboard * 50;
    }
    return 61 + (mAiEnabled ? 50 : 0) + (mTranslateEnabled && mTranslateAction != null ? 50 : 0);
  }

  private void applyButtonVisibilities() {
    if (mAiButton != null) mAiButton.setVisibility(mAiEnabled ? View.VISIBLE : View.GONE);
    if (mTranslateButton != null) {
      mTranslateButton.setVisibility(mTranslateEnabled ? View.VISIBLE : View.GONE);
    }
    if (mEmojiButton != null) mEmojiButton.setVisibility(mEmojiEnabled ? View.VISIBLE : View.GONE);
    if (mVoiceButton != null) mVoiceButton.setVisibility(mVoiceEnabled ? View.VISIBLE : View.GONE);
    if (mRedoButton != null) mRedoButton.setVisibility(mRedoEnabled ? View.VISIBLE : View.GONE);
    if (mIncognitoButton != null) {
      mIncognitoButton.setVisibility(mIncognitoEnabled ? View.VISIBLE : View.GONE);
    }
    if (mOneHandedButton != null) {
      mOneHandedButton.setVisibility(mOneHandedEnabled ? View.VISIBLE : View.GONE);
    }
    if (mTextEditButton != null) {
      mTextEditButton.setVisibility(mTextEditEnabled ? View.VISIBLE : View.GONE);
    }
    if (mUndoButton != null) mUndoButton.setVisibility(mUndoEnabled ? View.VISIBLE : View.GONE);
  }

  private void updateToggleHighlights() {
    if (mRootView == null) return;
    final int activeColor = AdvancedLtTheme.accent(mRootView.getContext());
    if (mIncognitoButton != null) {
      mIncognitoButton.setImageTintList(
          ColorStateList.valueOf(mIncognitoActive ? activeColor : mIconColor));
    }
    if (mOneHandedButton != null) {
      mOneHandedButton.setImageTintList(
          ColorStateList.valueOf(mOneHandedActive ? activeColor : mIconColor));
    }
  }

  public void setClipboardHint(String text, Runnable pasteAction, Runnable dismissAction) {
    setClipboardHint(text, 0, pasteAction, dismissAction);
  }

  public void setClipboardHint(
      String text, @DrawableRes int iconRes, Runnable pasteAction, Runnable dismissAction) {
    mClipboardText = text;
    mClipboardIconRes = iconRes;
    mPasteAction = pasteAction;
    mDismissAction = dismissAction;
    updateClipboardHint();
  }

  private void updateClipboardHintMargins() {
    if (mClipboardHintContainer == null) return;
    FrameLayout.LayoutParams params = (FrameLayout.LayoutParams) mClipboardHintContainer.getLayoutParams();
    params.setMarginStart(dp(mClipboardHint, hintStartMargin()));
    mClipboardHintContainer.setLayoutParams(params);
  }

  private void updateClipboardHint() {
    if (mClipboardHint == null) return;
    boolean visible = mClipboardText != null && mPasteAction != null;
    if (visible) {
      if (mClipboardButton != null) {
        mClipboardButton.setVisibility(View.GONE);
      }
      if (mLeftActions != null && mClipboardButton != null) {
        boolean afterClipboard = false;
        for (int i = 0; i < mLeftActions.getChildCount(); i++) {
          final View child = mLeftActions.getChildAt(i);
          if (child == mClipboardButton) {
            afterClipboard = true;
          } else if (afterClipboard) {
            child.setVisibility(View.GONE);
          }
        }
      }
    } else {
      applyButtonVisibilities();
      if (mClipboardButton != null) {
        mClipboardButton.setVisibility(mClipboardEnabled ? View.VISIBLE : View.GONE);
      }
    }
    mClipboardHintContainer.setVisibility(visible ? View.VISIBLE : View.GONE);
    if (visible) {
      String preview = mClipboardText.substring(0, Math.min(mClipboardText.length(), 160))
          .replace('\n', ' ').replace('\r', ' ');
      mClipboardHint.setText(preview);
      boolean lt = AdvancedLtTheme.isLithuanian(mClipboardHint.getContext());
      mClipboardHint.setContentDescription((lt ? "Įklijuoti: " : "Paste: ") + preview);
      styleClipboardHint();
    }
    updateClipboardHintMargins();
  }

  private void styleClipboardHint() {
    if (mClipboardHint == null) return;
    final Context context = mClipboardHint.getContext();
    final int textColor = AdvancedLtTheme.chipText(context);
    mClipboardHint.setTextColor(textColor);
    final android.graphics.drawable.GradientDrawable background =
        new android.graphics.drawable.GradientDrawable();
    background.setCornerRadius(dp(mClipboardHint, 18));
    background.setColor(AdvancedLtTheme.chipBackground(context));
    background.setStroke(dp(mClipboardHint, 1), AdvancedLtTheme.chipStroke(context));
    mClipboardHint.setBackground(background);
    if (mClipboardIconRes != 0) {
      final android.graphics.drawable.Drawable icon =
          androidx.core.content.ContextCompat.getDrawable(context, mClipboardIconRes);
      if (icon != null) {
        final android.graphics.drawable.Drawable wrapped = icon.mutate();
        final int size = dp(mClipboardHint, 16);
        wrapped.setBounds(0, 0, size, size);
        wrapped.setTint(textColor);
        mClipboardHint.setCompoundDrawablesRelative(wrapped, null, null, null);
        mClipboardHint.setCompoundDrawablePadding(dp(mClipboardHint, 6));
      } else {
        mClipboardHint.setCompoundDrawablesRelative(null, null, null, null);
      }
    } else {
      mClipboardHint.setCompoundDrawablesRelative(null, null, null, null);
    }
    if (mClipboardDivider != null) {
      mClipboardDivider.setBackgroundColor((textColor & 0x00FFFFFF) | 0x38000000);
    }
  }

  @NonNull
  private static ImageButton addButton(
      @NonNull LinearLayout toolbar,
      @DrawableRes int icon,
      @StringRes int description,
      @NonNull Runnable action) {
    final ImageButton button = createButton(toolbar, icon, description, action);
    final LinearLayout.LayoutParams params =
        new LinearLayout.LayoutParams(dp(toolbar, 44), dp(toolbar, 44));
    params.setMargins(dp(toolbar, 3), 0, dp(toolbar, 3), 0);
    toolbar.addView(button, params);
    return button;
  }

  @NonNull
  private static ImageButton createButton(
      @NonNull View parent,
      @DrawableRes int icon,
      @StringRes int description,
      @NonNull Runnable action) {
    final ImageButton button = new ImageButton(parent.getContext());
    button.setImageResource(icon);
    button.setPadding(dp(parent, 11), dp(parent, 11), dp(parent, 11), dp(parent, 11));
    button.setScaleType(ImageButton.ScaleType.CENTER_INSIDE);
    button.setContentDescription(parent.getResources().getString(description));
    button.setClickable(true);
    button.setFocusable(true);
    final android.util.TypedValue rippleValue = new android.util.TypedValue();
    if (parent.getContext().getTheme().resolveAttribute(
        android.R.attr.selectableItemBackgroundBorderless, rippleValue, true)) {
      button.setBackgroundResource(rippleValue.resourceId);
    } else {
      button.setBackgroundColor(Color.TRANSPARENT);
    }
    button.setOnClickListener(ignored -> action.run());
    return button;
  }

  private static int dp(@NonNull View view, int value) {
    return Math.round(value * view.getResources().getDisplayMetrics().density);
  }

  private static void tintButtons(View view, int color) {
    if (view instanceof ImageButton) {
      ((ImageButton) view).setImageTintList(ColorStateList.valueOf(color));
    } else if (view instanceof ViewGroup) {
      ViewGroup group = (ViewGroup) view;
      for (int i = 0; i < group.getChildCount(); i++) tintButtons(group.getChildAt(i), color);
    }
  }

  @Override
  public void onRemoved() {
    if (mThemeSubscription != null) mThemeSubscription.dispose();
    mThemeSubscription = null;
    mRootView = null;
    mEmojiButton = null;
    mClipboardButton = null;
    mAiButton = null;
    mTranslateButton = null;
    mVoiceButton = null;
    mRedoButton = null;
    mIncognitoButton = null;
    mOneHandedButton = null;
    mTextEditButton = null;
    mUndoButton = null;
    mLeftActions = null;
    mClipboardHint = null;
    mClipboardHintContainer = null;
    mDismissClipboardHint = null;
    mClipboardDivider = null;
    mLastAppliedOrder = null;
  }
}
