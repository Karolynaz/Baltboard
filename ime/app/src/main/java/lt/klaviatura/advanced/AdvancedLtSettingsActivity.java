package lt.klaviatura.advanced;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.InputType;
import android.text.TextUtils;
import android.text.method.LinkMovementMethod;
import android.text.util.Linkify;
import android.util.SparseArray;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.SwitchCompat;
import androidx.core.widget.CompoundButtonCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.graphics.Insets;
import com.anysoftkeyboard.keyboards.KeyboardFactory;
import com.anysoftkeyboard.prefs.DirectBootAwareSharedPreferences;
import com.anysoftkeyboard.prefs.GlobalPrefsBackup;
import com.anysoftkeyboard.quicktextkeys.QuickTextKey;
import com.anysoftkeyboard.quicktextkeys.QuickTextKeyFactory;
import com.anysoftkeyboard.theme.KeyboardThemeFactory;
import com.anysoftkeyboard.ui.settings.setup.SetupSupport;
import com.menny.android.anysoftkeyboard.AnyApplication;
import com.menny.android.anysoftkeyboard.BuildConfig;
import com.menny.android.anysoftkeyboard.R;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Branded, Samsung One UI-inspired settings for Balticboard. */
public final class AdvancedLtSettingsActivity extends AppCompatActivity {
  public static final String PREFS_NAME = "advanced_lt_keyboard";
  public static final String PREF_MODEL = "gemini_model";
  public static final String PREF_AI_ENABLED = "gemini_ai_enabled";
  public static final String PREF_AI_TRANSLATE_ENABLED = "ai_translate_enabled";
  public static final String PREF_PROMPT = "ai_correction_prompt";
  public static final String PREF_TRANSLATE_PROMPT = "ai_translate_prompt";
  public static final String PREF_PROVIDER = "ai_provider";
  public static String modelPreference(String provider) {
    return "gemini".equals(provider) ? PREF_MODEL : "ai_model_" + provider;
  }
  public static void migrateAiPreferences(android.content.Context context) {
    SharedPreferences prefs = context.getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
    if (prefs.contains("languagetool_enabled")) {
      SharedPreferences.Editor edit = prefs.edit().remove("languagetool_enabled");
      if (prefs.getBoolean("languagetool_enabled", false)) edit.putBoolean(PREF_AI_ENABLED, true);
      edit.apply();
    }
  }
  public static final String DEFAULT_MODEL = "gemini-3.5-flash-lite";

  private static final int BACKGROUND = Color.rgb(0, 0, 0);
  private static final int CARD = Color.rgb(28, 28, 31);
  private static final int FIELD = Color.rgb(44, 44, 48);
  private static final int DIVIDER = Color.rgb(55, 55, 60);
  private static final int PRIMARY = Color.WHITE;
  private static final int SECONDARY = Color.rgb(174, 174, 181);
  private static final int ACCENT = Color.rgb(154, 112, 230);

  private static final String THEME_GRAY = "8774f99e-fb4a-49fa-b8d0-4083f762250a";
  private static final String THEME_WHITE = "18c558ef-bc8c-433a-a36e-92c3ca3be4dd";

  private static final int SCREEN_MAIN = 0;
  private static final int SCREEN_THEMES = 1;
  private static final int SCREEN_EMOJI = 2;
  private static final int SCREEN_AI = 3;
  private static final int SCREEN_ABOUT = 4;
  private static final int SCREEN_APPEARANCE = 5;
  private static final int SCREEN_CORRECTION = 6;
  private static final int SCREEN_TYPING = 7;
  private static final int SCREEN_GESTURES = 8;
  private static final int SCREEN_EFFECTS = 9;
  private static final int SCREEN_ADVANCED = 10;
  private static final int SCREEN_SETUP = 11;
  private static final int SCREEN_TOOLBAR = 12;
  public static final int SCREEN_SNIPPETS = 13;
  private static final int SCREEN_USER_DICTIONARY = 14;
  private static final int SCREEN_TRANSLATE_LANGUAGES = 15;
  public static final String EXTRA_SCREEN = "extra_screen";
  public static final String EXTRA_EDIT_CLIP_INDEX = "extra_edit_clip_index";
  public static final String EXTRA_EDIT_CLIP_TEXT = "extra_edit_clip_text";
  private static final String LT_LAYOUT_4ROWS_ID = "aace6147-5687-4ac4-26a6-011d507d90ff";
  private static final String LT_LAYOUT_COMPACT_ID = "9f1c3a50-7b2e-4d88-a1c4-3e5f8b920411";
  private static final String STATE_SCREEN = "settings_screen";
  private static final int TWO_PANE_WIDTH_DP = 600;

  private final GeminiClient mGeminiClient = new GeminiClient();
  private final ExecutorService mBackupExecutor = Executors.newSingleThreadExecutor();
  private final Handler mMainHandler = new Handler(Looper.getMainLooper());
  private final SparseArray<View> mNavigationRows = new SparseArray<>();
  private int mCurrentScreen = SCREEN_MAIN;
  private FrameLayout mSettingsRoot;
  private LinearLayout mPanes;
  private ScrollView mNavigation;
  private TextView mNavigationHeading;
  @Nullable private ScrollView mDetail;
  @Nullable private TextView mThemeSummary;
  @Nullable private EditText mApiKey;
  @Nullable private EditText mModel;
  private ActivityResultLauncher<String> mExportLauncher;
  private ActivityResultLauncher<String[]> mImportLauncher;
  @Nullable private List<GlobalPrefsBackup.ProviderDetails> mPendingBackupProviders;
  @Nullable private Boolean[] mPendingBackupChecked;

  @Override
  protected void onCreate(Bundle savedInstanceState) {
    super.onCreate(savedInstanceState);
    migrateAiPreferences(this);
    getWindow().setStatusBarColor(BACKGROUND);
    getWindow().setNavigationBarColor(BACKGROUND);
    getWindow().getDecorView().setSystemUiVisibility(0);
    WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
    getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
    getOnBackPressedDispatcher().addCallback(this,
        new androidx.activity.OnBackPressedCallback(true) {
          @Override
          public void handleOnBackPressed() {
            if (mCurrentScreen != SCREEN_MAIN) {
              navigateBack();
            } else {
              setEnabled(false);
              getOnBackPressedDispatcher().onBackPressed();
            }
          }
        });
    createSettingsLayout();
    mExportLauncher =
        registerForActivityResult(
            new ActivityResultContracts.CreateDocument("text/xml"), this::onExportUriSelected);
    mImportLauncher =
        registerForActivityResult(
            new ActivityResultContracts.OpenDocument(), this::onImportUriSelected);
    showMain();
    if (savedInstanceState != null) {
      openScreen(savedInstanceState.getInt(STATE_SCREEN, SCREEN_MAIN));
    } else if (getIntent() != null && getIntent().hasExtra(EXTRA_SCREEN)) {
      final int requested = getIntent().getIntExtra(EXTRA_SCREEN, SCREEN_MAIN);
      openScreen(requested);
      if (requested == SCREEN_SNIPPETS && getIntent().hasExtra(EXTRA_EDIT_CLIP_INDEX)) {
        final int idx = getIntent().getIntExtra(EXTRA_EDIT_CLIP_INDEX, -1);
        final String text = getIntent().getStringExtra(EXTRA_EDIT_CLIP_TEXT);
        showSnippetDialog(idx, text == null ? "" : text);
      }
    }
  }

  @Override
  protected void onSaveInstanceState(@NonNull Bundle outState) {
    outState.putInt(STATE_SCREEN, mCurrentScreen);
    super.onSaveInstanceState(outState);
  }

  @Override
  protected void onResume() {
    super.onResume();
    if (mCurrentScreen == SCREEN_SETUP) showSetup();
  }

  private void showMain() {
    mCurrentScreen = SCREEN_MAIN;
    if (mNavigation != null) {
      if (mDetail != null) {
        final var controller = ViewCompat.getWindowInsetsController(mDetail);
        if (controller != null) controller.hide(WindowInsetsCompat.Type.ime());
        mPanes.removeView(mDetail);
        mDetail = null;
      }
      setTitle(tr("Nustatymai", "Settings"));
      refreshPanes();
      return;
    }
    final LinearLayout content = page(tr("Nustatymai", "Settings"), false);

    addSectionLabel(content, tr("Išvaizda", "Appearance"));
    content.addView(
        card(
            navigationRow(
                R.id.advanced_lt_settings_themes,
                tr("Temos", "Themes"),
                currentThemeName(),
                SCREEN_THEMES),
            navigationRow(
                R.id.advanced_lt_settings_emoji,
                "Emoji",
                tr("Rodomos kategorijos ir elgsena", "Visible categories and behavior"),
                SCREEN_EMOJI),
            navigationRow(
                R.id.advanced_lt_settings_appearance,
                tr("Daugiau parinkčių", "More details"),
                tr("Tarpai, klavišai ir klaviatūros aukštis", "Spacing, keys and keyboard height"),
                SCREEN_APPEARANCE)));

    addSectionLabel(content, tr("Rašymas", "Typing"));
    content.addView(
        card(
            navigationRow(
                R.id.advanced_lt_settings_correction,
                tr("Teksto taisymas", "Text correction"),
                tr("Pasiūlymai, žodynai ir automatinis taisymas", "Suggestions, dictionaries and autocorrect"),
                SCREEN_CORRECTION),
            navigationRow(
                R.id.advanced_lt_settings_typing,
                tr("Rašymas ir kalbos", "Typing and languages"),
                tr("Lietuvių ir anglų kalbų elgsena", "Lithuanian and English typing behavior"),
                SCREEN_TYPING),
            navigationRow(
                R.id.advanced_lt_settings_gestures,
                tr("Gestai", "Gestures"),
                tr("Braukimas ir kiti gestai", "Swipe typing and other gestures"),
                SCREEN_GESTURES)));

    addSectionLabel(content, tr("Klaviatūra", "Keyboard"));
    content.addView(
        card(
            navigationRow(
                R.id.advanced_lt_settings_effects,
                tr("Garsas ir vibracija", "Sound and vibration"),
                tr("Paspaudimų garsai ir vibracija", "Key press sounds and vibration"),
                SCREEN_EFFECTS),
            navigationRow(
                R.id.advanced_lt_settings_advanced,
                tr("Papildomi nustatymai", "Advanced settings"),
                tr("Elgsena ir išplėstinės parinktys", "Behavior and advanced options"),
                SCREEN_ADVANCED)));

    addSectionLabel(content, "AI");
    content.addView(
        card(
            navigationRow(
                R.id.advanced_lt_settings_ai,
                tr("AI taisymas ir vertimas", "AI rewrite & translate"),
                tr("Tiekėjas, API raktas ir taisymo instrukcija", "Provider, API key and correction instructions"),
                SCREEN_AI)));

    addSectionLabel(content, tr("Informacija", "Information"));
    content.addView(
        card(
            navigationRow(
                R.id.advanced_lt_settings_setup,
                tr("Klaviatūros įjungimas", "Enable keyboard"),
                tr("Įjungimo ir pasirinkimo vedlys", "Setup and selection guide"),
                SCREEN_SETUP),
            navigationRow(
                R.id.advanced_lt_settings_about,
                tr("Apie", "About"),
                "Baltboard",
                SCREEN_ABOUT)));
    addBottomSpace(content);
  }

  private void openScreen(int screen) {
    if (screen == mCurrentScreen) return;
    switch (screen) {
      case SCREEN_THEMES -> showThemes();
      case SCREEN_EMOJI -> showEmoji();
      case SCREEN_AI -> showAi();
      case SCREEN_ABOUT -> showAbout();
      case SCREEN_APPEARANCE -> showAppearance();
      case SCREEN_CORRECTION -> showCorrection();
      case SCREEN_TYPING -> showTyping();
      case SCREEN_GESTURES -> showGestures();
      case SCREEN_EFFECTS -> showEffects();
      case SCREEN_ADVANCED -> showAdvanced();
      case SCREEN_SETUP -> showSetup();
      case SCREEN_TOOLBAR -> showToolbar();
      case SCREEN_SNIPPETS -> showSnippets();
      case SCREEN_USER_DICTIONARY -> showUserDictionary();
      case SCREEN_TRANSLATE_LANGUAGES -> showTranslateLanguages();
    }
  }

  private void navigateBack() {
    switch (mCurrentScreen) {
      case SCREEN_USER_DICTIONARY -> showCorrection();
      case SCREEN_TOOLBAR -> showAppearance();
      case SCREEN_SNIPPETS -> showTyping();
      case SCREEN_TRANSLATE_LANGUAGES -> showAi();
      default -> showMain();
    }
  }

