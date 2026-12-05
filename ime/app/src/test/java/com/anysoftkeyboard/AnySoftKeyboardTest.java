package com.anysoftkeyboard;

import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import com.anysoftkeyboard.prefs.DirectBootAwareSharedPreferences;
import com.menny.android.anysoftkeyboard.AnyApplication;
import com.menny.android.anysoftkeyboard.R;
import com.menny.android.anysoftkeyboard.SoftKeyboard;
import lt.klaviatura.advanced.AdvancedLtTheme;
import org.junit.After;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.android.controller.ServiceController;

@RunWith(AnySoftKeyboardRobolectricTestRunner.class)
public class AnySoftKeyboardTest {

  private ServiceController<SoftKeyboard> mAnySoftKeyboardUnderTest;

  @Before
  public void setUp() throws Exception {
    mAnySoftKeyboardUnderTest = Robolectric.buildService(SoftKeyboard.class);
  }

  @After
  public void tearDown() throws Exception {}

  @Test
  public void testSimpleLifeCycle() throws Exception {
    mAnySoftKeyboardUnderTest.create().destroy();
  }

  @Test
  public void testOnCreateCandidatesView() throws Exception {
    // we do not use AOSP's candidates view mechanism.
    Assert.assertNull(mAnySoftKeyboardUnderTest.create().get().onCreateCandidatesView());
  }

  @Test
  public void testKeyboardHiddenBehavior() throws Exception {
    ServiceController<TestableAnySoftKeyboard> testableAnySoftKeyboardServiceController =
        Robolectric.buildService(TestableAnySoftKeyboard.class);
    TestableAnySoftKeyboard testableAnySoftKeyboard =
        testableAnySoftKeyboardServiceController.create().get();
    Assert.assertTrue(testableAnySoftKeyboard.isKeyboardViewHidden());

    final EditorInfo editorInfo = TestableAnySoftKeyboard.createEditorInfoTextWithSuggestions();

    testableAnySoftKeyboard.onCreateInputView();
    testableAnySoftKeyboard.onStartInput(editorInfo, false);

    Assert.assertTrue(testableAnySoftKeyboard.isKeyboardViewHidden());
    testableAnySoftKeyboard.onStartInputView(editorInfo, false);
    Assert.assertFalse(testableAnySoftKeyboard.isKeyboardViewHidden());

    testableAnySoftKeyboardServiceController.destroy();
    Assert.assertTrue(testableAnySoftKeyboard.isKeyboardViewHidden());
  }

  @Test
  public void testKeyboardDoesNotCloseWhenUserCancelKey() throws Exception {
    ServiceController<TestableAnySoftKeyboard> testableAnySoftKeyboardServiceController =
        Robolectric.buildService(TestableAnySoftKeyboard.class);
    TestableAnySoftKeyboard testableAnySoftKeyboard =
        testableAnySoftKeyboardServiceController.create().get();
    final EditorInfo editorInfo = TestableAnySoftKeyboard.createEditorInfoTextWithSuggestions();

    testableAnySoftKeyboard.onCreateInputView();
    testableAnySoftKeyboard.onStartInput(editorInfo, false);
    testableAnySoftKeyboard.onStartInputView(editorInfo, false);
    Assert.assertFalse(testableAnySoftKeyboard.isKeyboardViewHidden());

    testableAnySoftKeyboard.onCancel();
    Assert.assertFalse(testableAnySoftKeyboard.isKeyboardViewHidden());
  }

  @Test
  public void testExtractViewFollowsKeyboardThemeBeforeInputViewExists() {
    final SoftKeyboard keyboard = mAnySoftKeyboardUnderTest.create().get();
    final var themes = AnyApplication.getKeyboardThemeFactory(keyboard);
    themes.setAddOnEnabled(AdvancedLtTheme.STEVE_DARK, true);

    assertExtractViewColors(
        keyboard.onCreateExtractTextView(), 0xFF222222, Color.WHITE, 0xFFC4C4C4);

    themes.setAddOnEnabled(AdvancedLtTheme.STEVE_LIGHT, true);
    assertExtractViewColors(
        keyboard.onCreateExtractTextView(), 0xFFFAFAFA, Color.BLACK, 0xFF595959);
  }

  @Test
  public void testExtractViewUsesExplicitThemeWithGlassEnabled() {
    final SoftKeyboard keyboard = mAnySoftKeyboardUnderTest.create().get();
    AnyApplication.getKeyboardThemeFactory(keyboard).setAddOnEnabled(AdvancedLtTheme.NIGHT, true);
    DirectBootAwareSharedPreferences.create(keyboard)
        .edit()
        .putBoolean(keyboard.getString(R.string.settings_key_baltboard_glass), true)
        .putString(keyboard.getString(R.string.settings_key_fullscreen_editor_theme), "light")
        .apply();

    assertExtractViewColors(
        keyboard.onCreateExtractTextView(), 0xFFFAFAFA, Color.BLACK, 0xFF595959);
  }

  private static void assertExtractViewColors(
      View extractView, int background, int text, int hint) {
    Assert.assertEquals(background, ((ColorDrawable) extractView.getBackground()).getColor());
    final EditText extractEditText = extractView.findViewById(android.R.id.inputExtractEditText);
    Assert.assertEquals(text, extractEditText.getCurrentTextColor());
    Assert.assertEquals(hint, extractEditText.getCurrentHintTextColor());
  }
}
