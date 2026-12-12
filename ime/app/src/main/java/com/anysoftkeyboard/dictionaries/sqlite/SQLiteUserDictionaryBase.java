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

package com.anysoftkeyboard.dictionaries.sqlite;

import android.content.Context;
import com.anysoftkeyboard.base.utils.Logger;
import com.anysoftkeyboard.dictionaries.content.ContentObserverDictionary;

public abstract class SQLiteUserDictionaryBase extends ContentObserverDictionary {
  private static final String TAG = "SQLiteUserDictBase";
  private final String mLocale;
  private volatile WordsSQLiteConnection mStorage;

  protected SQLiteUserDictionaryBase(String dictionaryName, Context context, String locale) {
    super(dictionaryName, context, null /*internal storage, we know when it changes*/);
    mLocale = locale;
    Logger.d(TAG, "Created instance of %s for locale %s.", dictionaryName, locale);
  }

  public String getLocale() {
    return mLocale;
  }

  @Override
  protected void readWordsFromActualStorage(WordReadListener listener) {
    if (mStorage == null) mStorage = createStorage(mLocale);
    // A transient read failure must never erase the user's entire dictionary.
    mStorage.loadWords(listener);
  }

  protected final boolean saveStoredWord(String original, String word, int frequency) {
    return mStorage != null && word.length() < getMaxWordLength()
        && mStorage.saveWord(original, word, frequency);
  }

  protected WordsSQLiteConnection createStorage(String locale) {
    return new WordsSQLiteConnection(mContext, getDictionaryName() + ".db", locale);
  }

  @Override
  protected final void addWordToStorage(String word, int frequency) {
    if (mStorage != null) mStorage.addWord(word, frequency);
  }

  @Override
  protected final void deleteWordFromStorage(String word) {
    if (mStorage != null) mStorage.deleteWord(word);
  }

  @Override
  protected void closeStorage() {
    if (mStorage != null) mStorage.close();
    mStorage = null;
  }
}
