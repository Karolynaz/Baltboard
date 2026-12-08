package lt.klaviatura.advanced;

import android.content.Context;
import android.content.SharedPreferences;
import android.text.TextUtils;
import androidx.annotation.NonNull;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Stores visibility and order preferences for Baltboard's idle toolbar buttons. */
public final class AdvancedLtToolbarConfig {
  public static final String ACTION_AI = "ai";
  public static final String ACTION_TRANSLATE = "translate";
  public static final String ACTION_EMOJI = "emoji";
  public static final String ACTION_CLIPBOARD = "clipboard";
  public static final String ACTION_VOICE = "voice";
  public static final String ACTION_REDO = "redo";
  public static final String ACTION_INCOGNITO = "incognito";
  public static final String ACTION_ONE_HANDED = "one_handed";
  public static final String ACTION_TEXT_EDIT = "text_edit";
  public static final String ACTION_UNDO = "undo";

  private static final String PREF_ORDER = "toolbar_left_order";
  private static final String PREF_ENABLED_PREFIX = "toolbar_enabled_";

  public static final List<String> DEFAULT_LEFT_ORDER =
      Collections.unmodifiableList(
          Arrays.asList(
              ACTION_AI,
              ACTION_TRANSLATE,
              ACTION_EMOJI,
              ACTION_CLIPBOARD,
              ACTION_VOICE,
              ACTION_REDO,
              ACTION_INCOGNITO,
              ACTION_ONE_HANDED,
              ACTION_TEXT_EDIT));

  private AdvancedLtToolbarConfig() {}

  private static SharedPreferences prefs(@NonNull Context context) {
    return context.getSharedPreferences(AdvancedLtSettingsActivity.PREFS_NAME, Context.MODE_PRIVATE);
  }

  public static boolean isDefaultEnabled(@NonNull String actionId) {
    return ACTION_AI.equals(actionId)
        || ACTION_EMOJI.equals(actionId)
        || ACTION_CLIPBOARD.equals(actionId)
        || ACTION_UNDO.equals(actionId);
  }

  public static boolean isEnabled(@NonNull Context context, @NonNull String actionId) {
    final SharedPreferences p = prefs(context);
    if (ACTION_AI.equals(actionId)) {
      return p.getBoolean(AdvancedLtSettingsActivity.PREF_AI_ENABLED, true);
    }
    if (ACTION_TRANSLATE.equals(actionId)) {
      return p.getBoolean(AdvancedLtSettingsActivity.PREF_AI_TRANSLATE_ENABLED, false);
    }
    return p.getBoolean(PREF_ENABLED_PREFIX + actionId, isDefaultEnabled(actionId));
  }

  public static void setEnabled(
      @NonNull Context context, @NonNull String actionId, boolean enabled) {
    final SharedPreferences.Editor edit = prefs(context).edit();
    if (ACTION_AI.equals(actionId)) {
      edit.putBoolean(AdvancedLtSettingsActivity.PREF_AI_ENABLED, enabled);
    } else if (ACTION_TRANSLATE.equals(actionId)) {
      edit.putBoolean(AdvancedLtSettingsActivity.PREF_AI_TRANSLATE_ENABLED, enabled);
    } else {
      edit.putBoolean(PREF_ENABLED_PREFIX + actionId, enabled);
    }
    edit.apply();
  }

  @NonNull
  public static List<String> getLeftOrder(@NonNull Context context) {
    final String raw = prefs(context).getString(PREF_ORDER, "");
    final Set<String> ordered = new LinkedHashSet<>();
    if (!TextUtils.isEmpty(raw)) {
      for (String token : raw.split(",")) {
        final String trimmed = token.trim();
        if (DEFAULT_LEFT_ORDER.contains(trimmed)) {
          ordered.add(trimmed);
        }
      }
    }
    ordered.addAll(DEFAULT_LEFT_ORDER);
    return new ArrayList<>(ordered);
  }

  public static void setLeftOrder(@NonNull Context context, @NonNull List<String> order) {
    final Set<String> sanitized = new LinkedHashSet<>();
    for (String id : order) {
      if (DEFAULT_LEFT_ORDER.contains(id)) sanitized.add(id);
    }
    sanitized.addAll(DEFAULT_LEFT_ORDER);
    prefs(context).edit().putString(PREF_ORDER, TextUtils.join(",", sanitized)).apply();
  }

  public static boolean moveLeftAction(
      @NonNull Context context, @NonNull String actionId, int delta) {
    final List<String> order = getLeftOrder(context);
    final int index = order.indexOf(actionId);
    final int target = index + delta;
    if (index < 0 || target < 0 || target >= order.size()) return false;
    Collections.swap(order, index, target);
    setLeftOrder(context, order);
    return true;
  }

  public static void resetDefaults(@NonNull Context context) {
    final SharedPreferences.Editor edit = prefs(context).edit().remove(PREF_ORDER);
    for (String id : DEFAULT_LEFT_ORDER) {
      if (!ACTION_AI.equals(id) && !ACTION_TRANSLATE.equals(id)) {
        edit.remove(PREF_ENABLED_PREFIX + id);
      }
    }
    edit.remove(PREF_ENABLED_PREFIX + ACTION_UNDO);
    edit.apply();
  }
}
