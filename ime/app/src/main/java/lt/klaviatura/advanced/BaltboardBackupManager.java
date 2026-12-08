package lt.klaviatura.advanced;

import android.content.Context;
import android.content.SharedPreferences;
import androidx.annotation.NonNull;
import androidx.core.util.Pair;
import com.anysoftkeyboard.prefs.GlobalPrefsBackup;
import com.anysoftkeyboard.prefs.RxSharedPrefs;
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
      return filterSafeItems(new RxSharedPrefs.SharedPrefsProvider(mPrefs).getPrefsRoot());
    }

    @Override
    public void storePrefsRoot(PrefsRoot prefsRoot) {
      new RxSharedPrefs.SharedPrefsProvider(mPrefs).storePrefsRoot(filterSafeItems(prefsRoot));
    }

    private static PrefsRoot filterSafeItems(PrefsRoot source) {
      final PrefsRoot filtered = new PrefsRoot(source.getVersion());
      for (PrefItem child : source.getChildren()) {
        boolean allowed = true;
        for (Map.Entry<String, String> value : child.getValues()) {
          if (!"type".equals(value.getKey()) && !isAllowedKey(value.getKey())) {
            allowed = false;
            break;
          }
        }
        if (!allowed) continue;
        final PrefItem copy = filtered.createChild();
        for (Map.Entry<String, String> value : child.getValues()) {
          copy.addValue(value.getKey(), value.getValue());
        }
        for (PrefItem grandChild : child.getChildren()) {
          final PrefItem gcCopy = copy.createChild();
          for (Map.Entry<String, String> value : grandChild.getValues()) {
            gcCopy.addValue(value.getKey(), value.getValue());
          }
        }
      }
      return filtered;
    }

    private static boolean isAllowedKey(@NonNull String key) {
      final String lower = key.toLowerCase(java.util.Locale.ROOT);
      return !lower.contains("secret") && !lower.contains("api_key") && !lower.contains("token");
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
