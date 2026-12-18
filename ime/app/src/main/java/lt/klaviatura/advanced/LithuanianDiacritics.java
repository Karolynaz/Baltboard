package lt.klaviatura.advanced;

import androidx.annotation.NonNull;
import com.anysoftkeyboard.dictionaries.KeyCodesProvider;
import java.util.Locale;

/** Folds Lithuanian diacritics and augments dictionary lookup codes when restoring ąčęėįšųūž. */
public final class LithuanianDiacritics {
  private static final int MAX_CODES = 16;

  private LithuanianDiacritics() {}

  public static char foldChar(char ch) {
    return switch (Character.toLowerCase(ch)) {
      case 'ą' -> 'a';
      case 'č' -> 'c';
      case 'ę', 'ė' -> 'e';
      case 'į' -> 'i';
      case 'š' -> 's';
      case 'ų', 'ū' -> 'u';
      case 'ž' -> 'z';
      default -> Character.toLowerCase(ch);
    };
  }

  @NonNull
  public static String foldString(@NonNull CharSequence input) {
    final StringBuilder out = new StringBuilder(input.length());
    for (int i = 0; i < input.length(); i++) {
      out.append(foldChar(input.charAt(i)));
    }
    return out.toString().toLowerCase(Locale.ROOT);
  }

  @NonNull
  public static int[] diacriticAlternatives(int codePoint) {
    return switch (codePoint) {
      case 'a' -> new int[] {'ą'};
      case 'A' -> new int[] {'Ą'};
      case 'c' -> new int[] {'č'};
      case 'C' -> new int[] {'Č'};
      case 'e' -> new int[] {'ę', 'ė'};
      case 'E' -> new int[] {'Ę', 'Ė'};
      case 'ę' -> new int[] {'ė'};
      case 'Ę' -> new int[] {'Ė'};
      case 'ė' -> new int[] {'ę'};
      case 'Ė' -> new int[] {'Ę'};
      case 'i' -> new int[] {'į'};
      case 'I' -> new int[] {'Į'};
      case 's' -> new int[] {'š'};
      case 'S' -> new int[] {'Š'};
      case 'u' -> new int[] {'ų', 'ū'};
      case 'U' -> new int[] {'Ų', 'Ū'};
      case 'ų' -> new int[] {'ū'};
      case 'Ų' -> new int[] {'Ū'};
      case 'ū' -> new int[] {'ų'};
      case 'Ū' -> new int[] {'Ų'};
      case 'z' -> new int[] {'ž'};
      case 'Z' -> new int[] {'Ž'};
      default -> new int[0];
    };
  }

  /**
   * Returns true if {@code word} has the same folded base characters as {@code lowerTyped},
   * while differing in at least one Lithuanian diacritic.
   */
  public static boolean matchesFoldedDiacriticWord(
      @NonNull CharSequence lowerTyped,
      @NonNull char[] word,
      int wordOffset,
      int wordLength) {
    if (lowerTyped.length() == 0 || wordLength != lowerTyped.length()) {
      return false;
    }
    boolean hasDiacriticDifference = false;
    for (int i = 0; i < wordLength; i++) {
      final char typedChar = Character.toLowerCase(lowerTyped.charAt(i));
      final char dictChar = Character.toLowerCase(word[wordOffset + i]);
      if (typedChar == dictChar) continue;
      if (foldChar(typedChar) != foldChar(dictChar)) return false;
      hasDiacriticDifference = true;
    }
    return hasDiacriticDifference;
  }

  @NonNull
  public static KeyCodesProvider wrapForLookup(@NonNull KeyCodesProvider original) {
    return new KeyCodesProvider() {
      @Override
      public int codePointCount() {
        return original.codePointCount();
      }

      @Override
      public int[] getCodesAt(int index) {
        final int[] base = original.getCodesAt(index);
        if (base == null || base.length == 0) return base;
        final int[] extras = diacriticAlternatives(base[0]);
        if (extras.length == 0) return base;

        final int[] merged = new int[Math.min(MAX_CODES, base.length + extras.length)];
        int count = 0;
        merged[count++] = base[0];
        for (int extra : extras) {
          if (count < merged.length && !contains(merged, count, extra)) {
            merged[count++] = extra;
          }
        }
        for (int i = 1; i < base.length && count < merged.length; i++) {
          if (!contains(merged, count, base[i])) {
            merged[count++] = base[i];
          }
        }
        if (count == merged.length) return merged;
        final int[] trimmed = new int[count];
        System.arraycopy(merged, 0, trimmed, 0, count);
        return trimmed;
      }

      @Override
      public CharSequence getTypedWord() {
        return original.getTypedWord();
      }
    };
  }

  private static boolean contains(int[] values, int limit, int target) {
    for (int i = 0; i < limit; i++) {
      if (values[i] == target) return true;
    }
    return false;
  }
}
