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

/** Configurable quick AI rewrite actions exposed in the AI panel header dropdown and settings. */
public final class AdvancedLtAiPresets {

  public static final String PREF_ENABLED = "ai_presets_enabled";
  public static final String PREF_SELECTED = "ai_selected_presets";
  public static final String PRESET_SPELLING = "spelling";

  public static final class Preset {
    @NonNull public final String id;
    @NonNull public final String labelLt;
    @NonNull public final String labelEn;
    @NonNull public final String prompt;
    public final boolean isTranslation;

    public Preset(
        @NonNull String id,
        @NonNull String labelLt,
        @NonNull String labelEn,
        @NonNull String prompt,
        boolean isTranslation) {
      this.id = id;
      this.labelLt = labelLt;
      this.labelEn = labelEn;
      this.prompt = prompt;
      this.isTranslation = isTranslation;
    }

    @NonNull
    public String label(boolean lithuanian) {
      return lithuanian ? labelLt : labelEn;
    }
  }

  public static final List<Preset> ALL =
      Collections.unmodifiableList(
          Arrays.asList(
              new Preset(
                  PRESET_SPELLING,
                  "Taisyti klaidas",
                  "Fix errors",
                  GeminiClient.DEFAULT_PROMPT,
                  false),
              new Preset(
                  "shorten",
                  "Sutrumpinti",
                  "Shorten",
                  "Make the supplied text concise and clear while preserving the meaning and language. Output only the shortened text.",
                  false),
              new Preset(
                  "formal",
                  "Formalus tonas",
                  "Formal tone",
                  "Rewrite the supplied text in a polite, formal, professional tone in the same language. Output only the rewritten text.",
                  false),
              new Preset(
                  "friendly",
                  "Draugiškas tonas",
                  "Friendly tone",
                  "Rewrite the supplied text in a warm, natural, friendly tone in the same language. Output only the rewritten text.",
                  false),
              new Preset(
                  "bullets",
                  "Paversti sąrašu",
                  "Bullet points",
                  "Organize the supplied text into clear bullet points in the same language without losing details. Output only the list.",
                  false)));

  private static final List<String> DEFAULT_SELECTED =
      Arrays.asList(PRESET_SPELLING, "shorten", "formal");

  private AdvancedLtAiPresets() {}

  private static SharedPreferences prefs(@NonNull Context context) {
    return context.getSharedPreferences(AdvancedLtSettingsActivity.PREFS_NAME, Context.MODE_PRIVATE);
  }

  public static boolean isEnabled(@NonNull Context context) {
    return prefs(context).getBoolean(PREF_ENABLED, true);
  }

  public static void setEnabled(@NonNull Context context, boolean enabled) {
    prefs(context).edit().putBoolean(PREF_ENABLED, enabled).apply();
  }

  @NonNull
  public static Set<String> getSelectedIds(@NonNull Context context) {
    final String raw = prefs(context).getString(PREF_SELECTED, null);
    if (raw == null) return new LinkedHashSet<>(DEFAULT_SELECTED);
    final Set<String> selected = new LinkedHashSet<>();
    for (String token : raw.split(",")) {
      final String trimmed = token.trim();
      if (findById(trimmed) != null) selected.add(trimmed);
    }
    selected.add(PRESET_SPELLING);
    return selected;
  }

  public static void setPresetSelected(
      @NonNull Context context, @NonNull String presetId, boolean selected) {
    if (PRESET_SPELLING.equals(presetId)) return;
    final Set<String> ids = getSelectedIds(context);
    if (selected) ids.add(presetId);
    else ids.remove(presetId);
    ids.add(PRESET_SPELLING);
    prefs(context).edit().putString(PREF_SELECTED, TextUtils.join(",", ids)).apply();
  }

  @NonNull
  public static List<Preset> getSelectedPresets(@NonNull Context context) {
    final Set<String> selectedIds = getSelectedIds(context);
    final List<Preset> result = new ArrayList<>();
    for (Preset preset : ALL) {
      if (PRESET_SPELLING.equals(preset.id) || selectedIds.contains(preset.id)) {
        result.add(preset);
      }
    }
    return result;
  }

  @Nullable
  public static Preset findById(@Nullable String id) {
    if (id == null) return null;
    for (Preset preset : ALL) {
      if (preset.id.equals(id)) return preset;
    }
    return null;
  }
}
