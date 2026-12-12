package lt.klaviatura.advanced;

import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ListView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import com.menny.android.anysoftkeyboard.R;
import androidx.annotation.NonNull;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import lt.klaviatura.advanced.BaltboardUserDictionaryStore.SavedWord;

final class DictionaryScreen {
  private final AdvancedLtSettingsActivity activity;
  private final ExecutorService executor;
  private ListView list;
  private EditText search;
  private List<SavedWord> words;
  private List<SavedWord> visible = Collections.emptyList();
  private volatile int generation;
  private String message;

  DictionaryScreen(AdvancedLtSettingsActivity activity, ExecutorService executor) {
    this.activity = activity;
    this.executor = executor;
    message = activity.getString(R.string.bb_loading_dictionary);
  }

  private final BaseAdapter adapter = new BaseAdapter() {
    @Override public int getCount() { return Math.max(1, visible.size()); }
    @Override public SavedWord getItem(int position) { return visible.isEmpty() ? null : visible.get(position); }
    @Override public long getItemId(int position) { return position; }
    @Override public int getViewTypeCount() { return 2; }
    @Override public int getItemViewType(int position) { return visible.isEmpty() ? 0 : 1; }

    @Override
    public View getView(int position, View recycled, ViewGroup parent) {
      SavedWord entry = getItem(position);
      if (entry == null) return activity.infoCard(message);
      TextView row = recycled instanceof TextView text ? text : new TextView(activity);
      row.setText(entry.word + "\n" + localeDisplayName(entry.locale));
      row.setTextSize(17);
      row.setTextColor(android.graphics.Color.WHITE);
      row.setBackgroundColor(AdvancedLtSettingsActivity.CARD);
      row.setPadding(activity.dp(20), activity.dp(12), activity.dp(20), activity.dp(12));
      row.setOnClickListener(v -> showUserWordDialog(entry, DictionaryScreen.this::reload));
      return row;
    }
  };

  void show() {
    list = new ListView(activity);
    LinearLayout header = activity.page(activity.getString(R.string.bb_personal_dictionary), true, list);
    activity.addIntro(header, activity.getString(R.string.bb_dictionary_intro));
    Button add = activity.primaryButton(activity.getString(R.string.bb_add_word));
    add.setId(R.id.advanced_lt_user_dictionary_add);
    add.setOnClickListener(v -> showUserWordDialog(null, this::reload));
    header.addView(add, activity.sectionParams());
    search = activity.field(activity.getString(R.string.bb_search_words));
    search.setId(R.id.advanced_lt_user_dictionary_search);
    header.addView(search, activity.sectionParams());
    list.setId(R.id.advanced_lt_user_dictionary_list);
    list.setDividerHeight(activity.dp(1));
    list.setDescendantFocusability(ViewGroup.FOCUS_AFTER_DESCENDANTS);
    list.setAdapter(adapter);
    search.addTextChangedListener(new TextWatcher() {
      @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
      @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
      @Override public void afterTextChanged(Editable s) { filter(); }
    });
    reload();
  }

  private void failed() {
    activity.runOnUiThread(() -> {
      if (activity.isCurrentDictionary(list)) {
        activity.toast(activity.getString(R.string.bb_dictionary_write_failed));
      }
    });
  }

  private void reload() {
    if (!activity.isCurrentDictionary(list)) return;
    executor.execute(() -> {
      try {
        List<SavedWord> loaded = BaltboardUserDictionaryStore.loadWords(activity.getApplicationContext());
        activity.runOnUiThread(() -> {
          if (!activity.isCurrentDictionary(list)) return;
          words = loaded;
          filter();
        });
      } catch (RuntimeException error) {
        activity.runOnUiThread(() -> {
          if (!activity.isCurrentDictionary(list)) return;
          message = activity.getString(R.string.bb_could_not_load_dictionary);
          adapter.notifyDataSetChanged();
        });
      }
    });
  }

  private void filter() {
    if (words == null || !activity.isCurrentDictionary(list)) return;
    int request = ++generation;
    String query = search.getText().toString();
    List<SavedWord> snapshot = words;
    executor.execute(() -> {
      if (request != generation) return;
      List<SavedWord> result = BaltboardUserDictionaryStore.filter(snapshot, query);
      activity.runOnUiThread(() -> {
        if (request != generation || !activity.isCurrentDictionary(list)) return;
        visible = result;
        message = snapshot.isEmpty() ? activity.getString(R.string.bb_no_saved_words_yet)
            : activity.getString(R.string.bb_no_matching_words);
        adapter.notifyDataSetChanged();
      });
    });
  }

