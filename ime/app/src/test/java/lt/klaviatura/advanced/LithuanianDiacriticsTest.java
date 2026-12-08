package lt.klaviatura.advanced;

import com.anysoftkeyboard.AnySoftKeyboardPlainTestRunner;
import com.anysoftkeyboard.dictionaries.KeyCodesProvider;
import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AnySoftKeyboardPlainTestRunner.class)
public class LithuanianDiacriticsTest {

  @Test
  public void foldsLithuanianCharactersToAscii() {
    Assert.assertEquals("a", LithuanianDiacritics.foldString("ą"));
    Assert.assertEquals("aciu", LithuanianDiacritics.foldString("Ačiū"));
    Assert.assertEquals("svenciu", LithuanianDiacritics.foldString("ŠVENČIŲ"));
    Assert.assertEquals("e", LithuanianDiacritics.foldString("ė"));
  }

  @Test
  public void matchesFoldedDiacriticWordsOnlyWhenDiacriticDiffers() {
    Assert.assertTrue(
        LithuanianDiacritics.matchesFoldedDiacriticWord("aciu", "ačiū".toCharArray(), 0, 4));
    Assert.assertTrue(
        LithuanianDiacritics.matchesFoldedDiacriticWord("sirdis", "širdis".toCharArray(), 0, 6));
    Assert.assertTrue(
        LithuanianDiacritics.matchesFoldedDiacriticWord(
            "svenciu", "švenčių".toCharArray(), 0, 7));

    // Exact match without diacritic difference returns false (handled by exact comparison).
    Assert.assertFalse(
        LithuanianDiacritics.matchesFoldedDiacriticWord("namas", "namas".toCharArray(), 0, 5));
    Assert.assertFalse(
        LithuanianDiacritics.matchesFoldedDiacriticWord("aciu", "ačiūū".toCharArray(), 0, 5));
    Assert.assertFalse(
        LithuanianDiacritics.matchesFoldedDiacriticWord("kat", "šuo".toCharArray(), 0, 3));
  }

  @Test
  public void wrapForLookupInjectsDiacriticAlternativesWithoutDroppingPrimary() {
    final KeyCodesProvider base =
        new KeyCodesProvider() {
          @Override
          public int codePointCount() {
            return 2;
          }

          @Override
          public int[] getCodesAt(int index) {
            return index == 0 ? new int[] {'e', 'r', 'w'} : new int[] {'t'};
          }

          @Override
          public CharSequence getTypedWord() {
            return "et";
          }
        };

    final KeyCodesProvider wrapped = LithuanianDiacritics.wrapForLookup(base);
    final int[] firstCodes = wrapped.getCodesAt(0);
    Assert.assertEquals('e', firstCodes[0]);
    Assert.assertEquals('ę', firstCodes[1]);
    Assert.assertEquals('ė', firstCodes[2]);
    Assert.assertEquals('r', firstCodes[3]);
    Assert.assertArrayEquals(new int[] {'t'}, wrapped.getCodesAt(1));
  }
}
