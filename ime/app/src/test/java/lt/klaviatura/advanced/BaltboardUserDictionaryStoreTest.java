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

  @Test public void failedRenamePreservesBothFrequenciesAndOtherLocales() {
    Context context = getApplicationContext();
    Assert.assertTrue(BaltboardUserDictionaryStore.addWord(context, "lt", "vienas", 100));
    Assert.assertTrue(BaltboardUserDictionaryStore.addWord(context, "lt", "du", 180));
    Assert.assertTrue(BaltboardUserDictionaryStore.addWord(context, "en", "vienas", 140));
    Assert.assertFalse(BaltboardUserDictionaryStore.updateWord(context, "lt", "vienas", "a".repeat(80), 12));
    Assert.assertFalse(BaltboardUserDictionaryStore.updateWord(context, "lt", "dingęs", "du", 10));
    Assert.assertFalse(BaltboardUserDictionaryStore.updateWord(context, "lt", "vienas", "du", 10));
    Assert.assertFalse(BaltboardUserDictionaryStore.updateWord(context, "lt", "dingęs", "naujas", 10));
    var words = BaltboardUserDictionaryStore.loadWords(context);
    Assert.assertEquals(-1, indexOf(words, "naujas", "lt"));
    Assert.assertEquals(100, words.get(indexOf(words, "vienas", "lt")).frequency);
    Assert.assertEquals(180, words.get(indexOf(words, "du", "lt")).frequency);
    BaltboardUserDictionaryStore.deleteWord(context, "lt", "vienas");
    words = BaltboardUserDictionaryStore.loadWords(context);
    Assert.assertEquals(140, words.get(indexOf(words, "vienas", "en")).frequency);
  }

  @Test public void foldedSearchKeepsOriginalSpellingAndOrderAtScale() {
    var words = new java.util.ArrayList<BaltboardUserDictionaryStore.SavedWord>();
    for (int size : new int[] {100, 1000, 10000}) {
      while (words.size() < size) {
        words.add(new BaltboardUserDictionaryStore.SavedWord("Ąžuolas" + words.size(), "lt", 128));
      }
      var result = BaltboardUserDictionaryStore.filter(words, " AZUOlas9 ");
      Assert.assertEquals((size - 1) / 9, result.size());
      Assert.assertEquals("Ąžuolas9", result.get(0).word);
      Assert.assertTrue(BaltboardUserDictionaryStore.filter(words, "beržas").isEmpty());
    }
  }
}
