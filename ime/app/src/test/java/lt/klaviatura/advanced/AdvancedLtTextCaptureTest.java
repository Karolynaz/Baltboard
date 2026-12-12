package lt.klaviatura.advanced;

import com.anysoftkeyboard.AnySoftKeyboardBaseTest;
import com.anysoftkeyboard.TestInputConnection;
import org.junit.*;
import org.mockito.Mockito;
import org.robolectric.util.ReflectionHelpers;

public class AdvancedLtTextCaptureTest extends AnySoftKeyboardBaseTest {
  @SuppressWarnings({"unchecked", "rawtypes"})
  private boolean replace(Object capture, String text) {
    return ReflectionHelpers.callInstanceMethod(mAnySoftKeyboardUnderTest, "replaceCapturedText",
        ReflectionHelpers.ClassParameter.from((Class) capture.getClass(), capture),
        ReflectionHelpers.ClassParameter.from(String.class, text));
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
