package com.anysoftkeyboard.ime;

import com.anysoftkeyboard.AnySoftKeyboardBaseTest;
import com.anysoftkeyboard.AnySoftKeyboardRobolectricTestRunner;
import com.menny.android.anysoftkeyboard.SoftKeyboard;
import java.lang.reflect.Method;
import lt.klaviatura.advanced.AdvancedLtRewriteView;
import lt.klaviatura.advanced.GeminiClient;
import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.util.ReflectionHelpers;

@RunWith(AnySoftKeyboardRobolectricTestRunner.class)
public class AdvancedLtAiSessionTest extends AnySoftKeyboardBaseTest {
  @Test
  public void resultCannotReplaceSameTextInANewInputSession() throws Exception {
    mAnySoftKeyboardUnderTest.simulateTextTyping("original ");
    Method captureMethod = SoftKeyboard.class.getDeclaredMethod("captureText");
    captureMethod.setAccessible(true);
    Object capture = captureMethod.invoke(mAnySoftKeyboardUnderTest);
    Assert.assertNotNull(capture);
    simulateFinishInputFlow();
    simulateOnStartInputFlow();
    mAnySoftKeyboardUnderTest.simulateTextTyping("original ");
    String before = getCurrentTestInputConnection().getCurrentTextInInputConnection();
    Method replaceMethod = SoftKeyboard.class.getDeclaredMethod(
        "replaceCapturedText", capture.getClass(), String.class);
    replaceMethod.setAccessible(true);
    replaceMethod.invoke(mAnySoftKeyboardUnderTest, capture, "replacement");
    Assert.assertEquals(before, getCurrentTestInputConnection().getCurrentTextInInputConnection());
  }

  @Test
  public void staleSessionCallbackClearsInFlightFlagAndShowsRetryableError() throws Exception {
    mAnySoftKeyboardUnderTest.simulateTextTyping("original ");
    Method captureMethod = SoftKeyboard.class.getDeclaredMethod("captureText");
    captureMethod.setAccessible(true);
    Object capture = captureMethod.invoke(mAnySoftKeyboardUnderTest);
    Assert.assertNotNull(capture);

    AdvancedLtRewriteView panel = new AdvancedLtRewriteView(mAnySoftKeyboardUnderTest, () -> {});
    ReflectionHelpers.setField(mAnySoftKeyboardUnderTest, "mRewriteView", panel);
    long generation = 42L;
    ReflectionHelpers.setField(mAnySoftKeyboardUnderTest, "mRewriteGeneration", generation);
    ReflectionHelpers.setField(mAnySoftKeyboardUnderTest, "mAiRequestInFlight", true);

    mAnySoftKeyboardUnderTest.onFinishInput();
    mAnySoftKeyboardUnderTest.onStartInput(
        com.anysoftkeyboard.TestableAnySoftKeyboard.createEditorInfoTextWithSuggestions(), false);

    Method resultMethod = SoftKeyboard.class.getDeclaredMethod(
        "onAiTextResult",
        boolean.class,
        long.class,
        AdvancedLtRewriteView.class,
        capture.getClass(),
        GeminiClient.Result.class);
    resultMethod.setAccessible(true);
    resultMethod.invoke(
        mAnySoftKeyboardUnderTest,
        false,
        generation,
        panel,
        capture,
        GeminiClient.Result.success("replacement"));

    Assert.assertFalse(ReflectionHelpers.getField(mAnySoftKeyboardUnderTest, "mAiRequestInFlight"));
    android.widget.LinearLayout card = (android.widget.LinearLayout) panel.getChildAt(1);
    android.widget.LinearLayout actions = (android.widget.LinearLayout) card.getChildAt(1);
    android.widget.Button retryButton = (android.widget.Button) actions.getChildAt(0);
    Assert.assertEquals(android.view.View.GONE, actions.getChildAt(1).getVisibility());
    Assert.assertEquals(android.view.View.GONE, actions.getChildAt(2).getVisibility());
    Assert.assertNotEquals("Cancel", retryButton.getText().toString());
  }
}
