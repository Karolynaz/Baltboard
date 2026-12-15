package com.anysoftkeyboard.keyboards;

import static androidx.test.core.app.ApplicationProvider.getApplicationContext;
import static com.anysoftkeyboard.keyboards.ExternalAnyKeyboardTest.SIMPLE_KeyboardDimens;

import android.content.Context;
import com.anysoftkeyboard.AnySoftKeyboardRobolectricTestRunner;
import com.anysoftkeyboard.addons.DefaultAddOn;
import com.anysoftkeyboard.api.KeyCodes;
import com.anysoftkeyboard.test.SharedPrefsHelper;
import com.menny.android.anysoftkeyboard.AnyApplication;
import com.menny.android.anysoftkeyboard.R;
import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.annotation.Config;

@RunWith(AnySoftKeyboardRobolectricTestRunner.class)
public class BaltboardFieldLayoutTest {
  @Test
  public void compactAddressAndNumericFields() throws Exception {
    checkLayouts(400, false);
  }

  @Test
  @Config(qualifiers = "sw600dp-land")
  public void wideAddressAndNumericFields() throws Exception {
    checkLayouts(800, false);
    checkLayouts(800, true);
  }

  private void checkLayouts(int width, boolean split) throws Exception {
    Context context = getApplicationContext();
    var addon = new DefaultAddOn(context, context);
    var dims = new BaltboardKeyboardDimens(SIMPLE_KeyboardDimens, width, width >= 600, true, split);
    var alphabets = AnyApplication.getKeyboardFactory(context).getEnabledAddOns();
    Assert.assertFalse(alphabets.isEmpty());
    for (var alphabet : alphabets) {
      var plain = alphabet.createKeyboard(Keyboard.KEYBOARD_ROW_MODE_NORMAL);
      var url = alphabet.createKeyboard(Keyboard.KEYBOARD_ROW_MODE_URL);
      plain.loadKeyboard(dims);
      url.loadKeyboard(dims);
      var keys = url.getKeys();
      Assert.assertEquals(plain.getKeys().size(), keys.size());
      Assert.assertFalse(keys.stream().anyMatch(k -> k.getPrimaryCode() == KeyCodes.DOMAIN));
      Assert.assertTrue(keys.stream().anyMatch(k -> k.getPrimaryCode() == ','));
      Assert.assertTrue(keys.stream().anyMatch(k -> k.getPrimaryCode() == '.'));
      int index = 0;
      for (var key : keys) {
        var original = plain.getKeys().get(index++);
        Assert.assertEquals(original.getPrimaryCode(), key.getPrimaryCode());
        Assert.assertEquals(original.x, key.x);
        Assert.assertEquals(original.y, key.y);
        Assert.assertEquals(original.width, key.width);
        Assert.assertEquals(original.height, key.height);
        Assert.assertEquals(original.popupCharacters, key.popupCharacters);
        Assert.assertEquals(original.popupResId, key.popupResId);
        Assert.assertEquals(original.label, key.label);
      }
    }
    for (String mode : new String[] {"default", "always"}) {
      SharedPrefsHelper.setPrefsValue(R.string.settings_key_baltboard_number_row_mode, mode);
      for (int layout : new int[] {R.xml.simple_numbers, R.xml.simple_alt_numbers,
          R.xml.simple_phone, R.xml.simple_datetime, R.xml.symbols}) {
        var keypad = new GenericKeyboard(addon, context, layout, layout, "digits", "digits",
            Keyboard.KEYBOARD_ROW_MODE_NORMAL);
        keypad.loadKeyboard(dims);
        if (layout != R.xml.symbols) {
          Assert.assertEquals(4, keypad.getKeys().stream().map(k -> k.y).distinct().count());
        }
        for (int digit = '0'; digit <= '9'; digit++) {
          final int code = digit;
          Assert.assertEquals(1, keypad.getKeys().stream()
              .filter(k -> k.getPrimaryCode() == code).count());
        }
      }
    }
  }
}
