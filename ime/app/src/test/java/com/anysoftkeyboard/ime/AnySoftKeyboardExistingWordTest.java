package com.anysoftkeyboard.ime;

import com.anysoftkeyboard.AnySoftKeyboardBaseTest;
import com.anysoftkeyboard.TestInputConnection;
import com.anysoftkeyboard.api.KeyCodes;
import com.anysoftkeyboard.rx.TestRxSchedulers;
import com.anysoftkeyboard.test.SharedPrefsHelper;
import com.menny.android.anysoftkeyboard.R;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.mockito.Mockito;

public class AnySoftKeyboardExistingWordTest extends AnySoftKeyboardBaseTest {
  @Test
  public void sameConnectionRestartCancelsPendingWord() {
    var connection = delaySelection();
    mAnySoftKeyboardUnderTest.onStartInput(createEditorInfoTextWithSuggestionsForSetUp(), true);
    publishSelection(connection);
    Mockito.verify(connection, Mockito.never()).commitText("sujungusi", 1);
  }

  @Test
  public void cursorMovedAwayCancelsEvenIfOriginalSelectionArrivesLater() {
    var connection = delaySelection();
    connection.setSelection(1, 1);
    mAnySoftKeyboardUnderTest.onUpdateSelection(19, 19, 1, 1, -1, -1);
    publishSelection(connection);
    Mockito.verify(connection, Mockito.never()).commitText("sujungusi", 1);
  }

  @Test
  public void deselectionRestoresWordAtLiveCursor() {
    var connection = editWord("And that", 1);
    connection.setUpdateSelectionDelay(2000);
    connection.setSelection(0, 3);
    mAnySoftKeyboardUnderTest.onUpdateSelection(1, 1, 0, 3, -1, -1);
    connection.setSelection(6, 6);
    mAnySoftKeyboardUnderTest.onUpdateSelection(0, 3, 6, 6, -1, -1);
    TestRxSchedulers.foregroundAdvanceBy(500);
    Assert.assertEquals("that", verifyAndCaptureSuggestion(false).get(0).toString());
  }

  @Test
  public void noRestartInPrivateOrNumericFieldsOrWithSuggestionsDisabled() {
    var connection = getCurrentTestInputConnection();
    connection.commitText("And that", 1);
    connection.setSelection(6, 6);
    var editor = createEditorInfoTextWithSuggestionsForSetUp();
    editor.initialSelStart = editor.initialSelEnd = 6;
    for (int type : new int[] {
        android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD,
        android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD,
        android.text.InputType.TYPE_CLASS_NUMBER, android.text.InputType.TYPE_CLASS_PHONE,
        android.text.InputType.TYPE_CLASS_DATETIME, android.text.InputType.TYPE_CLASS_TEXT}) {
      if (type == android.text.InputType.TYPE_CLASS_TEXT) {
        SharedPrefsHelper.setPrefsValue(R.string.settings_key_show_suggestions, false);
        TestRxSchedulers.drainAllTasks();
      }
      editor.inputType = type;
      mAnySoftKeyboardUnderTest.onStartInput(editor, true);
      mAnySoftKeyboardUnderTest.onStartInputView(editor, true);
      TestRxSchedulers.foregroundAdvanceBy(500);
      Assert.assertTrue(mAnySoftKeyboardUnderTest.getCurrentComposedWord().isEmpty());
      Assert.assertEquals("And that", connection.getCurrentTextInInputConnection());
    }
  }

  @Test
  public void manualPickWithAutoCorrection() {
    checkManualPick(true);
  }

  @Test
  public void manualPickWithoutAutoCorrection() {
    checkManualPick(false);
  }

  private void checkManualPick(boolean enabled) {
    SharedPrefsHelper.setPrefsValue(R.string.settings_key_quick_fix, enabled);
    TestRxSchedulers.drainAllTasks();
    var connection = editWord("that", 2);
    mAnySoftKeyboardUnderTest.pickSuggestionManually(1, "this", true);
    Assert.assertEquals("this", connection.getCurrentTextInInputConnection());
  }