  private View navigationRow(int id, String title, String summary, int screen) {
    final View item = row(id, title, summary, ignored -> openScreen(screen));
    final StateListDrawable background = new StateListDrawable();
    background.addState(new int[] {android.R.attr.state_activated},
        rounded(Color.rgb(58, 43, 82), 18, 0, Color.TRANSPARENT));
    background.addState(new int[0], new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
    item.setBackground(background);
    mNavigationRows.put(screen, item);
    return item;
  }

  private void showThemes() {
    mCurrentScreen = SCREEN_THEMES;
    final LinearLayout content = page(tr("Temos", "Themes"), true);
    addIntro(content, tr("Pasirinkite klaviatūros spalvą.", "Choose the keyboard color."));

    final KeyboardThemeFactory factory = AnyApplication.getKeyboardThemeFactory(this);
    final var themePreferences = com.anysoftkeyboard.prefs.DirectBootAwareSharedPreferences.create(this);
    final String activeId = factory.getEnabledAddOn().getId();
    final boolean iosStyle = AdvancedLtTheme.usesIosStyle(this, activeId);
    final boolean materialYou = AdvancedLtTheme.usesMaterialYou(this, activeId);
    final String currentId = "auto".equals(themePreferences.getString(AdvancedLtTheme.MODE, "manual"))
        ? "auto" : AdvancedLtTheme.themeId(AdvancedLtTheme.isLightTheme(activeId), false, false);
    final RadioGroup choices = new RadioGroup(this);
    choices.setOrientation(LinearLayout.VERTICAL);
    choices.setBackground(rounded(CARD, 28, 0, Color.TRANSPARENT));
    choices.setPadding(0, dp(8), 0, dp(8));
    choices.addView(themeChoice(R.id.advanced_lt_theme_auto, "Auto", "auto", currentId));
    choices.addView(themeChoice(R.id.advanced_lt_theme_white, "Day", THEME_WHITE, currentId));
    choices.addView(themeChoice(R.id.advanced_lt_theme_gray, "Night", THEME_GRAY, currentId));

    final SwitchCompat[] toggles = new SwitchCompat[2];
    final boolean[] syncingToggles = {false};
    final View style = switchRow(tr("iOS klaviatūros stilius", "iOS keyboard style"),
        tr("Pritaiko šviesų arba tamsų „iOS“ klaviatūros stilių.",
            "Apply the light or dark iOS keyboard style."),
        iosStyle, R.id.advanced_lt_ios_style,
        (ignored, checked) -> {
          if (syncingToggles[0]) return;
          if (checked && toggles[1] != null && toggles[1].isChecked()) {
            syncingToggles[0] = true;
            toggles[1].setChecked(false);
            syncingToggles[0] = false;
          }
          applyThemeChoice(
              factory,
              choices.getCheckedRadioButtonId(),
              checked,
              toggles[1] != null && toggles[1].isChecked());
        });
    final SwitchCompat styleToggle = style.findViewById(R.id.advanced_lt_ios_style);
    toggles[0] = styleToggle;

    final View materialRow = switchRow(
        tr("Material You (dinaminės spalvos)", "Material You (Dynamic Color)"),
        tr("Klaviatūros spalvos priderinamos prie telefono fono paletės (Android 12+)",
            "Adapt keyboard colors to your system wallpaper palette (Android 12+)"),
        materialYou,
        R.id.advanced_lt_material_you,
        (ignored, checked) -> {
          if (syncingToggles[0]) return;
          if (checked && styleToggle.isChecked()) {
            syncingToggles[0] = true;
            styleToggle.setChecked(false);
            syncingToggles[0] = false;
          }
          applyThemeChoice(
              factory,
              choices.getCheckedRadioButtonId(),
              styleToggle.isChecked(),
              checked);
        });
    final SwitchCompat materialToggle = materialRow.findViewById(R.id.advanced_lt_material_you);
    toggles[1] = materialToggle;

    choices.setOnCheckedChangeListener((group, checkedId) -> {
      if (checkedId != View.NO_ID) {
        applyThemeChoice(factory, checkedId, styleToggle.isChecked(), materialToggle.isChecked());
      }
    });
    content.addView(choices, sectionParams());
    final SharedPreferences preferences = keyboardPreferences();
    final String glassKey = getString(R.string.settings_key_baltboard_glass);
    content.addView(card(style, materialRow, switchRow(
        tr("Permatomas stiklo fonas", "Translucent glass background"),
        tr("Pusiau permatomas klaviatūros fonas", "Use a translucent keyboard background"),
        preferences.getBoolean(glassKey, false),
        R.id.advanced_lt_glass,
        (ignored, checked) -> preferences.edit().putBoolean(glassKey, checked).apply())));
    addTestInputCard(content);
    addBottomSpace(content);
  }

  private void applyThemeChoice(
      KeyboardThemeFactory factory, int checkedId, boolean iosStyle, boolean materialYou) {
    final boolean automatic = checkedId == R.id.advanced_lt_theme_auto;
    com.anysoftkeyboard.prefs.DirectBootAwareSharedPreferences.create(this).edit()
        .putString(AdvancedLtTheme.MODE, automatic ? "auto" : "manual")
        .putBoolean(AdvancedLtTheme.IOS_STYLE, iosStyle)
        .putBoolean(AdvancedLtTheme.MATERIAL_YOU, materialYou)
        .apply();
    if (automatic) {
      factory.applyAutomaticTheme(getResources().getConfiguration());
    } else {
      factory.setAddOnEnabled(
          AdvancedLtTheme.themeId(
              checkedId == R.id.advanced_lt_theme_white, iosStyle, materialYou),
          true);
    }
    if (mThemeSummary != null) mThemeSummary.setText(currentThemeName());
  }

  private void showEmoji() {
    mCurrentScreen = SCREEN_EMOJI;
    final LinearLayout content = page("Emoji", true);
    addIntro(
        content,
        tr(
            "Pažymėkite kategorijas, kurias norite matyti emoji pasirinkime.",
            "Select the categories you want to see in the emoji picker."));

    final QuickTextKeyFactory factory = AnyApplication.getQuickTextKeyFactory(this);
    final List<String> enabledIds = factory.getEnabledIds();
    final LinearLayout list = new LinearLayout(this);
    list.setId(R.id.advanced_lt_emoji_categories);
    list.setOrientation(LinearLayout.VERTICAL);
    list.setBackground(rounded(CARD, 28, 0, Color.TRANSPARENT));
    for (QuickTextKey addOn : factory.getAllAddOns()) {
      if (addOn.getEmojiCategoryIconResId() == 0) continue;
      if (list.getChildCount() > 0) list.addView(divider(dp(56)));
      final CheckBox checkBox = new CheckBox(this);
      checkBox.setText(addOn.getName());
      checkBox.setTextColor(PRIMARY);
      checkBox.setTextSize(17f);
      checkBox.setGravity(Gravity.CENTER_VERTICAL);
      checkBox.setPadding(dp(20), dp(6), dp(20), dp(6));
      checkBox.setMinHeight(dp(58));
      CompoundButtonCompat.setButtonTintList(checkBox, checkTint());
      checkBox.setChecked(enabledIds.contains(addOn.getId()));
      checkBox.setOnCheckedChangeListener(
          (button, checked) -> factory.setAddOnEnabled(addOn.getId(), checked));
      list.addView(checkBox, matchWrap());
    }
    content.addView(list, sectionParams());

    final SharedPreferences keyboardPreferences =
        DirectBootAwareSharedPreferences.create(getApplicationContext());
    final String returnAfterEmojiKey =
        getString(R.string.settings_key_one_shot_quick_text_popup);
    final SwitchCompat returnAfterEmoji = new SwitchCompat(this);
    returnAfterEmoji.setText(
        tr("Pasirinkus emoji grįžti į klaviatūrą", "Return to keyboard after selecting an emoji"));
    returnAfterEmoji.setTextColor(PRIMARY);
    returnAfterEmoji.setTextSize(17f);
    returnAfterEmoji.setPadding(dp(20), dp(8), dp(20), dp(8));
    returnAfterEmoji.setMinHeight(dp(64));
    returnAfterEmoji.setBackground(rounded(CARD, 28, 0, Color.TRANSPARENT));
    returnAfterEmoji.setChecked(keyboardPreferences.getBoolean(returnAfterEmojiKey, false));
    returnAfterEmoji.setOnCheckedChangeListener(
        (ignored, checked) ->
            keyboardPreferences.edit().putBoolean(returnAfterEmojiKey, checked).apply());
    content.addView(returnAfterEmoji, sectionParams());
    addBottomSpace(content);
  }

  private void showAppearance() {
    mCurrentScreen = SCREEN_APPEARANCE;
    final LinearLayout content = page(tr("Daugiau parinkčių", "More details"), true);
    addIntro(
        content,
        tr(
            "Pritaikykite klavišų informaciją ir klaviatūros dydį.",
            "Customize key information and keyboard size."));

    addSectionLabel(content, tr("Tarpai", "Spacing"));
    final SharedPreferences preferences = keyboardPreferences();
    final String spacingKey = getString(R.string.settings_key_baltboard_wider_key_spacing);
    content.addView(
        card(
            switchRow(
                tr("Didesni tarpai tarp klavišų", "Wider key spacing"),
                tr("Padidina tarpus tarp klavišų ir jų eilių",
                    "Adds more space between keys and rows"),
                preferences.getBoolean(spacingKey, true),
                R.id.advanced_lt_wider_key_spacing,
                (ignored, checked) -> preferences.edit().putBoolean(spacingKey, checked).apply())));

    addSectionLabel(content, tr("Plataus ekrano išdėstymas", "Wide-screen layout"));
    final String splitKey = getString(R.string.settings_key_baltboard_split_wide_keyboard);
    final String layout = preferences.getBoolean(splitKey, false) ? "split" : "continuous";
    final RadioGroup layoutChoices = new RadioGroup(this);
    layoutChoices.setOrientation(LinearLayout.VERTICAL);
    layoutChoices.setPadding(0, dp(8), 0, dp(8));
    layoutChoices.addView(themeChoice(R.id.advanced_lt_fold_continuous,
        tr("Vientisa", "Continuous"), "continuous", layout));
    layoutChoices.addView(themeChoice(R.id.advanced_lt_fold_split,
        tr("Padalyta", "Split"), "split", layout));
    layoutChoices.setOnCheckedChangeListener((group, checkedId) ->
        preferences.edit().putBoolean(splitKey, checkedId == R.id.advanced_lt_fold_split).apply());
    content.addView(card(layoutChoices));
    addIntro(content, tr("Padalytas išdėstymas rodomas plačiame ekrane laikant telefoną horizontaliai.",
        "Split layout is available on a wide screen in landscape."));

    addSectionLabel(content, tr("Klavišai", "Keys"));
    content.addView(
        card(
            settingSwitch(
                tr("Rodyti paspausto klavišo peržiūrą", "Show key press preview"),
                tr("Virš klavišo trumpam parodoma paspausta raidė", "Briefly show the pressed character above the key"),
                R.string.settings_key_key_press_shows_preview_popup,
                R.bool.settings_default_key_press_shows_preview_popup),
            settingSwitch(
                tr("Rodyti papildomus simbolius", "Show secondary symbols"),
                tr("Ant klavišų rodomos ilgo paspaudimo užuominos", "Show long-press hints on keys"),
                R.string.settings_key_show_hint_text_key,
                R.bool.settings_default_show_hint_text_value),
            settingSwitch(
                tr("Rodyti klaviatūros pavadinimą", "Show keyboard name"),
                tr("Pavadinimas rodomas ant kalbos klavišo", "Show the name on the language key"),
                R.string.settings_key_show_keyboard_name_text_key,
                R.bool.settings_default_show_keyboard_name_text_value)));

    addSectionLabel(content, tr("Dydis", "Size"));
    content.addView(
        card(
            intSlider(
                tr("Klaviatūros dydis vertikaliai", "Portrait keyboard size"),
                tr("Keičia klavišų aukštį laikant telefoną stačiai", "Adjust key height while holding the phone upright"),
                R.string.settings_key_zoom_percent_in_portrait,
                R.integer.settings_default_zoom_percent_in_portrait,
                70,
                130,
                "%"),
            intSlider(
                tr("Klaviatūros dydis horizontaliai", "Landscape keyboard size"),
                tr("Keičia klavišų aukštį pasukus telefoną", "Adjust key height when the phone is rotated"),
                R.string.settings_key_zoom_percent_in_landscape,
                R.integer.settings_default_zoom_percent_in_landscape,
                70,
                130,
                "%")));

    addSectionLabel(content, tr("Patogumas ir įrankiai", "Comfort & tools"));
    content.addView(
        card(
            choiceSetting(
                tr("Vienos rankos režimas", "One-handed mode"),
                R.string.settings_key_default_split_state_portrait,
                getString(R.string.settings_default_default_split_state),
                new String[] {
                  tr("Išjungta", "Off"),
                  tr("Kairėje", "Left-handed"),
                  tr("Dešinėje", "Right-handed")
                },
                new String[] {"none", "compact_left", "compact_right"}),
            row(
                R.id.advanced_lt_settings_toolbar,
                tr("Įrankių juosta", "Toolbar"),
                tr("Mygtukų rodymas ir eiliškumas (balso įvestis, Redo ir kt.)",
                    "Button visibility and order (voice input, Redo, etc.)"),
                ignored -> openScreen(SCREEN_TOOLBAR))));

    addTestInputCard(content);
    addBottomSpace(content);
  }

  private void showCorrection() {
    mCurrentScreen = SCREEN_CORRECTION;
    final LinearLayout content = page(tr("Teksto taisymas", "Text correction"), true);
    addIntro(
        content,
        tr(
            "Valdykite žodžių pasiūlymus ir automatinį klaidų taisymą.",
            "Control word suggestions and automatic corrections."));

    addSectionLabel(content, tr("Pasiūlymai", "Suggestions"));
    content.addView(
        card(
            settingSwitch(
                tr("Rodyti žodžių pasiūlymus", "Show word suggestions"),
                tr("Virš klaviatūros rodomi siūlomi žodžiai", "Show suggested words above the keyboard"),
                R.string.settings_key_show_suggestions,
                R.bool.settings_default_show_suggestions),
            settingSwitch(
                tr("Automatinis taisymas", "Autocorrect"),
                tr("Rašybos klaidos taisomos vedant tekstą", "Correct spelling mistakes while typing"),
                R.string.settings_key_quick_fix,
                R.bool.settings_default_quick_fix),
            choiceSetting(
                tr("Automatinio taisymo stiprumas", "Autocorrect strength"),
                R.string.settings_key_auto_pick_suggestion_aggressiveness,
                getString(R.string.settings_default_auto_pick_suggestion_aggressiveness),
                new String[] {
                  tr("Išjungtas", "Off"),
                  tr("Silpnas", "Low"),
                  tr("Vidutinis", "Medium"),
                  tr("Stiprus", "High"),
                  tr("Labai stiprus", "Very high")
                },
                new String[] {
                  "none", "minimal_aggressiveness", "medium_aggressiveness",
                  "high_aggressiveness", "extreme_aggressiveness"
                }),
            settingSwitch(
                tr("Lietuvinimas", "Lithuanian diacritics"),
                tr("Rašant paprastomis raidėmis (pvz., „aciu“) siūlomi taisyklingi žodžiai („ačiū“)",
                    "Suggest proper Lithuanian letters when typing plain ASCII letters (e.g. aciu → ačiū)"),
                R.string.settings_key_baltboard_lt_diacritics_restore,
                R.bool.settings_default_true),
            settingSwitch(
                tr("Didžioji raidė sakinio pradžioje", "Auto-capitalization"),
                tr("Naujas sakinys automatiškai pradedamas didžiąja raide", "Automatically capitalize the start of a sentence"),
                R.string.settings_key_auto_capitalization,
                R.bool.settings_default_auto_capitalization),
            settingSwitch(
                tr("Taisyti sulipusius žodžius", "Split joined words"),
                tr("Bandoma atskirti netyčia be tarpo parašytus žodžius", "Try to split words accidentally typed without a space"),
                R.string.settings_key_try_splitting_words_for_correction,
                R.bool.settings_default_try_splitting_words_for_correction)));

    addSectionLabel(content, tr("Žodynas", "Dictionary"));
    content.addView(
        card(
            settingSwitch(
                tr("Naudoti asmeninį žodyną", "Use personal dictionary"),
                tr("Siūlomi anksčiau jūsų naudoti žodžiai", "Suggest words you have used before"),
                R.string.settings_key_use_user_dictionary,
                R.bool.settings_default_user_dictionary),
            settingSwitch(
                tr("Atnaujinti pasiūlymus perkėlus žymeklį", "Refresh suggestions after moving the cursor"),
                tr("Pasiūlymai perskaičiuojami redaguojant žodį", "Recalculate suggestions while editing a word"),
                R.string.settings_key_allow_suggestions_restart,
                R.bool.settings_default_allow_suggestions_restart),
            row(
                R.id.advanced_lt_settings_user_dictionary,
                tr("Peržiūrėti žodyną", "View dictionary"),
                tr("Išsaugoti asmeninio žodyno žodžiai", "Saved personal dictionary words"),
                ignored -> openScreen(SCREEN_USER_DICTIONARY))));
    addBottomSpace(content);
  }

  private void showTyping() {
    mCurrentScreen = SCREEN_TYPING;
    final LinearLayout content = page(tr("Rašymas ir kalbos", "Typing and languages"), true);
    addIntro(
        content,
        tr(
            "Lietuvių ir anglų QWERTY išdėstymai įjungti pagal numatymą.",
            "Lithuanian and English QWERTY layouts are enabled by default."));

    addSectionLabel(content, tr("Rašymas", "Typing"));
    content.addView(
        card(
            settingSwitch(
                tr("Tarpas pasirinkus pasiūlymą", "Space after selecting a suggestion"),
                tr("Po pasirinkto žodžio automatiškai įrašomas tarpas", "Automatically insert a space after the selected word"),
                R.string.settings_key_auto_space,
                R.bool.settings_default_auto_space),
            settingSwitch(
                tr("Taškas dukart paspaudus tarpą", "Double-space period"),
                tr("Du tarpai pakeičiami tašku ir tarpu", "Replace two spaces with a period and a space"),
                R.string.settings_key_double_space_to_period,
                R.bool.settings_default_double_space_to_period),
            settingSwitch(
                tr("Sinchronizuoti sistemos iškarpinę", "Sync system clipboard"),
                tr("Nukopijuotas tekstas patenka į klaviatūros iškarpinę", "Add copied text to the keyboard clipboard"),
                R.string.settings_key_os_clipboard_sync,
                R.bool.settings_default_os_clipboard_sync)));

    addSectionLabel(content, tr("Kalbos", "Languages"));
    content.addView(
        card(
            settingSwitch(
                tr("Dvikalbis rašymas (LT + EN)", "Multilingual typing (LT + EN)"),
                tr("Vienu metu siūlomi ir taisomi lietuviški bei angliški žodžiai neperjungiant kalbos",
                    "Predict and correct both Lithuanian and English words without switching layout"),
                R.string.settings_key_baltboard_multilingual_lt_en,
                R.bool.settings_default_true),
            settingSwitch(
                tr("Kalbos pasirinkimas ilgu paspaudimu", "Language picker on long press"),
                tr("Ilgai paspaudus kalbos klavišą rodomas pasirinkimas", "Show language choices after a long press"),
                R.string.settings_key_lang_key_shows_popup,
                R.bool.settings_default_lang_key_shows_popup),
            settingSwitch(
                tr("Slėpti atskirą kalbos klavišą", "Hide the separate language key"),
                tr("Kalba keičiama braukiant per tarpo klavišą", "Switch languages by swiping on the space bar"),
                R.string.settings_key_always_hide_language_key,
                R.bool.settings_default_always_hide_language_key),
            settingSwitch(
                tr("Rodyti visus simbolių puslapius", "Cycle through all symbol pages"),
                tr("Simbolių mygtukas perjungia visus galimus puslapius", "The symbols key cycles through all available pages"),
                R.string.settings_key_cycle_all_symbols,
                R.bool.settings_default_cycle_all_symbols)));

    addSectionLabel(content, tr("Išdėstymas", "Layout"));
    content.addView(
        card(
            choiceSetting(
                tr("Skaičių eilutė", "Number row"),
                R.string.settings_key_baltboard_number_row_mode,
                getString(R.string.settings_default_baltboard_number_row_mode),
                new String[] {
                  tr("Numatytoji (EN – su skaičiais, LT – be)", "Default (EN with numbers, LT without)"),
                  tr("Visada rodyti (LT ir EN)", "Always show (LT and EN)"),
                  tr("Nerodyti", "Hide")
                },
                new String[] {"default", "always", "never"}),
            choiceSetting(
                tr("Lietuvių kalbos išdėstymas", "Lithuanian layout"),
                R.string.settings_key_baltboard_lt_layout_variant,
                getString(R.string.settings_default_baltboard_lt_layout_variant),
                new String[] {
                  tr("4 eilės su ą č ę ė į š ų ū ž (numatytoji)", "4 rows with ą č ę ė į š ų ū ž (default)"),
                  tr("Kompaktiška QWERTY (lietuviškos raidės ilgu paspaudimu)", "Compact QWERTY (LT letters on long press)")
                },
                new String[] {"4rows", "compact_3rows"},
                this::applyLithuanianLayoutVariant)));

    addSectionLabel(content, tr("Iškarpinė", "Clipboard"));
    content.addView(
        card(
            row(
                View.NO_ID,
                tr("Prisegti tekstų šablonai", "Pinned text snippets"),
                tr("Kurti, redaguoti ir tvarkyti dažnai įklijuojamus tekstus",
                    "Create, edit, and manage reusable pinned snippets"),
                ignored -> openScreen(SCREEN_SNIPPETS))));
    addBottomSpace(content);
  }

  private void applyLithuanianLayoutVariant(@NonNull String variant) {
    final KeyboardFactory factory = AnyApplication.getKeyboardFactory(this);
    if ("compact_3rows".equals(variant)) {
      factory.setAddOnEnabled(LT_LAYOUT_COMPACT_ID, true);
      factory.setAddOnEnabled(LT_LAYOUT_4ROWS_ID, false);
    } else {
      factory.setAddOnEnabled(LT_LAYOUT_4ROWS_ID, true);
      factory.setAddOnEnabled(LT_LAYOUT_COMPACT_ID, false);
    }
  }

  private void showGestures() {
    mCurrentScreen = SCREEN_GESTURES;
    final LinearLayout content = page(tr("Gestai", "Gestures"), true);
    addIntro(
        content,
        tr(
            "Nustatykite rašymą braukiant ir gestų jautrumą.",
            "Configure swipe typing and gesture sensitivity."));

    addSectionLabel(content, tr("Rašymas braukiant", "Swipe typing"));
    content.addView(
        card(
            settingSwitch(
                tr("Rašyti braukiant per raides", "Type by swiping over letters"),
                tr("Žodis įvedamas neatkeliant piršto nuo klaviatūros", "Enter a word without lifting your finger"),
                R.string.settings_key_gesture_typing,
                R.bool.settings_default_gesture_typing),
            settingSwitch(
                tr("Tikslesnė piršto trajektorija", "Improve touch trajectory"),
                tr("Koreguojami nedideli braukimo netikslumai", "Correct small inaccuracies while swiping"),
                R.string.settings_key_touch_trajectory_correction,
                R.bool.settings_default_touch_trajectory_correction),
            settingSwitch(
                tr("Trinti žodžius braukiant nuo Backspace",
                    "Swipe from Backspace to delete words"),
                tr("Braukiant į kairę nuo trynimo klavišo trinami ištisi žodžiai (veikia kartu su rašymu braukiant)",
                    "Slide left from Backspace to delete whole words (works alongside swipe typing)"),
                R.string.settings_key_baltboard_backspace_swipe_delete,
                R.bool.settings_default_true)));

    addSectionLabel(content, tr("Jautrumas", "Sensitivity"));
    content.addView(
        card(
            stringSlider(
                tr("Minimalus gesto greitis", "Minimum gesture speed"),
                tr("Mažesnė reikšmė lengviau atpažįsta lėtą braukimą", "A lower value recognizes slower swipes"),
                R.string.settings_key_swipe_velocity_threshold,
                R.string.settings_default_swipe_velocity_threshold,
                new String[] {"220", "300", "380", "460", "540"}),
            stringSlider(
                tr("Minimalus gesto atstumas", "Minimum gesture distance"),
                tr("Mažesnė reikšmė atpažįsta trumpesnį braukimą", "A lower value recognizes shorter swipes"),
                R.string.settings_key_swipe_distance_threshold,
                R.string.settings_default_swipe_distance_threshold,
                new String[] {"30", "80", "140", "180", "240"})));

    addSectionLabel(content, tr("Tarpo klavišas", "Space bar"));
    content.addView(
        infoCard(
            tr(
                "Braukiant į kairę arba dešinę per tarpo klavišą perjungiamos LT ir EN kalbos.",
                "Swipe left or right on the space bar to switch between LT and EN.")));
    addBottomSpace(content);
  }

  private void showEffects() {
    mCurrentScreen = SCREEN_EFFECTS;
    final LinearLayout content = page(tr("Garsas ir vibracija", "Sound and vibration"), true);
    addIntro(
        content,
        tr(
            "Pasirinkite klavišų paspaudimo grįžtamąjį ryšį.",
            "Choose feedback for key presses."));

    addSectionLabel(content, tr("Paspaudimai", "Key presses"));
    content.addView(
        card(
            settingSwitch(
                tr("Klavišų garsas", "Key press sound"),
                tr("Paspaudus klavišą atkuriamas trumpas garsas", "Play a short sound when a key is pressed"),
                R.string.settings_key_sound_on,
                R.bool.settings_default_sound_on),
            settingSwitch(
                tr("Naudoti sistemos vibraciją", "Use system vibration"),
                tr("Vibracijos stiprumą nustato telefonas", "Let Android control vibration strength"),
                R.string.settings_key_use_system_vibration,
                R.bool.settings_default_use_system_vibration),
            settingSwitch(
                tr("Vibruoti ilgai paspaudus", "Vibrate on long press"),
                tr("Trumpa vibracija aktyvavus papildomą klavišo veiksmą", "Vibrate when a secondary key action is triggered"),
                R.string.settings_key_vibrate_on_long_press,
                R.bool.settings_default_vibrate_on_long_press),
            intSlider(
                tr("Klavišo vibracijos trukmė", "Key vibration duration"),
                tr("Naudojama, kai sistemos vibracija išjungta", "Used when system vibration is disabled"),
                R.string.settings_key_vibrate_on_key_press_duration_int,
                R.integer.settings_default_vibrate_on_key_press_duration_int,
                0,
                100,
                " ms")));
    addSectionLabel(content, tr("Energijos taupymas", "Power saving"));
    final SharedPreferences preferences = keyboardPreferences();
    final String powerKey = getString(R.string.settings_key_power_save_mode);
    content.addView(card(switchRow(
        tr("Taupyti klaviatūros energiją", "Keyboard power saving"),
        tr("Esant mažai baterijai ar energijos taupymo režimui keisti temą ir išjungti vibraciją. Išjungus paliekamos įprastos nuostatos.",
            "Change the theme and disable vibration on low battery or Battery Saver. When off, keep your normal keyboard settings."),
        !"never".equals(preferences.getString(powerKey,
            getString(R.string.settings_default_power_save_mode_value))),
        R.id.advanced_lt_power_saving,
        (ignored, checked) -> preferences.edit()
            .putString(powerKey, checked ? "on_low_battery" : "never").apply())));
    addBottomSpace(content);
  }

  private void showAdvanced() {
    mCurrentScreen = SCREEN_ADVANCED;
    final LinearLayout content = page(tr("Papildomi nustatymai", "Advanced settings"), true);
    addIntro(
        content,
        tr(
            "Rečiau naudojamos klaviatūros elgsenos parinktys.",
            "Less frequently used keyboard behavior options."));

    addSectionLabel(content, tr("Sąsaja", "Interface"));
    content.addView(
        card(
            settingSwitch(
                tr("Papildoma klavišų eilutė", "Extension key row"),
                tr("Virš pagrindinės klaviatūros leidžiama papildoma eilutė", "Allow an extra row above the main keyboard"),
                R.string.settings_key_extension_keyboard_enabled,
                R.bool.settings_default_extension_keyboard_enabled),
            choiceSetting(
                tr("Atskiras rašymo langas", "Floating text editor"),
                R.string.settings_key_fullscreen_editor_mode,
                FullscreenEditorMode.get(this).name(),
                new String[] {
                  tr("Išjungta", "Off"),
                  tr("Tik kai klaviatūra perskelta", "Only with split keyboard"),
                  tr("Visada", "Always"),
                  tr("Tik horizontaliai", "Landscape only"),
                  tr("Tik vertikaliai", "Portrait only")
                },
                new String[] {
                  FullscreenEditorMode.NEVER.name(),
                  FullscreenEditorMode.SPLIT.name(),
                  FullscreenEditorMode.ALWAYS.name(),
                  FullscreenEditorMode.LANDSCAPE.name(),
                  FullscreenEditorMode.PORTRAIT.name()
                }),
            choiceSetting(
                tr("Viso ekrano redaktoriaus tema", "Fullscreen editor theme"),
                R.string.settings_key_fullscreen_editor_theme,
                getString(R.string.settings_default_fullscreen_editor_theme),
                new String[] {
                  tr("Pagal klaviatūros temą", "Match keyboard theme"),
                  tr("Šviesi", "Light"),
                  tr("Tamsi", "Dark")
                },
                new String[] {"keyboard", "light", "dark"}),
            settingSwitch(
                tr("Derinti navigacijos juostos spalvą", "Match navigation bar color"),
                tr("Apatinė sistemos juosta priderinama prie klaviatūros", "Match the bottom system bar to the keyboard"),
                R.string.settings_key_colorize_nav_bar,
                R.bool.settings_default_colorize_nav_bar)));

    addSectionLabel(content, tr("Redagavimas", "Editing"));
    content.addView(
        card(
            settingSwitch(
                tr("Trinti visą žodį", "Delete whole words"),
                tr("Ilgai laikant trynimo klavišą trinami ištisi žodžiai", "Delete complete words while holding backspace"),
                R.string.settings_key_use_backword,
                R.bool.settings_default_use_backword),
            settingSwitch(
                tr("Rodyti klaidų pranešimus", "Show crash notifications"),
                tr("Leisti pranešti, jei klaviatūra netikėtai sustoja", "Notify you if the keyboard stops unexpectedly"),
                R.string.settings_key_show_chewbacca,
                R.bool.settings_default_show_chewbacca)));

    addSectionLabel(content, tr("Atsarginė kopija ir atkūrimas", "Backup & restore"));
    content.addView(
        card(
            row(
                R.id.advanced_lt_backup_export,
                tr("Eksportuoti nustatymus", "Export backup"),
                tr("Išsaugoti nustatymus, žodyną, AI instrukcijas ir prisegtus šablonus",
                    "Save settings, user dictionary, AI instructions and pinned snippets"),
                ignored -> startBackupRestoreDialog(true)),
            row(
                R.id.advanced_lt_backup_restore,
                tr("Atkurti iš failo", "Restore from file"),
                tr("Įkelti anksčiau išsaugotą atsarginę kopiją",
                    "Load a previously saved backup file"),
                ignored -> startBackupRestoreDialog(false))));
    addIntro(
        content,
        tr(
            "API raktai dėl saugumo į atsarginę kopiją neįtraukiami.",
            "For security, API keys are not included in backups."));
    addBottomSpace(content);
  }

  private void showSetup() {
    mCurrentScreen = SCREEN_SETUP;
    final LinearLayout content = page(tr("Klaviatūros įjungimas", "Enable keyboard"), true);
    addIntro(
        content,
        tr(
            "Du trumpi žingsniai, kad Baltboard būtų paruošta naudoti.",
            "Complete two short steps to start using Baltboard."));

    final boolean enabled = SetupSupport.isThisKeyboardEnabled(this);
    final boolean selected = SetupSupport.isThisKeyboardSetAsDefaultIME(this);
    addSectionLabel(content, tr("1 žingsnis", "Step 1"));
    content.addView(
        guideCard(
            tr("Įjunkite klaviatūrą", "Enable the keyboard"),
            enabled
                ? tr("Įjungta", "Enabled")
                : tr("Android sąraše įjunkite „Baltboard“.", "Enable Baltboard in the Android keyboard list."),
            enabled
                ? tr("Atidaryti klaviatūrų sąrašą", "Open keyboard list")
                : tr("Įjungti klaviatūrą", "Enable keyboard"),
            ignored -> startActivity(new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)),
            enabled));

    addSectionLabel(content, tr("2 žingsnis", "Step 2"));
    content.addView(
        guideCard(
            tr("Pasirinkite klaviatūrą", "Select the keyboard"),
            selected
                ? tr("Pasirinkta kaip dabartinė klaviatūra", "Selected as the current keyboard")
                : tr("Pasirinkite ją Android klaviatūrų lange.", "Select it in the Android keyboard dialog."),
            selected
                ? tr("Keisti klaviatūrą", "Change keyboard")
                : tr("Pasirinkti klaviatūrą", "Select keyboard"),
            ignored -> {
              final var imm =
                  (android.view.inputmethod.InputMethodManager)
                      getSystemService(Context.INPUT_METHOD_SERVICE);
              if (imm != null) imm.showInputMethodPicker();
            },
            selected));
    addBottomSpace(content);
  }

