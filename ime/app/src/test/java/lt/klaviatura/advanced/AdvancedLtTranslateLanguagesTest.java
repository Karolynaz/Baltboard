package lt.klaviatura.advanced;

import static androidx.test.core.app.ApplicationProvider.getApplicationContext;

import android.content.Context;
import com.anysoftkeyboard.AnySoftKeyboardRobolectricTestRunner;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AnySoftKeyboardRobolectricTestRunner.class)
public class AdvancedLtTranslateLanguagesTest {

  @Test
  public void includesAllTwentyFourEuLanguagesAndUkrainianWithUniqueCodes() {
    Assert.assertEquals(25, AdvancedLtTranslateLanguages.ALL.size());
    final Set<String> codes = new HashSet<>();
    for (AdvancedLtTranslateLanguages.Language language : AdvancedLtTranslateLanguages.ALL) {
      Assert.assertTrue(codes.add(language.code));
    }
    Assert.assertTrue(codes.contains("uk"));
    Assert.assertTrue(codes.contains("lt"));
    Assert.assertTrue(codes.contains("ga"));
    Assert.assertTrue(codes.contains("mt"));
  }

  @Test
  public void defaultsToFiveLanguagesAndRefusesRemovingLastLanguage() {
    final Context context = getApplicationContext();
    final List<AdvancedLtTranslateLanguages.Language> defaults =
        AdvancedLtTranslateLanguages.getSelectedLanguages(context);
    Assert.assertEquals(5, defaults.size());
    Assert.assertEquals(
        Arrays.asList("en", "de", "fr", "it", "es"),
        defaults.stream().map(lang -> lang.code).toList());

    Assert.assertTrue(AdvancedLtTranslateLanguages.setLanguageSelected(context, "uk", true));
    Assert.assertTrue(AdvancedLtTranslateLanguages.getSelectedCodes(context).contains("uk"));

    for (String code : new String[] {"en", "de", "fr", "it", "es"}) {
      Assert.assertTrue(AdvancedLtTranslateLanguages.setLanguageSelected(context, code, false));
    }
    Assert.assertFalse(AdvancedLtTranslateLanguages.setLanguageSelected(context, "uk", false));
    Assert.assertEquals(1, AdvancedLtTranslateLanguages.getSelectedLanguages(context).size());
    Assert.assertEquals(
        "uk", AdvancedLtTranslateLanguages.getSelectedLanguages(context).get(0).code);
  }

  @Test
  public void buildPromptUsesTargetLanguageNameForNonEnglishLanguages() {
    final AdvancedLtTranslateLanguages.Language german =
        AdvancedLtTranslateLanguages.findByCode("de");
    final AdvancedLtTranslateLanguages.Language ukrainian =
        AdvancedLtTranslateLanguages.findByCode("uk");
    Assert.assertNotNull(german);
    Assert.assertNotNull(ukrainian);

    final String dePrompt =
        AdvancedLtTranslateLanguages.buildPrompt(german, GeminiClient.DEFAULT_TRANSLATE_PROMPT);
    Assert.assertTrue(dePrompt.contains("German"));
    Assert.assertFalse(dePrompt.contains("English"));

    final String ukPrompt = AdvancedLtTranslateLanguages.buildPrompt(ukrainian, "Keep formatting.");
    Assert.assertTrue(ukPrompt.contains("Ukrainian"));
    Assert.assertTrue(ukPrompt.contains("Keep formatting."));
  }
}
