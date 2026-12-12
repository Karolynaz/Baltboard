package com.anysoftkeyboard;

import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.inputmethodservice.ExtractEditText;
import android.view.View;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.EditText;
import com.anysoftkeyboard.prefs.DirectBootAwareSharedPreferences;
import com.menny.android.anysoftkeyboard.AnyApplication;
import com.menny.android.anysoftkeyboard.R;
import com.menny.android.anysoftkeyboard.SoftKeyboard;
import lt.klaviatura.advanced.AdvancedLtTheme;
import lt.klaviatura.advanced.FullscreenEditorMode;
import org.junit.After;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.android.controller.ServiceController;
import org.robolectric.annotation.Config;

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
  @Config(sdk = 32)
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
  @Config(sdk = 32)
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
    Assert.assertNull(extractView.getBackground());
    Assert.assertTrue(extractView.getPaddingStart() > 0);
    final View card = extractView.findViewById(R.id.advanced_lt_fullscreen_editor_card);
    Assert.assertEquals(background, ((GradientDrawable) card.getBackground()).getColor().getDefaultColor());
    Assert.assertTrue(card.getPaddingStart() > 0);
    final EditText extractEditText = extractView.findViewById(android.R.id.inputExtractEditText);
    Assert.assertTrue(extractEditText instanceof ExtractEditText);
    Assert.assertTrue(extractEditText.isCursorVisible());
    Assert.assertEquals(text, extractEditText.getCurrentTextColor());
    Assert.assertEquals(hint, extractEditText.getCurrentHintTextColor());
  }

  @Test
  public void fullscreenDoneClosesKeyboardForNextAction() {
    final var keyboard = Robolectric.buildService(TestableAnySoftKeyboard.class).create().get();
    final EditorInfo info = TestableAnySoftKeyboard.createEditorInfoTextWithSuggestions();
    info.imeOptions = EditorInfo.IME_ACTION_NEXT;
    keyboard.onCreateInputView();
    keyboard.onStartInput(info, false);
    keyboard.onStartInputView(info, false);
    final View editor = keyboard.onCreateExtractTextView();
    keyboard.onUpdateExtractingViews(info);

    final Button done = editor.findViewById(R.id.advanced_lt_fullscreen_editor_done);
    Assert.assertEquals(keyboard.getText(R.string.label_done_key), done.getText());
    Assert.assertSame(editor.findViewById(R.id.advanced_lt_fullscreen_editor_card), done.getParent());
    Assert.assertFalse(keyboard.isKeyboardViewHidden());
    Assert.assertTrue(done.performClick());
    Assert.assertTrue(keyboard.isKeyboardViewHidden());
  }

  @Test
  public void alwaysModeWorksInPortraitAndHonorsAppOptOut() {
    final var keyboard = Robolectric.buildService(TestableAnySoftKeyboard.class).create().get();
    final EditorInfo info = TestableAnySoftKeyboard.createEditorInfoTextWithSuggestions();
    setFullscreenMode(keyboard, FullscreenEditorMode.ALWAYS);
    keyboard.onStartInput(info, false);
    Assert.assertTrue(keyboard.onEvaluateFullscreenMode());

    info.imeOptions |= EditorInfo.IME_FLAG_NO_EXTRACT_UI;
    keyboard.onStartInput(info, false);
    Assert.assertFalse(keyboard.onEvaluateFullscreenMode());
  }

  @Test
  @Config(qualifiers = "w800dp-land")
  public void splitModeRequiresSplitLayout() {
    final SoftKeyboard keyboard = mAnySoftKeyboardUnderTest.create().get();
    setFullscreenMode(keyboard, FullscreenEditorMode.SPLIT);
    Assert.assertFalse(keyboard.onEvaluateFullscreenMode());

    DirectBootAwareSharedPreferences.create(keyboard).edit()
        .putBoolean(keyboard.getString(R.string.settings_key_baltboard_split_wide_keyboard), true)
        .apply();
    Assert.assertTrue(keyboard.onEvaluateFullscreenMode());
  }

  @Test
  @Config(qualifiers = "w400dp-port")
  public void splitModeDoesNotOpenWithOrdinaryKeyboard() {
    final SoftKeyboard keyboard = mAnySoftKeyboardUnderTest.create().get();
    setFullscreenMode(keyboard, FullscreenEditorMode.SPLIT);
    DirectBootAwareSharedPreferences.create(keyboard).edit()
        .putBoolean(keyboard.getString(R.string.settings_key_baltboard_split_wide_keyboard), true)
        .apply();
    Assert.assertFalse(keyboard.onEvaluateFullscreenMode());
  }

  @Test
  @Config(sdk = 32)
  public void glassKeepsHostAppSharpAndFullscreenTransparent() {
    final SoftKeyboard keyboard = mAnySoftKeyboardUnderTest.create().get();
    final var window = keyboard.getWindow().getWindow();
    final var prefs = DirectBootAwareSharedPreferences.create(keyboard);
    final String glassKey = keyboard.getString(R.string.settings_key_baltboard_glass);
    prefs.edit().putBoolean(glassKey, true).apply();
    keyboard.onConfigureWindow(window, false, false);
    Assert.assertEquals(0, window.getAttributes().getBlurBehindRadius());
    Assert.assertEquals(0, window.getAttributes().flags & WindowManager.LayoutParams.FLAG_BLUR_BEHIND);
    Assert.assertEquals(PixelFormat.TRANSLUCENT, window.getAttributes().format);

    prefs.edit().putBoolean(glassKey, false).apply();
    keyboard.onConfigureWindow(window, true, false);
    Assert.assertEquals(0, window.getAttributes().getBlurBehindRadius());
    Assert.assertEquals(PixelFormat.TRANSLUCENT, window.getAttributes().format);
  }

  private static void setFullscreenMode(SoftKeyboard keyboard, FullscreenEditorMode mode) {
    DirectBootAwareSharedPreferences.create(keyboard).edit()
        .putString(keyboard.getString(R.string.settings_key_fullscreen_editor_mode), mode.name())
        .apply();
  }

}
