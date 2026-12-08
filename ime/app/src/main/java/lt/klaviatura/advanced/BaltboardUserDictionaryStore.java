package lt.klaviatura.advanced;

import android.content.Context;
import android.text.TextUtils;
import androidx.annotation.NonNull;
import com.anysoftkeyboard.dictionaries.BTreeDictionary;
import com.anysoftkeyboard.dictionaries.ExternalDictionaryFactory;
import com.anysoftkeyboard.dictionaries.UserDictionary;
import com.anysoftkeyboard.dictionaries.content.AndroidUserDictionary;
import com.anysoftkeyboard.dictionaries.sqlite.FallbackUserDictionary;
import java.text.Collator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Reads and updates words stored in Baltboard's per-locale personal dictionaries. */
public final class BaltboardUserDictionaryStore {

  public static final int DEFAULT_WORD_FREQUENCY = 128;

  private BaltboardUserDictionaryStore() {}

  /** Single saved word entry paired with its dictionary locale and frequency. */
  public static final class SavedWord {
    @NonNull public final String word;
    @NonNull public final String locale;
    public final int frequency;

    public SavedWord(@NonNull String word, @NonNull String locale, int frequency) {
      this.word = word;
      this.locale = locale;
      this.frequency = frequency;
    }
  }

  private interface WordCollector {
    @NonNull
    List<SavedWord> getCollectedWords();
  }

  /** Returns enabled/known dictionary locales with Lithuanian and English ordered first. */
  @NonNull
  public static List<String> getAvailableLocales(@NonNull Context context) {
    final List<String> raw = new ArrayList<>();
    for (String locale : ExternalDictionaryFactory.getLocalesFromDictionaryAddOns(context)) {
      if (!TextUtils.isEmpty(locale) && !raw.contains(locale)) {
        raw.add(locale);
      }
    }
    final List<String> ordered = new ArrayList<>();
    if (raw.contains("lt")) ordered.add("lt");
    if (raw.contains("en")) ordered.add("en");
    for (String locale : raw) {
      if (!ordered.contains(locale)) ordered.add(locale);
    }
    if (ordered.isEmpty()) {
      ordered.add("lt");
      ordered.add("en");
    }
    return ordered;
  }

  /** Loads all saved personal dictionary words across available locales, sorted alphabetically. */
  @NonNull
  public static List<SavedWord> loadWords(@NonNull Context context) {
    final Context appContext = context.getApplicationContext();
    final List<SavedWord> words = new ArrayList<>();
    final Set<String> seen = new HashSet<>();
    for (String locale : getAvailableLocales(appContext)) {
      final InspectableUserDictionary dictionary = new InspectableUserDictionary(appContext, locale);
      try {
        dictionary.loadDictionary();
        for (SavedWord item : dictionary.getCollectedWords()) {
          final String key = locale + '\u0000' + item.word;
          if (seen.add(key)) {
            words.add(item);
          }
        }
      } finally {
        dictionary.close();
      }
    }
    final Collator collator = Collator.getInstance(Locale.forLanguageTag("lt"));
    collator.setStrength(Collator.SECONDARY);
    words.sort(
        (left, right) -> {
          final int primary = collator.compare(left.word, right.word);
          if (primary != 0) return primary;
          final int exact = left.word.compareTo(right.word);
          return exact != 0 ? exact : left.locale.compareTo(right.locale);
        });
    return words;
  }

  /** Adds or replaces a word in the personal dictionary for the specified locale. */
  public static void addWord(
      @NonNull Context context, @NonNull String locale, @NonNull String word, int frequency) {
    final String trimmed = word.trim();
    if (trimmed.isEmpty()) return;
    final UserDictionary dictionary = new UserDictionary(context.getApplicationContext(), locale);
    try {
      dictionary.loadDictionary();
      dictionary.deleteWord(trimmed);
      dictionary.addWord(trimmed, frequency);
    } finally {
      dictionary.close();
    }
  }

  /** Updates an existing word in the personal dictionary for the specified locale. */
  public static void updateWord(
      @NonNull Context context,
      @NonNull String locale,
      @NonNull String oldWord,
      @NonNull String newWord,
      int frequency) {
    final String trimmed = newWord.trim();
    if (trimmed.isEmpty()) return;
    final UserDictionary dictionary = new UserDictionary(context.getApplicationContext(), locale);
    try {
      dictionary.loadDictionary();
      dictionary.deleteWord(oldWord);
      if (!oldWord.equals(trimmed)) {
        dictionary.deleteWord(trimmed);
      }
      dictionary.addWord(trimmed, frequency);
    } finally {
      dictionary.close();
    }
  }

  /** Deletes a word from the personal dictionary for the specified locale. */
  public static void deleteWord(
      @NonNull Context context, @NonNull String locale, @NonNull String word) {
    final UserDictionary dictionary = new UserDictionary(context.getApplicationContext(), locale);
    try {
      dictionary.loadDictionary();
      dictionary.deleteWord(word);
    } finally {
      dictionary.close();
    }
  }

  private static final class InspectableUserDictionary extends UserDictionary {
    @NonNull private final String mLocale;

    InspectableUserDictionary(@NonNull Context context, @NonNull String locale) {
      super(context, locale);
      mLocale = locale;
    }

    @NonNull
    List<SavedWord> getCollectedWords() {
      final BTreeDictionary actual = getActualDictionary();
      if (actual instanceof WordCollector collector) {
        return collector.getCollectedWords();
      }
      return Collections.emptyList();
    }

    @NonNull
    @Override
    protected AndroidUserDictionary createAndroidUserDictionary(Context context, String locale) {
      return new InspectableAndroidUserDictionary(context, mLocale);
    }

    @NonNull
    @Override
    protected FallbackUserDictionary createFallbackUserDictionary(Context context, String locale) {
      return new InspectableFallbackUserDictionary(context, mLocale);
    }
  }

  private static final class InspectableAndroidUserDictionary extends AndroidUserDictionary
      implements WordCollector {
    @NonNull private final String mLocale;
    @NonNull private final List<SavedWord> mWords = new ArrayList<>();

    InspectableAndroidUserDictionary(Context context, @NonNull String locale) {
      super(context, locale);
      mLocale = locale;
    }

    @Override
    protected void readWordsFromActualStorage(WordReadListener listener) {
      mWords.clear();
      super.readWordsFromActualStorage(
          (word, frequency) -> {
            if (!TextUtils.isEmpty(word) && frequency > 0) {
              mWords.add(new SavedWord(word, mLocale, frequency));
            }
            return listener.onWordRead(word, frequency);
          });
    }

    @NonNull
    @Override
    public List<SavedWord> getCollectedWords() {
      return mWords;
    }
  }

  private static final class InspectableFallbackUserDictionary extends FallbackUserDictionary
      implements WordCollector {
    @NonNull private final String mLocale;
    @NonNull private final List<SavedWord> mWords = new ArrayList<>();

    InspectableFallbackUserDictionary(Context context, @NonNull String locale) {
      super(context, locale);
      mLocale = locale;
    }

    @Override
    protected void readWordsFromActualStorage(WordReadListener listener) {
      mWords.clear();
      super.readWordsFromActualStorage(
          (word, frequency) -> {
            if (!TextUtils.isEmpty(word) && frequency > 0) {
              mWords.add(new SavedWord(word, mLocale, frequency));
            }
            return listener.onWordRead(word, frequency);
          });
    }

    @NonNull
    @Override
    public List<SavedWord> getCollectedWords() {
      return mWords;
    }
  }
}
