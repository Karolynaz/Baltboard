package lt.klaviatura.advanced;

import android.content.Context;
import android.content.SharedPreferences;
import android.text.TextUtils;
import androidx.annotation.NonNull;
import com.anysoftkeyboard.devicespecific.ClipboardV11;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Reads and edits persisted clipboard history and pinned text snippets. */
public final class BaltboardClipboardStore {

  public static final class StoredEntry {
    @NonNull public String text;
    public boolean favorite;

    public StoredEntry(@NonNull String text, boolean favorite) {
      this.text = text;
      this.favorite = favorite;
    }
  }

  private BaltboardClipboardStore() {}

  private static SharedPreferences prefs(@NonNull Context context) {
    return context.getSharedPreferences(ClipboardV11.HISTORY_PREFS_NAME, Context.MODE_PRIVATE);
  }

  @NonNull
  public static List<StoredEntry> readAll(@NonNull Context context) {
    final String raw = prefs(context).getString(ClipboardV11.HISTORY_PREFS_KEY, "[]");
    final List<StoredEntry> result = new ArrayList<>();
    final Set<String> seen = new HashSet<>();
    try {
      final JSONArray array = new JSONArray(raw);
      for (int i = 0; i < array.length(); i++) {
        final JSONObject obj = array.optJSONObject(i);
        final String text = obj == null ? array.optString(i, "") : obj.optString("text", "");
        if (!TextUtils.isEmpty(text) && seen.add(normalize(text))) {
          result.add(new StoredEntry(text, obj != null && obj.optBoolean("favorite", false)));
        }
      }
    } catch (JSONException ignored) {
      return Collections.emptyList();
    }
    return result;
  }

  public static void writeAll(@NonNull Context context, @NonNull List<StoredEntry> entries) {
    final JSONArray array = new JSONArray();
    final Set<String> seen = new HashSet<>();
    for (StoredEntry entry : entries) {
      if (TextUtils.isEmpty(entry.text) || !seen.add(normalize(entry.text))) continue;
      final JSONObject obj = new JSONObject();
      try {
        obj.put("text", entry.text);
        obj.put("favorite", entry.favorite);
      } catch (JSONException e) {
        throw new IllegalStateException(e);
      }
      array.put(obj);
    }
    final SharedPreferences p = prefs(context);
    final long nextVersion = p.getLong(ClipboardV11.SNIPPETS_VERSION_KEY, 0L) + 1L;
    p.edit()
        .putString(ClipboardV11.HISTORY_PREFS_KEY, array.toString())
        .putLong(ClipboardV11.SNIPPETS_VERSION_KEY, nextVersion)
        .apply();
  }

  public static void addOrUpdatePinned(
      @NonNull Context context, int existingHistoryIndex, @NonNull String newText) {
    if (TextUtils.isEmpty(newText)) return;
    final List<StoredEntry> all = readAll(context);
    if (existingHistoryIndex >= 0 && existingHistoryIndex < all.size()) {
      all.set(existingHistoryIndex, new StoredEntry(newText, true));
    } else {
      all.add(0, new StoredEntry(newText, true));
    }
    writeAll(context, all);
  }

  public static void mergePinnedFromBackup(
      @NonNull Context context, @NonNull List<String> pinnedTexts) {
    final List<StoredEntry> existing = readAll(context);
    final Set<String> existingNorms = new HashSet<>();
    for (StoredEntry entry : existing) {
      if (pinnedTexts.contains(entry.text)) {
        entry.favorite = true;
      }
      existingNorms.add(normalize(entry.text));
    }
    for (int i = pinnedTexts.size() - 1; i >= 0; i--) {
      final String text = pinnedTexts.get(i);
      if (!TextUtils.isEmpty(text) && existingNorms.add(normalize(text))) {
        existing.add(0, new StoredEntry(text, true));
      }
    }
    writeAll(context, existing);
  }

  private static String normalize(@NonNull String text) {
    return Normalizer.normalize(text.replace("\r\n", "\n"), Normalizer.Form.NFC);
  }
}
