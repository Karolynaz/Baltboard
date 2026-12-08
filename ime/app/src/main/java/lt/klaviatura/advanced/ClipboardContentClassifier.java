package lt.klaviatura.advanced;

import android.text.TextUtils;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Classifies copied clipboard text into OTP codes, URLs, emails, or plain text. */
public final class ClipboardContentClassifier {

  public enum Type {
    OTP,
    URL,
    EMAIL,
    PLAIN
  }

  public static final class Classification {
    @NonNull public final Type type;
    @Nullable public final String value;

    public Classification(@NonNull Type type, @Nullable String value) {
      this.type = type;
      this.value = value;
    }
  }

  private static final Pattern STANDALONE_OTP =
      Pattern.compile("^\\s*(\\d{4,8}|\\d{3}[\\s-]\\d{3}|\\d{4}[\\s-]\\d{4})\\s*$");
  private static final Pattern OTP_KEYWORD =
      Pattern.compile(
          "(?i)\\b(otp|pin|code|kodas|kodu|patvirtin\\w*|verif\\w*|passcode|2fa|auth\\w*|prisijung\\w*|saugos|vienkart\\w*)\\b");
  private static final Pattern EMBEDDED_OTP =
      Pattern.compile("(?<!\\d)(\\d{4,8}|\\d{3}[\\s-]\\d{3})(?!\\d)");
  private static final Pattern YEAR_DATE =
      Pattern.compile("\\b(19|20)\\d{2}[-./]\\d{1,2}[-./]\\d{1,2}\\b");
  private static final Pattern URL_PATTERN =
      Pattern.compile("(?i)\\b((?:https?://|www\\.)[^\\s<>\"'()]+)");
  private static final Pattern EMAIL_PATTERN =
      Pattern.compile("\\b([A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,})\\b");

  private ClipboardContentClassifier() {}

  @NonNull
  public static Classification classify(@Nullable CharSequence input) {
    if (TextUtils.isEmpty(input)) return new Classification(Type.PLAIN, null);
    final String text = input.toString().trim();
    if (text.isEmpty()) return new Classification(Type.PLAIN, null);

    final Matcher standalone = STANDALONE_OTP.matcher(text);
    if (standalone.matches()) {
      final String digits = standalone.group(1).replaceAll("[\\s-]+", "");
      return new Classification(Type.OTP, digits);
    }

    if (text.length() <= 300 && OTP_KEYWORD.matcher(text).find()) {
      final String withoutDates = YEAR_DATE.matcher(text).replaceAll(" ");
      final Matcher embedded = EMBEDDED_OTP.matcher(withoutDates);
      while (embedded.find()) {
        final String candidate = embedded.group(1).replaceAll("[\\s-]+", "");
        if (candidate.length() >= 4 && candidate.length() <= 8) {
          return new Classification(Type.OTP, candidate);
        }
      }
    }

    final Matcher url = URL_PATTERN.matcher(text);
    if (url.find()) {
      String found = url.group(1);
      while (found.length() > 1
          && (found.endsWith(".")
              || found.endsWith(",")
              || found.endsWith(";")
              || found.endsWith("!")
              || found.endsWith("?"))) {
        found = found.substring(0, found.length() - 1);
      }
      if (!found.toLowerCase(java.util.Locale.ROOT).startsWith("http")) {
        found = "https://" + found;
      }
      return new Classification(Type.URL, found);
    }

    final Matcher email = EMAIL_PATTERN.matcher(text);
    if (email.find()) {
      return new Classification(Type.EMAIL, email.group(1));
    }

    return new Classification(Type.PLAIN, null);
  }
}
