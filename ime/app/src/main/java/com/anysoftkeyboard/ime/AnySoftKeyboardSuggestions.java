package com.anysoftkeyboard.ime;

import android.animation.Animator;
import android.animation.AnimatorInflater;
import android.animation.AnimatorListenerAdapter;
import android.content.Context;
import android.graphics.drawable.Drawable;
import android.os.SystemClock;
import android.text.TextUtils;
import android.util.SparseBooleanArray;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.CompletionInfo;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.ExtractedText;
import android.view.inputmethod.ExtractedTextRequest;
import android.view.inputmethod.InputConnection;
import android.widget.ImageView;
import androidx.annotation.CallSuper;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.VisibleForTesting;
import androidx.core.content.ContextCompat;
import com.anysoftkeyboard.android.PowerSaving;
import com.anysoftkeyboard.api.KeyCodes;
import com.anysoftkeyboard.base.utils.Logger;
import com.anysoftkeyboard.dictionaries.Dictionary;
import com.anysoftkeyboard.dictionaries.DictionaryAddOnAndBuilder;
import com.anysoftkeyboard.dictionaries.DictionaryBackgroundLoader;
import com.anysoftkeyboard.dictionaries.Suggest;
import com.anysoftkeyboard.dictionaries.SuggestImpl;
import com.anysoftkeyboard.dictionaries.WordComposer;
import com.anysoftkeyboard.keyboards.AnyKeyboard;
import com.anysoftkeyboard.keyboards.Keyboard;
import com.anysoftkeyboard.keyboards.KeyboardSwitcher;
import com.anysoftkeyboard.keyboards.views.CandidateView;
import com.anysoftkeyboard.keyboards.views.KeyboardViewContainerView;
import com.anysoftkeyboard.rx.GenericOnError;
import com.anysoftkeyboard.rx.RxSchedulers;
import com.anysoftkeyboard.utils.IMEUtil;
import com.anysoftkeyboard.utils.Triple;
import com.menny.android.anysoftkeyboard.AnyApplication;
import com.menny.android.anysoftkeyboard.BuildConfig;
import com.menny.android.anysoftkeyboard.R;
import io.reactivex.Observable;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public abstract class AnySoftKeyboardSuggestions extends AnySoftKeyboardKeyboardSwitchedListener {

  @VisibleForTesting public static final long MAX_TIME_TO_EXPECT_SELECTION_UPDATE = 1500;
  private static final long CLOSE_DICTIONARIES_DELAY = 10 * ONE_FRAME_DELAY;
  private static final long NEVER_TIME_STAMP = -1L * 365L * 24L * 60L * 60L * 1000L; // a year ago.
  private static final DictionaryBackgroundLoader.Listener NO_OP_DICTIONARY_LOADER_LISTENER =
      new DictionaryBackgroundLoader.Listener() {

        @Override
        public void onDictionaryLoadingStarted(Dictionary dictionary) {}

        @Override
        public void onDictionaryLoadingDone(Dictionary dictionary) {}

        @Override
        public void onDictionaryLoadingFailed(Dictionary dictionary, Throwable exception) {}
      };
  private static final CompletionInfo[] EMPTY_COMPLETIONS = new CompletionInfo[0];
  @VisibleForTesting public static final long GET_SUGGESTIONS_DELAY = 5 * ONE_FRAME_DELAY;

  @VisibleForTesting
  final KeyboardUIStateHandler mKeyboardHandler = new KeyboardUIStateHandler(this);

  @NonNull private final SparseBooleanArray mSentenceSeparators = new SparseBooleanArray();

  protected int mWordRevertLength = 0;
  private int mExistingWordStart = -1;
  @Nullable private PendingReplacement mPendingReplacement;
  @Nullable private WordComposer mSelectedWord;
  private int mSelectedWordStart;
  @NonNull private String mSelectedWordPrefix = "";
  @NonNull private String mSelectedWordSuffix = "";
  private WordComposer mWord = new WordComposer();
  private WordComposer mPreviousWord = new WordComposer();
  private Suggest mSuggest;
  private CandidateView mCandidateView;
  @NonNull private CompletionInfo[] mCompletions = EMPTY_COMPLETIONS;
  private long mLastSpaceTimeStamp = NEVER_TIME_STAMP;
  @Nullable private Keyboard.Key mLastKey;
  private int mLastPrimaryKey = Integer.MIN_VALUE;
  private long mExpectingSelectionUpdateBy = NEVER_TIME_STAMP;
  private boolean mLastCharacterWasShifted = false;
  private boolean mFrenchSpacePunctuationBehavior;
  /*
   * is prediction needed for the current input connection
   */
  private boolean mPredictionOn;
  private boolean mDictionariesSetupForSession;
  /*
   * is out-side completions needed
   */
  private boolean mCompletionOn;
  private boolean mAutoSpace;
  private boolean mInputFieldSupportsAutoPick;
  private boolean mAutoCorrectOn;
  private boolean mAllowSuggestionsRestart = true;

  private boolean mJustAutoAddedWord = false;

  @VisibleForTesting
  final CancelSuggestionsAction mCancelSuggestionsAction =
      new CancelSuggestionsAction(() -> abortCorrectionAndResetPredictionState(true));

  /*
   * Configuration flag. Should we support dictionary suggestions
   */
  private boolean mShowSuggestions = false;
  private boolean mAutoComplete;
  private boolean mLtDiacriticsRestoreEnabled = true;
  private boolean mLithuanianDictionaryActive = false;

  private static void fillSeparatorsSparseArray(
      SparseBooleanArray sparseBooleanArray, char[] chars) {
    sparseBooleanArray.clear();
    for (char separator : chars) sparseBooleanArray.put(separator, true);
  }

  @Nullable
  protected Keyboard.Key getLastUsedKey() {
    return mLastKey;
  }

  @NonNull
  private static CompletionInfo[] copyCompletionsFromAndroid(
      @Nullable CompletionInfo[] completions) {
    if (completions == null) {
      return new CompletionInfo[0];
    } else {
      return Arrays.copyOf(completions, completions.length);
    }
  }

  @Override
  public void onCreate() {
    super.onCreate();

    mSuggest = createSuggest();

    addDisposable(
        prefs()
            .getBoolean(
                R.string.settings_key_allow_suggestions_restart,
                R.bool.settings_default_allow_suggestions_restart)
            .asObservable()
            .subscribe(
                aBoolean -> mAllowSuggestionsRestart = aBoolean,
                GenericOnError.onError("settings_key_allow_suggestions_restart")));

    addDisposable(
        prefs()
            .getBoolean(
                R.string.settings_key_baltboard_lt_diacritics_restore,
                R.bool.settings_default_true)
            .asObservable()
            .subscribe(
                enabled -> {
                  mLtDiacriticsRestoreEnabled = enabled;
                  if (mSuggest != null) {
                    mSuggest.setLithuanianDiacriticsEnabled(
                        mLtDiacriticsRestoreEnabled && mLithuanianDictionaryActive);
                  }
                },
                GenericOnError.onError("settings_key_baltboard_lt_diacritics_restore")));

    final Observable<Boolean> powerSavingShowSuggestionsObservable =
        Observable.combineLatest(
            prefs()
                .getBoolean(
                    R.string.settings_key_show_suggestions,
                    R.bool.settings_default_show_suggestions)
                .asObservable(),
            PowerSaving.observePowerSavingState(
                getApplicationContext(),
                R.string.settings_key_power_save_mode_suggestions_control,
                BuildConfig.TESTING_BUILD
                    ? R.bool.settings_default_true
                    : R.bool.settings_default_false),
            (prefsShowSuggestions, powerSavingState) -> {
              if (powerSavingState) {
                return false;
              } else {
                return prefsShowSuggestions;
              }
            });

    addDisposable(
        Observable.combineLatest(
                powerSavingShowSuggestionsObservable,
                Observable.combineLatest(
                    prefs()
                        .getString(
                            R.string.settings_key_auto_pick_suggestion_aggressiveness,
                            R.string.settings_default_auto_pick_suggestion_aggressiveness)
                        .asObservable(),
                    prefs()
                        .getBoolean(
                            R.string.settings_key_quick_fix,
                            R.bool.settings_default_quick_fix)
                        .asObservable(),
                    (strength, enabled) -> enabled ? strength : "none"),
                prefs()
                    .getBoolean(
                        R.string.settings_key_try_splitting_words_for_correction,
                        R.bool.settings_default_try_splitting_words_for_correction)
                    .asObservable(),
                Triple::create)
            .subscribe(
                triple -> {
                  final boolean showSuggestionsChanged = mShowSuggestions != triple.getFirst();
                  mShowSuggestions = triple.getFirst();
                  final String autoPickAggressiveness = triple.getSecond();

                  final int calculatedCommonalityMaxLengthDiff;
                  final int calculatedCommonalityMaxDistance;
                  switch (autoPickAggressiveness) {
                    case "none":
                      calculatedCommonalityMaxLengthDiff = 0;
                      calculatedCommonalityMaxDistance = 0;
                      mAutoComplete = false;
                      break;
                    case "minimal_aggressiveness":
                      calculatedCommonalityMaxLengthDiff = 1;
                      calculatedCommonalityMaxDistance = 1;
                      mAutoComplete = true;
                      break;
                    case "high_aggressiveness":
                      calculatedCommonalityMaxLengthDiff = 3;
                      calculatedCommonalityMaxDistance = 4;
                      mAutoComplete = true;
                      break;
                    case "extreme_aggressiveness":
                      calculatedCommonalityMaxLengthDiff = 5;
                      calculatedCommonalityMaxDistance = 5;
                      mAutoComplete = true;
                      break;
                    default:
                      calculatedCommonalityMaxLengthDiff = 2;
                      calculatedCommonalityMaxDistance = 3;
                      mAutoComplete = true;
                  }
                  mSuggest.setCorrectionMode(
                      mShowSuggestions,
                      calculatedCommonalityMaxLengthDiff,
                      calculatedCommonalityMaxDistance,
                      triple.getThird());
                  // starting over
                  if (showSuggestionsChanged) {
                    if (mShowSuggestions) {
                      setDictionariesForCurrentKeyboard();
                    } else {
                      closeDictionaries();
                      // Only abort correction if the user is currently typing/predicting
                      // to avoid clearing suggestions mock state/interactions prematurely.
                      if (isCurrentlyPredicting()) {
                        abortCorrectionAndResetPredictionState(false);
                      }
                    }
                  }
                },
                GenericOnError.onError("combineLatest settings_key_show_suggestions")));
  }

  @Override
  public void onDestroy() {
    super.onDestroy();
    mKeyboardHandler.removeAllMessages();
    mSuggest.destroy();
  }

  @Override
  public void onStartInput(EditorInfo attribute, boolean restarting) {
    cancelPendingReplacement();
    super.onStartInput(attribute, restarting);
    // removing close request (if it was asked for a previous onFinishInput).
    mKeyboardHandler.removeMessages(KeyboardUIStateHandler.MSG_CLOSE_DICTIONARIES);

    abortCorrectionAndResetPredictionState(false);
    mExpectingSelectionUpdateBy = NEVER_TIME_STAMP;
    configurePredictionForEditor(attribute);
  }

  private void configurePredictionForEditor(@Nullable EditorInfo attribute) {
    mPredictionOn = false;
    mInputFieldSupportsAutoPick = false;
    mAutoSpace = mPrefsAutoSpace;
    if (attribute == null) return;

    mPredictionOn = true;
    switch (attribute.inputType & EditorInfo.TYPE_MASK_CLASS) {
      case EditorInfo.TYPE_CLASS_DATETIME:
      case EditorInfo.TYPE_CLASS_NUMBER:
      case EditorInfo.TYPE_CLASS_PHONE:
        mPredictionOn = false;
        break;
      case EditorInfo.TYPE_CLASS_TEXT:
        final int textVariation = attribute.inputType & EditorInfo.TYPE_MASK_VARIATION;
        switch (textVariation) {
          case EditorInfo.TYPE_TEXT_VARIATION_PASSWORD:
          case EditorInfo.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD:
          case EditorInfo.TYPE_TEXT_VARIATION_WEB_PASSWORD:
            mPredictionOn = false;
            break;
          case EditorInfo.TYPE_TEXT_VARIATION_EMAIL_ADDRESS:
          case EditorInfo.TYPE_TEXT_VARIATION_URI:
          case EditorInfo.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS:
            mInputFieldSupportsAutoPick = false;
            break;
          default:
            mInputFieldSupportsAutoPick = true;
        }
        switch (textVariation) {
          case EditorInfo.TYPE_TEXT_VARIATION_EMAIL_ADDRESS:
          case EditorInfo.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS:
            mAutoSpace = false;
            break;
          default:
            mAutoSpace = mPrefsAutoSpace;
        }
        break;
      default:
        mAutoSpace = mPrefsAutoSpace;
    }

    final int textFlag = attribute.inputType & EditorInfo.TYPE_MASK_FLAGS;
    if (IMEUtil.shouldHonorNoSuggestionsFlag(textFlag)) {
      if (shouldKeepStripSuggestionsDespiteNoSuggestionsFlag(attribute, textFlag)) {
        Logger.d(
            TAG, "Input requested NO_SUGGESTIONS on a message/text field; disabling auto-pick.");
        mInputFieldSupportsAutoPick = false;
      } else {
        Logger.d(TAG, "Input requested NO_SUGGESTIONS.");
        mPredictionOn = false;
      }
    }

    mPredictionOn = mPredictionOn && mShowSuggestions;
  }

  private static boolean shouldKeepStripSuggestionsDespiteNoSuggestionsFlag(
      @NonNull EditorInfo attribute, int textFlag) {
    if ((attribute.inputType & EditorInfo.TYPE_MASK_CLASS) != EditorInfo.TYPE_CLASS_TEXT) {
      return false;
    }
    final int variation = attribute.inputType & EditorInfo.TYPE_MASK_VARIATION;
    switch (variation) {
      case EditorInfo.TYPE_TEXT_VARIATION_PASSWORD:
      case EditorInfo.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD:
      case EditorInfo.TYPE_TEXT_VARIATION_WEB_PASSWORD:
      case EditorInfo.TYPE_TEXT_VARIATION_EMAIL_ADDRESS:
      case EditorInfo.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS:
      case EditorInfo.TYPE_TEXT_VARIATION_URI:
      case EditorInfo.TYPE_TEXT_VARIATION_FILTER:
        return false;
      case EditorInfo.TYPE_TEXT_VARIATION_SHORT_MESSAGE:
      case EditorInfo.TYPE_TEXT_VARIATION_LONG_MESSAGE:
      case EditorInfo.TYPE_TEXT_VARIATION_WEB_EDIT_TEXT:
        return true;
      default:
        return (textFlag
                & (EditorInfo.TYPE_TEXT_FLAG_MULTI_LINE
                    | EditorInfo.TYPE_TEXT_FLAG_IME_MULTI_LINE
                    | EditorInfo.TYPE_TEXT_FLAG_CAP_SENTENCES))
            != 0;
    }
  }

  @Override
  public void onStartInputView(final EditorInfo attribute, final boolean restarting) {
    cancelPendingReplacement();
    super.onStartInputView(attribute, restarting);

    mCompletionOn = false;
    mCompletions = EMPTY_COMPLETIONS;
    configurePredictionForEditor(attribute);

    switch (attribute.inputType & EditorInfo.TYPE_MASK_CLASS) {
      case EditorInfo.TYPE_CLASS_DATETIME:
        Logger.d(
            TAG,
            "Setting INPUT_MODE_DATETIME as keyboard due to a TYPE_CLASS_DATETIME" + " input.");
        getKeyboardSwitcher()
            .setKeyboardMode(KeyboardSwitcher.INPUT_MODE_DATETIME, attribute, restarting);
        break;
      case EditorInfo.TYPE_CLASS_NUMBER:
        Logger.d(TAG, "Setting INPUT_MODE_NUMBERS as keyboard due to a TYPE_CLASS_NUMBER input.");
        getKeyboardSwitcher()
            .setKeyboardMode(KeyboardSwitcher.INPUT_MODE_NUMBERS, attribute, restarting);
        break;
      case EditorInfo.TYPE_CLASS_PHONE:
        Logger.d(TAG, "Setting INPUT_MODE_PHONE as keyboard due to a TYPE_CLASS_PHONE input.");
        getKeyboardSwitcher()
            .setKeyboardMode(KeyboardSwitcher.INPUT_MODE_PHONE, attribute, restarting);
        break;
      case EditorInfo.TYPE_CLASS_TEXT:
        Logger.d(TAG, "A TYPE_CLASS_TEXT input.");
        final int textVariation = attribute.inputType & EditorInfo.TYPE_MASK_VARIATION;
        switch (textVariation) {
          case EditorInfo.TYPE_TEXT_VARIATION_EMAIL_ADDRESS:
          case EditorInfo.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS:
            Logger.d(
                TAG,
                "Setting INPUT_MODE_EMAIL as keyboard due to a"
                    + " TYPE_TEXT_VARIATION_EMAIL_ADDRESS input.");
            getKeyboardSwitcher()
                .setKeyboardMode(KeyboardSwitcher.INPUT_MODE_EMAIL, attribute, restarting);
            break;
          case EditorInfo.TYPE_TEXT_VARIATION_URI:
            Logger.d(
                TAG,
                "Setting INPUT_MODE_URL as keyboard due to a" + " TYPE_TEXT_VARIATION_URI input.");
            getKeyboardSwitcher()
                .setKeyboardMode(KeyboardSwitcher.INPUT_MODE_URL, attribute, restarting);
            break;
          case EditorInfo.TYPE_TEXT_VARIATION_SHORT_MESSAGE:
            Logger.d(
                TAG,
                "Setting INPUT_MODE_IM as keyboard due to a"
                    + " TYPE_TEXT_VARIATION_SHORT_MESSAGE input.");
            getKeyboardSwitcher()
                .setKeyboardMode(KeyboardSwitcher.INPUT_MODE_IM, attribute, restarting);
            break;
          default:
            Logger.d(TAG, "Setting INPUT_MODE_TEXT as keyboard due to a default input.");
            getKeyboardSwitcher()
                .setKeyboardMode(KeyboardSwitcher.INPUT_MODE_TEXT, attribute, restarting);
        }
        break;
      default:
        Logger.d(TAG, "Setting INPUT_MODE_TEXT as keyboard due to a default input.");
        // No class. Probably a console window, or no GUI input connection
        getKeyboardSwitcher()
            .setKeyboardMode(KeyboardSwitcher.INPUT_MODE_TEXT, attribute, restarting);
    }

    if (isPredictionOn() && !mDictionariesSetupForSession) {
      setDictionariesForCurrentKeyboard();
    }

    if (useDefaultCancelSuggestionsAction()) {
      mCancelSuggestionsAction.setCancelIconVisible(false);
      getInputViewContainer().addStripAction(mCancelSuggestionsAction, false);
    }
    getInputViewContainer().setActionsStripVisibility(shouldShowActionsStrip());
    clearSuggestions();
    // Editors need not send a selection change when reopening a draft. The view may
    // still be attaching, so check visibility and the live cursor when the message runs.
    mKeyboardHandler.removeMessages(KeyboardUIStateHandler.MSG_RESTART_NEW_WORD_SUGGESTIONS);
    if (isPredictionOn() && !hasSuggestionWord()) {
      if (attribute.initialSelStart >= 0 && attribute.initialSelEnd >= 0
          && attribute.initialSelStart != attribute.initialSelEnd) {
        updateSelectedWord(Math.min(attribute.initialSelStart, attribute.initialSelEnd),
            Math.max(attribute.initialSelStart, attribute.initialSelEnd));
      } else if (mAllowSuggestionsRestart) {
        mKeyboardHandler.sendEmptyMessageDelayed(
            KeyboardUIStateHandler.MSG_RESTART_NEW_WORD_SUGGESTIONS, 10 * ONE_FRAME_DELAY);
      }
    }
  }

  @Override
  public void onFinishInput() {
    cancelPendingReplacement();
    super.onFinishInput();
    mCancelSuggestionsAction.setCancelIconVisible(false);
    mPredictionOn = false;
    mDictionariesSetupForSession = false;
    // Cancel any pending suggestion messages to prevent them from executing after input ends
    mKeyboardHandler.removeAllSuggestionMessages();
    mKeyboardHandler.sendEmptyMessageDelayed(
        KeyboardUIStateHandler.MSG_CLOSE_DICTIONARIES, CLOSE_DICTIONARIES_DELAY);
    mExpectingSelectionUpdateBy = NEVER_TIME_STAMP;
  }

  protected boolean shouldShowActionsStrip() {
    return isPredictionOn();
  }

  @Override
  public void onFinishInputView(boolean finishingInput) {
    cancelPendingReplacement();
    super.onFinishInputView(finishingInput);
    abortCorrectionAndResetPredictionState(true);
  }

  /*
   * this function is called EVERY TIME them selection is changed. This also
   * includes the underlined suggestions.
   */
  @Override
  public void onUpdateSelection(
      int oldSelStart,
      int oldSelEnd,
      int newSelStart,
      int newSelEnd,
      int candidatesStart,
      int candidatesEnd) {
    final int oldCandidateStart = mGlobalCandidateStartPositionDangerous;
    final int oldCandidateEnd = mGlobalCandidateEndPositionDangerous;
    super.onUpdateSelection(
        oldSelStart, oldSelEnd, newSelStart, newSelEnd, candidatesStart, candidatesEnd);
    Logger.v(
        TAG,
        "onUpdateSelection: word '%s', position %d.",
        mWord.getTypedWord(),
        mWord.cursorPosition());
    if (mPendingReplacement != null) {
      final PendingReplacement pending = mPendingReplacement;
      if (Math.min(newSelStart, newSelEnd) == pending.start
          && Math.max(newSelStart, newSelEnd) == pending.start + pending.word.length()) {
        // This is our selection, not a new request for suggestions.
        pending.run();
        return;
      }
      if (newSelStart == oldSelStart && newSelEnd == oldSelEnd) return;
      cancelPendingReplacement();
    }
    final boolean noChange =
        newSelStart == oldSelStart
            && oldSelEnd == newSelEnd
            && oldCandidateStart == candidatesStart
            && oldCandidateEnd == candidatesEnd;
    final boolean isExpectedEvent = SystemClock.uptimeMillis() < mExpectingSelectionUpdateBy;
    if (noChange) {
      Logger.v(TAG, "onUpdateSelection: no-change. Discarding.");
      return;
    }
    mExpectingSelectionUpdateBy = NEVER_TIME_STAMP;

    if (newSelStart != newSelEnd && isPredictionOn()) {
      if (newSelStart >= 0 && newSelEnd >= 0) {
        updateSelectedWord(Math.min(newSelStart, newSelEnd), Math.max(newSelStart, newSelEnd));
      } else {
        resetPredictionState(false);
      }
      return;
    }
    if (mSelectedWord != null) {
      mSelectedWord = null;
      mSelectedWordPrefix = "";
      mSelectedWordSuffix = "";
      clearSuggestions();
    }
    if (isExpectedEvent) {
      Logger.v(TAG, "onUpdateSelection: Expected event. Discarding.");
      return;
    }

    final boolean cursorMovedUnexpectedly = (oldSelStart != newSelStart || oldSelEnd != newSelEnd);
    if (cursorMovedUnexpectedly) {
      mLastSpaceTimeStamp = NEVER_TIME_STAMP;
      if (shouldRevertOnDelete()) {
        Logger.d(
            TAG,
            "onUpdateSelection: user moved cursor from a undo-commit sensitive"
                + " position. Will not be able to undo-commit.");
        mWordRevertLength = 0;
      }
    }

    if (!isPredictionOn()) {
      return; // not relevant if no prediction is needed.
    }

    final InputConnection ic = getCurrentInputConnection();
    if (ic == null) {
      return; // well, I can't do anything without this connection
    }

    Logger.d(TAG, "onUpdateSelection: ok, let's see what can be done");

    if (cursorMovedUnexpectedly) {
      // we have the following options (we are in an input which requires
      // predicting (mPredictionOn == true):
      // 1) predicting and moved inside the word
      // 2) predicting and moved outside the word
      // 2.1) to a new word
      // 2.2) to no word land
      // 3) not predicting
      // 3.1) to a new word
      // 3.2) to no word land

      // so, 1 and 2 requires that predicting is currently done, and the
      // cursor moved
      if (isCurrentlyPredicting()) {
        final var newPosition = newSelEnd - candidatesStart;
        if (candidatesStart >= 0
            && newSelStart >= candidatesStart
            && newSelStart <= candidatesEnd
            && newPosition >= 0
            && newPosition <= mWord.charCount()) {
          // 1) predicting and moved inside the word - just update the
          // cursor position and shift state
          // inside the currently typed word
          Logger.d(
              TAG,
              "onUpdateSelection: inside the currently typed word to location %d.",
              newPosition);
          mWord.setCursorPosition(newPosition);
        } else if (candidatesStart < 0
            && candidatesEnd < 0
            && newSelStart == newSelEnd
            && matchesTypedWordBeforeCursor(ic, mWord)) {
          Logger.d(
              TAG, "onUpdateSelection: editor omitted candidate bounds, keeping active word.");
        } else {
          Logger.d(
              TAG, "onUpdateSelection: cursor moving outside the currently predicting" + " word");
          abortCorrectionAndResetPredictionState(false);
          postRestartWordSuggestion();
        }
      } else {
        Logger.d(
            TAG,
            "onUpdateSelection: not predicting at this moment, maybe the cursor is now"
                + " at a new word?");
        postRestartWordSuggestion();
      }
    } else {
      Logger.v(TAG, "onUpdateSelection: cursor moved expectedly");
    }
  }

  @Override
  public View onCreateInputView() {
    final View view = super.onCreateInputView();
    mCandidateView = getInputViewContainer().getCandidateView();
    mCandidateView.setService(this);
    mCancelSuggestionsAction.setOwningCandidateView(mCandidateView);
    return view;
  }

  protected WordComposer getCurrentComposedWord() {
    return mWord;
  }

  @Override
  @CallSuper
  public void onKey(
      int primaryCode, Keyboard.Key key, int multiTapIndex, int[] nearByKeyCodes, boolean fromUI) {
    cancelPendingReplacement();
    if (mSelectedWord != null) {
      mSelectedWord = null;
      mSelectedWordPrefix = "";
      mSelectedWordSuffix = "";
      clearSuggestions();
    }
    final InputConnection connection = getCurrentInputConnection();
    // A user selection can reach the editor before onUpdateSelection reaches the IME.
    // Existing words already check the live selection in restoreExistingWordComposingRegion.
    final boolean selectedWhileTyping =
        mExistingWordStart < 0 && !mWord.isEmpty() && connection != null
            && !TextUtils.isEmpty(connection.getSelectedText(0));
    if (selectedWhileTyping || !restoreExistingWordComposingRegion(connection)) {
      // A delayed selection callback must never let an old composer overwrite another word.
      abortCorrectionAndResetPredictionState(false);
    }
    mLastKey = key;
    mLastPrimaryKey = primaryCode;
    super.onKey(primaryCode, key, multiTapIndex, nearByKeyCodes, fromUI);
    if (primaryCode != KeyCodes.DELETE) {
      mWordRevertLength = 0;
    }
    mCandidateView.dismissAddToDictionaryHint();
  }

  protected void resetLastPressedKey() {
    mLastKey = null;
  }

  @Override
  public void onRelease(int primaryCode) {
    // not allowing undo on-text in clipboard paste operations.
    if (primaryCode == KeyCodes.CLIPBOARD_PASTE) mWordRevertLength = 0;
    if (mLastPrimaryKey == primaryCode && KeyCodes.isOutputKeyCode(primaryCode)) {
      setSpaceTimeStamp(primaryCode == KeyCodes.SPACE);
    }
    if (!isCurrentlyPredicting()
        && (primaryCode == KeyCodes.DELETE
            || primaryCode == KeyCodes.DELETE_WORD
            || primaryCode == KeyCodes.FORWARD_DELETE)) {
      postRestartWordSuggestion();
    }
  }

  private void postRestartWordSuggestion() {
    mKeyboardHandler.removeMessages(KeyboardUIStateHandler.MSG_UPDATE_SUGGESTIONS);
    mKeyboardHandler.removeMessages(KeyboardUIStateHandler.MSG_RESTART_NEW_WORD_SUGGESTIONS);
    if (canRestartWordSuggestion()) {
      mKeyboardHandler.sendEmptyMessageDelayed(
          KeyboardUIStateHandler.MSG_RESTART_NEW_WORD_SUGGESTIONS, 10 * ONE_FRAME_DELAY);
    }
  }

  @Override
  @CallSuper
  public void onMultiTapStarted() {
    final InputViewBinder inputView = getInputView();
    if (inputView != null) {
      inputView.setShifted(mLastCharacterWasShifted);
    }
  }

  @Override
  protected boolean isSelectionUpdateDelayed() {
    return mExpectingSelectionUpdateBy > 0;
  }

  protected boolean shouldRevertOnDelete() {
    return mWordRevertLength > 0;
  }

  protected void handleCharacter(
      final int primaryCode,
      final Keyboard.Key key,
      final int multiTapIndex,
      int[] nearByKeyCodes) {
    final InputConnection ic = getCurrentInputConnection();
    mKeyboardHandler.removeMessages(KeyboardUIStateHandler.MSG_RESTART_NEW_WORD_SUGGESTIONS);
    if (isPredictionOn() && !mDictionariesSetupForSession) {
      setDictionariesForCurrentKeyboard();
    }
    if (isPredictionOn() && mWord.isEmpty() && isAlphabet(primaryCode) && isCursorTouchingWord()) {
      // A cursor touch/deletion can precede the delayed suggestion restart. Never start
      // composing only the new prefix while leaving the existing suffix outside its region.
      performRestartWordSuggestion(ic);
      if (mWord.isEmpty() && ic != null) {
        // Restart may be disabled or unsupported by this editor. Keep the edit literal.
        abortCorrectionAndResetPredictionState(false);
        ic.commitText(new String(Character.toChars(primaryCode)), 1);
        return;
      }
    }
    if (BuildConfig.DEBUG) {
      Logger.d(
          TAG,
          "handleCharacter: %d, isPredictionOn: %s, isCurrentlyPredicting: %s",
          primaryCode,
          isPredictionOn(),
          isCurrentlyPredicting());
    }

    if (mWord.charCount() == 0) {
      mWordRevertLength = 0;
      mWord.reset();
      mAutoCorrectOn = isPredictionOn() && mAutoComplete && mInputFieldSupportsAutoPick;
      if (isAlphabet(primaryCode) && mShiftKeyState.isActive()) {
        mWord.setFirstCharCapitalized(true);
      }
    }

    mLastCharacterWasShifted = (getInputView() != null) && getInputView().isShifted();

    if (isPredictionOn()) {
      mWord.add(primaryCode, nearByKeyCodes);
      if (ic != null) {
        final boolean startedBatchEdit = mWord.cursorPosition() != mWord.charCount();
        int newCursorPosition = -1;
        if (startedBatchEdit) {
          /* Cursor is not at the end of the word. I'll need to reposition.
          The code for tracking the current position is split among several files and difficult to debug.
          This has been proven to work in every case: */
          if (multiTapIndex > 0) {
            final int previousKeyCode = key.getMultiTapCode(multiTapIndex - 1);
            newCursorPosition =
                Character.charCount(primaryCode) - Character.charCount(previousKeyCode);
          } else {
            newCursorPosition = Character.charCount(primaryCode);
          }
          newCursorPosition += getCursorPosition();
          ic.beginBatchEdit();
        }
        try {
          markExpectingSelectionUpdate();
          ic.setComposingText(mWord.getTypedWord(), 1);
          if (newCursorPosition > 0) {
            ic.setSelection(newCursorPosition, newCursorPosition);
          }
        } finally {
          if (startedBatchEdit) {
            ic.endBatchEdit();
          }
        }
      }
      // this should be done ONLY if the key is a letter, and not a inner
      // character (like ').
      if (isSuggestionAffectingCharacter(primaryCode)) {
        postUpdateSuggestions();
      } else {
        // just replace the typed word in the candidates view
        mCandidateView.replaceTypedWord(mWord.getTypedWord());
      }
    } else {
      if (ic != null) {
        ic.beginBatchEdit();
      }
      markExpectingSelectionUpdate();
      for (char c : Character.toChars(primaryCode)) {
        sendKeyChar(c);
      }
      if (ic != null) {
        ic.endBatchEdit();
      }
    }
    mJustAutoAddedWord = false;
  }

  // Make sure to call this BEFORE actually making changes, and not after.
  // the event might arrive immediately as changes occur.
  protected void markExpectingSelectionUpdate() {
    mExpectingSelectionUpdateBy = SystemClock.uptimeMillis() + MAX_TIME_TO_EXPECT_SELECTION_UPDATE;
  }

  protected void handleSeparator(int primaryCode) {
    performUpdateSuggestions();
    // Issue 146: Right to left languages require reversed parenthesis
    if (!getCurrentAlphabetKeyboard().isLeftToRightLanguage()) {
      if (primaryCode == (int) ')') {
        primaryCode = (int) '(';
      } else if (primaryCode == (int) '(') {
        primaryCode = (int) ')';
      }
    }
    // will not show next-word suggestion in case of a new line or if the separator is a
    // sentence separator.
    final boolean wasPredicting = isCurrentlyPredicting();
    final boolean newLine = primaryCode == KeyCodes.ENTER;
    boolean isEndOfSentence = newLine || isSentenceSeparator(primaryCode);
    final boolean isSpace = primaryCode == KeyCodes.SPACE;

    // Handle separator
    InputConnection ic = getCurrentInputConnection();
    if (ic != null) {
      ic.beginBatchEdit();
    }
    final WordComposer typedWord = prepareWordComposerForNextWord();
    CharSequence wordToOutput = typedWord.getTypedWord();
    // ACTION does not invoke default picking. See
    // https://github.com/AnySoftKeyboard/AnySoftKeyboard/issues/198
    if (isAutoCorrect() && !newLine /*we do not auto-pick on ENTER.*/) {
      if (!TextUtils.equals(wordToOutput, typedWord.getPreferredWord())) {
        wordToOutput = typedWord.getPreferredWord();
      }
    }
    // this is a special case, when the user presses a separator WHILE
    // inside the predicted word.
    // in this case, I will want to just dump the separator.
    final boolean separatorInsideWord = (typedWord.cursorPosition() < typedWord.charCount());
    if (wasPredicting && !separatorInsideWord) {
      commitWordToInput(wordToOutput, typedWord.getTypedWord());
      if (TextUtils.equals(typedWord.getTypedWord(), wordToOutput)) {
        // if the word typed was auto-replaced, we should not learn it.
        // Add the word to the auto dictionary if it's not a known word
        // this is "typed" if the auto-correction is off, or "picked" if it is on or
        // momentarily off.
        checkAddToDictionaryWithAutoDictionary(wordToOutput, SuggestImpl.AdditionType.Typed);
      }
      // Picked the suggestion by a space/punctuation character: we will treat it
      // as "added an auto space".
      if (mAutoComplete) {
        mWordRevertLength = wordToOutput.length() + 1;
      }
    } else if (separatorInsideWord) {
      // when putting a separator in the middle of a word, there is no
      // need to do correction, or keep knowledge
      abortCorrectionAndResetPredictionState(false);
    }

    boolean handledOutputToInputConnection = false;

    if (ic != null) {
      if (isSpace) {
        if (mIsDoubleSpaceChangesToPeriod
            && (SystemClock.uptimeMillis() - mLastSpaceTimeStamp) < mMultiTapTimeout) {
          // current text in the input-box should be something like "word "
          // the user pressed on space again. So we want to change the text in the
          // input-box
          // into "word "->"word. "
          ic.deleteSurroundingText(1, 0);
          ic.commitText(". ", 1);
          isEndOfSentence = true;
          handledOutputToInputConnection = true;
        }
      } else if (mLastSpaceTimeStamp != NEVER_TIME_STAMP /*meaning the previous key was SPACE*/
          && (mSwapPunctuationAndSpace || newLine)
          && isSpaceSwapCharacter(primaryCode)) {
        // current text in the input-box should be something like "word "
        // the user pressed a punctuation (say ","). So we want to change the text in the
        // input-box
        // into "word "->"word, "
        ic.deleteSurroundingText(1, 0);
        ic.commitText(new String(new int[] {primaryCode}, 0, 1) + (newLine ? "" : " "), 1);
        handledOutputToInputConnection = true;
      }
    }

    if (!handledOutputToInputConnection) {
      if (ic != null) {
        // sendKeyChar's KeyEvent makes some editors re-insert the just-committed word.
        ic.commitText(new String(Character.toChars(primaryCode)), 1);
      } else {
        for (char c : Character.toChars(primaryCode)) {
          sendKeyChar(c);
        }
      }
    }

    markExpectingSelectionUpdate();

    if (ic != null) {
      ic.endBatchEdit();
    }

    if (isEndOfSentence) {
      mSuggest.resetNextWordSentence();
      clearSuggestions();
    } else {
      setSuggestions(mSuggest.getNextSuggestions(wordToOutput, typedWord.isAllUpperCase()), -1);
    }
  }

  private WordComposer prepareWordComposerForNextWord() {
    mExistingWordStart = -1;
    if (mWord.isEmpty()) return mWord;

    final WordComposer typedWord = mWord;
    mWord = mPreviousWord;
    mPreviousWord = typedWord;
    mWord.reset(); // re-using
    return typedWord;
  }

  private boolean isSpaceSwapCharacter(int primaryCode) {
    if (isSentenceSeparator(primaryCode)) {
      if (mFrenchSpacePunctuationBehavior) {
        return switch (primaryCode) {
          case '!', '?', ':', ';' -> false;
          default -> true;
        };
      } else {
        return true;
      }
    } else {
      return false;
    }
  }

  public void performRestartWordSuggestion(final InputConnection ic) {
    mKeyboardHandler.removeMessages(KeyboardUIStateHandler.MSG_RESTART_NEW_WORD_SUGGESTIONS);
    mKeyboardHandler.removeMessages(KeyboardUIStateHandler.MSG_UPDATE_SUGGESTIONS);
    // I assume ASK DOES NOT predict at this moment!

    // 2) predicting and moved outside the word - abort predicting, update
    // shift state
    // 2.1) to a new word - restart predicting on the new word
    // 2.2) to no word land - nothing else

    // this means that the new cursor position is outside the candidates
    // underline
    // this can be either because the cursor is really outside the
    // previously underlined (suggested)
    // or nothing was suggested.
    // in this case, we would like to reset the prediction and restart
    // if the user clicked inside a different word
    // restart required?
    if (ic != null && canRestartWordSuggestion()) { // 2.1
      ic.beginBatchEdit(); // don't want any events till I finish handling
      try {
        abortCorrectionAndResetPredictionState(false);
        mAutoCorrectOn = false;
        final int contextLimit = 256;
        final CharSequence leftContext = ic.getTextBeforeCursor(contextLimit, 0);
        final CharSequence rightContext = ic.getTextAfterCursor(contextLimit, 0);
        if (leftContext == null || rightContext == null) return;
        boolean containsLetter = false;
        int start = leftContext.length();
        while (start > 0) {
          int code = Character.codePointBefore(leftContext, start);
          if (!isExistingWordCharacter(code)) break;
          containsLetter |= isSuggestionAffectingCharacter(code);
          start -= Character.charCount(code);
        }
        int end = 0;
        while (end < rightContext.length()) {
          int code = Character.codePointAt(rightContext, end);
          if (!isExistingWordCharacter(code)) break;
          containsLetter |= isSuggestionAffectingCharacter(code);
          end += Character.charCount(code);
        }
        while (start < leftContext.length()) {
          int code = Character.codePointAt(leftContext, start);
          if (Character.isLetterOrDigit(code)) break;
          start += Character.charCount(code);
        }
        while (end > 0) {
          int code = Character.codePointBefore(rightContext, end);
          if (Character.isLetterOrDigit(code)) break;
          end -= Character.charCount(code);
        }
        if (!containsLetter || (start == leftContext.length() && end == 0)) return;
        if (end == 0 && start < leftContext.length()
            && !Character.isLetterOrDigit(Character.codePointBefore(leftContext, leftContext.length()))) {
          return;
        }
        if (start == leftContext.length() && end > 0
            && !Character.isLetterOrDigit(Character.codePointAt(rightContext, 0))) {
          return;
        }
        // Do not compose a truncated fragment of a very long token.
        if ((start == 0 && leftContext.length() >= contextLimit)
            || (end == rightContext.length() && end >= contextLimit)) return;
        final int leftLength = leftContext.length() - start;
        final String word = leftContext.subSequence(start, leftContext.length()).toString()
            + rightContext.subSequence(0, end);

        final ExtractedText editor = editorSnapshot(ic);
        if (editor == null || editor.selectionStart != editor.selectionEnd
            || editor.selectionStart < 0) return;
        final int globalCursorPosition = editor.startOffset + editor.selectionStart;
        if (globalCursorPosition < leftLength || !ic.setComposingRegion(
            globalCursorPosition - leftLength, globalCursorPosition + end)) return;

        composeExistingWord(mWord, word);
        mWord.setCursorPosition(leftLength);
        mExistingWordStart = globalCursorPosition - leftLength;
      } finally {
        ic.endBatchEdit();
      }
      performUpdateSuggestions();
    } else {
      Logger.d(TAG, "performRestartWordSuggestion canRestartWordSuggestion == false");
    }
  }

  private void updateSelectedWord(int start, int end) {
    // Some editors omit the candidate range even while our last word is composing.
    final boolean composing = !mWord.isEmpty()
        || (mGlobalCandidateStartPositionDangerous >= 0
            && mGlobalCandidateEndPositionDangerous > mGlobalCandidateStartPositionDangerous);
    resetPredictionState(false);
    final InputConnection connection = getCurrentInputConnection();
    if (connection == null) return;
    // Resetting our composer alone leaves the old span active in Android editors.
    if (composing) connection.finishComposingText();
    if (end - start > 256) return;
    // A delayed callback may describe a selection that has already been cleared or moved.
    final ExtractedText snapshot = editorSnapshot(connection);
    CharSequence selected;
    if (snapshot == null) {
      selected = connection.getSelectedText(0);
    } else {
      final int snapStart = snapshot.startOffset + Math.min(snapshot.selectionStart, snapshot.selectionEnd);
      final int snapEnd = snapshot.startOffset + Math.max(snapshot.selectionStart, snapshot.selectionEnd);
      if (snapStart != start || snapEnd != end) return;
      selected = extractedSelection(snapshot, start, end);
      if (selected == null) selected = connection.getSelectedText(0);
    }
    if (selected == null || selected.length() != end - start) return;
    final String raw = selected.toString();
    int coreStart = 0;
    while (coreStart < raw.length()) {
      final int code = raw.codePointAt(coreStart);
      if (Character.isLetterOrDigit(code)) break;
      coreStart += Character.charCount(code);
    }
    int coreEnd = raw.length();
    while (coreEnd > coreStart) {
      final int code = raw.codePointBefore(coreEnd);
      if (Character.isLetterOrDigit(code)) break;
      coreEnd -= Character.charCount(code);
    }
    if (coreStart >= coreEnd) return;
    final String word = raw.substring(coreStart, coreEnd);
    boolean hasLetter = false;
    for (int index = 0; index < word.length(); ) {
      final int code = word.codePointAt(index);
      if (!isExistingWordCharacter(code)) return;
      hasLetter |= Character.isLetter(code);
      index += Character.charCount(code);
    }
    if (!hasLetter) return;
    mSelectedWord = new WordComposer();
    composeExistingWord(mSelectedWord, word);
    mSelectedWordStart = start;
    mSelectedWordPrefix = raw.substring(0, coreStart);
    mSelectedWordSuffix = raw.substring(coreEnd);
    performUpdateSuggestions();
  }

  private static void composeExistingWord(WordComposer composer, String word) {
    final int[] nearbyKeys = new int[1];
    composer.setFirstCharCapitalized(Character.isUpperCase(word.codePointAt(0)));
    for (int index = 0; index < word.length(); ) {
      final int code = word.codePointAt(index);
      nearbyKeys[0] = code;
      composer.add(code, nearbyKeys);
      index += Character.charCount(code);
    }
  }

  @Override
  public void onText(Keyboard.Key key, CharSequence text) {
    cancelPendingReplacement();
    Logger.d(TAG, "onText: '%s'", text);
    InputConnection ic = getCurrentInputConnection();
    if (ic == null) {
      return;
    }
    ic.beginBatchEdit();

    // simulating multiple keys
    final WordComposer initialWordComposer = new WordComposer();
    mWord.cloneInto(initialWordComposer);
    abortCorrectionAndResetPredictionState(false);
    ic.commitText(text, 1);

    // this will be the revert
    mWordRevertLength = initialWordComposer.charCount() + text.length();
    mPreviousWord = initialWordComposer;
    markExpectingSelectionUpdate();
    ic.endBatchEdit();
  }

  @Override
  public void onTyping(Keyboard.Key key, CharSequence text) {
    cancelPendingReplacement();
    Logger.d(TAG, "onTyping: '%s'", text);
    InputConnection ic = getCurrentInputConnection();
    if (ic == null) {
      return;
    }
    ic.beginBatchEdit();

    // simulating multiple keys
    final WordComposer initialWordComposer = new WordComposer();
    mWord.cloneInto(initialWordComposer);
    final boolean originalAutoCorrect = mAutoCorrectOn;
    mAutoCorrectOn = false;
    for (int pointCodeIndex = 0; pointCodeIndex < text.length(); ) {
      int pointCode = Character.codePointAt(text, pointCodeIndex);
      pointCodeIndex += Character.charCount(pointCode);
      // this will ensure that double-spaces will not count.
      mLastSpaceTimeStamp = NEVER_TIME_STAMP;
      // simulating key press
      onKey(pointCode, key, 0, new int[] {pointCode}, true);
    }
    mAutoCorrectOn = originalAutoCorrect;

    ic.endBatchEdit();
  }

  protected void setDictionariesForCurrentKeyboard() {
    mSuggest.resetNextWordSentence();

    if (mPredictionOn) {
      // It null at the creation of the application.
      final AnyKeyboard currentAlphabetKeyboard = getCurrentAlphabetKeyboard();
      if (currentAlphabetKeyboard != null && isInAlphabetKeyboardMode()) {
        fillSeparatorsSparseArray(
            mSentenceSeparators, currentAlphabetKeyboard.getSentenceSeparators());
        // ensure NEW-LINE is there
        mSentenceSeparators.put(KeyCodes.ENTER, true);

        List<DictionaryAddOnAndBuilder> buildersForKeyboard =
            AnyApplication.getExternalDictionaryFactory(this)
                .getBuildersForKeyboard(currentAlphabetKeyboard);
        boolean ltActive = "lt".equals(currentAlphabetKeyboard.getDefaultDictionaryLocale());
        if (!ltActive) {
          for (DictionaryAddOnAndBuilder builder : buildersForKeyboard) {
            if ("lt".equals(builder.getLanguage())) {
              ltActive = true;
              break;
            }
          }
        }
        mLithuanianDictionaryActive = ltActive;
        mSuggest.setLithuanianDiacriticsEnabled(
            mLtDiacriticsRestoreEnabled && mLithuanianDictionaryActive);

        mSuggest.setupSuggestionsForKeyboard(
            buildersForKeyboard, getDictionaryLoadedListener(currentAlphabetKeyboard));
        mDictionariesSetupForSession = true;
      }
    }
  }

  @NonNull
  protected DictionaryBackgroundLoader.Listener getDictionaryLoadedListener(
      @NonNull AnyKeyboard currentAlphabetKeyboard) {
    return new DictionaryBackgroundLoader.Listener() {
      @Override
      public void onDictionaryLoadingStarted(Dictionary dictionary) {}

      @Override
      public void onDictionaryLoadingDone(Dictionary dictionary) {
        mKeyboardHandler.post(
            () -> {
              if (isPredictionOn() && hasSuggestionWord()) {
                performUpdateSuggestions();
              }
            });
      }

      @Override
      public void onDictionaryLoadingFailed(Dictionary dictionary, Throwable exception) {}
    };
  }

  @Override
  protected void onOrientationChanged(int oldOrientation, int newOrientation) {
    super.onOrientationChanged(oldOrientation, newOrientation);
    abortCorrectionAndResetPredictionState(false);

    String sentenceSeparatorsForCurrentKeyboard =
        getKeyboardSwitcher().getCurrentKeyboardSentenceSeparators();
    if (sentenceSeparatorsForCurrentKeyboard == null) {
      mSentenceSeparators.clear();
    } else {
      fillSeparatorsSparseArray(
          mSentenceSeparators, sentenceSeparatorsForCurrentKeyboard.toCharArray());
    }
  }

  @CallSuper
  protected void abortCorrectionAndResetPredictionState(boolean disabledUntilNextInputStart) {
    final InputConnection ic = getCurrentInputConnection();
    // Finishing or setting a composing region does not move the selection.
    // Waiting for a callback here can swallow the next real cursor move.
    if (ic != null) ic.finishComposingText();
    resetPredictionState(disabledUntilNextInputStart);
  }

  private void resetPredictionState(boolean disabledUntilNextInputStart) {
    cancelPendingReplacement();
    mExistingWordStart = -1;
    mSelectedWord = null;
    mSelectedWordPrefix = "";
    mSelectedWordSuffix = "";
    mSuggest.resetNextWordSentence();

    mLastSpaceTimeStamp = NEVER_TIME_STAMP;
    mJustAutoAddedWord = false;
    mKeyboardHandler.removeAllSuggestionMessages();

    clearSuggestions();

    mWord.reset();
    mWordRevertLength = 0;
    mJustAutoAddedWord = false;
    if (disabledUntilNextInputStart) {
      Logger.d(TAG, "abortCorrection will abort correct forever");
      final KeyboardViewContainerView inputViewContainer = getInputViewContainer();
      if (inputViewContainer != null && useDefaultCancelSuggestionsAction()) {
        inputViewContainer.removeStripAction(mCancelSuggestionsAction);
      }
      mPredictionOn = false;
    }
  }

  protected boolean canRestartWordSuggestion() {
    final InputViewBinder inputView = getInputView();
    if (!isPredictionOn()
        || !mAllowSuggestionsRestart
        || inputView == null
        || !inputView.isShown()) {
      // Conditions checked:
      // - isPredictionOn(): Global prediction must be enabled for the current input field
      // - mAllowSuggestionsRestart: User setting to enable/disable suggestion restart
      // - inputView visibility: Input view must be shown
      //
      // Note: We don't check isCurrentlyPredicting() here because this method is called
      // AFTER abortCorrectionAndResetPredictionState() in onUpdateSelection(). Any previous
      // prediction has already been aborted before we reach this point.
      Logger.d(
          TAG,
          "performRestartWordSuggestion: no need to restart: isPredictionOn=%s,"
              + " mAllowSuggestionsRestart=%s, mAutoComplete=%s",
          isPredictionOn(),
          mAllowSuggestionsRestart,
          mAutoComplete);
      return false;
    } else if (!isCursorTouchingWord()) {
      Logger.d(TAG, "User moved cursor to no-man land. Bye bye.");
      return false;
    }

    return true;
  }

  protected void clearSuggestions() {
    mKeyboardHandler.removeAllSuggestionMessages();
    setSuggestions(Collections.emptyList(), -1);
  }

  protected void setSuggestions(
      @NonNull List<? extends CharSequence> suggestions, int highlightedSuggestionIndex) {
    if (!mShowSuggestions || !isPredictionOn()) {
      suggestions = Collections.emptyList();
      highlightedSuggestionIndex = -1;
    }
    if (useDefaultCancelSuggestionsAction()) {
      mCancelSuggestionsAction.setCancelIconVisible(!suggestions.isEmpty());
    }
    if (mCandidateView != null) {
      mCandidateView.setSuggestions(suggestions, highlightedSuggestionIndex);
    }
  }

  protected boolean useDefaultCancelSuggestionsAction() {
    return true;
  }

  @NonNull
  protected Suggest getSuggest() {
    return mSuggest;
  }

  @Override
  @NonNull
  protected List<Drawable> generateWatermark() {
    final List<Drawable> watermark = super.generateWatermark();
    if (mSuggest.isIncognitoMode()) {
      watermark.add(ContextCompat.getDrawable(this, R.drawable.ic_watermark_incognito));
    }
    return watermark;
  }

  @NonNull
  protected Suggest createSuggest() {
    return new SuggestImpl(this);
  }

  protected abstract boolean isAlphabet(int code);

  public void addWordToDictionary(String word) {
    mInputSessionDisposables.add(
        Observable.just(word)
            .subscribeOn(RxSchedulers.background())
            .map(mSuggest::addWordToUserDictionary)
            .filter(added -> added)
            .observeOn(RxSchedulers.mainThread())
            .subscribe(
                added -> {
                  if (mCandidateView != null) {
                    mCandidateView.notifyAboutWordAdded(word);
                  }
                },
                e -> Logger.w(TAG, e, "Failed to add word '%s' to user-dictionary!", word)));
  }

  /** posts an update suggestions request to the messages queue. Removes any previous request. */
  protected void postUpdateSuggestions() {
    mKeyboardHandler.removeMessages(KeyboardUIStateHandler.MSG_UPDATE_SUGGESTIONS);
    mKeyboardHandler.sendMessageDelayed(
        mKeyboardHandler.obtainMessage(KeyboardUIStateHandler.MSG_UPDATE_SUGGESTIONS),
        GET_SUGGESTIONS_DELAY);
  }

  protected boolean isPredictionOn() {
    return mPredictionOn;
  }

  protected boolean isCurrentlyPredicting() {
    return isPredictionOn() && !mWord.isEmpty();
  }

  protected boolean hasSuggestionWord() {
    return mSelectedWord != null || !mWord.isEmpty();
  }

  protected boolean isAutoCorrect() {
    return mAutoCorrectOn && mAutoComplete && mInputFieldSupportsAutoPick && mPredictionOn;
  }

  public void performUpdateSuggestions() {
    mKeyboardHandler.removeMessages(KeyboardUIStateHandler.MSG_UPDATE_SUGGESTIONS);

    if (!isPredictionOn() || !mShowSuggestions) {
      clearSuggestions();
      return;
    }
    if (!mDictionariesSetupForSession) {
      setDictionariesForCurrentKeyboard();
    }

    final WordComposer suggestionWord = mSelectedWord != null ? mSelectedWord : mWord;
    final List<CharSequence> suggestionsList = mSuggest.getSuggestions(suggestionWord);
    int highlightedSuggestionIndex =
        mSelectedWord == null && isAutoCorrect() ? mSuggest.getLastValidSuggestionIndex() : -1;

    // Don't auto-correct words with multiple capital letter
    if (highlightedSuggestionIndex == 1 && mWord.isMostlyCaps()) highlightedSuggestionIndex = -1;

    setSuggestions(suggestionsList, highlightedSuggestionIndex);
    if (highlightedSuggestionIndex >= 0) {
      mWord.setPreferredWord(suggestionsList.get(highlightedSuggestionIndex));
    } else {
      mWord.setPreferredWord(null);
    }
  }

  public void pickSuggestionManually(int index, CharSequence suggestion) {
    pickSuggestionManually(index, suggestion, mAutoSpace);
  }

  @CallSuper
  public void pickSuggestionManually(
      int index, CharSequence suggestion, boolean withAutoSpaceEnabled) {
    if (mPendingReplacement != null) {
      // A second tap must never fall through to a plain insertion with an empty composer.
      mPendingReplacement.suggestion = suggestion.toString();
      mPendingReplacement.run();
      return;
    }
    mWordRevertLength = 0; // no reverts
    final InputConnection ic = getCurrentInputConnection();
    if (ic != null) {
      ic.beginBatchEdit();
    }

    try {
      final boolean isEditorCompletion = mCompletionOn && index >= 0 && index < mCompletions.length;
      if (!isEditorCompletion && mSelectedWord != null) {
        final String prefix = mSelectedWordPrefix;
        final String suffix = mSelectedWordSuffix;
        final String fullSelected = prefix + mSelectedWord.getTypedWord() + suffix;
        final int start = mSelectedWordStart;
        final int end = start + fullSelected.length();
        if (ic != null && matchesCurrentSelection(ic, start, end, fullSelected)) {
          ic.finishComposingText();
          if (matchesCurrentSelection(ic, start, end, fullSelected)) {
            markExpectingSelectionUpdate();
            ic.commitText(prefix + suggestion + suffix, 1);
          }
        }
        resetPredictionState(false);
        return;
      }
      final boolean replacingExistingWord =
          !isEditorCompletion && mExistingWordStart >= 0 && !mWord.isEmpty();
      if (replacingExistingWord) {
        final int start = findExistingWordStart(ic, true);
        if (start < 0 || ic == null) {
          abortCorrectionAndResetPredictionState(false);
          return;
        }
        final String word = mWord.getTypedWord().toString();
        ic.finishComposingText();
        if (!ic.setSelection(start, start + word.length())) {
          resetPredictionState(false);
          return;
        }
        if (!TextUtils.equals(extractedSelection(ic, start, start + word.length()), word)) {
          // Some editors publish the selection only after endBatchEdit.
          resetPredictionState(false);
          mPendingReplacement = new PendingReplacement(ic, start, word, suggestion.toString());
          // The finally block checks again after endBatchEdit has flushed the selection.
          return;
        }
      }
      final WordComposer typedWord = prepareWordComposerForNextWord();

      if (isEditorCompletion) {
        CompletionInfo ci = mCompletions[index];
        if (ic != null) {
          ic.commitCompletion(ci);
        }

        if (mCandidateView != null) {
          mCandidateView.clear();
        }
        return;
      }
      commitWordToInput(
          suggestion,
          suggestion /*user physically picked a word from the suggestions strip. this is not a fix*/);

      // Follow it with a space
      if (!replacingExistingWord
          && withAutoSpaceEnabled
          && (index == 0 || !typedWord.isAtTagsSearchState())) {
        if (ic != null) {
          ic.commitText(" ", 1);
        } else {
          sendKeyChar((char) KeyCodes.SPACE);
        }
        setSpaceTimeStamp(true);
      }
      // Add the word to the auto dictionary if it's not a known word
      mJustAutoAddedWord = false;

      if (!typedWord.isAtTagsSearchState()) {
        if (index == 0) {
          checkAddToDictionaryWithAutoDictionary(
              typedWord.getTypedWord(), SuggestImpl.AdditionType.Picked);
        }

        final boolean showingAddToDictionaryHint =
            !mJustAutoAddedWord
                && index == 0
                && mShowSuggestions
                && !mSuggest.isValidWord(suggestion) // this is for the case that the word was
                // auto-added upon picking
                && !mSuggest.isValidWord(
                    suggestion.toString().toLowerCase(getCurrentAlphabetKeyboard().getLocale()));

        if (showingAddToDictionaryHint) {
          if (mCandidateView != null) mCandidateView.showAddToDictionaryHint(suggestion);
        } else {
          setSuggestions(mSuggest.getNextSuggestions(suggestion, mWord.isAllUpperCase()), -1);
        }
      }
    } finally {
      if (ic != null) {
        ic.endBatchEdit();
        if (mPendingReplacement != null) mPendingReplacement.run();
      }
    }
  }

  /**
   * Commits the chosen word to the text field and saves it for later retrieval.
   *
   * @param wordToCommit the suggestion picked by the user to be committed to the text field
   * @param typedWord the word the user typed.
   */
  @CallSuper
  protected void commitWordToInput(
      @NonNull CharSequence wordToCommit, @NonNull CharSequence typedWord) {
    InputConnection ic = getCurrentInputConnection();
    if (ic != null) {
      final boolean delayedUpdates = isSelectionUpdateDelayed();
      markExpectingSelectionUpdate();
      // we DO NOT want to use commitCorrection if we do not know
      // the exact position in the text-box.
      if (TextUtils.equals(wordToCommit, typedWord) || delayedUpdates) {
        ic.commitText(wordToCommit, 1);
      } else {
        AnyApplication.getDeviceSpecific()
            .commitCorrectionToInputConnection(
                ic, getCursorPosition() - typedWord.length(), typedWord, wordToCommit);
      }
    }

    clearSuggestions();
  }

  private boolean restoreExistingWordComposingRegion(@Nullable InputConnection connection) {
    if (mExistingWordStart < 0 || mWord.isEmpty()) return true;
    final int start = findExistingWordStart(connection, false);
    // Matching text alone does not prove the editor still has the composing span.
    return start >= 0 && connection.setComposingRegion(start, start + mWord.charCount());
  }

  private void cancelPendingReplacement() {
    if (mPendingReplacement != null) {
      mKeyboardHandler.removeCallbacks(mPendingReplacement);
      mPendingReplacement = null;
    }
  }

  private final class PendingReplacement implements Runnable {
    final InputConnection connection;
    final int start;
    final String word;
    String suggestion;
    final long deadline = SystemClock.uptimeMillis() + 500;

    PendingReplacement(InputConnection connection, int start, String word, String suggestion) {
      this.connection = connection;
      this.start = start;
      this.word = word;
      this.suggestion = suggestion;
    }

    @Override
    public void run() {
      if (mPendingReplacement != this) return;
      mKeyboardHandler.removeCallbacks(this);
      if (connection != getCurrentInputConnection() || !isPredictionOn()
          || !mShowSuggestions || SystemClock.uptimeMillis() >= deadline) {
        if (connection == getCurrentInputConnection() && SystemClock.uptimeMillis() >= deadline) {
          final ExtractedText editor = editorSnapshot(connection);
          if (editor != null && TextUtils.equals(
              extractedSelection(editor, start, start + word.length()), word)) {
            markExpectingSelectionUpdate();
            connection.setSelection(start + word.length(), start + word.length());
          }
        }
        cancelPendingReplacement();
        return;
      }
      final ExtractedText editor = editorSnapshot(connection);
      if (TextUtils.equals(extractedSelection(editor, start, start + word.length()), word)) {
        // Detach before committing. Some editors synchronously dispatch selection callbacks.
        cancelPendingReplacement();
        markExpectingSelectionUpdate();
        connection.commitText(suggestion, 1);
        setSuggestions(mSuggest.getNextSuggestions(suggestion, false), -1);
      } else if (editor != null && editor.selectionStart >= 0
          && (editor.selectionStart != editor.selectionEnd
              || editor.startOffset + editor.selectionStart < start
              || editor.startOffset + editor.selectionStart > start + word.length())) {
        cancelPendingReplacement();
      } else {
        mKeyboardHandler.postDelayed(this, 3 * ONE_FRAME_DELAY);
      }
    }
  }

  private static boolean matchesCurrentSelection(
      @NonNull InputConnection connection, int start, int end, @NonNull CharSequence expected) {
    final ExtractedText snapshot = editorSnapshot(connection);
    if (snapshot == null) {
      return TextUtils.equals(expected, connection.getSelectedText(0));
    }
    final CharSequence extracted = extractedSelection(snapshot, start, end);
    if (extracted != null) {
      return TextUtils.equals(expected, extracted);
    }
    final int snapStart = snapshot.startOffset + Math.min(snapshot.selectionStart, snapshot.selectionEnd);
    final int snapEnd = snapshot.startOffset + Math.max(snapshot.selectionStart, snapshot.selectionEnd);
    return snapStart == start && snapEnd == end
        && TextUtils.equals(expected, connection.getSelectedText(0));
  }

  @Nullable
  private static ExtractedText editorSnapshot(@Nullable InputConnection connection) {
    if (connection == null) return null;
    final ExtractedText state = connection.getExtractedText(new ExtractedTextRequest(), 0);
    if (state != null && state.startOffset >= 0 && state.selectionStart >= 0
        && state.selectionEnd >= 0) {
      return state;
    }
    if (android.os.Build.VERSION.SDK_INT < 31) return null;
    final android.view.inputmethod.SurroundingText context = connection.getSurroundingText(0, 0, 0);
    if (context == null || context.getOffset() < 0 || context.getSelectionStart() < 0
        || context.getSelectionEnd() < 0) {
      return null;
    }
    final ExtractedText snapshot = new ExtractedText();
    snapshot.startOffset = context.getOffset();
    snapshot.selectionStart = context.getSelectionStart();
    snapshot.selectionEnd = context.getSelectionEnd();
    snapshot.text = context.getText();
    return snapshot;
  }

  @Nullable
  private static CharSequence extractedSelection(InputConnection connection, int start, int end) {
    return extractedSelection(editorSnapshot(connection), start, end);
  }

  @Nullable
  private static CharSequence extractedSelection(@Nullable ExtractedText editor, int start, int end) {
    if (editor == null || editor.text == null || editor.startOffset < 0) return null;
    final int from = Math.min(editor.selectionStart, editor.selectionEnd);
    final int to = Math.max(editor.selectionStart, editor.selectionEnd);
    if (from < 0 || to > editor.text.length()
        || editor.startOffset + from != start || editor.startOffset + to != end) return null;
    return editor.text.subSequence(from, to);
  }

  private int findExistingWordStart(@Nullable InputConnection connection, boolean useLiveCursor) {
    if (connection == null) return -1;
    final CharSequence selected = connection.getSelectedText(0);
    if (!TextUtils.isEmpty(selected)) return -1;
    final String word = mWord.getTypedWord().toString();
    final ExtractedText editor = editorSnapshot(connection);
    if (editor == null || editor.selectionStart < 0 || editor.selectionStart != editor.selectionEnd) {
      return -1;
    }
    final int liveCursor = editor.startOffset + editor.selectionStart - mExistingWordStart;
    final int cursor = useLiveCursor ? liveCursor : mWord.cursorPosition();
    if (cursor != liveCursor) return -1;
    if (cursor < 0 || cursor > word.length()) return -1;
    final String prefix = word.substring(0, cursor);
    final String suffix = word.substring(cursor);
    final CharSequence left = prefix.isEmpty() ? "" : connection.getTextBeforeCursor(prefix.length(), 0);
    final CharSequence right = suffix.isEmpty() ? "" : connection.getTextAfterCursor(suffix.length(), 0);
    if (left == null || right == null || !left.toString().endsWith(prefix)
        || !right.toString().startsWith(suffix)) return -1;
    return mExistingWordStart;
  }

  protected boolean isInnerWordCharacter(int code) {
    return isAlphabet(code);
  }

  private boolean isExistingWordCharacter(int code) {
    return isInnerWordCharacter(code) || Character.isDigit(code);
  }

  private static boolean matchesTypedWordBeforeCursor(
      @NonNull InputConnection ic, @NonNull WordComposer word) {
    final CharSequence typed = word.getTypedWord();
    if (TextUtils.isEmpty(typed) || word.cursorPosition() != word.charCount()) return false;
    final CharSequence before = ic.getTextBeforeCursor(typed.length(), 0);
    return before != null && before.toString().endsWith(typed.toString());
  }

  private boolean isCursorTouchingWord() {
    InputConnection ic = getCurrentInputConnection();
    if (ic == null) {
      return false;
    }

    CharSequence toLeft = ic.getTextBeforeCursor(1, 0);
    // It is not exactly clear to me why, but sometimes, although I request
    // 1 character, I get the entire text
    if (!TextUtils.isEmpty(toLeft)
        && isExistingWordCharacter(Character.codePointBefore(toLeft, toLeft.length()))) {
      return true;
    }

    CharSequence toRight = ic.getTextAfterCursor(1, 0);
    if (!TextUtils.isEmpty(toRight) && isExistingWordCharacter(Character.codePointAt(toRight, 0))) {
      return true;
    }

    return false;
  }

  protected void setSpaceTimeStamp(boolean isSpace) {
    if (isSpace) {
      mLastSpaceTimeStamp = SystemClock.uptimeMillis();
    } else {
      mLastSpaceTimeStamp = NEVER_TIME_STAMP;
    }
  }

  @Override
  public void onAlphabetKeyboardSet(@NonNull AnyKeyboard keyboard) {
    super.onAlphabetKeyboardSet(keyboard);

    final Locale locale = keyboard.getLocale();
    mFrenchSpacePunctuationBehavior =
        mSwapPunctuationAndSpace && locale.toString().toLowerCase(Locale.US).startsWith("fr");
  }

  public void revertLastWord() {
    if (mWordRevertLength == 0) {
      sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL);
    } else {
      final int length = mWordRevertLength;
      mAutoCorrectOn = false;
      // note: typedWord may be empty
      final InputConnection ic = getCurrentInputConnection();
      final int globalCursorPosition = getCursorPosition();
      ic.setComposingRegion(globalCursorPosition - length, globalCursorPosition);
      WordComposer temp = mWord;
      mWord = mPreviousWord;
      mPreviousWord = temp;
      mWordRevertLength = 0;
      final CharSequence typedWord = mWord.getTypedWord();
      ic.setComposingText(typedWord /* mComposing */, 1);
      performUpdateSuggestions();
      if (mJustAutoAddedWord) {
        removeFromUserDictionary(typedWord.toString());
      }
    }
  }

  protected boolean isSentenceSeparator(int code) {
    return mSentenceSeparators.get(code, false);
  }

  protected boolean isWordSeparator(int code) {
    return !isAlphabet(code);
  }

  public boolean preferCapitalization() {
    return mWord.isFirstCharCapitalized();
  }

  public void closeDictionaries() {
    mDictionariesSetupForSession = false;
    mSuggest.closeDictionaries();
  }

  @Override
  public void onDisplayCompletions(CompletionInfo[] completions) {
    if (BuildConfig.DEBUG) {
      Logger.d(TAG, "Received completions:");
      for (int i = 0; i < (completions != null ? completions.length : 0); i++) {
        Logger.d(TAG, "  #" + i + ": " + completions[i]);
      }
    }

    // completions should be shown if dictionary requires, or if we are in
    // full-screen and have outside completions
    if (mCompletionOn || (isFullscreenMode() && (completions != null))) {
      mCompletions = copyCompletionsFromAndroid(completions);
      mCompletionOn = true;
      if (mCompletions.length == 0) {
        clearSuggestions();
      } else {
        List<CharSequence> stringList = new ArrayList<>();
        for (CompletionInfo ci : mCompletions) {
          if (ci != null) stringList.add(ci.getText());
        }
        // CharSequence typedWord = mWord.getTypedWord();
        setSuggestions(stringList, -1);
        mWord.setPreferredWord(null);
      }
    }
  }

  private void checkAddToDictionaryWithAutoDictionary(
      CharSequence newWord, Suggest.AdditionType type) {
    mJustAutoAddedWord = false;

    // unfortunately, has to do it on the main-thread (because we checking mJustAutoAddedWord)
    if (mSuggest.tryToLearnNewWord(newWord, type)) {
      addWordToDictionary(newWord.toString());
      mJustAutoAddedWord = true;
    }
  }

  @CallSuper
  protected boolean isSuggestionAffectingCharacter(int code) {
    return Character.isLetter(code);
  }

  public void removeFromUserDictionary(String wordToRemove) {
    mInputSessionDisposables.add(
        Observable.just(wordToRemove)
            .subscribeOn(RxSchedulers.background())
            .map(
                word -> {
                  mSuggest.removeWordFromUserDictionary(word);
                  return word;
                })
            .observeOn(RxSchedulers.mainThread())
            .subscribe(
                word -> {
                  if (mCandidateView != null) {
                    mCandidateView.notifyAboutRemovedWord(word);
                  }
                },
                e ->
                    Logger.w(
                        TAG, e, "Failed to remove word '%s' from user-dictionary!", wordToRemove)));
    mJustAutoAddedWord = false;
    abortCorrectionAndResetPredictionState(false);
  }

  @VisibleForTesting
  static class CancelSuggestionsAction implements KeyboardViewContainerView.StripActionProvider {
    @NonNull private final Runnable mCancelPrediction;
    private Animator mCancelToGoneAnimation;
    private Animator mCancelToVisibleAnimation;
    private Animator mCloseTextToVisibleToGoneAnimation;
    private View mRootView;
    private View mCloseText;
    @Nullable private CandidateView mCandidateView;

    CancelSuggestionsAction(@NonNull Runnable cancelPrediction) {
      mCancelPrediction = cancelPrediction;
    }

    @Override
    public @NonNull View inflateActionView(@NonNull ViewGroup parent) {
      final Context context = parent.getContext();
      mCancelToGoneAnimation =
          AnimatorInflater.loadAnimator(context, R.animator.suggestions_cancel_to_gone);
      mCancelToGoneAnimation.addListener(
          new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
              super.onAnimationEnd(animation);
              mRootView.setVisibility(View.GONE);
            }
          });
      mCancelToVisibleAnimation =
          AnimatorInflater.loadAnimator(context, R.animator.suggestions_cancel_to_visible);
      mCloseTextToVisibleToGoneAnimation =
          AnimatorInflater.loadAnimator(
              context, R.animator.suggestions_cancel_text_to_visible_to_gone);
      mCloseTextToVisibleToGoneAnimation.addListener(
          new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
              super.onAnimationEnd(animation);
              mCloseText.setVisibility(View.GONE);
            }
          });
      mRootView =
          LayoutInflater.from(context).inflate(R.layout.cancel_suggestions_action, parent, false);

      mCloseText = mRootView.findViewById(R.id.close_suggestions_strip_text);
      ImageView closeIcon = mRootView.findViewById(R.id.close_suggestions_strip_icon);
      if (mCandidateView != null) {
        closeIcon.setImageDrawable(mCandidateView.getCloseIcon());
      }
      mRootView.setOnClickListener(
          view -> {
            if (mCloseText.getVisibility() == View.VISIBLE) {
              // already shown, so just cancel suggestions.
              mCancelPrediction.run();
            } else {
              mCloseText.setVisibility(View.VISIBLE);
              mCloseText.setPivotX(mCloseText.getWidth());
              mCloseText.setPivotY(mCloseText.getHeight() / 2f);
              mCloseTextToVisibleToGoneAnimation.setTarget(mCloseText);
              mCloseTextToVisibleToGoneAnimation.start();
            }
          });

      return mRootView;
    }

    @Override
    public void onRemoved() {
      mCloseTextToVisibleToGoneAnimation.cancel();
      mCancelToGoneAnimation.cancel();
      mCancelToVisibleAnimation.cancel();
    }

    void setOwningCandidateView(@NonNull CandidateView view) {
      mCandidateView = view;
    }

    void setCancelIconVisible(boolean visible) {
      if (mRootView != null) {
        final int visibility = visible ? View.VISIBLE : View.GONE;
        if (mRootView.getVisibility() != visibility) {
          mRootView.setVisibility(View.VISIBLE); // just to make sure
          Animator anim = visible ? mCancelToVisibleAnimation : mCancelToGoneAnimation;
          anim.setTarget(mRootView);
          anim.start();
        }
      }
    }
  }
}
