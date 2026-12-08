package lt.klaviatura.advanced;

import android.content.Context;
import android.content.SharedPreferences;
import android.text.TextUtils;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Target languages supported by Baltboard's AI translation panel (24 EU languages + Ukrainian). */
public final class AdvancedLtTranslateLanguages {

  public static final String PREF_SELECTED_LANGUAGES = "ai_translate_languages";

  public static final class Language {
    @NonNull public final String code;
    @NonNull public final String nameLt;
    @NonNull public final String titleLt;
    @NonNull public final String nameEn;
    @NonNull public final String titleEn;
    @NonNull public final String englishName;

    public Language(
        @NonNull String code,
        @NonNull String nameLt,
        @NonNull String titleLt,
        @NonNull String nameEn,
        @NonNull String titleEn,
        @NonNull String englishName) {
      this.code = code;
      this.nameLt = nameLt;
      this.titleLt = titleLt;
      this.nameEn = nameEn;
      this.titleEn = titleEn;
      this.englishName = englishName;
    }

    @NonNull
    public String name(boolean lithuanian) {
      return lithuanian ? nameLt : nameEn;
    }

    @NonNull
    public String headerTitle(boolean lithuanian) {
      return lithuanian ? titleLt : titleEn;
    }
  }

  public static final List<Language> ALL =
      Collections.unmodifiableList(
          Arrays.asList(
              new Language(
                  "en",
                  "Anglų",
                  "Vertimas į anglų kalbą",
                  "English",
                  "Translate to English",
                  "English"),
              new Language(
                  "de",
                  "Vokiečių",
                  "Vertimas į vokiečių kalbą",
                  "German",
                  "Translate to German",
                  "German"),
              new Language(
                  "fr",
                  "Prancūzų",
                  "Vertimas į prancūzų kalbą",
                  "French",
                  "Translate to French",
                  "French"),
              new Language(
                  "it",
                  "Italų",
                  "Vertimas į italų kalbą",
                  "Italian",
                  "Translate to Italian",
                  "Italian"),
              new Language(
                  "es",
                  "Ispanų",
                  "Vertimas į ispanų kalbą",
                  "Spanish",
                  "Translate to Spanish",
                  "Spanish"),
              new Language(
                  "uk",
                  "Ukrainiečių",
                  "Vertimas į ukrainiečių kalbą",
                  "Ukrainian",
                  "Translate to Ukrainian",
                  "Ukrainian"),
              new Language(
                  "lt",
                  "Lietuvių",
                  "Vertimas į lietuvių kalbą",
                  "Lithuanian",
                  "Translate to Lithuanian",
                  "Lithuanian"),
              new Language(
                  "ga", "Airių", "Vertimas į airių kalbą", "Irish", "Translate to Irish", "Irish"),
              new Language(
                  "bg",
                  "Bulgarų",
                  "Vertimas į bulgarų kalbą",
                  "Bulgarian",
                  "Translate to Bulgarian",
                  "Bulgarian"),
              new Language(
                  "cs", "Čekų", "Vertimas į čekų kalbą", "Czech", "Translate to Czech", "Czech"),
              new Language(
                  "da", "Danų", "Vertimas į danų kalbą", "Danish", "Translate to Danish", "Danish"),
              new Language(
                  "et",
                  "Estų",
                  "Vertimas į estų kalbą",
                  "Estonian",
                  "Translate to Estonian",
                  "Estonian"),
              new Language(
                  "el",
                  "Graikų",
                  "Vertimas į graikų kalbą",
                  "Greek",
                  "Translate to Greek",
                  "Greek"),
              new Language(
                  "hr",
                  "Kroatų",
                  "Vertimas į kroatų kalbą",
                  "Croatian",
                  "Translate to Croatian",
                  "Croatian"),
              new Language(
                  "lv",
                  "Latvių",
                  "Vertimas į latvių kalbą",
                  "Latvian",
                  "Translate to Latvian",
                  "Latvian"),
              new Language(
                  "pl",
                  "Lenkų",
                  "Vertimas į lenkų kalbą",
                  "Polish",
                  "Translate to Polish",
                  "Polish"),
              new Language(
                  "mt",
                  "Maltiečių",
                  "Vertimas į maltiečių kalbą",
                  "Maltese",
                  "Translate to Maltese",
                  "Maltese"),
              new Language(
                  "nl",
                  "Olandų",
                  "Vertimas į olandų kalbą",
                  "Dutch",
                  "Translate to Dutch",
                  "Dutch"),
              new Language(
                  "pt",
                  "Portugalų",
                  "Vertimas į portugalų kalbą",
                  "Portuguese",
                  "Translate to Portuguese",
                  "Portuguese"),
              new Language(
                  "ro",
                  "Rumunų",
                  "Vertimas į rumunų kalbą",
                  "Romanian",
                  "Translate to Romanian",
                  "Romanian"),
              new Language(
                  "sk",
                  "Slovakų",
                  "Vertimas į slovakų kalbą",
                  "Slovak",
                  "Translate to Slovak",
                  "Slovak"),
              new Language(
                  "sl",
                  "Slovėnų",
                  "Vertimas į slovėnų kalbą",
                  "Slovenian",
                  "Translate to Slovenian",
                  "Slovenian"),
              new Language(
                  "fi",
                  "Suomių",
                  "Vertimas į suomių kalbą",
                  "Finnish",
                  "Translate to Finnish",
                  "Finnish"),
              new Language(
                  "sv",
                  "Švedų",
                  "Vertimas į švedų kalbą",
                  "Swedish",
                  "Translate to Swedish",
                  "Swedish"),
              new Language(
                  "hu",
                  "Vengrų",
                  "Vertimas į vengrų kalbą",
                  "Hungarian",
                  "Translate to Hungarian",
                  "Hungarian")));

