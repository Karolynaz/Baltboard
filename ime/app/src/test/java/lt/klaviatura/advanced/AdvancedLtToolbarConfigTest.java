package lt.klaviatura.advanced;

import static androidx.test.core.app.ApplicationProvider.getApplicationContext;

import com.anysoftkeyboard.AnySoftKeyboardRobolectricTestRunner;
import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AnySoftKeyboardRobolectricTestRunner.class)
public class AdvancedLtToolbarConfigTest {

  @Test
  public void voiceIsHiddenByDefaultAndReorderingPersistsAndResets() {
    final var context = getApplicationContext();
    Assert.assertFalse(
        AdvancedLtToolbarConfig.isEnabled(context, AdvancedLtToolbarConfig.ACTION_VOICE));
    Assert.assertFalse(
        AdvancedLtToolbarConfig.isEnabled(context, AdvancedLtToolbarConfig.ACTION_TEXT_EDIT));
    Assert.assertFalse(
        AdvancedLtToolbarConfig.isEnabled(context, AdvancedLtToolbarConfig.ACTION_REDO));
    Assert.assertTrue(
        AdvancedLtToolbarConfig.isEnabled(context, AdvancedLtToolbarConfig.ACTION_EMOJI));
    Assert.assertTrue(
        AdvancedLtToolbarConfig.isEnabled(context, AdvancedLtToolbarConfig.ACTION_UNDO));

    AdvancedLtToolbarConfig.setEnabled(context, AdvancedLtToolbarConfig.ACTION_VOICE, true);
    Assert.assertTrue(
        AdvancedLtToolbarConfig.isEnabled(context, AdvancedLtToolbarConfig.ACTION_VOICE));

    final String first = AdvancedLtToolbarConfig.getLeftOrder(context).get(0);
    final String second = AdvancedLtToolbarConfig.getLeftOrder(context).get(1);
    Assert.assertTrue(AdvancedLtToolbarConfig.moveLeftAction(context, second, -1));
    Assert.assertEquals(second, AdvancedLtToolbarConfig.getLeftOrder(context).get(0));
    Assert.assertEquals(first, AdvancedLtToolbarConfig.getLeftOrder(context).get(1));

    AdvancedLtToolbarConfig.resetDefaults(context);
    Assert.assertFalse(
        AdvancedLtToolbarConfig.isEnabled(context, AdvancedLtToolbarConfig.ACTION_VOICE));
    Assert.assertEquals(
        AdvancedLtToolbarConfig.DEFAULT_LEFT_ORDER,
        AdvancedLtToolbarConfig.getLeftOrder(context));
  }
}