  private void showAi() {
    mCurrentScreen = SCREEN_AI;
    final LinearLayout content = page(tr("AI taisymas ir vertimas", "AI rewrite & translate"), true);
    final SharedPreferences preferences = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
    final String[] providers = {"gemini", "openai", "claude", "grok"};
    final String provider = preferences.getString(PREF_PROVIDER, "gemini");
    final String[] providerLabels = {"Google Gemini", "OpenAI", "Anthropic Claude", "xAI Grok"};
    final int selectedIndex = Math.max(0, java.util.Arrays.asList(providers).indexOf(provider));
    content.addView(label(tr("AI tiekėjas", "AI provider")));
    final Spinner selector = new Spinner(this, Spinner.MODE_DROPDOWN);
    selector.setId(R.id.advanced_lt_ai_provider_spinner);
    final android.widget.ArrayAdapter<String> adapter =
        createDropdownAdapter(providerLabels, selectedIndex);
    selector.setAdapter(adapter);
    selector.setSelection(selectedIndex);
    final FrameLayout selectorBox =
        wrapDropdownSpinner(selector, R.id.advanced_lt_ai_provider_arrow);
    final LinearLayout.LayoutParams selectorParams = fieldParams();
    selectorParams.bottomMargin = dp(10);
    content.addView(selectorBox, selectorParams);
    selector.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
      @Override public void onNothingSelected(android.widget.AdapterView<?> parent) { }
      @Override public void onItemSelected(android.widget.AdapterView<?> parent, View view, int position, long id) {
        if (!providers[position].equals(provider)) {
          preferences.edit().putString(PREF_PROVIDER, providers[position]).apply();
          showAi();
        }
      }
    });
    addIntro(
        content,
        tr(
            "Tekstas siunčiamas pasirinktam tiekėjui tik paspaudus ✦. Raktai saugomi užšifruoti. Taisymui ir vertimui naudojamos atskiros instrukcijos.",
            "Text is sent to the selected provider only when you tap ✦. Keys are stored encrypted. Rewrite and translation use separate instructions."));

    content.addView(
        card(
            preferenceSwitch(
                tr("Įjungti AI taisymą", "Enable AI rewrite"),
                tr(
                    "Rodyti AI taisymo veiksmą klaviatūros įrankių juostoje",
                    "Show the AI rewrite action in the keyboard toolbar"),
                getSharedPreferences(PREFS_NAME, MODE_PRIVATE),
                PREF_AI_ENABLED,
                true),
            preferenceSwitch(
                tr("Įjungti AI vertimą", "Enable AI translate"),
                tr(
                    "Rodyti AI vertimo veiksmą klaviatūros įrankių juostoje",
                    "Show the AI translation action in the keyboard toolbar"),
                getSharedPreferences(PREFS_NAME, MODE_PRIVATE),
                PREF_AI_TRANSLATE_ENABLED,
                false)));

    final LinearLayout form = new LinearLayout(this);
    form.setOrientation(LinearLayout.VERTICAL);
    form.setPadding(dp(20), dp(18), dp(20), dp(20));
    form.setBackground(rounded(CARD, 28, 0, Color.TRANSPARENT));
    final SecretStore secretStore = new SecretStore(this, provider);

    form.addView(label(tr("API raktas", "API key")));
    final boolean[] hasSavedKey = {secretStore.exists()};
    final String enterKey = tr("Įveskite API raktą", "Enter API key");
    mApiKey = field(hasSavedKey[0] ? "••••••••" : enterKey);
    mApiKey.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
    mApiKey.setSingleLine(true);
    mApiKey.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
    final FrameLayout apiKeyRow = new FrameLayout(this);
    final FrameLayout.LayoutParams apiKeyParams = new FrameLayout.LayoutParams(-1, dp(56));
    mApiKey.setPadding(dp(14), 0, dp(56), 0);
    apiKeyRow.addView(mApiKey, apiKeyParams);

    final android.widget.ImageButton apiKeyMenu = new android.widget.ImageButton(this);
    apiKeyMenu.setImageResource(R.drawable.advanced_lt_ic_more);
    apiKeyMenu.setColorFilter(PRIMARY);
    apiKeyMenu.setContentDescription(tr("API rakto veiksmai", "API key actions"));
    apiKeyMenu.setBackgroundColor(Color.TRANSPARENT);
    apiKeyMenu.setPadding(dp(12), dp(12), dp(12), dp(12));
    apiKeyRow.addView(apiKeyMenu, new FrameLayout.LayoutParams(dp(48), dp(56), Gravity.END | Gravity.CENTER_VERTICAL));
    form.addView(apiKeyRow, matchWrap());
    final TextView apiKeyStatus = text("", 14f, SECONDARY);
    apiKeyStatus.setPadding(0, dp(6), 0, 0);
    apiKeyStatus.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
    form.addView(apiKeyStatus, matchWrap());
    final Runnable updateApiKeyStatus = () -> {
      final boolean hasDraft = !mApiKey.getText().toString().trim().isEmpty();
      apiKeyStatus.setVisibility(hasDraft || hasSavedKey[0] ? View.VISIBLE : View.GONE);
      apiKeyStatus.setText(hasDraft
          ? tr("API raktas pridėtas. Paspauskite „Išsaugoti“.", "API key added. Tap Save.")
          : tr("API raktas išsaugotas", "API key saved"));
      mApiKey.setHint(hasSavedKey[0] ? "••••••••" : enterKey);
    };
    mApiKey.addTextChangedListener(new android.text.TextWatcher() {
      @Override public void beforeTextChanged(CharSequence text, int start, int count, int after) {}
      @Override public void onTextChanged(CharSequence text, int start, int before, int count) {}
      @Override public void afterTextChanged(android.text.Editable text) {
        updateApiKeyStatus.run();
      }
    });
    updateApiKeyStatus.run();


    form.addView(labelWithTopMargin(tr("Modelis", "Model")));
    mModel = field("gemini".equals(provider) ? DEFAULT_MODEL
        : tr("Modelio ID iš tiekėjo dokumentacijos", "Model ID from your provider's documentation"));
    mModel.setText(preferences.getString(modelPreference(provider), "gemini".equals(provider) ? DEFAULT_MODEL : ""));
    form.addView(mModel, fieldParams());

    final EditText instruction = instructionEditor(
        form,
        tr("Taisymo instrukcija", "Correction instructions"),
        preferences.getString(PREF_PROMPT, GeminiClient.DEFAULT_PROMPT),
        GeminiClient.DEFAULT_PROMPT);
    final EditText translateInstruction = instructionEditor(
        form,
        tr("Vertimo instrukcija", "Translate instructions"),
        preferences.getString(PREF_TRANSLATE_PROMPT, GeminiClient.DEFAULT_TRANSLATE_PROMPT),
        GeminiClient.DEFAULT_TRANSLATE_PROMPT);

    final Button save = primaryButton(tr("Išsaugoti", "Save"));
    save.setOnClickListener(
        ignored -> {
          try {
            final String key = mApiKey.getText().toString().trim();
            if (!key.isEmpty()) {
              secretStore.save(key);
              hasSavedKey[0] = true;
              mApiKey.setText("");
            }
            String model = mModel.getText().toString().trim();
            if ("gemini".equals(provider) && model.isEmpty()) {
              model = DEFAULT_MODEL;
              mModel.setText(DEFAULT_MODEL);
            }
            preferences.edit().putString(modelPreference(provider), model)
                .putString(PREF_PROMPT, instruction.getText().toString().isBlank()
                    ? GeminiClient.DEFAULT_PROMPT : instruction.getText().toString())
                .putString(PREF_TRANSLATE_PROMPT, translateInstruction.getText().toString().isBlank()
                    ? GeminiClient.DEFAULT_TRANSLATE_PROMPT : translateInstruction.getText().toString())
                .apply();
            updateApiKeyStatus.run();
            toast(tr("Nustatymai išsaugoti", "Settings saved"));
          } catch (Exception exception) {
            toast(tr("Nepavyko saugiai išsaugoti API rakto", "Could not securely save the API key"));
          }
        });
    form.addView(save, buttonParams());

    final boolean[] testing = {false};
    apiKeyMenu.setOnClickListener(
        ignored -> {
          final PopupMenu menu = new PopupMenu(this, apiKeyMenu);
          final android.view.MenuItem testItem =
              menu.getMenu().add(testing[0] ? tr("Tikrinama…", "Testing…") : tr("Patikrinti ryšį", "Test connection"));
          testItem.setEnabled(!testing[0]);
          final android.view.MenuItem removeItem =
              menu.getMenu().add(tr("Pašalinti API raktą", "Remove API key"));
          removeItem.setIcon(android.R.drawable.ic_menu_delete);
          testItem.setOnMenuItemClickListener(
              item -> {
                if (testing[0]) return true;
                final String typedKey = mApiKey.getText().toString().trim();
                final String key = typedKey.isEmpty() ? secretStore.get() : typedKey;
                if (key == null || key.isEmpty()) {
                  toast(tr("Pirmiausia įveskite API raktą", "Enter an API key first"));
                  return true;
                }
                testing[0] = true;
                toast(tr("Tikrinama…", "Testing…"));
                mGeminiClient.correct(
                    "Test sentence.",
                    "English",
                    key,
                    mModel.getText().toString().trim(),
                    instruction.getText().toString(),
                    provider,
                    result -> {
                      testing[0] = false;
                      if (isFinishing() || (Build.VERSION.SDK_INT >= 17 && isDestroyed())) return;
                      if (result.isSuccess()) toast(tr("Ryšys veikia", "Connection works"));
                      else new AlertDialog.Builder(this)
                          .setTitle(tr("Ryšio klaida", "Connection error"))
                          .setMessage(result.error).setPositiveButton("OK", null).show();
                    });
                return true;
              });
          removeItem.setOnMenuItemClickListener(
              item -> {
                secretStore.remove();
                hasSavedKey[0] = false;
                mApiKey.setText("");
                updateApiKeyStatus.run();
                toast(tr("API raktas pašalintas", "API key removed"));
                return true;
              });
          menu.show();
        });
    content.addView(form, sectionParams());

    addSectionLabel(content, tr("AI taisymo veiksmai", "AI rewrite actions"));
    final LinearLayout presetsCard = new LinearLayout(this);
    presetsCard.setOrientation(LinearLayout.VERTICAL);
    presetsCard.setBackground(rounded(CARD, 28, 0, Color.TRANSPARENT));
    final Set<String> selectedIds = AdvancedLtAiPresets.getSelectedIds(this);
    int addedPresets = 0;
    for (AdvancedLtAiPresets.Preset preset : AdvancedLtAiPresets.ALL) {
      if (AdvancedLtAiPresets.PRESET_SPELLING.equals(preset.id)) continue;
      if (addedPresets > 0) presetsCard.addView(divider(dp(56)));
      addedPresets++;
      final CheckBox box = new CheckBox(this);
      box.setText(preset.label(isLithuanian()));
      box.setTextColor(PRIMARY);
      box.setTextSize(16f);
      box.setPadding(dp(20), dp(6), dp(20), dp(6));
      box.setMinHeight(dp(52));
      CompoundButtonCompat.setButtonTintList(box, checkTint());
      box.setChecked(selectedIds.contains(preset.id));
      box.setOnCheckedChangeListener(
          (ignored, checked) -> AdvancedLtAiPresets.setPresetSelected(this, preset.id, checked));
      presetsCard.addView(box, matchWrap());
    }
    content.addView(presetsCard, sectionParams());

    addSectionLabel(content, tr("Vertimo kalbos", "Translation languages"));
    content.addView(
        card(
            row(
                R.id.advanced_lt_settings_translate_languages,
                tr("Kalbos vertimui", "Translation languages"),
                formatSelectedTranslateLanguagesSummary(),
                ignored -> openScreen(SCREEN_TRANSLATE_LANGUAGES))));

    addBottomSpace(content);
  }

  @NonNull
  private String formatSelectedTranslateLanguagesSummary() {
    final List<AdvancedLtTranslateLanguages.Language> selected =
        AdvancedLtTranslateLanguages.getSelectedLanguages(this);
    final boolean lt = isLithuanian();
    final StringBuilder summary = new StringBuilder();
    final int previewCount = Math.min(selected.size(), 5);
    for (int i = 0; i < previewCount; i++) {
      if (i > 0) summary.append(", ");
      summary.append(selected.get(i).name(lt));
    }
    if (selected.size() > previewCount) {
      summary.append(" (+").append(selected.size() - previewCount).append(')');
    }
    return summary.toString();
  }

  private void showTranslateLanguages() {
    mCurrentScreen = SCREEN_TRANSLATE_LANGUAGES;
    final LinearLayout content = page(tr("Vertimo kalbos", "Translation languages"), true);
    addIntro(
        content,
        tr(
            "Pažymėkite kalbas, kurios bus rodomos AI vertimo sąraše.",
            "Select the languages shown in the AI translation dropdown."));

    final LinearLayout list = new LinearLayout(this);
    list.setId(R.id.advanced_lt_translate_languages_list);
    list.setOrientation(LinearLayout.VERTICAL);
    list.setBackground(rounded(CARD, 28, 0, Color.TRANSPARENT));
    final Set<String> selectedCodes = AdvancedLtTranslateLanguages.getSelectedCodes(this);
    final boolean lt = isLithuanian();
    for (int i = 0; i < AdvancedLtTranslateLanguages.ALL.size(); i++) {
      if (i > 0) list.addView(divider(dp(56)));
      final AdvancedLtTranslateLanguages.Language language = AdvancedLtTranslateLanguages.ALL.get(i);
      final CheckBox box = new CheckBox(this);
      box.setText(language.name(lt));
      box.setTextColor(PRIMARY);
      box.setTextSize(16f);
      box.setPadding(dp(20), dp(6), dp(20), dp(6));
      box.setMinHeight(dp(52));
      CompoundButtonCompat.setButtonTintList(box, checkTint());
      box.setChecked(selectedCodes.contains(language.code));
      box.setOnCheckedChangeListener(
          (button, checked) -> {
            if (!AdvancedLtTranslateLanguages.setLanguageSelected(this, language.code, checked)) {
              button.setChecked(true);
              toast(
                  tr(
                      "Turi likti bent viena kalba",
                      "At least one language must stay selected"));
            }
          });
      list.addView(box, matchWrap());
    }
    content.addView(list, sectionParams());
    addBottomSpace(content);
  }

  private void showAbout() {
    mCurrentScreen = SCREEN_ABOUT;
    final LinearLayout content = page(tr("Apie", "About"), true);
    final LinearLayout about = new LinearLayout(this);
    about.setOrientation(LinearLayout.VERTICAL);
    about.setPadding(dp(24), dp(24), dp(24), dp(24));
    about.setBackground(rounded(CARD, 28, 0, Color.TRANSPARENT));

    final TextView aboutHeading = text(tr("Apie", "About"), 21f, PRIMARY);
    aboutHeading.setTypeface(Typeface.DEFAULT_BOLD);
    about.addView(aboutHeading);
    final TextView description =
        text(
            tr(
                "Baltboard yra patobulinta ir individualiai pritaikyta klaviatūros versija su moderniu dizainu, specializuotomis lietuviško išdėstymo funkcijomis ir papildomu AI teksto perrašymo palaikymu.",
                "Baltboard is a customized and enhanced keyboard version featuring modern visual designs and specialized functions for Lithuanian layouts, as well as added AI rewrite support."),
            16f,
            PRIMARY);
    description.setPadding(0, dp(10), 0, dp(22));
    about.addView(description);

    final TextView creditsHeading = text(tr("Atvirasis kodas ir autoriai", "Open Source & Credits"), 21f, PRIMARY);
    creditsHeading.setTypeface(Typeface.DEFAULT_BOLD);
    about.addView(creditsHeading);
    final TextView credits =
        text(
            tr(
                "Ši programa sukurta naudojant atvirojo kodo projekto AnySoftKeyboard kodą. Labai vertiname originalių AnySoftKeyboard autorių ir bendruomenės darbą.\n\nPrograma licencijuojama pagal Apache License, Version 2.0 (toliau – Licencija).",
                "This application is based on and includes code from the open-source project AnySoftKeyboard. We highly appreciate the work of the original AnySoftKeyboard contributors.\n\nLicensed under the Apache License, Version 2.0 (the \"License\")."),
            16f,
            PRIMARY);
    credits.setPadding(0, dp(10), 0, dp(18));
    about.addView(credits);

    final TextView repository =
        text(
            tr(
                "Originalus projektas: AnySoftKeyboard\nPirminis kodas: https://github.com/AnySoftKeyboard/AnySoftKeyboard",
                "Original repository: AnySoftKeyboard\nSource code: https://github.com/AnySoftKeyboard/AnySoftKeyboard"),
            15f,
            ACCENT);
    Linkify.addLinks(repository, Linkify.WEB_URLS);
    repository.setMovementMethod(LinkMovementMethod.getInstance());
    about.addView(repository);

    final TextView version =
        text(tr("Versija ", "Version ") + BuildConfig.VERSION_NAME, 14f, SECONDARY);
    version.setPadding(0, dp(4), 0, dp(20));
    about.addView(version);
    content.addView(about, sectionParams());
    addBottomSpace(content);
  }

  private void createSettingsLayout() {
    mSettingsRoot = new FrameLayout(this);
    mSettingsRoot.setId(R.id.advanced_lt_settings_root);
    mSettingsRoot.setBackgroundColor(BACKGROUND);
    mPanes = new LinearLayout(this);
    mPanes.setOrientation(LinearLayout.HORIZONTAL);
    mSettingsRoot.addView(mPanes, new FrameLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT,
        Gravity.TOP | Gravity.CENTER_HORIZONTAL));
    ViewCompat.setOnApplyWindowInsetsListener(mSettingsRoot, (view, windowInsets) -> {
      final Insets safe = windowInsets.getInsets(
          WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout()
              | WindowInsetsCompat.Type.ime());
      view.setPadding(safe.left, safe.top, safe.right, safe.bottom);
      refreshPanes();
      final ScrollView detail = mDetail;
      if (detail != null && windowInsets.isVisible(WindowInsetsCompat.Type.ime())) {
        final View focused = detail.findFocus();
        if (focused instanceof EditText) focused.post(() -> {
          if (detail != mDetail || !focused.hasFocus()) return;
          android.graphics.Rect bounds = new android.graphics.Rect();
          focused.getDrawingRect(bounds);
          detail.offsetDescendantRectToMyCoords(focused, bounds);
          detail.smoothScrollTo(0, Math.max(0, bounds.top - dp(16)));
        });
      }
      return windowInsets;
    });
    mSettingsRoot.addOnLayoutChangeListener(
        (view, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> {
          if (right - left != oldRight - oldLeft) refreshPanes();
        });
    setContentView(mSettingsRoot);
    ViewCompat.requestApplyInsets(mSettingsRoot);
  }

  private void refreshPanes() {
    if (mNavigation == null) return;
    final int windowWidth = mSettingsRoot.getWidth() > 0
        ? mSettingsRoot.getWidth() : dp(getResources().getConfiguration().screenWidthDp);
    final int availableWidth =
        windowWidth - mSettingsRoot.getPaddingLeft() - mSettingsRoot.getPaddingRight();
    final boolean wide = availableWidth >= dp(TWO_PANE_WIDTH_DP);
    final boolean split = wide && mDetail != null;
    final int margin = dp(wide ? 24 : 16);
    final int width = Math.max(1, Math.min(availableWidth - 2 * margin, dp(split ? 1120 : 600)));
    final var paneParams = (FrameLayout.LayoutParams) mPanes.getLayoutParams();
    if (paneParams.width != width) {
      paneParams.width = width;
      mPanes.setLayoutParams(paneParams);
    }
    final int navigationWidth = split ? Math.min(dp(300), Math.round(width * 0.38f)) : width;
    sizePane(mNavigation, navigationWidth, 0);
    mNavigationHeading.setTextSize(split ? 29f : 36f);
    mNavigationHeading.setMinimumHeight(dp(split ? 72 : 100));
    mNavigation.setVisibility(mDetail == null || split ? View.VISIBLE : View.GONE);
    if (mDetail != null) {
      final int gap = split ? dp(20) : 0;
      sizePane(mDetail, split ? width - navigationWidth - gap : width, gap);
    }
    final int activeNavScreen =
        switch (mCurrentScreen) {
          case SCREEN_USER_DICTIONARY -> SCREEN_CORRECTION;
          case SCREEN_TOOLBAR -> SCREEN_APPEARANCE;
          case SCREEN_SNIPPETS -> SCREEN_TYPING;
          case SCREEN_TRANSLATE_LANGUAGES -> SCREEN_AI;
          default -> mCurrentScreen;
        };
    for (int index = 0; index < mNavigationRows.size(); index++) {
      final View row = mNavigationRows.valueAt(index);
      final boolean selected = split && mNavigationRows.keyAt(index) == activeNavScreen;
      row.setActivated(selected);
      row.setSelected(selected);
    }
    if (mThemeSummary != null) mThemeSummary.setText(currentThemeName());
  }

  private static void sizePane(ScrollView pane, int width, int gap) {
    final var params = (LinearLayout.LayoutParams) pane.getLayoutParams();
    if (params.width == width && params.getMarginStart() == gap) return;
    params.width = width;
    params.setMarginStart(gap);
    pane.setLayoutParams(params);
  }

  @NonNull
  private LinearLayout page(@NonNull String title, boolean showBack) {
    final boolean navigation = mCurrentScreen == SCREEN_MAIN;
    final ScrollView scroll = new ScrollView(this);
    scroll.setId(navigation ? R.id.advanced_lt_settings_main : R.id.advanced_lt_settings_detail);
    scroll.setFillViewport(true);
    scroll.setClipToPadding(true);
    scroll.setVerticalScrollBarEnabled(false);
    scroll.setFocusableInTouchMode(true);
    final LinearLayout content = new LinearLayout(this);
    content.setOrientation(LinearLayout.VERTICAL);
    content.setPadding(0, dp(8), 0, 0);
    scroll.addView(content, matchWrap());

    final LinearLayout header = new LinearLayout(this);
    header.setGravity(Gravity.CENTER_VERTICAL);
    if (showBack) {
      final android.widget.ImageButton back = new android.widget.ImageButton(this);
      back.setImageResource(R.drawable.advanced_lt_ic_arrow_back);
      back.setColorFilter(PRIMARY);
      back.setBackgroundColor(Color.TRANSPARENT);
      back.setScaleType(android.widget.ImageButton.ScaleType.FIT_CENTER);
      back.setPadding(dp(12), dp(24), dp(12), dp(24));
      back.setContentDescription(tr("Atgal", "Back"));
      back.setOnClickListener(ignored -> navigateBack());
      header.addView(back, new LinearLayout.LayoutParams(dp(48), dp(72)));
    }
    final TextView heading = text(title, showBack ? 29f : 36f, PRIMARY);
    heading.setGravity(Gravity.CENTER_VERTICAL);
    heading.setTypeface(Typeface.DEFAULT_BOLD);
    heading.setMinimumHeight(dp(showBack ? 72 : 100));
    header.addView(heading, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
    content.addView(header, matchWrap());
    setTitle(title);
    if (navigation) {
      mNavigation = scroll;
      mNavigationHeading = heading;
    } else {
      if (mDetail != null) {
        if (mDetail.findFocus() instanceof EditText) {
          final var controller = ViewCompat.getWindowInsetsController(mDetail);
          if (controller != null) controller.hide(WindowInsetsCompat.Type.ime());
        }
        mPanes.removeView(mDetail);
      }
      mDetail = scroll;
    }
    mPanes.addView(scroll, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT));
    refreshPanes();
    return content;
  }

  private View row(
      int id,
      @NonNull String title,
      @NonNull String summary,
      @NonNull View.OnClickListener listener) {
    final LinearLayout row = new LinearLayout(this);
    if (id != View.NO_ID) row.setId(id);
    row.setOrientation(LinearLayout.HORIZONTAL);
    row.setGravity(Gravity.CENTER_VERTICAL);
    row.setPadding(0, dp(12), 0, dp(12));
    row.setMinimumHeight(dp(78));
    row.setClickable(true);
    row.setFocusable(true);
    row.setOnClickListener(listener);

    final LinearLayout labels = new LinearLayout(this);
    labels.setOrientation(LinearLayout.VERTICAL);
    labels.addView(text(title, 18f, PRIMARY));
    final TextView detail = text(summary, 14f, SECONDARY);
    if (id == R.id.advanced_lt_settings_themes) mThemeSummary = detail;
    detail.setPadding(0, dp(3), 0, 0);
    labels.addView(detail);
    final var labelParams = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
    labelParams.setMarginStart(dp(20));
    labelParams.setMarginEnd(dp(8));
    row.addView(labels, labelParams);
    final TextView arrow = text("›", 31f, SECONDARY);
    arrow.setGravity(Gravity.CENTER);
    final var arrowParams = new LinearLayout.LayoutParams(dp(26), dp(50));
    arrowParams.setMarginEnd(dp(14));
    row.addView(arrow, arrowParams);
    return row;
  }

  private View settingSwitch(
      @NonNull String title, @NonNull String summary, int keyResource, int defaultResource) {
    return preferenceSwitch(
        title,
        summary,
        keyboardPreferences(),
        getString(keyResource),
        getResources().getBoolean(defaultResource));
  }

  private View preferenceSwitch(
      @NonNull String title,
      @NonNull String summary,
      @NonNull SharedPreferences preferences,
      @NonNull String key,
      boolean defaultValue) {
    return switchRow(title, summary, preferences.getBoolean(key, defaultValue), View.NO_ID,
        (ignored, checked) -> preferences.edit().putBoolean(key, checked).apply());
  }

  private View switchRow(String title, String summary, boolean checked, int id,
      android.widget.CompoundButton.OnCheckedChangeListener listener) {
    final LinearLayout container = new LinearLayout(this);
    container.setOrientation(LinearLayout.HORIZONTAL);
    container.setGravity(Gravity.CENTER_VERTICAL);
    container.setPadding(0, dp(12), 0, dp(12));
    container.setMinimumHeight(dp(78));

    final LinearLayout labels = new LinearLayout(this);
    labels.setOrientation(LinearLayout.VERTICAL);
    labels.addView(text(title, 17f, PRIMARY));
    final TextView detail = text(summary, 14f, SECONDARY);
    detail.setPadding(0, dp(3), 0, 0);
    labels.addView(detail);
    final var labelParams = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
    labelParams.setMarginStart(dp(20));
    labelParams.setMarginEnd(dp(12));
    container.addView(labels, labelParams);

    final SwitchCompat toggle = new SwitchCompat(this);
    toggle.setId(id);
    toggle.setShowText(false);
    toggle.setChecked(checked);
    toggle.setOnCheckedChangeListener(listener);
    final var toggleParams = new LinearLayout.LayoutParams(dp(58), dp(48));
    toggleParams.setMarginEnd(dp(16));
    container.addView(toggle, toggleParams);
    container.setClickable(true);
    container.setFocusable(true);
    container.setOnClickListener(ignored -> toggle.setChecked(!toggle.isChecked()));
    return container;
  }

  private View choiceSetting(
      @NonNull String title,
      int keyResource,
      @NonNull String defaultValue,
      @NonNull String[] labels,
      @NonNull String[] values) {
    return choiceSetting(title, keyResource, defaultValue, labels, values, null);
  }

  private View choiceSetting(
      @NonNull String title,
      int keyResource,
      @NonNull String defaultValue,
      @NonNull String[] labels,
      @NonNull String[] values,
      @Nullable java.util.function.Consumer<String> onSelected) {
    final SharedPreferences preferences = keyboardPreferences();
    final String key = getString(keyResource);
    final String current = preferences.getString(key, defaultValue);
    int initialSelected = 0;
    for (int index = 0; index < values.length; index++) {
      if (values[index].equals(current)) initialSelected = index;
    }
    final int[] selected = {initialSelected};
    final View settingRow = row(View.NO_ID, title, labels[initialSelected], ignored -> {});
    final TextView summaryView =
        (TextView) ((LinearLayout) ((LinearLayout) settingRow).getChildAt(0)).getChildAt(1);
    settingRow.setOnClickListener(
        ignored ->
            new AlertDialog.Builder(this)
                .setTitle(title)
                .setSingleChoiceItems(
                    labels,
                    selected[0],
                    (dialog, which) -> {
                      selected[0] = which;
                      preferences.edit().putString(key, values[which]).apply();
                      summaryView.setText(labels[which]);
                      if (onSelected != null) onSelected.accept(values[which]);
                      dialog.dismiss();
                    })
                .setNegativeButton(tr("Atšaukti", "Cancel"), null)
                .show());
    return settingRow;
  }

  private View intSlider(
      @NonNull String title,
      @NonNull String summary,
      int keyResource,
      int defaultResource,
      int minimum,
      int maximum,
      @NonNull String suffix) {
    final SharedPreferences preferences = keyboardPreferences();
    final String key = getString(keyResource);
    final LinearLayout container = sliderContainer(title, summary);
    final TextView value = text("", 14f, SECONDARY);
    value.setGravity(Gravity.END);
    container.addView(value, insetMatchWrap(20, 20));
    final SeekBar seekBar = new SeekBar(this);
    seekBar.setMax(maximum - minimum);
    seekBar.setProgress(
        Math.max(
            0,
            Math.min(
                maximum - minimum,
                preferences.getInt(key, getResources().getInteger(defaultResource)) - minimum)));
    value.setText((seekBar.getProgress() + minimum) + suffix);
    seekBar.setOnSeekBarChangeListener(
        new SeekBar.OnSeekBarChangeListener() {
          @Override
          public void onProgressChanged(SeekBar ignored, int progress, boolean fromUser) {
            final int actual = progress + minimum;
            value.setText(actual + suffix);
            if (fromUser) preferences.edit().putInt(key, actual).apply();
          }

          @Override
          public void onStartTrackingTouch(SeekBar ignored) {}

          @Override
          public void onStopTrackingTouch(SeekBar ignored) {}
        });
    container.addView(seekBar, insetMatchWrap(20, 20));
    return container;
  }

  private View stringSlider(
      @NonNull String title,
      @NonNull String summary,
      int keyResource,
      int defaultResource,
      @NonNull String[] values) {
    final SharedPreferences preferences = keyboardPreferences();
    final String key = getString(keyResource);
    final String current = preferences.getString(key, getString(defaultResource));
    int selected = 0;
    for (int index = 0; index < values.length; index++) {
      if (values[index].equals(current)) selected = index;
    }
    final LinearLayout container = sliderContainer(title, summary);
    final TextView value = text(values[selected], 14f, SECONDARY);
    value.setGravity(Gravity.END);
    container.addView(value, insetMatchWrap(20, 20));
    final SeekBar seekBar = new SeekBar(this);
    seekBar.setMax(values.length - 1);
    seekBar.setProgress(selected);
    seekBar.setOnSeekBarChangeListener(
        new SeekBar.OnSeekBarChangeListener() {
          @Override
          public void onProgressChanged(SeekBar ignored, int progress, boolean fromUser) {
            value.setText(values[progress]);
            if (fromUser) preferences.edit().putString(key, values[progress]).apply();
          }

          @Override
          public void onStartTrackingTouch(SeekBar ignored) {}

          @Override
          public void onStopTrackingTouch(SeekBar ignored) {}
        });
    container.addView(seekBar, insetMatchWrap(20, 20));
    return container;
  }

  private LinearLayout sliderContainer(@NonNull String title, @NonNull String summary) {
    final LinearLayout container = new LinearLayout(this);
    container.setOrientation(LinearLayout.VERTICAL);
    container.setPadding(0, dp(14), 0, dp(10));
    container.addView(text(title, 17f, PRIMARY), insetMatchWrap(20, 20));
    final TextView detail = text(summary, 14f, SECONDARY);
    detail.setPadding(0, dp(3), 0, 0);
    container.addView(detail, insetMatchWrap(20, 20));
    return container;
  }

  private View infoCard(@NonNull String message) {
    final TextView info = text(message, 16f, PRIMARY);
    info.setPadding(dp(22), dp(20), dp(22), dp(20));
    info.setBackground(rounded(CARD, 28, 0, Color.TRANSPARENT));
    info.setLayoutParams(sectionParams());
    return info;
  }

  private View guideCard(
      @NonNull String title,
      @NonNull String summary,
      @NonNull String buttonTitle,
      @NonNull View.OnClickListener listener,
      boolean complete) {
    final LinearLayout guide = new LinearLayout(this);
    guide.setOrientation(LinearLayout.VERTICAL);
    guide.setPadding(dp(22), dp(20), dp(22), dp(20));
    guide.setBackground(rounded(CARD, 28, 0, Color.TRANSPARENT));
    final TextView heading = text((complete ? "✓  " : "") + title, 19f, PRIMARY);
    heading.setTypeface(Typeface.DEFAULT_BOLD);
    guide.addView(heading, matchWrap());
    final TextView detail = text(summary, 15f, complete ? Color.rgb(127, 214, 154) : SECONDARY);
    detail.setPadding(0, dp(7), 0, dp(8));
    guide.addView(detail, matchWrap());
    final Button action = secondaryButton(buttonTitle);
    action.setOnClickListener(listener);
    guide.addView(action, buttonParams());
    guide.setLayoutParams(sectionParams());
    return guide;
  }

  private SharedPreferences keyboardPreferences() {
    return DirectBootAwareSharedPreferences.create(getApplicationContext());
  }

  private View card(View... rows) {
    final LinearLayout card = new LinearLayout(this);
    card.setOrientation(LinearLayout.VERTICAL);
    card.setBackground(rounded(CARD, 28, 0, Color.TRANSPARENT));
    for (int index = 0; index < rows.length; index++) {
      card.addView(rows[index], matchWrap());
      if (index < rows.length - 1) card.addView(divider(dp(22)));
    }
    card.setLayoutParams(sectionParams());
    return card;
  }

  private void addSectionLabel(LinearLayout content, String label) {
    final TextView section = text(label, 14f, SECONDARY);
    section.setTypeface(Typeface.DEFAULT_BOLD);
    final var params = insetMatchWrap(8, 8);
    params.topMargin = dp(16);
    params.bottomMargin = dp(7);
    content.addView(section, params);
  }

  private void addIntro(LinearLayout content, String intro) {
    final TextView view = text(intro, 16f, SECONDARY);
    final var params = insetMatchWrap(8, 8);
    params.bottomMargin = dp(12);
    content.addView(view, params);
  }

  private void addBottomSpace(LinearLayout content) {
    content.addView(new View(this), new LinearLayout.LayoutParams(1, dp(32)));
  }

  private View divider(int startMargin) {
    final View divider = new View(this);
    divider.setBackgroundColor(DIVIDER);
    final LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, dp(1));
    params.leftMargin = startMargin;
    params.rightMargin = dp(18);
    divider.setLayoutParams(params);
    return divider;
  }

  private RadioButton themeChoice(int id, String label, String themeId, String currentId) {
    final RadioButton choice = new RadioButton(this);
    choice.setId(id);
    choice.setText(label);
    choice.setTextColor(PRIMARY);
    choice.setTextSize(18f);
    choice.setGravity(Gravity.CENTER_VERTICAL);
    choice.setPadding(0, dp(8), 0, dp(8));
    final var params = new RadioGroup.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    params.setMarginStart(dp(16));
    params.setMarginEnd(dp(16));
    choice.setLayoutParams(params);
    choice.setMinHeight(dp(68));
    CompoundButtonCompat.setButtonTintList(choice, checkTint());
    choice.setChecked(themeId.equals(currentId));
    return choice;
  }

  private ColorStateList checkTint() {
    return new ColorStateList(
        new int[][] {new int[] {android.R.attr.state_checked}, new int[] {}},
        new int[] {ACCENT, SECONDARY});
  }

  private TextView label(String value) {
    final TextView label = text(value, 15f, SECONDARY);
    label.setTypeface(Typeface.DEFAULT_BOLD);
    return label;
  }

  private TextView labelWithTopMargin(String value) {
    final TextView label = label(value);
    label.setPadding(0, dp(16), 0, 0);
    return label;
  }

  private EditText field(String hint) {
    final EditText field = new EditText(this);
    field.setSingleLine(true);
    field.setTextColor(PRIMARY);
    field.setHintTextColor(SECONDARY);
    field.setTextSize(16f);
    field.setHint(hint);
    field.setPadding(dp(14), 0, dp(14), 0);
    field.setBackground(rounded(FIELD, 14, 1, DIVIDER));
    return field;
  }

  private EditText instructionEditor(
      LinearLayout form,
      String title,
      String value,
      String defaultValue) {
    final EditText instruction = field(title);
    final LinearLayout header = new LinearLayout(this);
    header.setGravity(Gravity.CENTER_VERTICAL);
    final TextView heading = label(title);
    header.addView(heading, new LinearLayout.LayoutParams(0, -2, 1f));
    final Button restore = button(tr("Atkurti", "Set default"));
    restore.setBackgroundResource(android.R.drawable.list_selector_background);
    restore.setTextColor(Build.VERSION.SDK_INT >= 31
        ? getColor(R.color.advanced_lt_pressed_light_color) : ACCENT);
    restore.setMinHeight(dp(48));
    restore.setOnClickListener(view -> instruction.setText(defaultValue));
    header.addView(restore, new LinearLayout.LayoutParams(-2, -2));
    form.addView(header, matchWrap());
    instruction.setSingleLine(false);
    instruction.setMinLines(3);
    instruction.setMaxLines(3);
    instruction.setEllipsize(TextUtils.TruncateAt.END);
    instruction.setVerticalFadingEdgeEnabled(true);
    instruction.setFadingEdgeLength(dp(20));
    instruction.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
    instruction.setVerticalScrollBarEnabled(true);
    instruction.setText(value);
    instruction.setGravity(Gravity.TOP | Gravity.START);
    instruction.setPadding(dp(14), dp(14), dp(14), dp(14));

    final FrameLayout.LayoutParams instructionParams = new FrameLayout.LayoutParams(-1, -2);
    final FrameLayout instructionFrame = new FrameLayout(this);
    instructionFrame.addView(instruction, instructionParams);
    final View instructionFade = new View(this);
    instructionFade.setBackground(
        new GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            new int[] {Color.TRANSPARENT, FIELD}));
    instructionFade.setClickable(false);
    final FrameLayout.LayoutParams fadeParams =
        new FrameLayout.LayoutParams(-1, instruction.getLineHeight(), Gravity.BOTTOM);
    fadeParams.setMargins(dp(14), 0, dp(14), dp(14));
    instructionFrame.addView(instructionFade, fadeParams);
    form.addView(instructionFrame, matchWrap());

    instruction.setOnFocusChangeListener((view, focused) -> {
      if (focused) {
        instructionFade.setVisibility(View.GONE);
        instruction.setMaxLines(Integer.MAX_VALUE);
        instruction.setEllipsize(null);
        instruction.setMinLines(6);
        instructionParams.height = ViewGroup.LayoutParams.WRAP_CONTENT;
        instruction.setLayoutParams(instructionParams);
        view.postDelayed(() -> {
          if (!view.hasFocus()) return;
          final var imm =
              (android.view.inputmethod.InputMethodManager)
                  getSystemService(Context.INPUT_METHOD_SERVICE);
          if (imm != null) {
            imm.showSoftInput(view, android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT);
          }
          view.requestRectangleOnScreen(
              new android.graphics.Rect(0, 0, view.getWidth(), view.getHeight()), false);
        }, 250);
      } else {
        instructionFade.setVisibility(View.VISIBLE);
        instruction.setMaxLines(3);
        instruction.setEllipsize(TextUtils.TruncateAt.END);
        instruction.setMinLines(3);
        instructionParams.height = ViewGroup.LayoutParams.WRAP_CONTENT;
        instruction.scrollTo(0, 0);
        instruction.setLayoutParams(instructionParams);
      }
    });
    instruction.setOnClickListener(view -> {
      view.requestFocus();
      final var imm =
          (android.view.inputmethod.InputMethodManager)
              getSystemService(Context.INPUT_METHOD_SERVICE);
      if (imm != null) {
        imm.showSoftInput(view, android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT);
      }
    });

    return instruction;
  }

  private Button primaryButton(String title) {
    final Button button = button(title);
    button.setTextColor(PRIMARY);
    button.setBackground(rounded(ACCENT, 16, 0, Color.TRANSPARENT));
    return button;
  }

  private Button secondaryButton(String title) {
    final Button button = button(title);
    button.setTextColor(PRIMARY);
    button.setBackground(rounded(FIELD, 16, 1, DIVIDER));
    return button;
  }

  private Button button(String title) {
    final Button button = new Button(this);
    button.setText(title);
    button.setTextSize(16f);
    button.setAllCaps(false);
    button.setGravity(Gravity.CENTER);
    button.setMinHeight(0);
    button.setMinimumHeight(0);
    return button;
  }

  private TextView text(String value, float size, int color) {
    final TextView text = new TextView(this);
    text.setText(value);
    text.setTextSize(size);
    text.setTextColor(color);
    text.setLineSpacing(0f, 1.12f);
    return text;
  }

  private GradientDrawable rounded(int color, int radiusDp, int strokeDp, int strokeColor) {
    final GradientDrawable drawable = new GradientDrawable();
    drawable.setColor(color);
    drawable.setCornerRadius(dp(radiusDp));
    if (strokeDp > 0) drawable.setStroke(dp(strokeDp), strokeColor);
    return drawable;
  }

  private LinearLayout.LayoutParams matchWrap() {
    return new LinearLayout.LayoutParams(-1, -2);
  }

  private LinearLayout.LayoutParams sectionParams() {
    final LinearLayout.LayoutParams params = matchWrap();
    params.bottomMargin = dp(12);
    return params;
  }

  private LinearLayout.LayoutParams insetMatchWrap(int start, int end) {
    final var params = matchWrap();
    params.setMarginStart(dp(start));
    params.setMarginEnd(dp(end));
    return params;
  }

  private LinearLayout.LayoutParams fieldParams() {
    final LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, dp(52));
    params.topMargin = dp(7);
    return params;
  }

  private LinearLayout.LayoutParams buttonParams() {
    final LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, dp(52));
    params.topMargin = dp(12);
    return params;
  }

  private String currentThemeName() {
    final String current = AnyApplication.getKeyboardThemeFactory(this).getEnabledAddOn().getId();
    if ("auto".equals(com.anysoftkeyboard.prefs.DirectBootAwareSharedPreferences.create(this)
        .getString(AdvancedLtTheme.MODE, "manual"))) return "Auto";
    return AdvancedLtTheme.isLightTheme(current) ? "Day" : "Night";
  }

  private int dp(int value) {
    return Math.round(value * getResources().getDisplayMetrics().density);
  }

  private void toast(@NonNull String message) {
    Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
  }

  private boolean isLithuanian() {
    return AdvancedLtTheme.isLithuanian(this);
  }

  @NonNull
  private String tr(@NonNull String lithuanian, @NonNull String english) {
    return isLithuanian() ? lithuanian : english;
  }

  private void addTestInputCard(@NonNull LinearLayout content) {
    addSectionLabel(content, tr("Išbandyti klaviatūrą", "Test keyboard"));
    final LinearLayout container = new LinearLayout(this);
    container.setOrientation(LinearLayout.VERTICAL);
    container.setPadding(dp(18), dp(16), dp(18), dp(16));
    container.setBackground(rounded(CARD, 28, 0, Color.TRANSPARENT));
    final EditText testInput = field(tr("Išbandykite klaviatūrą čia…", "Test your keyboard here…"));
    testInput.setId(R.id.advanced_lt_test_input);
    testInput.setSingleLine(false);
    testInput.setMinLines(2);
    testInput.setMaxLines(4);
    testInput.setGravity(Gravity.TOP | Gravity.START);
    testInput.setPadding(dp(14), dp(12), dp(14), dp(12));
    container.addView(testInput, matchWrap());
    content.addView(container, sectionParams());
  }

  private void showToolbar() {
    mCurrentScreen = SCREEN_TOOLBAR;
    final LinearLayout content = page(tr("Įrankių juosta", "Toolbar"), true);
    addIntro(
        content,
        tr(
            "Įjunkite, išjunkite arba pakeiskite įrankių juostos mygtukų eiliškumą.",
            "Enable, disable or reorder toolbar buttons."));

    final LinearLayout listCard = new LinearLayout(this);
    listCard.setOrientation(LinearLayout.VERTICAL);
    listCard.setBackground(rounded(CARD, 28, 0, Color.TRANSPARENT));
    final List<String> order = AdvancedLtToolbarConfig.getLeftOrder(this);
    for (int i = 0; i < order.size(); i++) {
      final String id = order.get(i);
      if (i > 0) listCard.addView(divider(dp(20)));
      listCard.addView(toolbarConfigRow(id, i > 0, i < order.size() - 1), matchWrap());
    }
    listCard.addView(divider(dp(20)));
    listCard.addView(toolbarConfigRow(AdvancedLtToolbarConfig.ACTION_UNDO, false, false), matchWrap());
    content.addView(listCard, sectionParams());

    final Button reset = secondaryButton(tr("Atkurti numatytuosius", "Reset defaults"));
    reset.setOnClickListener(
        ignored -> {
          AdvancedLtToolbarConfig.resetDefaults(this);
          mCurrentScreen = -1;
          openScreen(SCREEN_TOOLBAR);
          toast(tr("Numatytieji nustatymai atkurti", "Defaults restored"));
        });
    content.addView(reset, buttonParams());
    addBottomSpace(content);
  }

  private View toolbarConfigRow(@NonNull String actionId, boolean canMoveUp, boolean canMoveDown) {
    final LinearLayout row = new LinearLayout(this);
    row.setOrientation(LinearLayout.HORIZONTAL);
    row.setGravity(Gravity.CENTER_VERTICAL);
    row.setPadding(dp(16), dp(10), dp(12), dp(10));
    row.setMinimumHeight(dp(64));

    final TextView title = text(toolbarActionLabel(actionId), 16f, PRIMARY);
    row.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

    if (canMoveUp) {
      final Button up = button("↑");
      up.setTextColor(SECONDARY);
      up.setBackgroundColor(Color.TRANSPARENT);
      up.setOnClickListener(
          ignored -> {
            AdvancedLtToolbarConfig.moveLeftAction(this, actionId, -1);
            mCurrentScreen = -1;
            openScreen(SCREEN_TOOLBAR);
          });
      row.addView(up, new LinearLayout.LayoutParams(dp(40), dp(40)));
    }
    if (canMoveDown) {
      final Button down = button("↓");
      down.setTextColor(SECONDARY);
      down.setBackgroundColor(Color.TRANSPARENT);
      down.setOnClickListener(
          ignored -> {
            AdvancedLtToolbarConfig.moveLeftAction(this, actionId, 1);
            mCurrentScreen = -1;
            openScreen(SCREEN_TOOLBAR);
          });
      row.addView(down, new LinearLayout.LayoutParams(dp(40), dp(40)));
    }

    final SwitchCompat toggle = new SwitchCompat(this);
    final int switchId = toolbarActionViewId(actionId);
    if (switchId != View.NO_ID) toggle.setId(switchId);
    toggle.setChecked(AdvancedLtToolbarConfig.isEnabled(this, actionId));
    toggle.setOnCheckedChangeListener(
        (ignored, checked) -> AdvancedLtToolbarConfig.setEnabled(this, actionId, checked));
    row.addView(toggle, new LinearLayout.LayoutParams(dp(58), dp(44)));
    return row;
  }

  private int toolbarActionViewId(@NonNull String actionId) {
    return switch (actionId) {
      case AdvancedLtToolbarConfig.ACTION_VOICE -> R.id.advanced_lt_toolbar_voice;
      case AdvancedLtToolbarConfig.ACTION_REDO -> R.id.advanced_lt_toolbar_redo;
      case AdvancedLtToolbarConfig.ACTION_INCOGNITO -> R.id.advanced_lt_toolbar_incognito;
      case AdvancedLtToolbarConfig.ACTION_ONE_HANDED -> R.id.advanced_lt_toolbar_one_handed;
      case AdvancedLtToolbarConfig.ACTION_TEXT_EDIT -> R.id.advanced_lt_toolbar_text_edit;
      default -> View.NO_ID;
    };
  }

  @NonNull
  private String toolbarActionLabel(@NonNull String actionId) {
    return switch (actionId) {
      case AdvancedLtToolbarConfig.ACTION_AI -> tr("AI taisymas (✦)", "AI rewrite (✦)");
      case AdvancedLtToolbarConfig.ACTION_TRANSLATE -> tr("AI vertimas", "AI translate");
      case AdvancedLtToolbarConfig.ACTION_EMOJI -> "Emoji";
      case AdvancedLtToolbarConfig.ACTION_CLIPBOARD -> tr("Iškarpinė", "Clipboard");
      case AdvancedLtToolbarConfig.ACTION_VOICE -> tr("Įvestis balsu", "Voice input");
      case AdvancedLtToolbarConfig.ACTION_REDO -> tr("Grąžinti pakeitimą (Redo)", "Redo");
      case AdvancedLtToolbarConfig.ACTION_INCOGNITO -> tr("Privatus režimas (Incognito)", "Incognito mode");
      case AdvancedLtToolbarConfig.ACTION_ONE_HANDED -> tr("Vienos rankos režimas", "One-handed mode");
      case AdvancedLtToolbarConfig.ACTION_TEXT_EDIT -> tr("Teksto redagavimo skydelis", "Text editing panel");
      case AdvancedLtToolbarConfig.ACTION_UNDO -> tr("Atšaukti (Undo)", "Undo");
      default -> actionId;
    };
  }

  private void showSnippets() {
    mCurrentScreen = SCREEN_SNIPPETS;
    final LinearLayout content = page(tr("Prisegti šablonai", "Pinned snippets"), true);
    addIntro(
        content,
        tr(
            "Pridėkite arba redaguokite prisegtus tekstus, kurie visada lieka iškarpinėje.",
            "Add or edit pinned snippets that stay saved in your clipboard."));

    final Button add = primaryButton(tr("Pridėti naują šabloną", "Add new snippet"));
    add.setOnClickListener(ignored -> showSnippetDialog(-1, ""));
    content.addView(add, sectionParams());

    final List<BaltboardClipboardStore.StoredEntry> all = BaltboardClipboardStore.readAll(this);
    final LinearLayout listCard = new LinearLayout(this);
    listCard.setOrientation(LinearLayout.VERTICAL);
    listCard.setBackground(rounded(CARD, 28, 0, Color.TRANSPARENT));
    int pinnedCount = 0;
    for (int i = 0; i < all.size(); i++) {
      final BaltboardClipboardStore.StoredEntry entry = all.get(i);
      if (!entry.favorite) continue;
      if (pinnedCount > 0) listCard.addView(divider(dp(20)));
      pinnedCount++;
      final int historyIndex = i;
      listCard.addView(
          row(
              View.NO_ID,
              entry.text.length() > 60 ? entry.text.substring(0, 60) + "…" : entry.text,
              tr("Bakstelėkite norėdami redaguoti", "Tap to edit"),
              ignored -> showSnippetDialog(historyIndex, entry.text)),
          matchWrap());
    }
    if (pinnedCount == 0) {
      content.addView(
          infoCard(
              tr(
                  "Kol kas nėra prisegtų šablonų.",
                  "No pinned snippets yet.")));
    } else {
      content.addView(listCard, sectionParams());
    }
    addBottomSpace(content);
  }

  private void showSnippetDialog(int historyIndex, @NonNull String initialText) {
    final EditText input = field(tr("Įveskite tekstą…", "Enter text…"));
    input.setSingleLine(false);
    input.setMinLines(3);
    input.setMaxLines(6);
    input.setGravity(Gravity.TOP | Gravity.START);
    input.setPadding(dp(14), dp(12), dp(14), dp(12));
    input.setText(initialText);

    final FrameLayout wrapper = new FrameLayout(this);
    wrapper.setPadding(dp(20), dp(12), dp(20), dp(4));
    wrapper.addView(input, matchWrap());

    final AlertDialog.Builder builder =
        new AlertDialog.Builder(this)
            .setTitle(
                historyIndex >= 0
                    ? tr("Redaguoti šabloną", "Edit snippet")
                    : tr("Naujas šablonas", "New snippet"))
            .setView(wrapper)
            .setPositiveButton(
                tr("Išsaugoti", "Save"),
                (dialog, which) -> {
                  final String updated = input.getText().toString().trim();
                  if (!updated.isEmpty()) {
                    BaltboardClipboardStore.addOrUpdatePinned(this, historyIndex, updated);
                    mCurrentScreen = -1;
                    openScreen(SCREEN_SNIPPETS);
                  }
                })
            .setNegativeButton(tr("Atšaukti", "Cancel"), null);
    if (historyIndex >= 0) {
      builder.setNeutralButton(
          tr("Ištrinti", "Delete"),
          (dialog, which) -> {
            final List<BaltboardClipboardStore.StoredEntry> all =
                BaltboardClipboardStore.readAll(this);
            if (historyIndex < all.size()) {
              all.remove(historyIndex);
              BaltboardClipboardStore.writeAll(this, all);
              mCurrentScreen = -1;
              openScreen(SCREEN_SNIPPETS);
            }
          });
    }
    builder.show();
  }

  private void showUserDictionary() {
    mCurrentScreen = SCREEN_USER_DICTIONARY;
    final LinearLayout content = page(tr("Asmeninis žodynas", "Personal dictionary"), true);
    addIntro(
        content,
        tr(
            "Išsaugoti žodžiai naudojami siūlymams ir taisymui. Galite juos peržiūrėti, pridėti, redaguoti arba ištrinti.",
            "Saved words are used for suggestions and autocorrect. You can view, add, edit, or delete them."));

    final EditText searchInput = field(tr("Ieškoti žodžio…", "Search words…"));
    searchInput.setId(R.id.advanced_lt_user_dictionary_search);
    searchInput.setLayoutParams(new LinearLayout.LayoutParams(-1, dp(50)));

    final LinearLayout listHost = new LinearLayout(this);
    listHost.setId(R.id.advanced_lt_user_dictionary_list);
    listHost.setOrientation(LinearLayout.VERTICAL);

    final List<BaltboardUserDictionaryStore.SavedWord> allWords = new ArrayList<>();
    final boolean[] loaded = {false};

    final Runnable[] reloadHolder = new Runnable[1];
    final Runnable render =
        () ->
            renderUserDictionaryList(
                listHost,
                allWords,
                searchInput.getText().toString(),
                loaded[0],
                reloadHolder[0]);
    reloadHolder[0] =
        () ->
            mBackupExecutor.execute(
                () -> {
                  final List<BaltboardUserDictionaryStore.SavedWord> fetched =
                      BaltboardUserDictionaryStore.loadWords(getApplicationContext());
                  mMainHandler.post(
                      () -> {
                        if (isFinishing()
                            || isDestroyed()
                            || mCurrentScreen != SCREEN_USER_DICTIONARY) {
                          return;
                        }
                        allWords.clear();
                        allWords.addAll(fetched);
                        loaded[0] = true;
                        render.run();
                      });
                });

    final Button addButton = primaryButton(tr("Pridėti žodį", "Add word"));
    addButton.setId(R.id.advanced_lt_user_dictionary_add);
    addButton.setOnClickListener(ignored -> showUserWordDialog(null, reloadHolder[0]));
    content.addView(addButton, sectionParams());

    final LinearLayout searchCard = new LinearLayout(this);
    searchCard.setOrientation(LinearLayout.VERTICAL);
    searchCard.setPadding(dp(16), dp(14), dp(16), dp(14));
    searchCard.setBackground(rounded(CARD, 28, 0, Color.TRANSPARENT));
    searchCard.addView(searchInput);
    content.addView(searchCard, sectionParams());

    searchInput.addTextChangedListener(
        new android.text.TextWatcher() {
          @Override
          public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

          @Override
          public void onTextChanged(CharSequence s, int start, int before, int count) {}

          @Override
          public void afterTextChanged(android.text.Editable s) {
            render.run();
          }
        });

    content.addView(listHost, sectionParams());
    addBottomSpace(content);
    reloadHolder[0].run();
  }

  private void renderUserDictionaryList(
      @NonNull LinearLayout host,
      @NonNull List<BaltboardUserDictionaryStore.SavedWord> allWords,
      @NonNull String query,
      boolean loaded,
      @NonNull Runnable onChanged) {
    host.removeAllViews();
    if (!loaded) {
      host.addView(infoCard(tr("Kraunamas žodynas…", "Loading dictionary…")), matchWrap());
      return;
    }
    if (allWords.isEmpty()) {
      host.addView(infoCard(tr("Išsaugotų žodžių dar nėra.", "No saved words yet.")), matchWrap());
      return;
    }
    final String foldedQuery = LithuanianDiacritics.foldString(query.trim());
    final List<BaltboardUserDictionaryStore.SavedWord> visible = new ArrayList<>();
    for (BaltboardUserDictionaryStore.SavedWord entry : allWords) {
      if (foldedQuery.isEmpty()
          || LithuanianDiacritics.foldString(entry.word).contains(foldedQuery)) {
        visible.add(entry);
      }
    }
    if (visible.isEmpty()) {
      host.addView(infoCard(tr("Žodžių nerasta.", "No matching words.")), matchWrap());
      return;
    }
    final LinearLayout listCard = new LinearLayout(this);
    listCard.setOrientation(LinearLayout.VERTICAL);
    listCard.setBackground(rounded(CARD, 28, 0, Color.TRANSPARENT));
    for (int i = 0; i < visible.size(); i++) {
      if (i > 0) listCard.addView(divider(dp(20)));
      final BaltboardUserDictionaryStore.SavedWord entry = visible.get(i);
      listCard.addView(
          row(
              View.NO_ID,
              entry.word,
              localeDisplayName(entry.locale),
              ignored -> showUserWordDialog(entry, onChanged)),
          matchWrap());
    }
    host.addView(listCard, matchWrap());
  }

  private void showUserWordDialog(
      @Nullable BaltboardUserDictionaryStore.SavedWord existing, @NonNull Runnable onChanged) {
    final LinearLayout body = new LinearLayout(this);
    body.setOrientation(LinearLayout.VERTICAL);
    body.setPadding(dp(20), dp(12), dp(20), dp(4));

    final EditText wordInput = field(tr("Įveskite žodį…", "Enter word…"));
    wordInput.setPadding(dp(14), dp(12), dp(14), dp(12));
    if (existing != null) {
      wordInput.setText(existing.word);
      wordInput.setSelection(existing.word.length());
    }
    body.addView(wordInput, new LinearLayout.LayoutParams(-1, dp(52)));

    final List<String> locales = BaltboardUserDictionaryStore.getAvailableLocales(this);
    final String[] chosenLocale = {existing != null ? existing.locale : locales.get(0)};
    if (existing == null && locales.size() > 1) {
      body.addView(labelWithTopMargin(tr("Žodyno kalba", "Dictionary language")));
      final String[] localeLabels = new String[locales.size()];
      for (int i = 0; i < locales.size(); i++) {
        localeLabels[i] = localeDisplayName(locales.get(i));
      }
      final Spinner localeSpinner = new Spinner(this, Spinner.MODE_DROPDOWN);
      localeSpinner.setAdapter(createDropdownAdapter(localeLabels, 0));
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
      body.addView(wrapDropdownSpinner(localeSpinner, View.NO_ID), fieldParams());
    }

    final AlertDialog.Builder builder =
        new AlertDialog.Builder(this)
            .setTitle(
                existing != null
                    ? tr("Redaguoti žodį", "Edit word")
                    : tr("Pridėti žodį", "Add word"))
            .setView(body)
            .setPositiveButton(
                tr("Išsaugoti", "Save"),
                (dialog, which) -> {
                  final String updated = wordInput.getText().toString().trim();
                  if (updated.isEmpty()) return;
                  final String targetLocale = chosenLocale[0];
                  mBackupExecutor.execute(
                      () -> {
                        if (existing != null) {
                          BaltboardUserDictionaryStore.updateWord(
                              this,
                              targetLocale,
                              existing.word,
                              updated,
                              existing.frequency);
                        } else {
                          BaltboardUserDictionaryStore.addWord(
                              this,
                              targetLocale,
                              updated,
                              BaltboardUserDictionaryStore.DEFAULT_WORD_FREQUENCY);
                        }
                        mMainHandler.post(onChanged);
                      });
                })
            .setNegativeButton(tr("Atšaukti", "Cancel"), null);
    if (existing != null) {
      builder.setNeutralButton(
          tr("Ištrinti", "Delete"),
          (dialog, which) ->
              mBackupExecutor.execute(
                  () -> {
                    BaltboardUserDictionaryStore.deleteWord(this, existing.locale, existing.word);
                    mMainHandler.post(onChanged);
                  }));
    }
    builder.show();
  }

  @NonNull
  private String localeDisplayName(@NonNull String locale) {
    if ("lt".equalsIgnoreCase(locale)) return tr("Lietuvių", "Lithuanian");
    if ("en".equalsIgnoreCase(locale)) return tr("Anglų", "English");
    final String name =
        Locale.forLanguageTag(locale)
            .getDisplayLanguage(isLithuanian() ? Locale.forLanguageTag("lt") : Locale.ENGLISH);
    return TextUtils.isEmpty(name) ? locale.toUpperCase(Locale.ROOT) : name;
  }

  @NonNull
  private android.widget.ArrayAdapter<String> createDropdownAdapter(
      @NonNull String[] items, int selectedIndex) {
    final android.widget.ArrayAdapter<String> adapter =
        new android.widget.ArrayAdapter<>(
            this, android.R.layout.simple_spinner_item, items) {
          @Override
          public View getView(int position, View convertView, ViewGroup parent) {
            final View view = super.getView(position, convertView, parent);
            if (view instanceof TextView textView) {
              textView.setTextColor(PRIMARY);
              textView.setTextSize(16f);
              textView.setSingleLine(true);
              textView.setEllipsize(TextUtils.TruncateAt.END);
            }
            return view;
          }

          @Override
          public View getDropDownView(int position, View convertView, ViewGroup parent) {
            final View view = super.getDropDownView(position, convertView, parent);
            if (view instanceof TextView textView) {
              final boolean current = position == selectedIndex;
              textView.setText(current ? "✓  " + items[position] : items[position]);
              textView.setTextColor(current ? ACCENT : PRIMARY);
              textView.setTypeface(null, current ? Typeface.BOLD : Typeface.NORMAL);
              textView.setTextSize(16f);
              textView.setPadding(dp(16), dp(12), dp(16), dp(12));
              textView.setMinHeight(dp(48));
            }
            return view;
          }
        };
    adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
    return adapter;
  }

  @NonNull
  private FrameLayout wrapDropdownSpinner(@NonNull Spinner spinner, int arrowId) {
    spinner.setBackgroundColor(Color.TRANSPARENT);
    spinner.setPadding(dp(14), 0, dp(44), 0);
    spinner.setPopupBackgroundDrawable(rounded(CARD, 14, 1, DIVIDER));
    spinner.setDropDownVerticalOffset(dp(54));

    final FrameLayout wrapper = new FrameLayout(this);
    wrapper.setBackground(rounded(FIELD, 14, 1, DIVIDER));
    wrapper.addView(
        spinner,
        new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

    final ImageView arrow = new ImageView(this);
    if (arrowId != View.NO_ID) arrow.setId(arrowId);
    arrow.setImageResource(R.drawable.advanced_lt_ic_dropdown);
    arrow.setColorFilter(PRIMARY);
    arrow.setClickable(false);
    arrow.setFocusable(false);
    arrow.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
    final FrameLayout.LayoutParams arrowParams =
        new FrameLayout.LayoutParams(dp(24), dp(24), Gravity.END | Gravity.CENTER_VERTICAL);
    arrowParams.setMarginEnd(dp(14));
    wrapper.addView(arrow, arrowParams);
    return wrapper;
  }

  private void startBackupRestoreDialog(boolean export) {
    final List<GlobalPrefsBackup.ProviderDetails> providers =
        BaltboardBackupManager.getBackupProviders(this);
    final CharSequence[] titles = new CharSequence[providers.size()];
    final boolean[] checkedPrimitives = new boolean[providers.size()];
    final Boolean[] checked = new Boolean[providers.size()];
    for (int i = 0; i < providers.size(); i++) {
      titles[i] = getText(providers.get(i).providerTitle);
      checkedPrimitives[i] = true;
      checked[i] = true;
    }
    new AlertDialog.Builder(this)
        .setTitle(
            export
                ? tr("Ką įtraukti į atsarginę kopiją?", "Choose data to export")
                : tr("Ką atkurti iš failo?", "Choose data to restore"))
        .setMultiChoiceItems(
            titles,
            checkedPrimitives,
            (ignored, which, isChecked) -> checked[which] = isChecked)
        .setNegativeButton(tr("Atšaukti", "Cancel"), null)
        .setPositiveButton(
            export ? tr("Eksportuoti", "Export") : tr("Pasirinkti failą", "Choose file"),
            (ignored, which) -> {
              mPendingBackupProviders = providers;
              mPendingBackupChecked = checked;
              try {
                if (export) {
                  mExportLauncher.launch(BaltboardBackupManager.BACKUP_FILENAME);
                } else {
                  mImportLauncher.launch(new String[] {"text/xml", "application/xml", "*/*"});
                }
              } catch (Exception e) {
                toast(tr("Nepavyko atidaryti failų parinkiklio", "Could not open file picker"));
              }
            })
        .show();
  }

  private void onExportUriSelected(@Nullable Uri uri) {
    final List<GlobalPrefsBackup.ProviderDetails> providers = mPendingBackupProviders;
    final Boolean[] checked = mPendingBackupChecked;
    mPendingBackupProviders = null;
    mPendingBackupChecked = null;
    if (uri == null || providers == null || checked == null) return;
    mBackupExecutor.execute(
        () -> {
          try (OutputStream out = getContentResolver().openOutputStream(uri)) {
            if (out == null) throw new IllegalStateException("Null output stream");
            BaltboardBackupManager.exportBackup(this, providers, checked, out);
            mMainHandler.post(
                () -> toast(tr("Atsarginė kopija išsaugota", "Backup exported")));
          } catch (Exception e) {
            mMainHandler.post(
                () ->
                    toast(
                        tr("Nepavyko išsaugoti atsarginės kopijos", "Backup export failed")));
          }
        });
  }

  private void onImportUriSelected(@Nullable Uri uri) {
    final List<GlobalPrefsBackup.ProviderDetails> providers = mPendingBackupProviders;
    final Boolean[] checked = mPendingBackupChecked;
    mPendingBackupProviders = null;
    mPendingBackupChecked = null;
    if (uri == null || providers == null || checked == null) return;
    mBackupExecutor.execute(
        () -> {
          try (InputStream in = getContentResolver().openInputStream(uri)) {
            if (in == null) throw new IllegalStateException("Null input stream");
            BaltboardBackupManager.restoreBackup(this, providers, checked, in);
            mMainHandler.post(
                () -> {
                  toast(tr("Nustatymai atkurti", "Settings restored"));
                  showMain();
                });
          } catch (Exception e) {
            mMainHandler.post(
                () -> toast(tr("Nepavyko atkurti iš failo", "Restore failed")));
          }
        });
  }

  @Override
  protected void onDestroy() {
    mBackupExecutor.shutdownNow();
    mGeminiClient.close();
    super.onDestroy();
  }
}
