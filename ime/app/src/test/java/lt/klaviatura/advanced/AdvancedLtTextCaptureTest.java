package lt.klaviatura.advanced;

import com.anysoftkeyboard.AnySoftKeyboardBaseTest;
import com.anysoftkeyboard.TestInputConnection;
import org.junit.*;
import org.mockito.Mockito;
import org.robolectric.util.ReflectionHelpers;

public class AdvancedLtTextCaptureTest extends AnySoftKeyboardBaseTest {
  @Test public void selectedTextOnlyInSnapshotIsNotLost() {
    TestInputConnection connection = getCurrentTestInputConnection();
    connection.commitText("one two three", 1);
    connection.setSelection(4, 7);
    Mockito.doReturn(null).when(connection).getSelectedText(0);
    Object capture = ReflectionHelpers.callInstanceMethod(mAnySoftKeyboardUnderTest, "captureText");
    Assert.assertEquals("two", ReflectionHelpers.getField(capture, "text"));
    Assert.assertTrue(replace(capture, "2"));
    Assert.assertEquals("one 2 three", connection.getCurrentTextInInputConnection());
  }

  @Test public void touchCopiesThenReplacesActualResult() {
    var ime = mAnySoftKeyboardUnderTest;
    var connection = getCurrentTestInputConnection();
    connection.commitText("original", 1);
    Object capture = ReflectionHelpers.callInstanceMethod(ime, "captureText");
    ReflectionHelpers.callInstanceMethod(ime, "openOrReuseRewritePanel",
        ReflectionHelpers.ClassParameter.from(boolean.class, false),
        ReflectionHelpers.ClassParameter.from(String.class, "Test"));
    AdvancedLtRewriteView panel = ReflectionHelpers.getField(ime, "mRewriteView");
    Assert.assertTrue(panel.isAttachedToWindow());
    long generation = ReflectionHelpers.getField(ime, "mRewriteGeneration");
    ReflectionHelpers.callInstanceMethod(ime, "onAiTextResult",
        ReflectionHelpers.ClassParameter.from(boolean.class, false),
        ReflectionHelpers.ClassParameter.from(long.class, generation),
        ReflectionHelpers.ClassParameter.from(AdvancedLtRewriteView.class, panel),
        ReflectionHelpers.ClassParameter.from((Class) capture.getClass(), capture),
        ReflectionHelpers.ClassParameter.from(GeminiClient.Result.class, GeminiClient.Result.success("Ąžuolas 😊")));
    int exact = android.view.View.MeasureSpec.EXACTLY;
    panel.measure(exact | 810, exact | 560);
    panel.layout(0, 0, 810, 560);
    tap(panel, "copy");
    var clipboard = (android.content.ClipboardManager) ime.getSystemService("clipboard");
    Assert.assertEquals("Ąžuolas 😊", clipboard.getPrimaryClip().getItemAt(0).getText());
    Assert.assertEquals("original", connection.getCurrentTextInInputConnection());
    tap(panel, "replace");
    Assert.assertEquals("Ąžuolas 😊", connection.getCurrentTextInInputConnection());
  }