  private TestInputConnection delaySelection() {
    TestInputConnection connection = editWord("Prisijungus ir sujungus paskyras", 19);
    connection.setUpdateSelectionDelay(2000);
    Mockito.doReturn(true).when(connection).setSelection(15, 23);
    mAnySoftKeyboardUnderTest.pickSuggestionManually(1, "sujungusi", true);
    return connection;
  }

  private void publishSelection(TestInputConnection connection) {
    Mockito.doCallRealMethod().when(connection).setSelection(15, 23);
    connection.setSelection(15, 23);
    TestRxSchedulers.foregroundAdvanceBy(600);
  }

  @Test
  public void facebookSelectionCanArriveWithoutCallback() {
    var connection = delaySelection();
    TestRxSchedulers.foregroundAdvanceBy(200);
    publishSelection(connection);
    Assert.assertEquals("Prisijungus ir sujungusi paskyras", connection.getCurrentTextInInputConnection());
    Mockito.verify(connection).commitText("sujungusi", 1);
  }

  @Test
  public void newerChoiceSupersedesPendingWord() {
    var connection = delaySelection();
    mAnySoftKeyboardUnderTest.pickSuggestionManually(2, "jungė", true);
    publishSelection(connection);
    Assert.assertEquals("Prisijungus ir jungė paskyras", connection.getCurrentTextInInputConnection());
    Mockito.verify(connection, Mockito.never()).commitText("sujungusi", 1);
  }

  @Test
  public void closingViewCancelsPendingWord() {
    var connection = delaySelection();
    mAnySoftKeyboardUnderTest.onFinishInputView(false);
    publishSelection(connection);
    Mockito.verify(connection, Mockito.never()).commitText("sujungusi", 1);
  }

  @Test
  public void typingCancelsPendingWord() {
    var connection = delaySelection();
    mAnySoftKeyboardUnderTest.simulateKeyPress('x', false);
    publishSelection(connection);
    Mockito.verify(connection, Mockito.never()).commitText("sujungusi", 1);
  }

  @Test
  public void expiredSelectionCannotCommit() {
    var connection = delaySelection();
    TestRxSchedulers.foregroundAdvanceBy(550);
    publishSelection(connection);
    Mockito.verify(connection, Mockito.never()).commitText("sujungusi", 1);
  }

  @Test
  public void immediateWrongOccurrenceCannotCommit() {
    var connection = editWord("that and that", 2);
    Mockito.doAnswer(call -> connection.setSelection(9, 13)).when(connection).setSelection(0, 4);
    mAnySoftKeyboardUnderTest.pickSuggestionManually(1, "this", true);
    TestRxSchedulers.foregroundAdvanceBy(600);
    Assert.assertEquals("that and that", connection.getCurrentTextInInputConnection());
  }

  @Test
  public void initiallySelectedWordCanBeShortened() {
    var connection = getCurrentTestInputConnection();
    connection.setUpdateSelectionDelay(2000);
    connection.commitText("Žąsis, 🌿", 1);
    connection.setSelection(0, 5);
    var editor = createEditorInfoTextWithSuggestionsForSetUp();
    editor.initialSelStart = 0;
    editor.initialSelEnd = 5;
    mAnySoftKeyboardUnderTest.onStartInput(editor, true);
    mAnySoftKeyboardUnderTest.onStartInputView(editor, true);
    Assert.assertEquals("Žąsis", verifyAndCaptureSuggestion(false).get(0).toString());
    mAnySoftKeyboardUnderTest.pickSuggestionManually(1, "Čia", true);
    Assert.assertEquals("Čia, 🌿", connection.getCurrentTextInInputConnection());
  }

  @Test
  public void forwardDeleteInsideWordKeepsSuffix() {
    var connection = editWord("a žodis!", 3);
    mAnySoftKeyboardUnderTest.simulateKeyPress(KeyCodes.FORWARD_DELETE);
    Assert.assertEquals("a ždis!", connection.getCurrentTextInInputConnection());
  }