  private void showUserWordDialog(
      @Nullable BaltboardUserDictionaryStore.SavedWord existing, @NonNull Runnable onChanged) {
    final LinearLayout body = new LinearLayout(activity);
    body.setOrientation(LinearLayout.VERTICAL);
    body.setPadding(activity.dp(20), activity.dp(12), activity.dp(20), activity.dp(4));

    final EditText wordInput = activity.field(activity.getString(R.string.bb_enter_word));
    wordInput.setPadding(activity.dp(14), activity.dp(12), activity.dp(14), activity.dp(12));
    if (existing != null) {
      wordInput.setText(existing.word);
      wordInput.setSelection(existing.word.length());
    }
    body.addView(wordInput, new LinearLayout.LayoutParams(-1, activity.dp(52)));

    final List<String> locales = BaltboardUserDictionaryStore.getAvailableLocales(activity);
    final String[] chosenLocale = {existing != null ? existing.locale : locales.get(0)};
    if (existing == null && locales.size() > 1) {
      body.addView(activity.labelWithTopMargin(activity.getString(R.string.bb_dictionary_language)));
      final String[] localeLabels = new String[locales.size()];
      for (int i = 0; i < locales.size(); i++) {
        localeLabels[i] = localeDisplayName(locales.get(i));
      }
      final Spinner localeSpinner = new Spinner(activity, Spinner.MODE_DROPDOWN);
      localeSpinner.setAdapter(activity.createDropdownAdapter(localeLabels, 0));
      localeSpinner.setSelection(0);
      localeSpinner.setOnItemSelectedListener(
          new android.widget.AdapterView.OnItemSelectedListener() {
            @Override
            public void onNothingSelected(android.widget.AdapterView<?> parent) {}

            @Override
            public void onItemSelected(
                android.widget.AdapterView<?> parent, View view, int position, long id) {
              chosenLocale[0] = locales.get(position);
            }
          });
      body.addView(activity.wrapDropdownSpinner(localeSpinner, View.NO_ID), activity.fieldParams());
    }

    final AlertDialog.Builder builder =
        new AlertDialog.Builder(activity)
            .setTitle(
                existing != null
                    ? activity.getString(R.string.bb_edit_word)
                    : activity.getString(R.string.bb_add_word))
            .setView(body)
            .setPositiveButton(
                activity.getString(R.string.bb_save),
                (dialog, which) -> {
                  final String updated = wordInput.getText().toString().trim();
                  if (updated.isEmpty()) return;
                  final String targetLocale = chosenLocale[0];
                  executor.execute(
                      () -> {
                        try {
                          boolean saved = BaltboardUserDictionaryStore.updateWord(
                              activity, targetLocale, existing == null ? null : existing.word, updated,
                              existing == null ? BaltboardUserDictionaryStore.DEFAULT_WORD_FREQUENCY
                                  : existing.frequency);
                          if (saved) activity.runOnUiThread(onChanged);
                          else failed();
                        } catch (RuntimeException error) {
                          failed();
                        }
                      });
                })
            .setNegativeButton(activity.getString(R.string.bb_cancel), null);
    if (existing != null) {
      builder.setNeutralButton(
          activity.getString(R.string.bb_delete),
          (dialog, which) ->
              executor.execute(
                  () -> {
                    try {
                      BaltboardUserDictionaryStore.deleteWord(activity, existing.locale, existing.word);
                      activity.runOnUiThread(onChanged);
                    } catch (RuntimeException error) {
                      failed();
                    }
                  }));
    }
    builder.show();
  }

  @NonNull
  private String localeDisplayName(@NonNull String locale) {
    if ("lt".equalsIgnoreCase(locale)) return activity.getString(R.string.bb_lithuanian);
    if ("en".equalsIgnoreCase(locale)) return activity.getString(R.string.bb_english);
    final String name =
        Locale.forLanguageTag(locale)
            .getDisplayLanguage(activity.isLithuanian() ? Locale.forLanguageTag("lt") : Locale.ENGLISH);
    return TextUtils.isEmpty(name) ? locale.toUpperCase(Locale.ROOT) : name;
  }

}
