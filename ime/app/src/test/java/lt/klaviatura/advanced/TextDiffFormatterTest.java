package lt.klaviatura.advanced;

import android.text.Spanned;
import android.text.style.StrikethroughSpan;
import android.text.style.StyleSpan;
import com.anysoftkeyboard.AnySoftKeyboardRobolectricTestRunner;
import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AnySoftKeyboardRobolectricTestRunner.class)
public class TextDiffFormatterTest {

  @Test
  public void highlightsDeletedAndAddedWordsWithSpans() {
    final CharSequence formatted =
        TextDiffFormatter.formatDiff("Aš einu į namą", "Aš einu į namus", false);
    Assert.assertTrue(formatted instanceof Spanned);
    final Spanned spanned = (Spanned) formatted;
    final String text = spanned.toString();
    Assert.assertTrue(text.contains("namą"));
    Assert.assertTrue(text.contains("namus"));
    Assert.assertEquals(
        1, spanned.getSpans(0, text.length(), StrikethroughSpan.class).length);
    Assert.assertEquals(1, spanned.getSpans(0, text.length(), StyleSpan.class).length);
  }

  @Test
  public void unchangedTextReturnsPlainString() {
    Assert.assertEquals("Sveiki", TextDiffFormatter.formatDiff("Sveiki", "Sveiki", true));
  }
}
