package lt.klaviatura.advanced;

import android.content.Context;
import android.content.SharedPreferences;
import androidx.annotation.NonNull;
import androidx.core.util.Pair;
import com.anysoftkeyboard.prefs.GlobalPrefsBackup;
import com.anysoftkeyboard.prefs.backup.PrefItem;
import com.anysoftkeyboard.prefs.backup.PrefsProvider;
import com.anysoftkeyboard.prefs.backup.PrefsRoot;
import com.menny.android.anysoftkeyboard.R;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Exports and restores keyboard settings, dictionaries, AI prompts, and pinned clipboard snippets (excluding API keys). */
public final class BaltboardBackupManager {

  public static final String BACKUP_FILENAME = "BaltboardBackup.xml";

  private BaltboardBackupManager() {}

  @NonNull
  public static List<GlobalPrefsBackup.ProviderDetails> getBackupProviders(
      @NonNull Context context) {
    final List<GlobalPrefsBackup.ProviderDetails> providers =
        new ArrayList<>(GlobalPrefsBackup.getAllPrefsProviders(context));
    providers.add(
        new GlobalPrefsBackup.ProviderDetails(
            new BaltboardAiAndToolbarPrefsProvider(context),
            R.string.advanced_lt_backup_ai_toolbar_provider));
    providers.add(
        new GlobalPrefsBackup.ProviderDetails(
            new BaltboardPinnedClipboardPrefsProvider(context),
            R.string.advanced_lt_backup_pinned_clipboard_provider));
    return providers;
  }

  public static void exportBackup(
      @NonNull Context context,
      @NonNull List<GlobalPrefsBackup.ProviderDetails> providers,
      @NonNull Boolean[] enabled,
      @NonNull OutputStream outputStream) {
    GlobalPrefsBackup.backup(Pair.create(providers, enabled), outputStream).blockingSubscribe();
  }

  public static void restoreBackup(
      @NonNull Context context,
      @NonNull List<GlobalPrefsBackup.ProviderDetails> providers,
      @NonNull Boolean[] enabled,
      @NonNull InputStream inputStream) {
    GlobalPrefsBackup.restore(Pair.create(providers, enabled), inputStream).blockingSubscribe();
  }

  /** Backs up non-secret AI instructions, presets, and toolbar configuration. */
  static final class BaltboardAiAndToolbarPrefsProvider implements PrefsProvider {
    private static final String PROVIDER_ID = "baltboard_ai_and_toolbar";
    private final SharedPreferences mPrefs;

    BaltboardAiAndToolbarPrefsProvider(@NonNull Context context) {
      mPrefs =
          context.getSharedPreferences(AdvancedLtSettingsActivity.PREFS_NAME, Context.MODE_PRIVATE);
    }

    @Override
    public String providerId() {
      return PROVIDER_ID;
    }

    @Override
    public PrefsRoot getPrefsRoot() {
      PrefsRoot root = new PrefsRoot(1);
      for (Map.Entry<String, ?> entry : mPrefs.getAll().entrySet()) {
        String type = expectedType(entry.getKey());
        if (("string".equals(type) && entry.getValue() instanceof String)
            || ("bool".equals(type) && entry.getValue() instanceof Boolean)) {
          root.createChild().addValue("type", type).addValue(entry.getKey(), entry.getValue().toString());
        }
      }
      return root;
    }

    @Override
    public void storePrefsRoot(PrefsRoot prefsRoot) {
      if (prefsRoot.getVersion() != 1) return;
      final SharedPreferences.Editor edit = mPrefs.edit();
      for (PrefItem child : prefsRoot.getChildren()) {
        String type = child.getValue("type");
        for (Map.Entry<String, String> value : child.getValues()) {
          String key = value.getKey();
          String data = value.getValue();
          if (data == null || !expectedType(key).equals(type)) continue;
          if ("bool".equals(type) && ("true".equals(data) || "false".equals(data))) {
            edit.putBoolean(key, Boolean.parseBoolean(data));
          } else if ("string".equals(type)) {
            edit.putString(key, data);
          }
        }
      }
      edit.apply();
    }

    private static String expectedType(String key) {
      if (key.startsWith(AdvancedLtToolbarConfig.PREF_ENABLED_PREFIX)) {
        String action = key.substring(AdvancedLtToolbarConfig.PREF_ENABLED_PREFIX.length());
        if (AdvancedLtToolbarConfig.DEFAULT_LEFT_ORDER.contains(action)
            || AdvancedLtToolbarConfig.ACTION_UNDO.equals(action)) return "bool";
      }
      return switch (key) {
        case AdvancedLtSettingsActivity.PREF_AI_ENABLED,
            AdvancedLtSettingsActivity.PREF_AI_TRANSLATE_ENABLED,
            AdvancedLtAiPresets.PREF_ENABLED -> "bool";
        case AdvancedLtSettingsActivity.PREF_MODEL, "ai_model_openai", "ai_model_claude",
            "ai_model_grok", AdvancedLtSettingsActivity.PREF_PROMPT,
            AdvancedLtSettingsActivity.PREF_TRANSLATE_PROMPT, AdvancedLtSettingsActivity.PREF_PROVIDER,
            AdvancedLtAiPresets.PREF_SELECTED, AdvancedLtTranslateLanguages.PREF_SELECTED_LANGUAGES,
            AdvancedLtToolbarConfig.PREF_ORDER -> "string";
        default -> "unsupported";
      };
    }
  }

  /** Backs up and merges pinned/favorite clipboard templates only. */
  static final class BaltboardPinnedClipboardPrefsProvider implements PrefsProvider {
    private static final String PROVIDER_ID = "baltboard_pinned_clipboard";
    private final Context mContext;

    BaltboardPinnedClipboardPrefsProvider(@NonNull Context context) {
      mContext = context.getApplicationContext();
    }

    @Override
    public String providerId() {
      return PROVIDER_ID;
    }

    @Override
    public PrefsRoot getPrefsRoot() {
      final PrefsRoot root = new PrefsRoot(1);
      for (BaltboardClipboardStore.StoredEntry entry : BaltboardClipboardStore.readAll(mContext)) {
        if (entry.favorite) {
          root.createChild().addValue("text", entry.text);
        }
      }
      return root;
    }

    @Override
    public void storePrefsRoot(PrefsRoot prefsRoot) {
      final List<String> pinnedTexts = new ArrayList<>();
      for (PrefItem child : prefsRoot.getChildren()) {
        final String text = child.getValue("text");
        if (text != null && !text.isEmpty()) {
          pinnedTexts.add(text);
        }
      }
      if (!pinnedTexts.isEmpty()) {
        BaltboardClipboardStore.mergePinnedFromBackup(mContext, pinnedTexts);
      }
    }
  }
}