  @Test
  public void wordAtStartAndEndOfText() {
    var connection = editWord("that", 0);
    Assert.assertEquals("that", mAnySoftKeyboardUnderTest.getCurrentComposedWord().getTypedWord().toString());
    connection.setSelection(4, 4);
    mAnySoftKeyboardUnderTest.performRestartWordSuggestion(connection);
    mAnySoftKeyboardUnderTest.pickSuggestionManually(1, "these", true);
    Assert.assertEquals("these", connection.getCurrentTextInInputConnection());
  }

  @Before
  public void enableExistingWordSuggestions() {
    SharedPrefsHelper.setPrefsValue(R.string.settings_key_allow_suggestions_restart, true);
    TestRxSchedulers.drainAllTasks();
    Mockito.doReturn(true).when(mAnySoftKeyboardUnderTest.getInputView()).isShown();
  }

  private TestInputConnection editWord(String text, int cursor) {
    TestInputConnection connection = getCurrentTestInputConnection();
    connection.commitText(text, 1);
    connection.setSelection(cursor, cursor);
    TestRxSchedulers.drainAllTasks();
    mAnySoftKeyboardUnderTest.performRestartWordSuggestion(connection);
    return connection;
  }

  @Test
  public void reopeningDraftRestoresWordWithoutSelectionCallback() {
    TestInputConnection connection = getCurrentTestInputConnection();
    connection.setUpdateSelectionDelay(2000);
    connection.commitText("And that", 1);
    connection.setSelection(6, 6);
    final var editor = createEditorInfoTextWithSuggestionsForSetUp();
    editor.initialSelStart = editor.initialSelEnd = 6;
    mAnySoftKeyboardUnderTest.onStartInput(editor, true);
    mAnySoftKeyboardUnderTest.onStartInputView(editor, true);
    TestRxSchedulers.foregroundAdvanceBy(500);

    Assert.assertEquals("that", verifyAndCaptureSuggestion(false).get(0).toString());
    Assert.assertEquals(2, mAnySoftKeyboardUnderTest.getCurrentComposedWord().cursorPosition());
    Assert.assertEquals("And that", connection.getCurrentTextInInputConnection());
  }

  @Test
  public void firstTapAfterRestartSwitchesWordsWithoutCompositionCallback() {
    TestInputConnection connection = getCurrentTestInputConnection();
    TestRxSchedulers.drainAllTasksUntilEnd();
    connection.setUpdateSelectionDelay(2000);
    connection.commitText("And that", 1);
    connection.setSelection(1, 1);
    mAnySoftKeyboardUnderTest.performRestartWordSuggestion(connection);
    Assert.assertEquals("And", verifyAndCaptureSuggestion(true).get(0).toString());
    connection.setSelection(6, 6);
    mAnySoftKeyboardUnderTest.onUpdateSelection(1, 1, 6, 6, -1, -1);
    TestRxSchedulers.foregroundAdvanceBy(500);

    Assert.assertEquals("that", verifyAndCaptureSuggestion(false).get(0).toString());
    Assert.assertEquals(6, connection.getCurrentStartPosition());
  }

  @Test
  public void oversizedLeftContextUsesCharacterNextToCursor() {
    TestInputConnection connection = getCurrentTestInputConnection();
    connection.commitText("  žodis.", 1);
    connection.setSelection(7, 7);
    Mockito.doReturn("  žodis").when(connection).getTextBeforeCursor(1, 0);
    mAnySoftKeyboardUnderTest.performRestartWordSuggestion(connection);

    Assert.assertEquals("žodis", verifyAndCaptureSuggestion(false).get(0).toString());
  }

