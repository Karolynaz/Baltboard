package lt.klaviatura.advanced;

import android.content.Context;
import android.content.SharedPreferences;
import android.text.TextUtils;
import androidx.annotation.NonNull;
import com.anysoftkeyboard.devicespecific.ClipboardV11;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Reads and edits persisted clipboard history and pinned text snippets. */
public final class BaltboardClipboardStore {

  public static final class StoredEntry {
    @NonNull public final String id;
    @NonNull public final String text;
    public boolean favorite;

    public StoredEntry(@NonNull String text, boolean favorite) {
      this(UUID.randomUUID().toString(), text, favorite);
    }

    public StoredEntry(String id, String text, boolean favorite) {
      this.id = id;
      this.text = text;
      this.favorite = favorite;
    }
  }

  private BaltboardClipboardStore() {}

  private static SharedPreferences prefs(@NonNull Context context) {
    return context.getSharedPreferences(ClipboardV11.HISTORY_PREFS_NAME, Context.MODE_PRIVATE);
  }

  @NonNull
  public static synchronized List<StoredEntry> readAll(@NonNull Context context) {
    final String raw = prefs(context).getString(ClipboardV11.HISTORY_PREFS_KEY, "[]");
    final List<StoredEntry> result = new ArrayList<>();
    final Map<String, StoredEntry> seen = new HashMap<>();
    final Set<String> ids = new HashSet<>();
    boolean migrate = false;
    try {
      final JSONArray array = new JSONArray(raw);
      for (int i = 0; i < array.length(); i++) {
        final JSONObject obj = array.optJSONObject(i);
        final String text = obj == null ? array.optString(i, "") : obj.optString("text", "");
        if (TextUtils.isEmpty(text)) continue;
        final boolean favorite = obj != null && obj.optBoolean("favorite");
        String key = normalize(text);
        StoredEntry previous = seen.get(key);
        if (previous != null) {
          previous.favorite |= favorite;
          migrate = true;
          continue;
        }
        String id = obj == null ? "" : obj.optString("id", "");
        if (id.isEmpty() || !ids.add(id)) {
          id = UUID.randomUUID().toString();
          ids.add(id);
          migrate = true;
        }
        StoredEntry entry = new StoredEntry(id, text, favorite);
        result.add(entry);
        seen.put(key, entry);
      }
    } catch (JSONException ignored) {
      return new ArrayList<>();
    }
    if (migrate) writeAll(context, result);
    return result;
  }

  public static synchronized void writeAll(@NonNull Context context, @NonNull List<StoredEntry> entries) {
    final JSONArray array = new JSONArray();
    final Set<String> seen = new HashSet<>();
    for (StoredEntry entry : entries) {
      if (TextUtils.isEmpty(entry.text) || !seen.add(normalize(entry.text))) continue;
      final JSONObject obj = new JSONObject();
      try {
        obj.put("id", entry.id);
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

  /** A null replacement deletes only the exact revision opened by the editor. */
  public static synchronized boolean changePinned(
      Context context, StoredEntry original, String replacement) {
    return changeEntry(context, original, replacement, true);
  }

  public static synchronized boolean updateHistoryEntry(
      Context context, StoredEntry original, String replacement) {
    return changeEntry(context, original, replacement, original.favorite);
  }

  private static boolean changeEntry(
      Context context, StoredEntry original, String replacement, boolean favorite) {
    List<StoredEntry> entries = readAll(context);
    int target = -1;
    for (int i = 0; i < entries.size(); i++) {
      StoredEntry entry = entries.get(i);
      if (original != null && entry.id.equals(original.id)) {
        if (!sameRevision(original, entry)) return false;
        target = i;
      }
    }
    if (original != null && target < 0) return false;
    if (replacement == null) {
      if (target < 0) return false;
      entries.remove(target);
    } else {
      if (replacement.isBlank()) return false;
      String key = normalize(replacement);
      for (StoredEntry entry : entries) {
        if (normalize(entry.text).equals(key) && (original == null || !entry.id.equals(original.id))) {
          if (original != null) return false;
          entry.favorite = true;
          writeAll(context, entries);
          return true;
        }
      }
      if (original == null) entries.add(0, new StoredEntry(replacement, true));
      else entries.set(target, new StoredEntry(original.id, replacement, favorite));
    }
    writeAll(context, entries);
    return true;
  }

  /** Apply keyboard changes without undoing concurrent edits from settings or backup import. */
  public static synchronized List<StoredEntry> saveHistory(
      Context context, Map<String, StoredEntry> snapshot,
      List<CharSequence> history, Set<String> favorites) {
    List<StoredEntry> current = readAll(context);
    Map<String, StoredEntry> byText = new HashMap<>();
    for (StoredEntry entry : current) byText.put(normalize(entry.text), entry);

    List<StoredEntry> result = new ArrayList<>();
    for (CharSequence text : history) {
      String key = normalize(text.toString());
      StoredEntry original = snapshot.get(key);
      StoredEntry latest = byText.remove(key);
      if (original == null) {
        if (latest == null) result.add(new StoredEntry(text.toString(), favorites.contains(key)));
        else result.add(new StoredEntry(latest.id, text.toString(), latest.favorite || favorites.contains(key)));
      } else if (latest != null) {
        if (sameRevision(original, latest)) {
          result.add(new StoredEntry(original.id, text.toString(), favorites.contains(key)));
        } else {
          result.add(latest);
        }
      }
    }
    for (StoredEntry entry : current) {
      String key = normalize(entry.text);
      if (byText.containsKey(key) && !sameRevision(snapshot.get(key), entry)) result.add(entry);
    }
    writeAll(context, result);
    return result;
  }

  private static boolean sameRevision(StoredEntry original, StoredEntry current) {
    return original != null && original.id.equals(current.id)
        && original.text.equals(current.text) && original.favorite == current.favorite;
  }

  public static synchronized void mergePinnedFromBackup(Context context, List<String> pinnedTexts) {
    List<StoredEntry> existing = readAll(context);
    Map<String, StoredEntry> byText = new HashMap<>();
    for (StoredEntry entry : existing) byText.put(normalize(entry.text), entry);
    List<StoredEntry> merged = new ArrayList<>();
    for (String text : pinnedTexts) {
      if (TextUtils.isEmpty(text)) continue;
      String key = normalize(text);
      StoredEntry match = byText.get(key);
      if (match != null) {
        match.favorite = true;
      } else {
        StoredEntry added = new StoredEntry(text, true);
        byText.put(key, added);
        merged.add(added);
      }
    }
    merged.addAll(existing);
    writeAll(context, merged);
  }

  public static String normalize(@NonNull String text) {
    return Normalizer.normalize(text.replace("\r\n", "\n"), Normalizer.Form.NFC);
  }
}
