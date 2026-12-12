package lt.klaviatura.advanced;

import android.graphics.Color;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import com.menny.android.anysoftkeyboard.R;
import java.util.List;

final class SnippetsScreen {
  private final AdvancedLtSettingsActivity activity;

  SnippetsScreen(AdvancedLtSettingsActivity activity) {
    this.activity = activity;
  }

  void show() {
    final LinearLayout content = activity.page(activity.getString(R.string.bb_pinned_snippets), true);
    activity.addIntro(
        content,
        activity.getString(R.string.bb_snippets_intro));

    final Button add = activity.primaryButton(activity.getString(R.string.bb_add_new_snippet));
    add.setOnClickListener(ignored -> edit(null, ""));
    content.addView(add, activity.sectionParams());

    final List<BaltboardClipboardStore.StoredEntry> all = BaltboardClipboardStore.readAll(activity);
    final LinearLayout listCard = new LinearLayout(activity);
    listCard.setOrientation(LinearLayout.VERTICAL);
    listCard.setBackground(activity.rounded(AdvancedLtSettingsActivity.CARD, 28, 0, Color.TRANSPARENT));
    int pinnedCount = 0;
    for (int i = 0; i < all.size(); i++) {
      final BaltboardClipboardStore.StoredEntry entry = all.get(i);
      if (!entry.favorite) continue;
      if (pinnedCount > 0) listCard.addView(activity.divider(activity.dp(20)));
      pinnedCount++;
      listCard.addView(
          activity.row(
              View.NO_ID,
              entry.text.length() > 60 ? entry.text.substring(0, 60) + "…" : entry.text,
              activity.getString(R.string.bb_tap_to_edit),
              ignored -> edit(entry, entry.text)),
          activity.matchWrap());
    }
    if (pinnedCount == 0) {
      content.addView(
          activity.infoCard(
              activity.getString(R.string.bb_no_pinned_snippets_yet)));
    } else {
      content.addView(listCard, activity.sectionParams());
    }
    activity.addBottomSpace(content);
  }

  void open(int index, String text, String id) {
    if (index >= 0) {
      for (var entry : BaltboardClipboardStore.readAll(activity)) {
        if (entry.text.equals(text) && (id == null || id.equals(entry.id))) {
          edit(entry, text);
          return;
        }
      }
      offerNew(text);
    } else {
      edit(null, text);
    }
  }

  private void offerNew(String text) {
    new AlertDialog.Builder(activity)
        .setMessage(activity.getString(R.string.bb_snippet_conflict))
        .setPositiveButton(activity.getString(R.string.bb_save_as_new), (dialog, which) -> edit(null, text))
        .setNegativeButton(android.R.string.cancel, null)
        .show();
  }

  private void edit(@Nullable BaltboardClipboardStore.StoredEntry original, String initialText) {
    final EditText input = activity.field(activity.getString(R.string.bb_enter_text));
    input.setSingleLine(false);
    input.setMinLines(3);
    input.setMaxLines(6);
    input.setGravity(Gravity.TOP | Gravity.START);
    input.setPadding(activity.dp(14), activity.dp(12), activity.dp(14), activity.dp(12));
    input.setText(initialText);

    final FrameLayout wrapper = new FrameLayout(activity);
    wrapper.setPadding(activity.dp(20), activity.dp(12), activity.dp(20), activity.dp(4));
    wrapper.addView(input, activity.matchWrap());

    final AlertDialog.Builder builder =
        new AlertDialog.Builder(activity)
            .setTitle(
                original != null
                    ? activity.getString(R.string.bb_edit_snippet)
                    : activity.getString(R.string.bb_new_snippet))
            .setView(wrapper)
            .setPositiveButton(
                activity.getString(R.string.bb_save),
                (dialog, which) -> {
                  final String updated = input.getText().toString().trim();
                  if (!updated.isEmpty()) {
                    if (BaltboardClipboardStore.changePinned(activity, original, updated)) show();
                    else offerNew(updated);
                  }
                })
            .setNegativeButton(android.R.string.cancel, null);
    if (original != null) {
      builder.setNeutralButton(activity.getString(R.string.bb_delete), (dialog, which) -> {
        if (!BaltboardClipboardStore.changePinned(activity, original, null)) {
          activity.toast(activity.getString(R.string.bb_the_snippet_changed_try_again));
        }
        show();
      });
    }
    builder.show();
  }
}