  @Test
  public void singleTapReplacesWordWhenSelectionAppearsAfterBatch() {
    TestInputConnection connection = editWord("ir sujungus paskyras", 7);
    Mockito.doReturn(true).when(connection).setSelection(3, 11);
    mAnySoftKeyboardUnderTest.pickSuggestionManually(1, "sujungusi", true);
    Assert.assertEquals("ir sujungus paskyras", connection.getCurrentTextInInputConnection());

    Mockito.doCallRealMethod().when(connection).setSelection(3, 11);
    connection.setSelection(3, 11);
    mAnySoftKeyboardUnderTest.onUpdateSelection(7, 7, 3, 11, -1, -1);
    TestRxSchedulers.foregroundAdvanceBy(600);
    Assert.assertEquals("ir sujungusi paskyras", connection.getCurrentTextInInputConnection());
    Assert.assertEquals(12, connection.getCurrentStartPosition());
    Mockito.verify(connection, Mockito.times(1)).commitText("sujungusi", 1);
  }

  @Test
  public void delayedReplacementCannotChangeAnotherOccurrence() {
    TestInputConnection connection = editWord("sujungus ir sujungus", 4);
    Mockito.doReturn(true).when(connection).setSelection(0, 8);
    mAnySoftKeyboardUnderTest.pickSuggestionManually(1, "sujungusi", true);
    connection.setSelection(12, 20);
    TestRxSchedulers.foregroundAdvanceBy(600);
    Assert.assertEquals("sujungus ir sujungus", connection.getCurrentTextInInputConnection());
  }

  @Test
  public void selectionWithoutCandidateOffsetsReplacesOnlyTheHighlightedText() {
    mAnySoftKeyboardUnderTest.simulateTextTyping("one two three");
    final TestInputConnection connection = getCurrentTestInputConnection();
    connection.setSelection(4, 7);
    mAnySoftKeyboardUnderTest.onUpdateSelection(13, 13, 4, 7, -1, -1);
    Assert.assertEquals("two", connection.getSelectedText(0).toString());
    Assert.assertEquals(connection.getCurrentState().candidateStart,
        connection.getCurrentState().candidateEnd);
    mAnySoftKeyboardUnderTest.simulateKeyPress('x', false);
    Assert.assertEquals("one x three", connection.getCurrentTextInInputConnection());
    Assert.assertEquals(5, connection.getCurrentStartPosition());
  }

  @Test
  public void typingOverSelectionLeavesLastComposingWordAlone() {
    TestInputConnection connection = editWord("one two three", 13);
    connection.setSelection(4, 7);
    mAnySoftKeyboardUnderTest.onUpdateSelection(13, 13, 4, 7, 8, 13);
    mAnySoftKeyboardUnderTest.simulateKeyPress('x', false);
    mAnySoftKeyboardUnderTest.simulateKeyPress('y', false);
    Assert.assertEquals("one xy three", connection.getCurrentTextInInputConnection());
    Assert.assertEquals(6, connection.getCurrentStartPosition());
  }

  @Test
  public void typingBeforeSelectionCallbackDoesNotAppendToLastWord() {
    mAnySoftKeyboardUnderTest.simulateTextTyping("one two three");
    TestInputConnection connection = getCurrentTestInputConnection();
    connection.setUpdateSelectionDelay(500);
    connection.setSelection(0, 3);
    mAnySoftKeyboardUnderTest.simulateKeyPress('x', false);
    Assert.assertEquals("x two three", connection.getCurrentTextInInputConnection());
    Assert.assertEquals(1, connection.getCurrentStartPosition());
  }

  @Test
  public void replacingFirstLetterDoesNotDuplicateSuffixAfterCompositionIsLost() {
    TestInputConnection connection = editWord("great game of the year.", 1);
    Assert.assertEquals("great", mAnySoftKeyboardUnderTest.getCurrentComposedWord().getTypedWord().toString());
    mAnySoftKeyboardUnderTest.simulateKeyPress(KeyCodes.DELETE);
    Assert.assertEquals("reat game of the year.", connection.getCurrentTextInInputConnection());
    // Editors may finish composing without moving the cursor before the next key arrives.
    connection.finishComposingText();
    mAnySoftKeyboardUnderTest.simulateKeyPress('G', false);
    Assert.assertEquals("Great game of the year.", connection.getCurrentTextInInputConnection());
    Assert.assertEquals(1, connection.getCurrentStartPosition());
  }

