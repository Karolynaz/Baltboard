package com.anysoftkeyboard.keyboards;

import static androidx.test.core.app.ApplicationProvider.getApplicationContext;
import static com.anysoftkeyboard.keyboards.ExternalAnyKeyboardTest.SIMPLE_KeyboardDimens;

import android.content.Context;
import com.anysoftkeyboard.AnySoftKeyboardRobolectricTestRunner;
import com.anysoftkeyboard.addons.AddOn;
import com.anysoftkeyboard.addons.DefaultAddOn;
import com.anysoftkeyboard.keyboardextensions.KeyboardExtension;
import com.menny.android.anysoftkeyboard.AnyApplication;
import com.menny.android.anysoftkeyboard.R;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AnySoftKeyboardRobolectricTestRunner.class)
public class GenericKeyboardTest {

  private AddOn mDefaultAddOn;
  private Context mContext;
  private KeyboardExtension mTopRow;
  private KeyboardExtension mBottomRow;

  @Before
  public void setup() {
    mContext = getApplicationContext();
    mDefaultAddOn = new DefaultAddOn(mContext, mContext);
    mTopRow = AnyApplication.getTopRowFactory(mContext).getEnabledAddOn();
    mBottomRow = AnyApplication.getBottomRowFactory(mContext).getEnabledAddOn();
  }

  @Test
  public void testDoNotShowPasswordTopRow() {
    // generic keyboards do not show password rows. ever.
    GenericKeyboard keyboard =
        new GenericKeyboard(
            mDefaultAddOn,
            mContext,
            R.xml.symbols,
            R.xml.symbols,
            "test",
            "test",
            Keyboard.KEYBOARD_ROW_MODE_NORMAL);
    keyboard.loadKeyboard(SIMPLE_KeyboardDimens, mTopRow, mBottomRow);

    final var normalCodes = keyboard.getKeys().stream().map(Keyboard.Key::getPrimaryCode).toList();
    Assert.assertEquals((int) '1', normalCodes.get(0).intValue());

    keyboard =
        new GenericKeyboard(
            mDefaultAddOn,
            mContext,
            R.xml.symbols,
            R.xml.symbols,
            "test",
            "test",
            Keyboard.KEYBOARD_ROW_MODE_PASSWORD);
    keyboard.loadKeyboard(SIMPLE_KeyboardDimens, mTopRow, mBottomRow);

    Assert.assertEquals(Keyboard.KEYBOARD_ROW_MODE_NORMAL, keyboard.getKeyboardMode());
    Assert.assertEquals(normalCodes, keyboard.getKeys().stream().map(Keyboard.Key::getPrimaryCode).toList());
  }

  @Test
  public void testKeyboardIdPassed() {
    GenericKeyboard keyboard =
        new GenericKeyboard(
            mDefaultAddOn,
            mContext,
            R.xml.symbols,
            R.xml.symbols,
            "test",
            "test",
            Keyboard.KEYBOARD_ROW_MODE_NORMAL);
    Assert.assertEquals("test", keyboard.getKeyboardId());
    Assert.assertNotEquals(keyboard.getKeyboardId(), mDefaultAddOn.getId());
  }

  @Test
  public void testFalseShowPreviewAtRoot() throws Exception {
    GenericKeyboard anyKeyboard =
        new GenericKeyboard(
            mDefaultAddOn,
            mContext,
            R.xml.keyboard_with_false_show_preview_at_root,
            R.xml.keyboard_with_false_show_preview_at_root,
            "test",
            "test",
            Keyboard.KEYBOARD_ROW_MODE_NORMAL);
    anyKeyboard.loadKeyboard(SIMPLE_KeyboardDimens, mTopRow, mBottomRow);

    final var previewKeys = anyKeyboard.getKeys().stream()
        .filter(key -> key.row.mParent == anyKeyboard).toList();
    Assert.assertEquals(4, previewKeys.size());

    Assert.assertFalse(anyKeyboard.showPreview);
    Assert.assertEquals(52, previewKeys.get(0).getPrimaryCode());
    Assert.assertFalse(previewKeys.get(0).showPreview);
    // overrides locally
    Assert.assertEquals(53, previewKeys.get(1).getPrimaryCode());
    Assert.assertFalse(previewKeys.get(1).showPreview);
    // overrides locally
    Assert.assertEquals(54, previewKeys.get(2).getPrimaryCode());
    Assert.assertTrue(previewKeys.get(2).showPreview);
    Assert.assertEquals(47, previewKeys.get(3).getPrimaryCode());
    Assert.assertFalse(previewKeys.get(3).showPreview);
  }

  @Test
  public void testTrueShowPreviewAtRoot() throws Exception {
    GenericKeyboard anyKeyboard =
        new GenericKeyboard(
            mDefaultAddOn,
            mContext,
            R.xml.keyboard_with_true_show_preview_at_root,
            R.xml.keyboard_with_true_show_preview_at_root,
            "test",
            "test",
            Keyboard.KEYBOARD_ROW_MODE_NORMAL);
    anyKeyboard.loadKeyboard(SIMPLE_KeyboardDimens, mTopRow, mBottomRow);

    final var previewKeys = anyKeyboard.getKeys().stream()
        .filter(key -> key.row.mParent == anyKeyboard).toList();
    Assert.assertEquals(4, previewKeys.size());

    Assert.assertTrue(anyKeyboard.showPreview);
    Assert.assertTrue(previewKeys.get(0).showPreview);
    // overrides locally
    Assert.assertFalse(previewKeys.get(1).showPreview);
    // overrides locally
    Assert.assertTrue(previewKeys.get(2).showPreview);
    Assert.assertTrue(previewKeys.get(3).showPreview);
  }

  @Test
  public void testNoShowPreviewAtRoot() throws Exception {
    GenericKeyboard anyKeyboard =
        new GenericKeyboard(
            mDefaultAddOn,
            mContext,
            R.xml.keyboard_with_no_show_preview_at_root,
            R.xml.keyboard_with_no_show_preview_at_root,
            "test",
            "test",
            Keyboard.KEYBOARD_ROW_MODE_NORMAL);
    anyKeyboard.loadKeyboard(SIMPLE_KeyboardDimens, mTopRow, mBottomRow);

    final var previewKeys = anyKeyboard.getKeys().stream()
        .filter(key -> key.row.mParent == anyKeyboard).toList();
    Assert.assertEquals(4, previewKeys.size());

    Assert.assertTrue(anyKeyboard.showPreview);
    Assert.assertTrue(previewKeys.get(0).showPreview);
    // overrides locally
    Assert.assertFalse(previewKeys.get(1).showPreview);
    // overrides locally
    Assert.assertTrue(previewKeys.get(2).showPreview);
    Assert.assertTrue(previewKeys.get(3).showPreview);
  }
}