  private void tap(AdvancedLtRewriteView panel, String field) {
    android.view.View button = ReflectionHelpers.getField(panel, field);
    android.graphics.Rect bounds = new android.graphics.Rect();
    button.getDrawingRect(bounds);
    panel.offsetDescendantRectToMyCoords(button, bounds);
    long down = android.os.SystemClock.uptimeMillis();
    for (int action : new int[]{android.view.MotionEvent.ACTION_DOWN, android.view.MotionEvent.ACTION_UP}) {
      var event = android.view.MotionEvent.obtain(down, down + action * 50,
          action, bounds.centerX(), bounds.centerY(), 0);
      Assert.assertTrue(panel.dispatchTouchEvent(event));
      event.recycle();
    }
    org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
  }
  @SuppressWarnings({"unchecked", "rawtypes"})
  private boolean replace(Object capture, String text) {
    return ReflectionHelpers.callInstanceMethod(mAnySoftKeyboardUnderTest, "replaceCapturedText",
        ReflectionHelpers.ClassParameter.from((Class) capture.getClass(), capture),
        ReflectionHelpers.ClassParameter.from(String.class, text));
  }
  @Test public void editorAppliesSelectionOnlyAfterBatchEnds() {
    TestInputConnection connection = getCurrentTestInputConnection();
    connection.commitText("original", 1);
    Object capture = ReflectionHelpers.callInstanceMethod(mAnySoftKeyboardUnderTest, "captureText");
    Mockito.doReturn(true).when(connection).setSelection(0, 8);
    Mockito.doAnswer(call -> {
      Mockito.doCallRealMethod().when(connection).setSelection(0, 8);
      connection.setSelection(0, 8);
      return call.callRealMethod();
    }).when(connection).endBatchEdit();
    Assert.assertTrue(replace(capture, "corrected"));
    Assert.assertEquals("corrected", connection.getCurrentTextInInputConnection());
  }

  @Test public void editorProvidesSelectionOnlyInExtractedText() {
    TestInputConnection connection = getCurrentTestInputConnection();
    connection.commitText("original", 1);
    Mockito.doReturn(null).when(connection).getSelectedText(0);
    Object capture = ReflectionHelpers.callInstanceMethod(mAnySoftKeyboardUnderTest, "captureText");
    Assert.assertTrue(replace(capture, "corrected"));
    Assert.assertEquals("corrected", connection.getCurrentTextInInputConnection());
  }

  @Test public void changedSelectionCannotOverwriteNewText() {
    TestInputConnection connection = getCurrentTestInputConnection();
    connection.commitText("before selected after", 1);
    connection.setSelection(7, 15);
    Object capture = ReflectionHelpers.callInstanceMethod(mAnySoftKeyboardUnderTest, "captureText");
    connection.setSelection(0, 6);
    Assert.assertFalse(replace(capture, "replacement"));
    Assert.assertEquals("before selected after", connection.getCurrentTextInInputConnection());
  }
  @Test public void unchangedFullTextCanBeReplaced() {
    TestInputConnection connection = getCurrentTestInputConnection();
    connection.commitText("original text", 1);
    Object capture = ReflectionHelpers.callInstanceMethod(mAnySoftKeyboardUnderTest, "captureText");
    Assert.assertTrue(replace(capture, "new text"));
    Assert.assertEquals("new text", connection.getCurrentTextInInputConnection());
  }
  @Test public void whitespaceSelectionIsNotSentToAi() {
    TestInputConnection connection = getCurrentTestInputConnection();
    connection.commitText("   ", 1);
    connection.setSelection(0, 3);
    Assert.assertNull(ReflectionHelpers.callInstanceMethod(mAnySoftKeyboardUnderTest, "captureText"));
  }
  @Test public void capturesAllParagraphsNotJustTheCursorParagraph() {
    TestInputConnection connection=getCurrentTestInputConnection();
    String text="First paragraph.\n\nSecond paragraph.\nThird.";
    connection.commitText(text,1);
    connection.setSelection(6,6);
    Object capture=ReflectionHelpers.callInstanceMethod(mAnySoftKeyboardUnderTest,"captureText");
    Assert.assertEquals(text,ReflectionHelpers.getField(capture,"text"));
  }
  @Test public void explicitSelectionTakesPrecedence() {
    TestInputConnection connection=getCurrentTestInputConnection();
    connection.commitText("before selected after",1);
    connection.setSelection(7,15);
    Object capture=ReflectionHelpers.callInstanceMethod(mAnySoftKeyboardUnderTest,"captureText");
    Assert.assertEquals("selected",ReflectionHelpers.getField(capture,"text"));
    Assert.assertEquals(true,ReflectionHelpers.getField(capture,"selection"));
  }
  @Test public void refusesOversizedTextRatherThanSilentlyTruncating() {
    getCurrentTestInputConnection().commitText("x".repeat(10001),1);
    Assert.assertNull(ReflectionHelpers.callInstanceMethod(mAnySoftKeyboardUnderTest,"captureText"));
  }