  @Test
  public void suggestionReplacesWholeExistingWordAfterCompositionIsLost() {
    TestInputConnection connection = editWord("great game of the year.", 1);
    connection.finishComposingText();
    mAnySoftKeyboardUnderTest.pickSuggestionManually(1, "Great", false);
    Assert.assertEquals("Great game of the year.", connection.getCurrentTextInInputConnection());
  }

  @Test
  public void highlightedWordOffersSuggestionsAndReplacesOnlyTheSelection() {
    TestInputConnection connection = editWord("It is probab fine.", 12);
    connection.setSelection(6, 12);
    mAnySoftKeyboardUnderTest.onUpdateSelection(12, 12, 6, 12, 6, 12);

    Assert.assertEquals("probab", verifyAndCaptureSuggestion(false).get(0).toString());
    mAnySoftKeyboardUnderTest.pickSuggestionManually(1, "probably", true);
    Assert.assertEquals("It is probably fine.", connection.getCurrentTextInInputConnection());
    Assert.assertEquals(14, connection.getCurrentStartPosition());
  }

  @Test
  public void suggestionForSelectionDoesNotReplaceAnIdenticalWordElsewhere() {
    TestInputConnection connection = editWord("probab and probab", 6);
    connection.setSelection(0, 6);
    mAnySoftKeyboardUnderTest.onUpdateSelection(6, 6, 0, 6, 0, 6);
    connection.setSelection(11, 17);
    mAnySoftKeyboardUnderTest.pickSuggestionManually(1, "probably", true);
    Assert.assertEquals("probab and probab", connection.getCurrentTextInInputConnection());
  }

  @Test
  public void suggestionUsesTheLiveCursorWithinTheOriginalWord() {
    TestInputConnection connection = editWord("It is probab fine.", 7);
    connection.setSelection(12, 12);
    mAnySoftKeyboardUnderTest.pickSuggestionManually(1, "probably", true);
    Assert.assertEquals("It is probably fine.", connection.getCurrentTextInInputConnection());
  }

  @Test
  public void suggestionUsesVerifiedExtractedSelectionWhenSelectedTextIsUnavailable() {
    TestInputConnection connection = editWord("It is probab fine.", 12);
    Mockito.doReturn(null).when(connection).getSelectedText(0);
    mAnySoftKeyboardUnderTest.pickSuggestionManually(1, "probably", true);
    Assert.assertEquals("It is probably fine.", connection.getCurrentTextInInputConnection());
  }

  @Test
  public void suggestionReplacesWholeWordWhenCursorIsBeforeDigit() {
    TestInputConnection connection = editWord("Some pe0ple are here.", 7);
    Assert.assertEquals("pe0ple", mAnySoftKeyboardUnderTest.getCurrentComposedWord().getTypedWord().toString());
    mAnySoftKeyboardUnderTest.pickSuggestionManually(1, "people", true);
    Assert.assertEquals("Some people are here.", connection.getCurrentTextInInputConnection());
    Assert.assertEquals(11, connection.getCurrentStartPosition());
  }

  @Test
  public void suggestionReplacesWholeWordWhenEditorIgnoresComposingRegion() {
    TestInputConnection connection = editWord("Some pe0ple are here.", 8);
    connection.finishComposingText();
    Mockito.doReturn(true).when(connection).setComposingRegion(Mockito.anyInt(), Mockito.anyInt());
    mAnySoftKeyboardUnderTest.pickSuggestionManually(1, "people", true);
    Assert.assertEquals("Some people are here.", connection.getCurrentTextInInputConnection());
  }

  @Test
  public void standaloneNumberDoesNotBecomeAnExistingWord() {
    editWord("Some 123 people.", 6);
    Assert.assertTrue(mAnySoftKeyboardUnderTest.getCurrentComposedWord().isEmpty());
  }

