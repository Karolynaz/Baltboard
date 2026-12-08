package lt.klaviatura.advanced;

import static androidx.test.core.app.ApplicationProvider.getApplicationContext;

import com.anysoftkeyboard.AnySoftKeyboardRobolectricTestRunner;
import java.util.Arrays;
import java.util.List;
import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AnySoftKeyboardRobolectricTestRunner.class)
public class AdvancedLtAiPresetsTest {

  @Test
  public void defaultsToVisibleSpellingShortenFormalAndSelectionPersists() {
    final var context = getApplicationContext();
    Assert.assertTrue(AdvancedLtAiPresets.isEnabled(context));

    final List<AdvancedLtAiPresets.Preset> defaults =
        AdvancedLtAiPresets.getSelectedPresets(context);
    Assert.assertEquals(
        Arrays.asList(AdvancedLtAiPresets.PRESET_SPELLING, "shorten", "formal"),
        defaults.stream().map(p -> p.id).toList());
    Assert.assertEquals("Taisyti klaidas", defaults.get(0).label(true));

    AdvancedLtAiPresets.setPresetSelected(context, "shorten", false);
    Assert.assertFalse(AdvancedLtAiPresets.getSelectedIds(context).contains("shorten"));
    AdvancedLtAiPresets.setPresetSelected(context, "bullets", true);
    Assert.assertTrue(AdvancedLtAiPresets.getSelectedIds(context).contains("bullets"));
    Assert.assertTrue(
        AdvancedLtAiPresets.getSelectedIds(context).contains(AdvancedLtAiPresets.PRESET_SPELLING));
  }
}