  @Test public void rejectedSelectionLeavesOriginalIntact() {
    TestInputConnection connection = getCurrentTestInputConnection();
    connection.commitText("Pirma 😊\nAntra", 1);
    Object capture = ReflectionHelpers.callInstanceMethod(mAnySoftKeyboardUnderTest, "captureText");
    Mockito.doReturn(false).when(connection).setSelection(0, "Pirma 😊\nAntra".length());
    Assert.assertFalse(replace(capture, "Naujas"));
    Assert.assertEquals("Pirma 😊\nAntra", connection.getCurrentTextInInputConnection());
  }

  @Test public void rejectedCommitDoesNotDeleteOrReplaceOriginal() {
    TestInputConnection connection = getCurrentTestInputConnection();
    connection.commitText("Pirma 😊\nAntra", 1);
    connection.setSelection(4, 4);
    Object capture = ReflectionHelpers.callInstanceMethod(mAnySoftKeyboardUnderTest, "captureText");
    Mockito.doReturn(false).when(connection).commitText("Naujas", 1);
    Assert.assertFalse(replace(capture, "Naujas"));
    Assert.assertEquals("Pirma 😊\nAntra", connection.getCurrentTextInInputConnection());
    Assert.assertEquals(4, connection.getCurrentState().selectionStart);
    Assert.assertEquals(4, connection.getCurrentState().selectionEnd);
  }

  @Test public void sameWordAtAnotherPositionIsNotTheOriginalSelection() {
    TestInputConnection connection = getCurrentTestInputConnection();
    connection.commitText("abc abc", 1);
    connection.setSelection(0, 3);
    Object capture = ReflectionHelpers.callInstanceMethod(mAnySoftKeyboardUnderTest, "captureText");
    connection.setSelection(4, 7);
    Assert.assertFalse(replace(capture, "xyz"));
    Assert.assertEquals("abc abc", connection.getCurrentTextInInputConnection());
  }

  @Test public void changedSessionCannotModifyMatchingText() {
    TestInputConnection connection = getCurrentTestInputConnection();
    connection.commitText("original", 1);
    Object capture = ReflectionHelpers.callInstanceMethod(mAnySoftKeyboardUnderTest, "captureText");
    mAnySoftKeyboardUnderTest.onFinishInput();
    Assert.assertFalse(replace(capture, "new"));
    Assert.assertEquals("original", connection.getCurrentTextInInputConnection());
  }

  @Test public void unavailableOffsetsAllowPreviewButPreventReplacement() {
    TestInputConnection connection = getCurrentTestInputConnection();
    connection.commitText("original", 1);
    Mockito.doReturn(null).when(connection).getExtractedText(Mockito.any(), Mockito.eq(0));
    Object capture = ReflectionHelpers.callInstanceMethod(mAnySoftKeyboardUnderTest, "captureText");
    Assert.assertNotNull(capture);
    Assert.assertFalse(replace(capture, "new"));
    Assert.assertEquals("original", connection.getCurrentTextInInputConnection());
  }

  @Test public void selectedEmojiAndParagraphsCanBeReplacedInOneCommit() {
    TestInputConnection connection = getCurrentTestInputConnection();
    String selection = "😊\nĄžuolas";
    connection.commitText("A" + selection + "B", 1);
    connection.setSelection(1, 1 + selection.length());
    Object capture = ReflectionHelpers.callInstanceMethod(mAnySoftKeyboardUnderTest, "captureText");
    Assert.assertTrue(replace(capture, "ž"));
    Assert.assertEquals("AžB", connection.getCurrentTextInInputConnection());
    Mockito.verify(connection, Mockito.never()).deleteSurroundingText(Mockito.anyInt(), Mockito.anyInt());
  }
}
