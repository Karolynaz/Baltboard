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
        .putString("unrecognized_field", "PRIVATE_CONTROL")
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
    Assert.assertFalse(xml.contains("PRIVATE_CONTROL"));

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

  @Test public void importIgnoresUnknownKeysAndWrongTypesWithoutClearingLocalState() {
    Context context = getApplicationContext();
    var prefs = context.getSharedPreferences(AdvancedLtSettingsActivity.PREFS_NAME, 0);
    prefs.edit().putString("private", "keep").putBoolean(AdvancedLtAiPresets.PREF_ENABLED, true).apply();
    var provider = new BaltboardBackupManager.BaltboardAiAndToolbarPrefsProvider(context);
    var root = new com.anysoftkeyboard.prefs.backup.PrefsRoot(1);
    root.createChild().addValue("type", "string").addValue("private", "overwrite");
    root.createChild().addValue("type", "string").addValue(AdvancedLtAiPresets.PREF_ENABLED, "oops");
    root.createChild().addValue("type", "string").addValue("toolbar_left_order", "voice,ai");
    provider.storePrefsRoot(root);
    Assert.assertEquals("keep", prefs.getString("private", ""));
    Assert.assertTrue(prefs.getBoolean(AdvancedLtAiPresets.PREF_ENABLED, false));
    Assert.assertEquals("voice", AdvancedLtToolbarConfig.getLeftOrder(context).get(0));
  }

  @Test public void legacyClipsKeepIdentityAcrossReorderingAndRepeatedImports() {
    Context context = getApplicationContext();
    context.getSharedPreferences("advanced_lt_clipboard_history", 0).edit()
        .putString("entries", "[\"temp\", {\"text\":\"B\",\"favorite\":true}]").apply();
    var original = BaltboardClipboardStore.readAll(context).get(1);
    BaltboardClipboardStore.changePinned(context, null, "A");
    Assert.assertTrue(BaltboardClipboardStore.changePinned(context, original, "B2"));
    Assert.assertFalse(BaltboardClipboardStore.changePinned(context, original, null));
    var entries = BaltboardClipboardStore.readAll(context);
    Assert.assertEquals("A", entries.get(0).text);
    Assert.assertEquals(original.id, entries.get(2).id);
    BaltboardClipboardStore.mergePinnedFromBackup(context, List.of("C"));
    Assert.assertTrue(BaltboardClipboardStore.changePinned(context, entries.get(2), null));
    Assert.assertEquals("A", BaltboardClipboardStore.readAll(context).get(1).text);
    Assert.assertFalse(BaltboardClipboardStore.changePinned(context, entries.get(2), "B3"));
  }

  @Test public void mergeMatchesCanonicalTextWithoutChangingOriginalSpelling() {
    Context context = getApplicationContext();
    var entry = new BaltboardClipboardStore.StoredEntry("ą\r\nž", false);
    BaltboardClipboardStore.writeAll(context, List.of(entry));
    for (int i = 0; i < 2; i++) {
      BaltboardClipboardStore.mergePinnedFromBackup(context, List.of("a\u0328\nž", "ą\nž"));
    }
    var entries = BaltboardClipboardStore.readAll(context);
    Assert.assertEquals(1, entries.size());
    Assert.assertEquals(entry.text, entries.get(0).text);
    Assert.assertTrue(entries.get(0).favorite);
  }

  @Test public void keyboardSnapshotDoesNotUndoConcurrentSnippetEdits() {
    Context context = getApplicationContext();
    var old = new BaltboardClipboardStore.StoredEntry("B", true);
    BaltboardClipboardStore.writeAll(context, List.of(old));
    Assert.assertTrue(BaltboardClipboardStore.changePinned(context, old, "B2"));
    BaltboardClipboardStore.mergePinnedFromBackup(context, List.of("C"));
    var result = BaltboardClipboardStore.saveHistory(context, java.util.Map.of("B", old),
        List.of("A", "B"), java.util.Set.of("B"));
    Assert.assertEquals(3, result.size());
    Assert.assertEquals("A", result.get(0).text);
    Assert.assertEquals("C", result.get(1).text);
    Assert.assertEquals("B2", result.get(2).text);
    Assert.assertEquals(old.id, result.get(2).id);
  }
}
