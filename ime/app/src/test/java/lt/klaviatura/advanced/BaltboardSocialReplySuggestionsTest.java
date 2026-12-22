package lt.klaviatura.advanced;

import static com.anysoftkeyboard.TestableAnySoftKeyboard.createEditorInfo;

import android.text.InputType;
import android.view.inputmethod.EditorInfo;
import com.anysoftkeyboard.AnySoftKeyboardBaseTest;
import com.anysoftkeyboard.api.KeyCodes;
import com.anysoftkeyboard.rx.TestRxSchedulers;
import com.menny.android.anysoftkeyboard.SoftKeyboard;
import java.util.List;
import org.junit.Assert;
import org.junit.Test;
import org.robolectric.util.ReflectionHelpers;

public class BaltboardSocialReplySuggestionsTest extends AnySoftKeyboardBaseTest {

  @Test
  public void restartingSameInputTypeAfterClosedDictionariesReloadsDictionaries() {
    final EditorInfo editorInfo = createEditorInfoTextWithSuggestionsForSetUp();
    simulateFinishInputFlow();
    TestRxSchedulers.foregroundAdvanceBy(500);
    simulateOnStartInputFlow(true, editorInfo);
    TestRxSchedulers.drainAllTasks();

    mAnySoftKeyboardUnderTest.simulateTextTyping("hel");
    TestRxSchedulers.drainAllTasks();

    final List suggestions = verifyAndCaptureSuggestion(false);
    Assert.assertTrue(
        "Expected dictionary suggestions after restarting with same inputType, got: " + suggestions,
        suggestions.size() > 1 && containsText(suggestions, "hello"));
  }

  @Test
  public void onStartInputWithoutOnStartInputViewEnablesPrediction() {
    mAnySoftKeyboardUnderTest.onFinishInput();
    Assert.assertFalse(mAnySoftKeyboardUnderTest.isPredictionOn());

    mAnySoftKeyboardUnderTest.onStartInput(createEditorInfoTextWithSuggestionsForSetUp(), false);
    Assert.assertTrue(mAnySoftKeyboardUnderTest.isPredictionOn());
  }

  @Test
  public void missingCandidateBoundsOnSelectionUpdateKeepsActiveComposingWord() {
    mAnySoftKeyboardUnderTest.simulateTextTyping("he");
    mAnySoftKeyboardUnderTest.onUpdateSelection(1, 1, 2, 2, -1, -1);
    mAnySoftKeyboardUnderTest.simulateTextTyping("ll");
    TestRxSchedulers.drainAllTasks();

    final com.anysoftkeyboard.dictionaries.WordComposer composed =
        ReflectionHelpers.callInstanceMethod(mAnySoftKeyboardUnderTest, "getCurrentComposedWord");
    Assert.assertEquals("hell", composed.getTypedWord().toString());
    final List suggestions = verifyAndCaptureSuggestion(false);
    Assert.assertTrue(
        "Expected dictionary suggestions containing 'hello', got: " + suggestions,
        containsText(suggestions, "hello"));
  }

  @Test
  public void socialMessageFieldWithNoSuggestionsShowsStripSuggestionsWithoutAutoPick() {
    simulateFinishInputFlow();
    final EditorInfo editorInfo =
        createEditorInfo(
            EditorInfo.IME_ACTION_SEND,
            InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_VARIATION_SHORT_MESSAGE
                | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
                | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
    simulateOnStartInputFlow(false, editorInfo);
    TestRxSchedulers.drainAllTasks();

    Assert.assertTrue(mAnySoftKeyboardUnderTest.isPredictionOn());
    mAnySoftKeyboardUnderTest.simulateTextTyping("hel");
    TestRxSchedulers.drainAllTasks();
    final List suggestions = verifyAndCaptureSuggestion(false);
    Assert.assertTrue(
        "Expected strip suggestions containing 'hello', got: " + suggestions,
        containsText(suggestions, "hello"));

    mAnySoftKeyboardUnderTest.simulateKeyPress(KeyCodes.SPACE);
    Assert.assertEquals("hel ", getCurrentTestInputConnection().getCurrentTextInInputConnection());
  }

  @Test
  public void deletingSuppressedWordClearsSuppressionForNextWord() {
    mAnySoftKeyboardUnderTest.simulateTextTyping("hel");
    ReflectionHelpers.callInstanceMethod(
        SoftKeyboard.class, mAnySoftKeyboardUnderTest, "hideCurrentWordSuggestions");
    Assert.assertTrue(
        (boolean)
            ReflectionHelpers.getField(
                mAnySoftKeyboardUnderTest, "mSuppressSuggestionsForCurrentWord"));

    mAnySoftKeyboardUnderTest.simulateKeyPress(KeyCodes.DELETE);
    mAnySoftKeyboardUnderTest.simulateKeyPress(KeyCodes.DELETE);
    mAnySoftKeyboardUnderTest.simulateKeyPress(KeyCodes.DELETE);

    Assert.assertFalse(
        (boolean)
            ReflectionHelpers.getField(
                mAnySoftKeyboardUnderTest, "mSuppressSuggestionsForCurrentWord"));
    mAnySoftKeyboardUnderTest.simulateTextTyping("hel");
    TestRxSchedulers.drainAllTasks();
    final List suggestions = verifyAndCaptureSuggestion(false);
    Assert.assertTrue(
        "Expected suggestions after deleting suppressed word, got: " + suggestions,
        containsText(suggestions, "hello"));
  }

  private static boolean containsText(List suggestions, String target) {
    for (Object suggestion : suggestions) {
      if (target.equals(suggestion.toString())) return true;
    }
    return false;
  }
}
