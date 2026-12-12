/*
 * Copyright (c) 2013 Menny Even-Danan
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.menny.android.anysoftkeyboard;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.PixelFormat;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.KeyEvent;
import android.view.View;
import android.view.Window;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.PopupWindow;
import android.widget.ScrollView;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import com.anysoftkeyboard.api.KeyCodes;
import com.anysoftkeyboard.devicespecific.ClipboardV11;
import com.anysoftkeyboard.keyboards.CondenseType;
import com.anysoftkeyboard.keyboards.Keyboard;
import com.anysoftkeyboard.keyboards.views.AnyKeyboardView;
import com.anysoftkeyboard.keyboards.views.KeyboardViewContainerView;
import com.anysoftkeyboard.prefs.DirectBootAwareSharedPreferences;
import com.anysoftkeyboard.saywhat.PublicNotices;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import lt.klaviatura.advanced.AdvancedLtAiPresets;
import lt.klaviatura.advanced.AdvancedLtClipboardView;
import lt.klaviatura.advanced.AdvancedLtSearchStripView;
import lt.klaviatura.advanced.AdvancedLtSettingsActivity;
import lt.klaviatura.advanced.AdvancedLtSuggestionActions;
import lt.klaviatura.advanced.AdvancedLtTextEditView;
import lt.klaviatura.advanced.AdvancedLtTheme;
import lt.klaviatura.advanced.AdvancedLtToolbarAction;
import lt.klaviatura.advanced.AdvancedLtTranslateLanguages;
import lt.klaviatura.advanced.BaltboardClipboardStore;
import lt.klaviatura.advanced.ClipboardContentClassifier;
import lt.klaviatura.advanced.GeminiClient;
import lt.klaviatura.advanced.LithuanianDiacritics;
import lt.klaviatura.advanced.QuickSettingsView;
import lt.klaviatura.advanced.SecretStore;

/*
 * Why is this class exists?
 * Well, I first released ASK as SoftKeyboard main class, and then renamed the class, but I can't do that
 * and still support upgrade... so SoftKeyboard inherits from the actual class
 */
public class SoftKeyboard extends PublicNotices {

  /* DEVELOPERS NOTICE:
  This TURNED-OFF code is used to simulate
  a very slow InputConnection updates:
  On some devices and apps, the onUpdateSelection callback will be
  very delayed, and may get com.anysoftkeyboard.ime.AnySoftKeyboardSuggestions.mGlobalCursorPosition
  out-of-sync.
   */
  private static final boolean DELAY_SELECTION_UPDATES = false;
  private Handler mDelayer = null;
  private AdvancedLtToolbarAction mAdvancedLtToolbar;
  private boolean mShowingWordSuggestions;
  private boolean mShowingCandidateAction;
  private AdvancedLtSuggestionActions mAdvancedLtSuggestionActions;
  private AdvancedLtClipboardView mAdvancedLtClipboardView;
  private GeminiClient mGeminiClient;
  private lt.klaviatura.advanced.AdvancedLtRewriteView mRewriteView;
  private long mRewriteGeneration;
  private boolean mAiRequestInFlight;
  private boolean mActiveAiIsTranslate;
  @NonNull private String mActiveRewritePresetId = AdvancedLtAiPresets.PRESET_SPELLING;
  @NonNull private String mActiveTranslateLangCode = "en";
  @Nullable private TextCapture mActiveAiCapture;
  private long mInputSessionId;
  private final Handler mClipboardHintHandler = new Handler(Looper.getMainLooper());
  private long mConsumedClipboardTimestamp;
  private KeyboardBackdrop mBackdrop;
  private PopupWindow mQuickSettings;
  private Window mTransparentWindow;
  private Drawable mOpaqueWindowBackground;
  private int mOpaqueWindowFormat;
  private final Runnable mRefreshClipboardHint = this::refreshClipboardHint;
  private enum SearchMode {
    NONE,
    CLIPBOARD
  }
  private SearchMode mSearchMode = SearchMode.NONE;
  private final StringBuilder mSearchQuery = new StringBuilder();
  @Nullable private AdvancedLtSearchStripView mSearchStripView;
  @Nullable private AdvancedLtTextEditView mTextEditView;
  private long mLoadedSnippetsVersion = -1L;

  @Override
  public void onStartInput(EditorInfo attribute, boolean restarting) {
    mInputSessionId++;
    super.onStartInput(attribute, restarting);
  }

  @Override
  public void onFinishInput() {
    mInputSessionId++;
    super.onFinishInput();
  }
  private boolean mSuppressSuggestionsForCurrentWord;
  private boolean mSawWordBoundaryAfterSuppression;

  @Override
  public void onCreate() {
    setTheme(R.style.AdvancedLtInputMethodTheme);
    super.onCreate();
    if (DELAY_SELECTION_UPDATES) mDelayer = new Handler(Looper.getMainLooper());
    mGeminiClient = new GeminiClient();
    AdvancedLtSettingsActivity.migrateAiPreferences(this);

    mAdvancedLtToolbar =
        new AdvancedLtToolbarAction(
            this::startAiCorrection,
            () -> startAiTextAction(true),
            this::switchToQuickTextKeyboard,
            this::showAdvancedLtClipboard,
            this::openAdvancedLtSettings,
            () -> onKey(KeyCodes.UNDO, null, 0, null, true));
    mAdvancedLtToolbar.setExtraActions(
        () -> onKey(KeyCodes.VOICE_INPUT, null, 0, null, true),
        () -> onKey(KeyCodes.REDO, null, 0, null, true),
        this::toggleIncognitoFromToolbar,
        this::cycleOneHandedFromToolbar);
    mAdvancedLtToolbar.setTextEditAction(this::showTextEditPanel);
    mAdvancedLtToolbar.setQuickSettingsAction(this::showQuickSettings);
    mAdvancedLtSuggestionActions =
        new AdvancedLtSuggestionActions(
            this::hideCurrentWordSuggestions, this::pickSuggestionManually);
  }

  @Override
  public void onDestroy() {
    dismissQuickSettings();
    closeBackdrop();
    mClipboardHintHandler.removeCallbacks(mRefreshClipboardHint);
    mInputSessionId++;
    if (mGeminiClient != null) mGeminiClient.close();
    closeSearchStrip(false);
    closeTextEditPanel(false);
    closeRewrite(false);
    detachToolbar();
    mTransparentWindow = null;
    mOpaqueWindowBackground = null;
    super.onDestroy();
  }

