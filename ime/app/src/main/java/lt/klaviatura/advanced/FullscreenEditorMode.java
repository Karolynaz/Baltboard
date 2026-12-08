package lt.klaviatura.advanced;

import android.content.Context;
import com.anysoftkeyboard.prefs.DirectBootAwareSharedPreferences;
import com.menny.android.anysoftkeyboard.R;

public enum FullscreenEditorMode {
  NEVER,
  SPLIT,
  ALWAYS,
  LANDSCAPE,
  PORTRAIT;

  public static FullscreenEditorMode get(Context context) {
    final var prefs = DirectBootAwareSharedPreferences.create(context);
    final String stored = prefs.getString(
        context.getString(R.string.settings_key_fullscreen_editor_mode), "");
    for (FullscreenEditorMode mode : values()) {
      if (mode.name().equals(stored)) return mode;
    }

    final var resources = context.getResources();
    final boolean landscape = prefs.getBoolean(
        context.getString(R.string.settings_key_landscape_fullscreen),
        resources.getBoolean(R.bool.settings_default_landscape_fullscreen));
    final boolean portrait = prefs.getBoolean(
        context.getString(R.string.settings_key_portrait_fullscreen),
        resources.getBoolean(R.bool.settings_default_portrait_fullscreen));
    if (landscape) return portrait ? ALWAYS : LANDSCAPE;
    return portrait ? PORTRAIT : NEVER;
  }
}
