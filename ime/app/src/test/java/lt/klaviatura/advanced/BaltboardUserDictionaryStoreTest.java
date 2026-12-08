package lt.klaviatura.advanced;

import static androidx.test.core.app.ApplicationProvider.getApplicationContext;

import android.content.Context;
import com.anysoftkeyboard.AnySoftKeyboardRobolectricTestRunner;
import java.util.List;
import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AnySoftKeyboardRobolectricTestRunner.class)
public class BaltboardUserDictionaryStoreTest {

  @Test
  public void availableLocalesOrdersLithuanianFirstThenEnglish() {
    final List<String> locales = BaltboardUserDictionaryStore.getAvailableLocales(getApplicationContext());
    Assert.assertTrue(locales.contains("lt"));
    Assert.assertTrue(locales.contains("en"));
    Assert.assertEquals("lt", locales.get(0));
    Assert.assertEquals("en", locales.get(1));
  }

  @Test
  public void addsUpdatesLoadsSortedAndDeletesWordsAcrossLocales() {
    final Context context = getApplicationContext();
    BaltboardUserDictionaryStore.addWord(
        context, "en", "zebraword", BaltboardUserDictionaryStore.DEFAULT_WORD_FREQUENCY);
    BaltboardUserDictionaryStore.addWord(
        context, "lt", "ąžuolas", BaltboardUserDictionaryStore.DEFAULT_WORD_FREQUENCY);

    List<BaltboardUserDictionaryStore.SavedWord> words =
        BaltboardUserDictionaryStore.loadWords(context);
    final int ltIndex = indexOf(words, "ąžuolas", "lt");
    final int enIndex = indexOf(words, "zebraword", "en");
    Assert.assertTrue(ltIndex >= 0);
    Assert.assertTrue(enIndex >= 0);
    Assert.assertTrue(ltIndex < enIndex);

    BaltboardUserDictionaryStore.updateWord(
        context, "lt", "ąžuolas", "beržas", BaltboardUserDictionaryStore.DEFAULT_WORD_FREQUENCY);
    words = BaltboardUserDictionaryStore.loadWords(context);
    Assert.assertEquals(-1, indexOf(words, "ąžuolas", "lt"));
    Assert.assertTrue(indexOf(words, "beržas", "lt") >= 0);

    BaltboardUserDictionaryStore.deleteWord(context, "lt", "beržas");
    BaltboardUserDictionaryStore.deleteWord(context, "en", "zebraword");
    words = BaltboardUserDictionaryStore.loadWords(context);
    Assert.assertEquals(-1, indexOf(words, "beržas", "lt"));
    Assert.assertEquals(-1, indexOf(words, "zebraword", "en"));
  }

  private static int indexOf(
      List<BaltboardUserDictionaryStore.SavedWord> words, String word, String locale) {
    for (int i = 0; i < words.size(); i++) {
      final BaltboardUserDictionaryStore.SavedWord entry = words.get(i);
      if (word.equals(entry.word) && locale.equals(entry.locale)) return i;
    }
    return -1;
  }
}