  @Test
  public void backspaceDoesNotInsertWholeWordAfterCompositionIsLost() {
    TestInputConnection connection = editWord("a great game.", 4);
    connection.finishComposingText();
    mAnySoftKeyboardUnderTest.simulateKeyPress(KeyCodes.DELETE, false);
    Assert.assertEquals("a geat game.", connection.getCurrentTextInInputConnection());
    Assert.assertEquals(3, connection.getCurrentStartPosition());
  }

  @Test
  public void typingBeforeDelayedRestartIncludesExistingSuffix() {
    TestInputConnection connection = getCurrentTestInputConnection();
    connection.commitText("reat game of the year.", 1);
    connection.setSelection(0, 0);
    mAnySoftKeyboardUnderTest.simulateKeyPress('G', false);
    Assert.assertEquals("Great game of the year.", connection.getCurrentTextInInputConnection());
    Assert.assertEquals("Great", mAnySoftKeyboardUnderTest.getCurrentComposedWord().getTypedWord().toString());
    mAnySoftKeyboardUnderTest.pickSuggestionManually(1, "Great", false);
    Assert.assertEquals("Great game of the year.", connection.getCurrentTextInInputConnection());
  }

  @Test
  public void disabledRestartKeepsMidWordEditsLiteral() {
    SharedPrefsHelper.setPrefsValue(R.string.settings_key_allow_suggestions_restart, false);
    TestRxSchedulers.drainAllTasks();
    TestInputConnection connection = getCurrentTestInputConnection();
    connection.commitText("reat game of the year.", 1);
    connection.setSelection(0, 0);
    mAnySoftKeyboardUnderTest.simulateKeyPress('G', false);
    Assert.assertEquals("Great game of the year.", connection.getCurrentTextInInputConnection());
    Assert.assertTrue(mAnySoftKeyboardUnderTest.getCurrentComposedWord().isEmpty());
  }

  @Test
  public void lateSelectionNotificationCannotReplaceAnotherWord() {
    TestInputConnection connection = editWord("great game of the year.", 1);
    connection.setSelection(8, 8);
    mAnySoftKeyboardUnderTest.pickSuggestionManually(1, "Great", false);
    Assert.assertEquals("great game of the year.", connection.getCurrentTextInInputConnection());
  }

  @Test
  public void unsupportedComposingRegionKeepsLetterReplacementLiteral() {
    TestInputConnection connection = editWord("great game of the year.", 1);
    mAnySoftKeyboardUnderTest.simulateKeyPress(KeyCodes.DELETE);
    connection.finishComposingText();
    Mockito.doReturn(false).when(connection).setComposingRegion(Mockito.anyInt(), Mockito.anyInt());
    mAnySoftKeyboardUnderTest.simulateKeyPress('G', false);
    Assert.assertEquals("Great game of the year.", connection.getCurrentTextInInputConnection());
    Assert.assertTrue(mAnySoftKeyboardUnderTest.getCurrentComposedWord().isEmpty());
  }

  @Test
  public void editorIgnoringSelectionDoesNotInsertManualSuggestion() {
    TestInputConnection connection = editWord("great game of the year.", 1);
    connection.finishComposingText();
    Mockito.doReturn(true).when(connection).setSelection(0, 5);
    mAnySoftKeyboardUnderTest.pickSuggestionManually(1, "Great", false);
    TestRxSchedulers.foregroundAdvanceBy(600);
    Assert.assertEquals("great game of the year.", connection.getCurrentTextInInputConnection());
  }

  @Test
  public void composingRegionUsesUtf16OffsetsAfterEmoji() {
    TestInputConnection connection = editWord("🌿 great game.", 4);
    mAnySoftKeyboardUnderTest.simulateKeyPress(KeyCodes.DELETE);
    connection.finishComposingText();
    mAnySoftKeyboardUnderTest.simulateKeyPress('G', false);
    Assert.assertEquals("🌿 Great game.", connection.getCurrentTextInInputConnection());
    Assert.assertEquals(4, connection.getCurrentStartPosition());
  }
}
