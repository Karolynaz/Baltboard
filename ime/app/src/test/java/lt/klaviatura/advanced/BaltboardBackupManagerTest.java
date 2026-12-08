package lt.klaviatura.advanced;

import static androidx.test.core.app.ApplicationProvider.getApplicationContext;

import android.content.Context;
import com.anysoftkeyboard.AnySoftKeyboardRobolectricTestRunner;
import com.anysoftkeyboard.prefs.GlobalPrefsBackup;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AnySoftKeyboardRobolectricTestRunner.class)
public class BaltboardBackupManagerTest {

  @Test
  public void exportsAndRestoresPromptsToolbarAndPinnedClipboardWithoutSecrets()
      throws Exception {
    final Context context = getApplicationContext();
    context
        .getSharedPreferences(AdvancedLtSettingsActivity.PREFS_NAME, Context.MODE_PRIVATE)
        .edit()
        .putString(AdvancedLtSettingsActivity.PREF_PROMPT, "Custom LT prompt")
        .putBoolean(AdvancedLtAiPresets.PREF_ENABLED, true)
        .putString("secret_fake_api_key", "MUST_NOT_BE_EXPORTED")
        .apply();
    AdvancedLtToolbarConfig.setEnabled(context, AdvancedLtToolbarConfig.ACTION_VOICE, true);
    BaltboardClipboardStore.writeAll(
        context,
        Arrays.asList(
            new BaltboardClipboardStore.StoredEntry("Pinned snippet", true),
            new BaltboardClipboardStore.StoredEntry("Unpinned temp", false)));

    final List<GlobalPrefsBackup.ProviderDetails> providers =
        BaltboardBackupManager.getBackupProviders(context);
    final Boolean[] all = new Boolean[providers.size()];
    Arrays.fill(all, true);

    final ByteArrayOutputStream out = new ByteArrayOutputStream();
    BaltboardBackupManager.exportBackup(context, providers, all, out);
    final String xml = out.toString(StandardCharsets.UTF_8);

    Assert.assertTrue(xml.contains("Custom LT prompt"));
    Assert.assertTrue(xml.contains("Pinned snippet"));
    Assert.assertFalse(xml.contains("Unpinned temp"));
    Assert.assertFalse(xml.contains("MUST_NOT_BE_EXPORTED"));

    // Wipe local state then restore from XML
    context
        .getSharedPreferences(AdvancedLtSettingsActivity.PREFS_NAME, Context.MODE_PRIVATE)
        .edit()
        .clear()
        .apply();
    BaltboardClipboardStore.writeAll(context, List.of());

    BaltboardBackupManager.restoreBackup(
        context, providers, all, new ByteArrayInputStream(out.toByteArray()));

    Assert.assertEquals(
        "Custom LT prompt",
        context
            .getSharedPreferences(AdvancedLtSettingsActivity.PREFS_NAME, Context.MODE_PRIVATE)
            .getString(AdvancedLtSettingsActivity.PREF_PROMPT, ""));
    Assert.assertTrue(
        AdvancedLtToolbarConfig.isEnabled(context, AdvancedLtToolbarConfig.ACTION_VOICE));
    final List<BaltboardClipboardStore.StoredEntry> restoredClips =
        BaltboardClipboardStore.readAll(context);
    Assert.assertEquals(1, restoredClips.size());
    Assert.assertEquals("Pinned snippet", restoredClips.get(0).text);
    Assert.assertTrue(restoredClips.get(0).favorite);
  }
}