  @Override
  public View onCreateInputView() {
    dismissQuickSettings();
    closeBackdrop();
    detachToolbar();
    final View container = super.onCreateInputView();
    if (!BuildConfig.TESTING_BUILD && getInputView() instanceof View keyboard) {
      attachToolbar();
      keyboard.addOnLayoutChangeListener(
          (view, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> {
            if (right - left != oldRight - oldLeft) {
              view.post(() -> {
                if (getInputView() == view) updateKeyboardGeometry();
              });
            }
          });
    }
    return container;
  }

  private void updateKeyboardGeometry() {
    if (getInputView() == null) return;
    final var preferences = DirectBootAwareSharedPreferences.create(this);
    final boolean wider =
        preferences.getBoolean(getString(R.string.settings_key_baltboard_wider_key_spacing), true);
    final boolean split = preferences.getBoolean(
        getString(R.string.settings_key_baltboard_split_wide_keyboard), false);
    getKeyboardSwitcher().setKeyboardGeometry(
        getAvailableKeyboardWidth(), wider, split, isInputViewShown() ? getCurrentInputEditorInfo() : null);
    if (isInputViewShown() && isFullscreenMode() != onEvaluateFullscreenMode()) {
      updateFullscreenMode();
    }
  }

  @Override
  public void onConfigurationChanged(Configuration configuration) {
    dismissQuickSettings();
    super.onConfigurationChanged(configuration);
    if (!BuildConfig.TESTING_BUILD && getInputView() instanceof View keyboard) {
      keyboard.post(() -> {
        if (getInputView() == keyboard) updateKeyboardGeometry();
      });
    }
  }

  private void updateGlassBackground() {
    if (getWindow() == null || getWindow().getWindow() == null) return;
    final Window window = getWindow().getWindow();
    final boolean glass = AdvancedLtTheme.usesGlass(this);
    updateWindowBackground(window, isFullscreenMode(), glass);
    final var container = getInputViewContainer();
    if (container == null) return;
    if (glass && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      if (mBackdrop == null) {
        mBackdrop = new KeyboardBackdrop(container, window.getWindowManager());
      } else {
        mBackdrop.refresh();
      }
    } else {
      closeBackdrop();
      container.setGlassBackground(glass ? AdvancedLtTheme.glassBackground(this, false) : null);
    }
  }

  private void closeBackdrop() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && mBackdrop != null) {
      mBackdrop.close();
      mBackdrop = null;
    }
  }

  @Override
  public void onConfigureWindow(Window window, boolean fullscreen, boolean candidatesOnly) {
    super.onConfigureWindow(window, fullscreen, candidatesOnly);
    updateWindowBackground(window, fullscreen, AdvancedLtTheme.usesGlass(this));
  }

  private void updateWindowBackground(Window window, boolean fullscreen, boolean glass) {
    final boolean transparent = fullscreen || glass;
    if (transparent && mTransparentWindow != window) {
      mTransparentWindow = window;
      mOpaqueWindowBackground = window.getDecorView().getBackground();
      mOpaqueWindowFormat = window.getAttributes().format;
      window.setBackgroundDrawableResource(android.R.color.transparent);
      window.setFormat(PixelFormat.TRANSLUCENT);
    } else if (!transparent && mTransparentWindow == window) {
      window.setBackgroundDrawable(mOpaqueWindowBackground);
      window.setFormat(mOpaqueWindowFormat);
      mOpaqueWindowBackground = null;
      mTransparentWindow = null;
    }
  }

  @Override
  public void onStartInputView(EditorInfo attribute, boolean restarting) {
    closeSearchStrip(false);
    closeTextEditPanel(true);
    closeRewrite(true);
    closeAdvancedLtClipboard(true);
    mSuppressSuggestionsForCurrentWord = false;
    mSawWordBoundaryAfterSuppression = false;
    if (!BuildConfig.TESTING_BUILD) updateKeyboardGeometry();
    super.onStartInputView(attribute, restarting);
    if (BuildConfig.TESTING_BUILD) {
      return;
    }
    final long snippetsVersion = ClipboardV11.getSnippetsVersion(this);
    if (mLoadedSnippetsVersion != -1L && snippetsVersion != mLoadedSnippetsVersion) {
      reloadClipboardHistory();
    }
    mLoadedSnippetsVersion = snippetsVersion;
    updateGlassBackground();
    mAdvancedLtToolbar.setAiLongClickAction(this::showAiPresetsMenu);
    mAdvancedLtToolbar.applyConfig(this);
    mAdvancedLtToolbar.setIncognitoActive(getSuggest().isIncognitoMode());
    mAdvancedLtToolbar.setOneHandedActive(
        getCondensedMode() == CondenseType.CompactToLeft
            || getCondensedMode() == CondenseType.CompactToRight);
    getInputViewContainer().setActionsStripVisibility(true);
    refreshClipboardHint();
  }

  private void attachToolbar() {
    getInputViewContainer().addStripAction(mAdvancedLtToolbar, false);
    mAdvancedLtSuggestionActions.attach(getInputViewContainer());
    mShowingWordSuggestions = false;
    mShowingCandidateAction = false;
    getInputViewContainer().getCandidateView().setActionStateListener(active -> {
      mShowingCandidateAction = active;
      if (getInputViewContainer().getCandidateView().getSuggestions().isEmpty()) {
        mShowingWordSuggestions = false;
        mAdvancedLtSuggestionActions.setSuggestions(Collections.emptyList());
      }
      updateToolbarVisibility();
    });
    updateToolbarVisibility();
    mAdvancedLtSuggestionActions.setSuggestions(Collections.emptyList());
  }

  @Override
  public void onFinishInputView(boolean finishingInput) {
    dismissQuickSettings();
    closeBackdrop();
    mClipboardHintHandler.removeCallbacks(mRefreshClipboardHint);
    mInputSessionId++;
    closeSearchStrip(false);
    closeTextEditPanel(false);
    closeRewrite(false);
    closeAdvancedLtClipboard(false);
    super.onFinishInputView(finishingInput);
  }

  private void detachToolbar() {
    final var container = getInputViewContainer();
    if (BuildConfig.TESTING_BUILD || container == null || mAdvancedLtSuggestionActions == null) return;
    container.getCandidateView().setActionStateListener(null);
    mAdvancedLtSuggestionActions.detach();
    container.removeStripAction(mAdvancedLtToolbar);
  }

  private void showAdvancedLtClipboard() {
    final KeyboardViewContainerView inputViewContainer = getInputViewContainer();
    if (inputViewContainer == null) return;
    if (mAdvancedLtClipboardView != null) {
      mAdvancedLtClipboardView.setEntries(getClipboardHistoryEntries());
      return;
    }

    abortCorrectionAndResetPredictionState(false);
    closeSearchStrip(false);
    closeTextEditPanel(false);
    closeRewrite(false);
    cleanUpQuickTextKeyboard(false);
    if (!(getInputView() instanceof AnyKeyboardView actualInputView)) return;

    final AdvancedLtClipboardView clipboardView =
        AdvancedLtClipboardView.create(
            this,
            inputViewContainer,
            new AdvancedLtClipboardView.Listener() {
              @Override
              public void onClose() {
                closeAdvancedLtClipboard(true);
              }

              @Override
              public void onPaste(@NonNull CharSequence text) {
                pasteClipboardText(text);
              }

              @Override
              public boolean isFavorite(int index) {
                return isClipboardFavorite(index);
              }

              @Override
              public boolean toggleFavorite(int index) {
                return toggleClipboardFavorite(index);
              }

              @Override
              public void onDelete(@NonNull List<Integer> positions) {
                deleteClipboardHistoryEntries(positions);
              }

              @Override
              public void onSearch() {
                openClipboardSearch();
              }

              @Override
              public void onAddSnippet() {
                openSnippetEditor(-1, null);
              }

              @Override
              public void onEditEntry(int index, @NonNull CharSequence text) {
                openSnippetEditor(index, text.toString());
              }

              @Override
              public void onOpenUrl(@NonNull String url) {
                openUrlFromClipboard(url);
              }

            });
    clipboardView.bindBackspace(this);
    clipboardView.setEntries(getClipboardHistoryEntries());
    actualInputView.resetInputView();
    actualInputView.setVisibility(View.GONE);
    mAdvancedLtClipboardView = clipboardView;
    inputViewContainer.addView(clipboardView);
    inputViewContainer.setActionsStripVisibility(false);
    updateBackCallbackState();
  }

  private boolean closeAdvancedLtClipboard(boolean reshowStandardKeyboard) {
    final KeyboardViewContainerView inputViewContainer = getInputViewContainer();
    if (inputViewContainer == null || mAdvancedLtClipboardView == null) return false;
    if (reshowStandardKeyboard && getInputView() != null) {
      ((View) getInputView()).setVisibility(View.VISIBLE);
    }
    inputViewContainer.removeView(mAdvancedLtClipboardView);
    mAdvancedLtClipboardView = null;
    inputViewContainer.setActionsStripVisibility(true);
    updateBackCallbackState();
    return true;
  }

  @Override
  protected void onClipboardHistoryChanged() {
    if (mAdvancedLtClipboardView != null) {
      mAdvancedLtClipboardView.setEntries(getClipboardHistoryEntries());
    }
    if (mAdvancedLtToolbar != null) refreshClipboardHint();
  }

  private boolean pasteClipboardText(CharSequence text) {
    InputConnection connection = getCurrentInputConnection();
    if (connection == null || TextUtils.isEmpty(text)) return false;
    connection.beginBatchEdit();
    try {
      // Clipboard insertion is not a composing word or a whole-span backspace undo.
      abortCorrectionAndResetPredictionState(false);
      return connection.commitText(text.toString(), 1);
    } finally {
      connection.endBatchEdit();
    }
  }

  private void refreshClipboardHint() {
    mClipboardHintHandler.removeCallbacks(mRefreshClipboardHint);
    if (mAdvancedLtToolbar == null) return;
    mAdvancedLtToolbar.setClipboardHint(null, null, null);
    if (!isInputViewShown()) return;
    EditorInfo editor = getCurrentInputEditorInfo();
    if (editor == null || isTextPassword(editor) || isNumberPassword(editor)
        || getSuggest().isIncognitoMode() || android.os.Build.VERSION.SDK_INT < 26) return;
    ClipboardManager manager = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
    if (manager == null) return;
    try {
      android.content.ClipDescription description = manager.getPrimaryClipDescription();
      if (description == null) return;
      long copiedAt = description.getTimestamp();
      long age = System.currentTimeMillis() - copiedAt;
      if (copiedAt <= 0 || copiedAt == mConsumedClipboardTimestamp || age < 0 || age >= 300_000L) return;
      if (description.getExtras() != null
          && description.getExtras().getBoolean("android.content.extra.IS_SENSITIVE", false)) return;
      ClipData clip = manager.getPrimaryClip();
      if (clip == null || clip.getItemCount() == 0) return;
      CharSequence text = clip.getItemAt(0).getText();
      if (TextUtils.isEmpty(text)) return;
      String pasteText = text.toString();
      final ClipboardContentClassifier.Classification classification =
          ClipboardContentClassifier.classify(pasteText);
      final String targetPaste =
          classification.type == ClipboardContentClassifier.Type.OTP && classification.value != null
              ? classification.value
              : pasteText;
      final String chipText = switch (classification.type) {
        case OTP -> "🔑 " + targetPaste;
        case URL -> "🔗 " + pasteText;
        case EMAIL -> "✉ " + pasteText;
        default -> pasteText;
      };
      mAdvancedLtToolbar.setClipboardHint(chipText, () -> {
        if (pasteClipboardText(targetPaste)) {
          mConsumedClipboardTimestamp = copiedAt;
          refreshClipboardHint();
        }
      }, () -> {
        mConsumedClipboardTimestamp = copiedAt;
        refreshClipboardHint();
      });
      mClipboardHintHandler.postDelayed(mRefreshClipboardHint, 300_000L - age);
    } catch (SecurityException ignored) {
      // The editor may have lost focus while Android was granting clipboard access.
    }
  }

  @Override
  protected boolean shouldShowClipboardSuggestion() {
    return BuildConfig.TESTING_BUILD;
  }

  @Override
  protected void switchToQuickTextKeyboard() {
    closeTextEditPanel(false);
    closeSearchStrip(false);
    super.switchToQuickTextKeyboard();
  }

  private void showTextEditPanel() {
    final KeyboardViewContainerView container = getInputViewContainer();
    if (container == null || mTextEditView != null) return;
    if (!(getInputView() instanceof AnyKeyboardView keyboard)) return;

    closeSearchStrip(false);
    closeTextEditPanel(false);
    closeRewrite(false);
    closeAdvancedLtClipboard(false);
    cleanUpQuickTextKeyboard(false);
    abortCorrectionAndResetPredictionState(false);
    keyboard.resetInputView();

    mTextEditView =
        new AdvancedLtTextEditView(
            this,
            new AdvancedLtTextEditView.Listener() {
              @Override
              public void onClose() {
                closeTextEditPanel(true);
              }

              @Override
              public void onMove(int keyEventCode, boolean selecting) {
                abortCorrectionAndResetPredictionState(false);
                sendDownUpKeyEvents(keyEventCode, selecting ? KeyEvent.META_SHIFT_ON : 0);
              }

              @Override
              public void onSelectAll() {
                onKey(KeyCodes.CLIPBOARD_SELECT_ALL, null, 0, null, true);
              }

              @Override
              public void onCopy() {
                onKey(KeyCodes.CLIPBOARD_COPY, null, 0, null, true);
              }

              @Override
              public void onCut() {
                onKey(KeyCodes.CLIPBOARD_CUT, null, 0, null, true);
              }

              @Override
              public void onPaste() {
                onKey(KeyCodes.CLIPBOARD_PASTE, null, 0, null, true);
              }

              @Override
              public void onBackspace() {
                onKey(KeyCodes.DELETE, null, 0, null, true);
              }

              @Override
              public void onForwardDelete() {
                onKey(KeyCodes.FORWARD_DELETE, null, 0, null, true);
              }

              @Override
              public void onUndo() {
                onKey(KeyCodes.UNDO, null, 0, null, true);
              }

              @Override
              public void onRedo() {
                onKey(KeyCodes.REDO, null, 0, null, true);
              }
            });
    container.addView(
        mTextEditView,
        new android.view.ViewGroup.LayoutParams(
            android.view.ViewGroup.LayoutParams.MATCH_PARENT,
            Math.max(container.getHeight(), keyboard.getHeight())));
    keyboard.setVisibility(View.GONE);
    container.setActionsStripVisibility(false);
    updateBackCallbackState();
  }

  private boolean closeTextEditPanel(boolean reshowStandardKeyboard) {
    final KeyboardViewContainerView container = getInputViewContainer();
    if (container == null || mTextEditView == null) return false;
    if (reshowStandardKeyboard && getInputView() != null) {
      ((View) getInputView()).setVisibility(View.VISIBLE);
    }
    container.removeView(mTextEditView);
    mTextEditView = null;
    if (reshowStandardKeyboard) container.setActionsStripVisibility(true);
    updateBackCallbackState();
    return true;
  }

  private void openClipboardSearch() {
    openSearchStrip(SearchMode.CLIPBOARD);
  }

  private void openSearchStrip(@NonNull SearchMode mode) {
    final KeyboardViewContainerView container = getInputViewContainer();
    if (container == null || !(getInputView() instanceof View keyboardView)) return;
    closeSearchStrip(false);
    closeTextEditPanel(false);
    closeRewrite(false);
    closeAdvancedLtClipboard(false);
    cleanUpQuickTextKeyboard(false);
    abortCorrectionAndResetPredictionState(false);

    keyboardView.setVisibility(View.VISIBLE);
    mSearchMode = mode;
    mSearchQuery.setLength(0);
    mSearchStripView =
        new AdvancedLtSearchStripView(
            this,
            () -> closeSearchStrip(true),
            () -> {
              mSearchQuery.setLength(0);
              refreshSearchStrip();
            });
    container.addView(mSearchStripView, 0);
    container.setActionsStripVisibility(false);
    refreshSearchStrip();
    updateBackCallbackState();
  }

  private boolean closeSearchStrip(boolean reshowStrip) {
    final KeyboardViewContainerView container = getInputViewContainer();
    if (mSearchMode == SearchMode.NONE && mSearchStripView == null) return false;
    mSearchMode = SearchMode.NONE;
    mSearchQuery.setLength(0);
    if (container != null && mSearchStripView != null) {
      container.removeView(mSearchStripView);
    }
    mSearchStripView = null;
    if (container != null && reshowStrip) {
      container.setActionsStripVisibility(true);
    }
    updateBackCallbackState();
    return true;
  }

  private void refreshSearchStrip() {
    if (mSearchStripView == null || mSearchMode == SearchMode.NONE) return;
    final String query = mSearchQuery.toString();
    final boolean lt = AdvancedLtTheme.isLithuanian(this);
    if (mSearchMode == SearchMode.CLIPBOARD) {
      mSearchStripView.setQuery(query, lt ? "Ieškoti iškarpinėje…" : "Search clipboard…");
      final String folded = LithuanianDiacritics.foldString(query).trim();
      final List<String> matches = new ArrayList<>();
      for (CharSequence entry : getClipboardHistoryEntries()) {
        final String str = entry.toString();
        if (folded.isEmpty() || LithuanianDiacritics.foldString(str).contains(folded)) {
          matches.add(str);
        }
      }
      mSearchStripView.setClipboardResults(
          matches,
          lt ? "Įrašų nerasta" : "No matching clips",
          text -> {
            pasteClipboardText(text);
            closeSearchStrip(true);
          });
    }
  }

  @Override
  protected boolean handleCloseRequest() {
    if (mSearchMode != SearchMode.NONE) { closeSearchStrip(true); return true; }
    if (mTextEditView != null) { closeTextEditPanel(true); return true; }
    if (mRewriteView != null) { closeRewrite(true); return true; }
    if (mAdvancedLtClipboardView != null) {
      if (mAdvancedLtClipboardView.handleBack()) return true;
      return closeAdvancedLtClipboard(true);
    }
    return super.handleCloseRequest();
  }

  @Override
  protected boolean hasStuffToClose() {
    return mSearchMode != SearchMode.NONE
        || mTextEditView != null
        || mRewriteView != null
        || mAdvancedLtClipboardView != null
        || super.hasStuffToClose();
  }

  @Override
  public void onKey(
      int primaryCode,
      Keyboard.Key key,
      int multiTapIndex,
      int[] nearByKeyCodes,
      boolean fromUI) {
    if (mSearchMode != SearchMode.NONE) {
      if (primaryCode == KeyCodes.CANCEL || primaryCode == KeyCodes.ENTER) {
        closeSearchStrip(true);
        return;
      }
      if (primaryCode == KeyCodes.DELETE) {
        if (mSearchQuery.length() > 0) {
          mSearchQuery.deleteCharAt(mSearchQuery.length() - 1);
          refreshSearchStrip();
        }
        return;
      }
      if (primaryCode == KeyCodes.DELETE_WORD) {
        if (mSearchQuery.length() > 0) {
          mSearchQuery.setLength(0);
          refreshSearchStrip();
        }
        return;
      }
      if (primaryCode == KeyCodes.SHIFT
          || primaryCode == KeyCodes.SHIFT_LOCK
          || primaryCode == KeyCodes.MODE_ALPHABET
          || primaryCode == KeyCodes.MODE_SYMBOLS
          || primaryCode == KeyCodes.KEYBOARD_CYCLE
          || primaryCode == KeyCodes.KEYBOARD_REVERSE_CYCLE
          || primaryCode == KeyCodes.KEYBOARD_MODE_CHANGE) {
        super.onKey(primaryCode, key, multiTapIndex, nearByKeyCodes, fromUI);
        return;
      }
      if (primaryCode > 0 && !Character.isISOControl(primaryCode)) {
        mSearchQuery.appendCodePoint(primaryCode);
        refreshSearchStrip();
        return;
      }
      return;
    }
    if (mSuppressSuggestionsForCurrentWord) {
      if (mSawWordBoundaryAfterSuppression
          && primaryCode > 0
          && Character.isLetterOrDigit(primaryCode)) {
        mSuppressSuggestionsForCurrentWord = false;
        mSawWordBoundaryAfterSuppression = false;
      } else if (isWordBoundary(primaryCode)) {
        mSawWordBoundaryAfterSuppression = true;
      }
    }
    super.onKey(primaryCode, key, multiTapIndex, nearByKeyCodes, fromUI);
  }

  @Override
  protected void onThemeChanged(@NonNull com.anysoftkeyboard.theme.KeyboardTheme theme) {
    super.onThemeChanged(theme);
    if (!BuildConfig.TESTING_BUILD) updateGlassBackground();
    if (mSearchStripView != null) mSearchStripView.refreshTheme();
    if (mTextEditView != null) mTextEditView.refreshTheme();
    if (mAdvancedLtClipboardView != null) mAdvancedLtClipboardView.refreshTheme();
    if (mRewriteView != null) mRewriteView.refreshTheme();
  }

  @Override
  protected void setSuggestions(
      @NonNull List<? extends CharSequence> suggestions, int highlightedSuggestionIndex) {
    if (BuildConfig.TESTING_BUILD) {
      super.setSuggestions(suggestions, highlightedSuggestionIndex);
      return;
    }
    final boolean showWordSuggestions =
        !mSuppressSuggestionsForCurrentWord
            && isPredictionOn()
            && hasSuggestionWord()
            && !suggestions.isEmpty();
    final List<? extends CharSequence> visibleSuggestions;
    if (showWordSuggestions) {
      visibleSuggestions = lt.klaviatura.advanced.AdvancedLtSuggestions.firstThree(suggestions);
      if (highlightedSuggestionIndex >= visibleSuggestions.size()) {
        highlightedSuggestionIndex = -1;
      }
    } else {
      visibleSuggestions = Collections.emptyList();
      highlightedSuggestionIndex = -1;
    }
    super.setSuggestions(visibleSuggestions, highlightedSuggestionIndex);
    final var container = getInputViewContainer();
    mShowingWordSuggestions = showWordSuggestions && container != null
        && container.getCandidateView() != null
        && !container.getCandidateView().getSuggestions().isEmpty();
    if (mAdvancedLtSuggestionActions != null) {
      mAdvancedLtSuggestionActions.setSuggestions(
          mShowingWordSuggestions ? suggestions : Collections.emptyList());
    }
    updateToolbarVisibility();
  }

  private void updateToolbarVisibility() {
    if (mAdvancedLtToolbar == null) return;
    mAdvancedLtToolbar.setVisible(!mShowingCandidateAction && !mShowingWordSuggestions);
    mAdvancedLtSuggestionActions.setSpecialAction(mShowingCandidateAction);
    final var container = getInputViewContainer();
    if (container != null && container.getCandidateView() != null) {
      container.getCandidateView().setPadding(
          mShowingCandidateAction || mShowingWordSuggestions ? dp(52) : 0,
          0, mShowingWordSuggestions && !mShowingCandidateAction ? dp(52) : 0, 0);
    }
  }

  @Override
  protected boolean useDefaultCancelSuggestionsAction() {
    return BuildConfig.TESTING_BUILD;
  }

  @Override
  protected boolean shouldShowActionsStrip() {
    if (BuildConfig.TESTING_BUILD) return super.shouldShowActionsStrip();
    // A restarted editor can disable predictions without reopening the input view.
    // Baltboard's tools are still useful in password, number and no-suggestions fields.
    return mSearchMode == SearchMode.NONE
        && mTextEditView == null
        && mRewriteView == null
        && mAdvancedLtClipboardView == null;
  }

  private void hideCurrentWordSuggestions() {
    mSuppressSuggestionsForCurrentWord = true;
    mSawWordBoundaryAfterSuppression = false;
    clearSuggestions();
    if (getInputViewContainer() != null && getInputViewContainer().getCandidateView() != null)
      getInputViewContainer().getCandidateView().clear();
  }

  private static boolean isWordBoundary(int primaryCode) {
    return primaryCode == KeyCodes.SPACE
        || primaryCode == KeyCodes.ENTER
        || (primaryCode > 0 && !Character.isLetterOrDigit(primaryCode));
  }

  private int dp(int value) {
    return Math.round(value * getResources().getDisplayMetrics().density);
  }

  @Override
  public void onUpdateSelection(
      int oldSelStart,
      int oldSelEnd,
      int newSelStart,
      int newSelEnd,
      int candidatesStart,
      int candidatesEnd) {
    if (newSelStart != oldSelStart
        && (newSelStart < candidatesStart || newSelStart > candidatesEnd)) {
      mSuppressSuggestionsForCurrentWord = false;
      mSawWordBoundaryAfterSuppression = false;
    }
    if (DELAY_SELECTION_UPDATES) {
      mDelayer.postDelayed(
          () ->
              SoftKeyboard.super.onUpdateSelection(
                  oldSelStart, oldSelEnd, newSelStart, newSelEnd, candidatesStart, candidatesEnd),
          1025);
    } else {
      super.onUpdateSelection(
          oldSelStart, oldSelEnd, newSelStart, newSelEnd, candidatesStart, candidatesEnd);
    }
  }

  @Override
  protected String getSettingsInputMethodId() {
    return new ComponentName(getApplication(), getClass()).flattenToShortString();
  }

  private void openAdvancedLtSettings() {
    hideWindow();
    startActivity(
        new Intent(this, AdvancedLtSettingsActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
  }

  private void openSnippetEditor(int historyIndex, @Nullable String initialText) {
    hideWindow();
    final Intent intent =
        new Intent(this, AdvancedLtSettingsActivity.class)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            .putExtra(
                AdvancedLtSettingsActivity.EXTRA_SCREEN,
                AdvancedLtSettingsActivity.SCREEN_SNIPPETS)
            .putExtra(AdvancedLtSettingsActivity.EXTRA_EDIT_CLIP_INDEX, historyIndex);
    if (initialText != null) {
      intent.putExtra(AdvancedLtSettingsActivity.EXTRA_EDIT_CLIP_TEXT, initialText);
      for (var entry : BaltboardClipboardStore.readAll(this)) {
        if (entry.text.equals(initialText)) {
          intent.putExtra(AdvancedLtSettingsActivity.EXTRA_EDIT_CLIP_ID, entry.id);
          break;
        }
      }
    }
    startActivity(intent);
  }

  private void openUrlFromClipboard(@NonNull String url) {
    try {
      hideWindow();
      startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
    } catch (Exception ignored) {
      pasteClipboardText(url);
    }
  }

  private void toggleIncognitoFromToolbar() {
    final boolean next = !getSuggest().isIncognitoMode();
    setIncognito(next, true);
    if (mAdvancedLtToolbar != null) mAdvancedLtToolbar.setIncognitoActive(next);
    showToastMessage(
        checkText(
            next ? "Privatus režimas įjungtas" : "Privatus režimas išjungtas",
            next ? "Incognito mode enabled" : "Incognito mode disabled"),
        true);
  }

  private void cycleOneHandedFromToolbar() {
    final CondenseType next =
        switch (getCondensedMode()) {
          case CompactToRight -> CondenseType.CompactToLeft;
          case CompactToLeft -> CondenseType.None;
          default -> CondenseType.CompactToRight;
        };
    applyOneHandedChoice(next);
  }

  private void applyOneHandedChoice(@NonNull CondenseType mode) {
    final var preferences = DirectBootAwareSharedPreferences.create(this);
    final String value =
        switch (mode) {
          case CompactToLeft -> "compact_left";
          case CompactToRight -> "compact_right";
          default -> "none";
        };
    preferences
        .edit()
        .putString(getString(R.string.settings_key_default_split_state_portrait), value)
        .apply();
    setCondensedMode(mode);
    if (mAdvancedLtToolbar != null) {
      mAdvancedLtToolbar.setOneHandedActive(
          mode == CondenseType.CompactToLeft || mode == CondenseType.CompactToRight);
    }
  }

  private boolean showQuickSettings(View anchor) {
    final var preferences = DirectBootAwareSharedPreferences.create(this);
    final String splitKey = getString(R.string.settings_key_baltboard_split_wide_keyboard);
    dismissQuickSettings();
    final Context context = anchor.getContext();
    final float density = getResources().getDisplayMetrics().density;
    final ScrollView scroll = new ScrollView(context);
    scroll.addView(new QuickSettingsView(context, preferences.getBoolean(splitKey, false),
        getCondensedMode(), split -> {
          preferences.edit().putBoolean(splitKey, split).apply();
          updateKeyboardGeometry();
        }, this::applyOneHandedChoice));
    final int width = Math.min(Math.round(360 * density),
        anchor.getRootView().getWidth() - Math.round(24 * density));
    if (width <= 0 || !anchor.isAttachedToWindow()) return false;
    final PopupWindow popup = new PopupWindow(scroll, width, ViewGroup.LayoutParams.WRAP_CONTENT, true);
    popup.setOutsideTouchable(true);
    popup.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT));
    popup.setElevation(10 * density);
    popup.setOnDismissListener(() -> mQuickSettings = null);
    mQuickSettings = popup;
    popup.showAsDropDown(anchor, 0, 0, Gravity.END);
    return true;
  }

  private void dismissQuickSettings() {
    if (mQuickSettings != null) mQuickSettings.dismiss();
  }

  private boolean showAiPresetsMenu(View anchor) {
    final List<AdvancedLtAiPresets.Preset> presets = AdvancedLtAiPresets.getSelectedPresets(this);
    if (presets.isEmpty()) return false;
    final boolean lt = AdvancedLtTheme.isLithuanian(this);
    final var popup = new android.widget.PopupMenu(anchor.getContext(), anchor);
    for (int i = 0; i < presets.size(); i++) {
      popup.getMenu().add(0, i, i, presets.get(i).label(lt));
    }
    popup.setOnMenuItemClickListener(item -> {
      final int idx = item.getItemId();
      if (idx >= 0 && idx < presets.size()) {
        startAiRewriteWithPreset(presets.get(idx).id);
        return true;
      }
      return false;
    });
    popup.show();
    return true;
  }

  private String checkText(String lithuanian, String english) {
    return AdvancedLtTheme.isLithuanian(this) ? lithuanian : english;
  }

  private void closeRewrite(boolean reshow) {
    mRewriteGeneration++;
    mAiRequestInFlight = false;
    mActiveAiCapture = null;
    if (mGeminiClient != null) mGeminiClient.cancel();
    if (mRewriteView == null) return;
    KeyboardViewContainerView container = getInputViewContainer();
    if (container != null) {
      container.removeView(mRewriteView);
    }
    mRewriteView = null;
    if (reshow && getInputView() != null) ((View)getInputView()).setVisibility(View.VISIBLE);
    // The strip's visibility is derived from its visible keyboard child. Restore that
    // child first, otherwise the container removes the toolbar until the IME reopens.
    if (container != null && reshow) container.setActionsStripVisibility(true);
    updateBackCallbackState();
  }

  private void startAiCorrection() {
    startAiTextAction(false);
  }

  private void startAiTextAction(boolean translate) {
    if (translate) {
      startAiTranslateWithLanguage(AdvancedLtTranslateLanguages.getDefaultLanguage(this).code);
    } else {
      startAiRewriteWithPreset(AdvancedLtAiPresets.PRESET_SPELLING);
    }
  }

  private void startAiRewriteWithPreset(@NonNull String presetId) {
    if (!getSharedPreferences(AdvancedLtSettingsActivity.PREFS_NAME, MODE_PRIVATE)
        .getBoolean(AdvancedLtSettingsActivity.PREF_AI_ENABLED, true)) {
      return;
    }
    if (!canRunAiInCurrentEditor() || mAiRequestInFlight) return;
    AdvancedLtAiPresets.Preset preset = AdvancedLtAiPresets.findById(presetId);
    if (preset == null) preset = AdvancedLtAiPresets.ALL.get(0);
    mActiveAiIsTranslate = false;
    mActiveRewritePresetId = preset.id;
    openOrReuseRewritePanel(false, preset.label(AdvancedLtTheme.isLithuanian(this)));
    startCaptureAndRunAi();
  }

  private void startAiTranslateWithLanguage(@NonNull String langCode) {
    if (!getSharedPreferences(AdvancedLtSettingsActivity.PREFS_NAME, MODE_PRIVATE)
        .getBoolean(AdvancedLtSettingsActivity.PREF_AI_TRANSLATE_ENABLED, false)) {
      return;
    }
    if (!canRunAiInCurrentEditor() || mAiRequestInFlight) return;
    AdvancedLtTranslateLanguages.Language lang = AdvancedLtTranslateLanguages.findByCode(langCode);
    if (lang == null) lang = AdvancedLtTranslateLanguages.getDefaultLanguage(this);
    mActiveAiIsTranslate = true;
    mActiveTranslateLangCode = lang.code;
    openOrReuseRewritePanel(true, lang.headerTitle(AdvancedLtTheme.isLithuanian(this)));
    startCaptureAndRunAi();
  }

  private boolean canRunAiInCurrentEditor() {
    EditorInfo editor = getCurrentInputEditorInfo();
    if (isTextPassword(editor) || isNumberPassword(editor) || getSuggest().isIncognitoMode()) {
      showToastMessage(
          checkText(
              "Šiame lauke AI tikrinimas išjungtas.", "AI checking is disabled in this field."),
          true);
      return false;
    }
    return true;
  }

  private void openOrReuseRewritePanel(boolean translate, @NonNull String initialTitle) {
    if (mRewriteView == null) {
      KeyboardViewContainerView container = getInputViewContainer();
      if (container == null || !(getInputView() instanceof AnyKeyboardView keyboard)) return;
      closeSearchStrip(false);
      closeTextEditPanel(false);
      closeAdvancedLtClipboard(false);
      cleanUpQuickTextKeyboard(false);
      abortCorrectionAndResetPredictionState(false);
      keyboard.resetInputView();
      mRewriteView =
          new lt.klaviatura.advanced.AdvancedLtRewriteView(
              this, () -> closeRewrite(true), translate, initialTitle);
      container.addView(
          mRewriteView,
          new android.view.ViewGroup.LayoutParams(
              android.view.ViewGroup.LayoutParams.MATCH_PARENT,
              Math.max(container.getHeight(), keyboard.getHeight())));
      keyboard.setVisibility(View.GONE);
      container.setActionsStripVisibility(false);
      updateBackCallbackState();
    }
    configureRewritePanelOptions(mRewriteView, translate);
  }

  private void configureRewritePanelOptions(
      @Nullable lt.klaviatura.advanced.AdvancedLtRewriteView panel, boolean translate) {
    if (panel == null) return;
    final boolean lt = AdvancedLtTheme.isLithuanian(this);
    final List<lt.klaviatura.advanced.AdvancedLtRewriteView.ModeOption> options =
        new ArrayList<>();
    if (!translate) {
      for (AdvancedLtAiPresets.Preset preset : AdvancedLtAiPresets.getSelectedPresets(this)) {
        options.add(
            new lt.klaviatura.advanced.AdvancedLtRewriteView.ModeOption(
                preset.id, preset.label(lt), preset.label(lt)));
      }
      panel.setModeOptions(options, mActiveRewritePresetId, this::switchRewritePreset);
    } else {
      for (AdvancedLtTranslateLanguages.Language lang :
          AdvancedLtTranslateLanguages.getSelectedLanguages(this)) {
        options.add(
            new lt.klaviatura.advanced.AdvancedLtRewriteView.ModeOption(
                lang.code, lang.name(lt), lang.headerTitle(lt)));
      }
      panel.setModeOptions(options, mActiveTranslateLangCode, this::switchTranslateLanguage);
    }
  }

  private void switchRewritePreset(@NonNull String presetId) {
    mRewriteGeneration++;
    mAiRequestInFlight = false;
    if (mGeminiClient != null) mGeminiClient.cancel();
    mActiveAiIsTranslate = false;
    mActiveRewritePresetId = presetId;
    if (mRewriteView == null) return;
    rerunWithCapturedOrFreshText(mRewriteView);
  }

  private void switchTranslateLanguage(@NonNull String langCode) {
    mRewriteGeneration++;
    mAiRequestInFlight = false;
    if (mGeminiClient != null) mGeminiClient.cancel();
    mActiveAiIsTranslate = true;
    mActiveTranslateLangCode = langCode;
    if (mRewriteView == null) return;
    rerunWithCapturedOrFreshText(mRewriteView);
  }

  private void rerunWithCapturedOrFreshText(
      @NonNull lt.klaviatura.advanced.AdvancedLtRewriteView panel) {
    final TextCapture capture =
        mActiveAiCapture != null && mActiveAiCapture.sessionId == mInputSessionId
            ? mActiveAiCapture
            : captureText();
    if (capture == null) {
      panel.message(
          checkText(
              "Nėra teksto arba programa jo nepateikia. Pasirinkite tekstą (iki 10 000 ženklų).",
              "No text is available, or the app did not provide it. Select the text (up to 10,000 characters)."));
      return;
    }
    mActiveAiCapture = capture;
    runActiveAiRequest(panel, capture);
  }

  private void startCaptureAndRunAi() {
    final lt.klaviatura.advanced.AdvancedLtRewriteView panel = mRewriteView;
    if (panel == null) return;
    final android.content.SharedPreferences prefs =
        getSharedPreferences(AdvancedLtSettingsActivity.PREFS_NAME, MODE_PRIVATE);
    final String provider = prefs.getString(AdvancedLtSettingsActivity.PREF_PROVIDER, "gemini");
    final String key = new SecretStore(this, provider).get();
    if (TextUtils.isEmpty(key)) {
      panel.message(
          checkText(
              "Įveskite pasirinkto tiekėjo API raktą nustatymuose.",
              "Enter the selected provider's API key in settings."));
      return;
    }
    final TextCapture capture = captureText();
    if (capture == null) {
      panel.message(
          checkText(
              "Nėra teksto arba programa jo nepateikia. Pasirinkite tekstą (iki 10 000 ženklų).",
              "No text is available, or the app did not provide it. Select the text (up to 10,000 characters)."));
      return;
    }
    mActiveAiCapture = capture;
    runActiveAiRequest(panel, capture);
  }

  private void runActiveAiRequest(
      @NonNull lt.klaviatura.advanced.AdvancedLtRewriteView panel, @NonNull TextCapture capture) {
    final android.content.SharedPreferences prefs =
        getSharedPreferences(AdvancedLtSettingsActivity.PREFS_NAME, MODE_PRIVATE);
    final String provider = prefs.getString(AdvancedLtSettingsActivity.PREF_PROVIDER, "gemini");
    final String key = new SecretStore(this, provider).get();
    if (TextUtils.isEmpty(key)) {
      panel.message(
          checkText(
              "Įveskite pasirinkto tiekėjo API raktą nustatymuose.",
              "Enter the selected provider's API key in settings."));
      return;
    }
    final long generation = ++mRewriteGeneration;
    final String locale =
        getCurrentAlphabetKeyboard() == null
            ? ""
            : getCurrentAlphabetKeyboard().getDefaultDictionaryLocale();
    mAiRequestInFlight = true;
    panel.loading();
    final String instructions;
    if (mActiveAiIsTranslate) {
      AdvancedLtTranslateLanguages.Language lang =
          AdvancedLtTranslateLanguages.findByCode(mActiveTranslateLangCode);
      if (lang == null) lang = AdvancedLtTranslateLanguages.getDefaultLanguage(this);
      instructions =
          AdvancedLtTranslateLanguages.buildPrompt(
              lang, prefs.getString(AdvancedLtSettingsActivity.PREF_TRANSLATE_PROMPT, null));
    } else if (AdvancedLtAiPresets.PRESET_SPELLING.equals(mActiveRewritePresetId)) {
      final String savedPrompt =
          prefs.getString(AdvancedLtSettingsActivity.PREF_PROMPT, GeminiClient.DEFAULT_PROMPT);
      instructions =
          savedPrompt == null || savedPrompt.isBlank() ? GeminiClient.DEFAULT_PROMPT : savedPrompt;
    } else {
      final AdvancedLtAiPresets.Preset preset =
          AdvancedLtAiPresets.findById(mActiveRewritePresetId);
      instructions = preset != null ? preset.prompt : GeminiClient.DEFAULT_PROMPT;
    }
    final boolean translate = mActiveAiIsTranslate;
    mGeminiClient.correct(
        capture.text,
        locale == null ? "" : locale,
        key,
        prefs.getString(
            AdvancedLtSettingsActivity.modelPreference(provider),
            "gemini".equals(provider) ? AdvancedLtSettingsActivity.DEFAULT_MODEL : ""),
        instructions,
        provider,
        result -> onAiTextResult(translate, generation, panel, capture, result));
  }

  private void onAiTextResult(
      boolean translate,
      long generation,
      @NonNull lt.klaviatura.advanced.AdvancedLtRewriteView panel,
      @NonNull TextCapture capture,
      @NonNull GeminiClient.Result result) {
    if (generation != mRewriteGeneration || panel != mRewriteView) return;
    mAiRequestInFlight = false;
    if (capture.sessionId != mInputSessionId) {
      panel.error(
          checkText(
              "Tekstas pasikeitė. Paleiskite veiksmą dar kartą.",
              "The text changed. Run the action again."),
          () -> startAiTextAction(translate));
      return;
    }
    if (!result.isSuccess()) {
      panel.error(
          (translate
                  ? checkText("Negaliu išversti šio teksto. ", "Could not translate this text. ")
                  : checkText("Negaliu pataisyti šio teksto. ", "Could not correct this text. "))
              + result.error,
          () -> runActiveAiRequest(panel, capture));
    } else if (capture.text.equals(result.text)) {
      panel.message(
          translate
              ? checkText("Tekstas jau tinkamas.", "The text looks good.")
              : checkText("Klaidų neradau.", "No errors found."));
    } else {
      panel.result(
          capture.text,
          result.text,
          () -> {
            ClipboardManager clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (clipboard != null) {
              clipboard.setPrimaryClip(ClipData.newPlainText("Corrected text", result.text));
              showToastMessage(checkText("Nukopijuota", "Copied"), true);
            }
          },
          () -> {
            if (replaceCapturedText(capture, result.text)) closeRewrite(true);
          });
    }
  }

  private TextCapture captureText() {
    final InputConnection connection = getCurrentInputConnection();
    if (connection == null) return null;
    final CharSequence selected = connection.getSelectedText(0);
    if (!TextUtils.isEmpty(selected)) {
      if (selected.length() > 10000 || selected.toString().isBlank()) return null;
      return new TextCapture(selected.toString(), "", "", true, mInputSessionId, captureStart(connection, 0));
    }
    final CharSequence beforeCursor = connection.getTextBeforeCursor(10001, 0);
    final CharSequence afterCursor = connection.getTextAfterCursor(10001, 0);
    if (beforeCursor == null || afterCursor == null) return null;
    final String before = beforeCursor.toString(), after = afterCursor.toString();
    String text = before + after;
    return text.isBlank() || text.length() > 10000 ? null
        : new TextCapture(text, before, after, false, mInputSessionId, captureStart(connection, before.length()));
  }

  private boolean replaceCapturedText(@NonNull TextCapture capture, @NonNull String correctedText) {
    final InputConnection connection = getCurrentInputConnection();
    if (capture.sessionId != mInputSessionId || connection == null) return false;
    if (commitReplacement(connection, capture, correctedText)) return true;
    showToastMessage(checkText(
        "Nepavyko saugiai pakeisti teksto. Nukopijuokite rezultatą.",
        "Could not safely replace the text. Copy the result instead."), false);
    return false;
  }

  private static boolean commitReplacement(
      InputConnection connection, TextCapture capture, String correctedText) {
    if (capture.start < 0) return false;
    connection.beginBatchEdit();
    try {
      if (!connection.finishComposingText()) return false;
      final var state = connection.getExtractedText(new android.view.inputmethod.ExtractedTextRequest(), 0);
      if (state == null || state.text == null) return false;
      final int start = Math.min(state.selectionStart, state.selectionEnd);
      final int end = Math.max(state.selectionStart, state.selectionEnd);
      if (capture.selection) {
        if (state.startOffset + start != capture.start || end - start != capture.text.length()) {
          return false;
        }
      } else {
        if (start != end || state.startOffset + start != capture.start + capture.left.length()
            || !TextUtils.equals(connection.getTextBeforeCursor(10001, 0), capture.left)
            || !TextUtils.equals(connection.getTextAfterCursor(10001, 0), capture.right)
            || !connection.setSelection(capture.start, capture.start + capture.text.length())) {
          return false;
        }
      }
      boolean committed = TextUtils.equals(connection.getSelectedText(0), capture.text)
          && connection.commitText(correctedText, 1);
      if (!committed && !capture.selection) {
        int cursor = capture.start + capture.left.length();
        connection.setSelection(cursor, cursor);
      }
      return committed;
    } finally {
      connection.endBatchEdit();
    }
  }

  private static int captureStart(InputConnection connection, int precedingLength) {
    final var state = connection.getExtractedText(new android.view.inputmethod.ExtractedTextRequest(), 0);
    if (state == null || state.selectionStart < 0 || state.selectionEnd < 0) return -1;
    return state.startOffset + Math.min(state.selectionStart, state.selectionEnd) - precedingLength;
  }

  private static final class TextCapture {
    final String text;
    final String left;
    final String right;
    final boolean selection;
    final long sessionId;
    final int start;

    TextCapture(String text, String left, String right, boolean selection, long sessionId, int start) {
      this.start = start;
      this.text = text;
      this.left = left;
      this.right = right;
      this.selection = selection;
      this.sessionId = sessionId;
    }
  }
}
