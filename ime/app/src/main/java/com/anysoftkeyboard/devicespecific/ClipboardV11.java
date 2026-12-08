/*
 * Copyright (c) 2013 Menny Even-Danan
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.anysoftkeyboard.devicespecific;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.text.TextUtils;
import androidx.annotation.Nullable;
import com.menny.android.anysoftkeyboard.BuildConfig;
import java.util.ArrayList;
import java.util.List;
import java.util.HashSet;
import java.util.Set;
import java.text.Normalizer;
import org.json.JSONArray;
import org.json.JSONException;

public class ClipboardV11 implements Clipboard {
  private static final int MAX_ENTRIES_COUNT = 25;
  public static final String HISTORY_PREFS_NAME = "advanced_lt_clipboard_history";
  public static final String HISTORY_PREFS_KEY = "entries";
  public static final String SNIPPETS_VERSION_KEY = "snippets_version";

  private final Set<String> mFavorites = new HashSet<>();

  protected final List<CharSequence> mEntries = new ArrayList<>(MAX_ENTRIES_COUNT);
  protected final ClipboardManager mClipboardManager;
  protected final Context mContext;
  private final SharedPreferences mHistoryPreferences;
  private boolean mListenerWasConfigured;
  @Nullable private ClipboardUpdatedListener mClipboardEntryAddedListener;
  private final ClipboardManager.OnPrimaryClipChangedListener mOsClipboardChangedListener =
      this::onPrimaryClipChanged;

  ClipboardV11(Context context) {
    mContext = context;
    mClipboardManager = (ClipboardManager) context.getSystemService(Context.CLIPBOARD_SERVICE);
    mHistoryPreferences =
        context.getSharedPreferences(HISTORY_PREFS_NAME, Context.MODE_PRIVATE);
    if (!BuildConfig.TESTING_BUILD) {
      loadHistory();
    }
  }

  @Override
  public void setClipboardUpdatedListener(@Nullable ClipboardUpdatedListener listener) {
    if (mListenerWasConfigured && mClipboardEntryAddedListener != listener) {
      mEntries.removeIf(entry -> !mFavorites.contains(normalizedText(entry)));
      persistHistory();
    }
    if (listener == null) {
      mClipboardManager.removePrimaryClipChangedListener(mOsClipboardChangedListener);
    } else if (mClipboardEntryAddedListener != listener) {
      mClipboardManager.addPrimaryClipChangedListener(mOsClipboardChangedListener);
    }
    mClipboardEntryAddedListener = listener;
    mListenerWasConfigured = true;
  }

  @Override
  public CharSequence getText(int entryIndex) {
    return mEntries.get(entryIndex);
  }

  @Override
  public boolean isOsClipboardEmpty() {
    return !mClipboardManager.hasPrimaryClip();
  }

  @Override
  public int getClipboardEntriesCount() {
    return mEntries.size();
  }

  @Override
  public boolean isFavorite(int entryIndex) {
    if (entryIndex < 0 || entryIndex >= mEntries.size()) return false;
    return mFavorites.contains(normalizedText(mEntries.get(entryIndex)));
  }

  @Override
  public boolean toggleFavorite(int entryIndex) {
    if (entryIndex < 0 || entryIndex >= mEntries.size()) return false;
    final String text = normalizedText(mEntries.get(entryIndex));
    final boolean selected = mFavorites.add(text);
    if (!selected) mFavorites.remove(text);
    persistHistory();
    return selected;
  }

  @Override
  public void deleteEntry(int entryIndex) {
    mFavorites.remove(normalizedText(mEntries.remove(entryIndex)));
    persistHistory();
    if (entryIndex == 0) {
      clearPrimaryClip();
    }
  }

  protected void clearPrimaryClip() {
    mClipboardManager.setPrimaryClip(ClipData.newPlainText("", ""));
  }

  @Override
  public void deleteAllEntries() {
    mEntries.clear();
    mFavorites.clear();
    persistHistory();
    clearPrimaryClip();
  }

  protected CharSequence getTextFromClipItem(ClipData.Item item) {
    return item.getText();
  }

  private synchronized void onPrimaryClipChanged() {
    // this is call on every change in the clip:
    // new item, clear clip, updated clip, etc.
    // we will only notify the listener if the clip is new or cleared.
    final var addedListener = mClipboardEntryAddedListener;
    if (addedListener != null) {
      final ClipData cp;
      try {
        cp = mClipboardManager.hasPrimaryClip() ? mClipboardManager.getPrimaryClip() : null;
      } catch (SecurityException ignored) {
        return;
      }
      if (cp != null && cp.getItemCount() > 0) {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.N
            && cp.getDescription().getExtras() != null
            && cp.getDescription().getExtras().getBoolean("android.content.extra.IS_SENSITIVE", false)) {
          addedListener.onClipboardCleared();
          return;
        }
        // we're only taking the first item!
        // complex clips (multiple items) means that it was a multi-selection
        // copy. This only works if we have the OS doing the paste.
        final var text = getTextFromClipItem(cp.getItemAt(0));
        if (!TextUtils.isEmpty(text)) {
          final String storedText = text.toString();
          for (int index = mEntries.size() - 1; index >= 0; index--) {
            if (entriesMatch(mEntries.get(index), storedText)) mEntries.remove(index);
          }
          mEntries.add(0, storedText);

          int nonFavoriteCount = 0;
          for (int index = 0; index < mEntries.size(); ) {
            if (isFavorite(index)) {
              index++;
            } else if (++nonFavoriteCount > MAX_ENTRIES_COUNT) {
              mEntries.remove(index);
            } else {
              index++;
            }
          }

          persistHistory();
          addedListener.onClipboardEntryAdded(text);
        } else {
          addedListener.onClipboardCleared();
        }
      } else {
        addedListener.onClipboardCleared();
      }
    }
  }

  @Override
  public synchronized boolean addPinnedEntry(CharSequence text) {
    if (TextUtils.isEmpty(text)) return false;
    final String storedText = text.toString();
    final String norm = normalizedText(storedText);
    for (int index = mEntries.size() - 1; index >= 0; index--) {
      if (entriesMatch(mEntries.get(index), storedText)) {
        mEntries.remove(index);
      }
    }
    mEntries.add(0, storedText);
    mFavorites.add(norm);
    persistHistory();
    return true;
  }

  @Override
  public synchronized boolean updateEntry(int entryIndex, CharSequence newText) {
    if (entryIndex < 0 || entryIndex >= mEntries.size() || TextUtils.isEmpty(newText)) return false;
    final String oldNorm = normalizedText(mEntries.get(entryIndex));
    final boolean wasFav = mFavorites.remove(oldNorm);
    final String updated = newText.toString();
    mEntries.set(entryIndex, updated);
    if (wasFav) mFavorites.add(normalizedText(updated));
    persistHistory();
    return true;
  }

  @Override
  public synchronized void reloadFromPersistence() {
    mEntries.clear();
    mFavorites.clear();
    loadHistory();
  }

  public static long getSnippetsVersion(Context context) {
    return context
        .getSharedPreferences(HISTORY_PREFS_NAME, Context.MODE_PRIVATE)
        .getLong(SNIPPETS_VERSION_KEY, 0L);
  }

  public static void bumpSnippetsVersion(Context context) {
    final SharedPreferences prefs =
        context.getSharedPreferences(HISTORY_PREFS_NAME, Context.MODE_PRIVATE);
    prefs.edit().putLong(SNIPPETS_VERSION_KEY, prefs.getLong(SNIPPETS_VERSION_KEY, 0L) + 1L).apply();
  }

  private int findEntry(CharSequence text) {
    for (int index = 0; index < mEntries.size(); index++) {
      if (entriesMatch(mEntries.get(index), text)) {
        return index;
      }
    }
    return -1;
  }

  private static boolean entriesMatch(CharSequence first, CharSequence second) {
    return normalizedText(first).equals(normalizedText(second));
  }

  private static String normalizedText(CharSequence text) {
    return Normalizer.normalize(text.toString().replace("\r\n", "\n"), Normalizer.Form.NFC);
  }

  private void loadHistory() {
    final String storedHistory = mHistoryPreferences.getString(HISTORY_PREFS_KEY, "[]");
    try {
      final JSONArray entries = new JSONArray(storedHistory);
      for (int index = 0;
          index < entries.length();
          index++) {
        final var saved = entries.optJSONObject(index);
        final String text = saved == null ? entries.optString(index, "") : saved.optString("text");
        if (!TextUtils.isEmpty(text) && findEntry(text) < 0) {
          mEntries.add(text);
          if (saved != null && saved.optBoolean("favorite")) mFavorites.add(normalizedText(text));
        }
      }
    } catch (JSONException ignored) {
      mHistoryPreferences.edit().remove(HISTORY_PREFS_KEY).apply();
    }
  }

  private void persistHistory() {
    if (BuildConfig.TESTING_BUILD) return;
    final JSONArray entries = new JSONArray();
    for (CharSequence entry : mEntries) {
      final var saved = new org.json.JSONObject();
      try {
        saved.put("text", entry.toString());
        saved.put("favorite", mFavorites.contains(normalizedText(entry)));
      } catch (JSONException exception) {
        throw new IllegalStateException(exception);
      }
      entries.put(saved);
    }
    mHistoryPreferences.edit().putString(HISTORY_PREFS_KEY, entries.toString()).apply();
  }
}
