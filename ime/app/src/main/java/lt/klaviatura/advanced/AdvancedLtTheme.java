package lt.klaviatura.advanced;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import com.menny.android.anysoftkeyboard.AnyApplication;
import com.menny.android.anysoftkeyboard.R;
import java.util.Locale;

/** Shared colors for the keyboard's auxiliary panels, independent of the host app theme. */
public final class AdvancedLtTheme {
  public static final String DAY = "18c558ef-bc8c-433a-a36e-92c3ca3be4dd";
  public static final String NIGHT = "8774f99e-fb4a-49fa-b8d0-4083f762250a";
  public static final String STEVE_LIGHT = "201a874a-3db8-4acf-904f-83055b0ab327";
  public static final String STEVE_DARK = "3e1e38c1-89c2-480b-a81f-e75aa373b0c5";
  public static final String MATERIAL_YOU_LIGHT = "5d7f4f90-4a12-4c8d-9b30-2e6f1a8c0101";
  public static final String MATERIAL_YOU_DARK = "5d7f4f90-4a12-4c8d-9b30-2e6f1a8c0202";
  public static final String MODE = "advanced_lt_theme_mode";
  public static final String IOS_STYLE = "advanced_lt_ios_style";
  public static final String MATERIAL_YOU = "advanced_lt_material_you";

  public static boolean usesIosStyle(Context context, String themeId) {
    return com.anysoftkeyboard.prefs.DirectBootAwareSharedPreferences.create(context)
        .getBoolean(IOS_STYLE, STEVE_LIGHT.equals(themeId) || STEVE_DARK.equals(themeId));
  }

  public static boolean usesMaterialYou(Context context, String themeId) {
    return com.anysoftkeyboard.prefs.DirectBootAwareSharedPreferences.create(context)
        .getBoolean(
            MATERIAL_YOU,
            MATERIAL_YOU_LIGHT.equals(themeId) || MATERIAL_YOU_DARK.equals(themeId));
  }

  public static String themeId(boolean day, boolean iosStyle) {
    return themeId(day, iosStyle, false);
  }

  public static String themeId(boolean day, boolean iosStyle, boolean materialYou) {
    if (materialYou) return day ? MATERIAL_YOU_LIGHT : MATERIAL_YOU_DARK;
    if (iosStyle) return day ? STEVE_LIGHT : STEVE_DARK;
    return day ? DAY : NIGHT;
  }

  private AdvancedLtTheme() {}

  public static boolean isLithuanian(Context context) {
    final Locale locale;
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
      locale = context.getResources().getConfiguration().getLocales().get(0);
    } else {
      locale = context.getResources().getConfiguration().locale;
    }
    return locale != null && "lt".equalsIgnoreCase(locale.getLanguage());
  }

  public static boolean isDay(Context context) {
    return isLightTheme(AnyApplication.getKeyboardThemeFactory(context).getEnabledAddOn().getId());
  }
  public static boolean isLightTheme(String id) {
    return DAY.equals(id) || STEVE_LIGHT.equals(id) || MATERIAL_YOU_LIGHT.equals(id);
  }
  public static int text(Context context) { return isDay(context) ? Color.rgb(51,51,51) : Color.WHITE; }
  public static int surface(Context context) {
    final String id = AnyApplication.getKeyboardThemeFactory(context).getEnabledAddOn().getId();
    if (MATERIAL_YOU_LIGHT.equals(id)) return context.getColor(R.color.material_you_light_surface);
    if (MATERIAL_YOU_DARK.equals(id)) return context.getColor(R.color.material_you_dark_surface);
    if (STEVE_LIGHT.equals(id)) return context.getColor(R.color.steve_light_surface);
    if (STEVE_DARK.equals(id)) return context.getColor(R.color.steve_dark_surface);
    return isLightTheme(id) ? Color.rgb(221, 221, 221) : Color.rgb(34, 34, 34);
  }
  public static int card(Context context) {
    final String id = AnyApplication.getKeyboardThemeFactory(context).getEnabledAddOn().getId();
    if (MATERIAL_YOU_LIGHT.equals(id)) return context.getColor(R.color.material_you_light_key);
    if (MATERIAL_YOU_DARK.equals(id)) return context.getColor(R.color.material_you_dark_key);
    if (STEVE_LIGHT.equals(id)) return context.getColor(R.color.steve_light_key);
    if (STEVE_DARK.equals(id)) return context.getColor(R.color.steve_dark_key);
    return isLightTheme(id) ? Color.rgb(250, 250, 250) : Color.rgb(42, 42, 42);
  }
  public static int accent(Context context) {
    final String id = AnyApplication.getKeyboardThemeFactory(context).getEnabledAddOn().getId();
    if (MATERIAL_YOU_LIGHT.equals(id)) return context.getColor(R.color.material_you_light_accent);
    if (MATERIAL_YOU_DARK.equals(id)) return context.getColor(R.color.material_you_dark_accent);
    return context.getColor(isDay(context) ? R.color.advanced_lt_pressed_color : R.color.advanced_lt_pressed_light_color);
  }
  public static boolean usesGlass(Context context) {
    return com.anysoftkeyboard.prefs.DirectBootAwareSharedPreferences.create(context)
        .getBoolean(context.getString(R.string.settings_key_baltboard_glass), false);
  }

  public static int panelSurface(Context context) {
    return usesGlass(context) ? Color.TRANSPARENT : surface(context);
  }

  public static GradientDrawable glassBackground(Context context, boolean blurred) {
    final int color = surface(context);
    final int tint = color & 0x00ffffff;
    final GradientDrawable glass = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
        blurred
            ? new int[] {0x99000000 | tint, 0xc2000000 | tint}
            : new int[] {color, color});
    final float radius = 18 * context.getResources().getDisplayMetrics().density;
    glass.setCornerRadii(new float[] {radius, radius, radius, radius, 0, 0, 0, 0});
    return glass;
  }
  public static GradientDrawable fade(Context context) {
    int color = surface(context);
    if (usesGlass(context)) color = (color & 0x00ffffff) | 0x66000000;
    return new GradientDrawable(GradientDrawable.Orientation.BOTTOM_TOP,
        new int[] {color, (color & 0x00ffffff) | (Color.alpha(color) * 9 / 10 << 24), color & 0x00ffffff});
  }
  public static GradientDrawable rounded(Context context, boolean selected) {
    GradientDrawable shape = new GradientDrawable();
    int fill = card(context);
    shape.setColor(usesGlass(context) ? (fill & 0x00ffffff) | 0xcc000000 : fill);
    shape.setCornerRadius(16 * context.getResources().getDisplayMetrics().density);
    shape.setStroke(Math.round(context.getResources().getDisplayMetrics().density),
        selected ? accent(context) : (isDay(context) ? Color.LTGRAY : Color.GRAY));
    return shape;
  }
  public static void tintContents(View view) {
    int color = text(view.getContext());
    if (view instanceof ImageView) ((ImageView)view).setImageTintList(ColorStateList.valueOf(color));
    if (view instanceof TextView) ((TextView)view).setTextColor(color);
    if (view instanceof ViewGroup) {
      ViewGroup group = (ViewGroup)view;
      for (int i=0;i<group.getChildCount();i++) tintContents(group.getChildAt(i));
    }
  }
}