  private static final List<String> DEFAULT_SELECTED_CODES =
      Arrays.asList("en", "de", "fr", "it", "es");

  private AdvancedLtTranslateLanguages() {}

  private static SharedPreferences prefs(@NonNull Context context) {
    return context.getSharedPreferences(AdvancedLtSettingsActivity.PREFS_NAME, Context.MODE_PRIVATE);
  }

  @NonNull
  public static Set<String> getSelectedCodes(@NonNull Context context) {
    final String raw = prefs(context).getString(PREF_SELECTED_LANGUAGES, null);
    if (raw == null) return new LinkedHashSet<>(DEFAULT_SELECTED_CODES);
    final Set<String> selected = new LinkedHashSet<>();
    for (String token : raw.split(",")) {
      final String trimmed = token.trim();
      if (findByCode(trimmed) != null) selected.add(trimmed);
    }
    return selected.isEmpty() ? new LinkedHashSet<>(Collections.singletonList("en")) : selected;
  }

  public static boolean setLanguageSelected(
      @NonNull Context context, @NonNull String code, boolean selected) {
    if (findByCode(code) == null) return false;
    final Set<String> codes = getSelectedCodes(context);
    if (!selected) {
      if (codes.size() <= 1 && codes.contains(code)) {
        return false;
      }
      codes.remove(code);
    } else {
      codes.add(code);
    }
    prefs(context).edit().putString(PREF_SELECTED_LANGUAGES, TextUtils.join(",", codes)).apply();
    return true;
  }

  @NonNull
  public static List<Language> getSelectedLanguages(@NonNull Context context) {
    final Set<String> selectedCodes = getSelectedCodes(context);
    final List<Language> result = new ArrayList<>();
    for (Language lang : ALL) {
      if (selectedCodes.contains(lang.code)) {
        result.add(lang);
      }
    }
    if (result.isEmpty()) {
      result.add(ALL.get(0));
    }
    return result;
  }

  @NonNull
  public static Language getDefaultLanguage(@NonNull Context context) {
    final List<Language> selected = getSelectedLanguages(context);
    for (Language lang : selected) {
      if ("en".equals(lang.code)) return lang;
    }
    return selected.get(0);
  }

  @Nullable
  public static Language findByCode(@Nullable String code) {
    if (code == null) return null;
    for (Language lang : ALL) {
      if (lang.code.equals(code)) return lang;
    }
    return null;
  }

  @NonNull
  public static String buildPrompt(
      @NonNull Language language, @Nullable String customTranslatePrompt) {
    final String custom = customTranslatePrompt == null ? "" : customTranslatePrompt.trim();
    if ("en".equals(language.code)) {
      final String body = custom.isEmpty() ? GeminiClient.DEFAULT_TRANSLATE_PROMPT : custom;
      return "Task: translate the supplied text into English.\n" + body;
    }
    if (!custom.isEmpty() && !GeminiClient.DEFAULT_TRANSLATE_PROMPT.equals(custom)) {
      return "Task: translate the supplied text into "
          + language.englishName
          + " (output ONLY in "
          + language.englishName
          + ").\n"
          + custom;
    }
    return "Translate the supplied text into natural, fluent "
        + language.englishName
        + ". Convey what the writer means in context rather than translating word for word. "
        + "Preserve the meaning, facts, names, tone, intent, level of formality and paragraph breaks. "
        + "Output ONLY in "
        + language.englishName
        + ". Do not invent information, omit details, answer questions in the text or add explanations. "
        + "If the text is already natural "
        + language.englishName
        + ", return it unchanged.";
  }
}
