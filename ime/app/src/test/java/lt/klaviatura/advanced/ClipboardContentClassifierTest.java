package lt.klaviatura.advanced;

import com.anysoftkeyboard.AnySoftKeyboardRobolectricTestRunner;
import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AnySoftKeyboardRobolectricTestRunner.class)
public class ClipboardContentClassifierTest {

  @Test
  public void detectsStandaloneAndSmsOtpCodes() {
    final var standalone = ClipboardContentClassifier.classify("482915");
    Assert.assertEquals(ClipboardContentClassifier.Type.OTP, standalone.type);
    Assert.assertEquals("482915", standalone.value);

    final var hyphenated = ClipboardContentClassifier.classify("123-456");
    Assert.assertEquals(ClipboardContentClassifier.Type.OTP, hyphenated.type);
    Assert.assertEquals("123456", hyphenated.value);

    final var sms =
        ClipboardContentClassifier.classify(
            "Jūsų patvirtinimo kodas: 739201. Niekam jo neatskleiskite.");
    Assert.assertEquals(ClipboardContentClassifier.Type.OTP, sms.type);
    Assert.assertEquals("739201", sms.value);
  }

  @Test
  public void detectsUrlsEmailsAndPlainText() {
    final var url = ClipboardContentClassifier.classify("Nuoroda: https://baltboard.lt/docs.");
    Assert.assertEquals(ClipboardContentClassifier.Type.URL, url.type);
    Assert.assertEquals("https://baltboard.lt/docs", url.value);

    final var email = ClipboardContentClassifier.classify("Parašykite man į test@example.lt");
    Assert.assertEquals(ClipboardContentClassifier.Type.EMAIL, email.type);
    Assert.assertEquals("test@example.lt", email.value);

    final var plain = ClipboardContentClassifier.classify("Susitikime rytoj 14 valandą.");
    Assert.assertEquals(ClipboardContentClassifier.Type.PLAIN, plain.type);
    Assert.assertNull(plain.value);
  }
}
