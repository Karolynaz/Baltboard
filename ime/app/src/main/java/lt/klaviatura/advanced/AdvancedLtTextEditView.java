package lt.klaviatura.advanced;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import com.menny.android.anysoftkeyboard.R;
import java.util.ArrayList;
import java.util.List;
import net.evendanan.pixel.MainChild;

/** Full-height cursor navigation, selection, and clipboard editing panel shown in place of the keyboard. */
public final class AdvancedLtTextEditView extends LinearLayout implements MainChild {

  public interface Listener {
    void onClose();

    void onMove(int keyEventCode, boolean selecting);

    void onSelectAll();

    void onCopy();

    void onCut();

    void onPaste();

    void onBackspace();

    void onForwardDelete();

    void onUndo();

    void onRedo();
  }

  private static final long REPEAT_START_DELAY_MS = 350L;
  private static final long REPEAT_INTERVAL_MS = 65L;

  private final Listener mListener;
  private final boolean mLithuanian;
  private final Handler mRepeatHandler = new Handler(Looper.getMainLooper());
  private final List<Button> mGridButtons = new ArrayList<>();
  private final ImageButton mCloseButton;
  private final View mTopDivider;
  private final TextView mTitle;
  private final ImageButton mUndoButton;
  private final ImageButton mRedoButton;
  private final Button mSelectToggleButton;
  private boolean mSelecting;
  private int mBaseBottomPadding;
  @Nullable private Runnable mActiveRepeat;

  public AdvancedLtTextEditView(@NonNull Context context, @NonNull Listener listener) {
    super(context);
    mListener = listener;
    mLithuanian = AdvancedLtTheme.isLithuanian(context);
    setOrientation(VERTICAL);
    mBaseBottomPadding = dp(10);

    final LinearLayout topBar = new LinearLayout(context);
    topBar.setGravity(Gravity.CENTER_VERTICAL);
    topBar.setPadding(dp(4), 0, dp(4), 0);

    mCloseButton = new ImageButton(context);
    mCloseButton.setImageResource(R.drawable.advanced_lt_ic_keyboard);
    mCloseButton.setBackgroundColor(Color.TRANSPARENT);
    mCloseButton.setPadding(dp(10), dp(10), dp(10), dp(10));
    mCloseButton.setContentDescription(tr("Grįžti į klaviatūrą", "Back to keyboard"));
    mCloseButton.setOnClickListener(ignored -> mListener.onClose());
    topBar.addView(mCloseButton, new LayoutParams(dp(48), dp(48)));

    mTopDivider = new View(context);
    final LayoutParams dividerParams = new LayoutParams(dp(1), dp(28));
    dividerParams.setMargins(dp(6), 0, dp(12), 0);
    topBar.addView(mTopDivider, dividerParams);

    mTitle = new TextView(context);
    mTitle.setText(tr("Teksto redagavimas", "Text editing"));
    mTitle.setTextSize(18f);
    mTitle.setTypeface(null, Typeface.BOLD);
    topBar.addView(mTitle, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));

    mUndoButton = new ImageButton(context);
    mUndoButton.setImageResource(R.drawable.advanced_lt_ic_undo);
    mUndoButton.setBackgroundColor(Color.TRANSPARENT);
    mUndoButton.setPadding(dp(10), dp(10), dp(10), dp(10));
    mUndoButton.setContentDescription(context.getString(R.string.advanced_lt_toolbar_undo));
    mUndoButton.setOnClickListener(ignored -> mListener.onUndo());
    topBar.addView(mUndoButton, new LayoutParams(dp(44), dp(44)));

    mRedoButton = new ImageButton(context);
    mRedoButton.setImageResource(R.drawable.advanced_lt_ic_redo);
    mRedoButton.setBackgroundColor(Color.TRANSPARENT);
    mRedoButton.setPadding(dp(10), dp(10), dp(10), dp(10));
    mRedoButton.setContentDescription(context.getString(R.string.advanced_lt_toolbar_redo));
    mRedoButton.setOnClickListener(ignored -> mListener.onRedo());
    topBar.addView(mRedoButton, new LayoutParams(dp(44), dp(44)));

    addView(topBar, new LayoutParams(LayoutParams.MATCH_PARENT, dp(50)));

    final LinearLayout workspace = new LinearLayout(context);
    workspace.setOrientation(HORIZONTAL);
    workspace.setPadding(dp(10), dp(6), dp(10), dp(4));

    // Left 3x3 directional pad + quick jumps + delete actions
    final LinearLayout dpad = new LinearLayout(context);
    dpad.setOrientation(VERTICAL);

    final LinearLayout row1 = newRow();
    addActionButton(
        row1,
        "↖",
        tr("Eilutės pradžia", "Line start"),
        18f,
        () -> mListener.onMove(KeyEvent.KEYCODE_MOVE_HOME, mSelecting),
        false);
    addActionButton(
        row1,
        "↑",
        tr("Aukštyn", "Up"),
        20f,
        () -> mListener.onMove(KeyEvent.KEYCODE_DPAD_UP, mSelecting),
        true);
    addActionButton(
        row1,
        "↘",
        tr("Eilutės pabaiga", "Line end"),
        18f,
        () -> mListener.onMove(KeyEvent.KEYCODE_MOVE_END, mSelecting),
        false);
    dpad.addView(row1, new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f));

    final LinearLayout row2 = newRow();
    addActionButton(
        row2,
        "←",
        tr("Kairėn", "Left"),
        20f,
        () -> mListener.onMove(KeyEvent.KEYCODE_DPAD_LEFT, mSelecting),
        true);
    mSelectToggleButton =
        addActionButton(
            row2,
            tr("Žymėti", "Select"),
            tr("Išplėsti žymėjimą rodyklėmis", "Select text with arrows"),
            14f,
            this::toggleSelecting,
            false);
    addActionButton(
        row2,
        "→",
        tr("Dešinėn", "Right"),
        20f,
        () -> mListener.onMove(KeyEvent.KEYCODE_DPAD_RIGHT, mSelecting),
        true);
    dpad.addView(row2, new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f));

    final LinearLayout row3 = newRow();
    addActionButton(
        row3,
        "⌫",
        tr("Trinti atgal", "Backspace"),
        18f,
        mListener::onBackspace,
        true);
    addActionButton(
        row3,
        "↓",
        tr("Žemyn", "Down"),
        20f,
        () -> mListener.onMove(KeyEvent.KEYCODE_DPAD_DOWN, mSelecting),
        true);
    addActionButton(
        row3,
        "⌦",
        tr("Trinti į priekį", "Forward delete"),
        18f,
        mListener::onForwardDelete,
        true);
    dpad.addView(row3, new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f));

    final LayoutParams dpadParams = new LayoutParams(0, LayoutParams.MATCH_PARENT, 1.45f);
    dpadParams.setMarginEnd(dp(8));
    workspace.addView(dpad, dpadParams);

    // Right clipboard/selection actions column
    final LinearLayout actionsCol = new LinearLayout(context);
    actionsCol.setOrientation(VERTICAL);
    addColumnButton(
        actionsCol,
        tr("Žymėti viską", "Select all"),
        () -> {
          setSelecting(false);
          mListener.onSelectAll();
        });
    addColumnButton(
        actionsCol,
        tr("Kopijuoti", "Copy"),
        () -> {
          setSelecting(false);
          mListener.onCopy();
        });
    addColumnButton(
        actionsCol,
        tr("Iškirpti", "Cut"),
        () -> {
          setSelecting(false);
          mListener.onCut();
        });
    addColumnButton(actionsCol, tr("Įklijuoti", "Paste"), mListener::onPaste);

    workspace.addView(actionsCol, new LayoutParams(0, LayoutParams.MATCH_PARENT, 0.9f));
    addView(workspace, new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f));

    setBottomOffset(0);
    refreshTheme();
  }

  public boolean isSelecting() {
    return mSelecting;
  }

  private void toggleSelecting() {
    setSelecting(!mSelecting);
  }

  private void setSelecting(boolean selecting) {
    mSelecting = selecting;
    updateButtonBackgrounds();
  }

  private LinearLayout newRow() {
    final LinearLayout row = new LinearLayout(getContext());
    row.setOrientation(HORIZONTAL);
    return row;
  }

  private Button addActionButton(
      @NonNull LinearLayout row,
      @NonNull String label,
      @NonNull String description,
      float textSizeSp,
      @NonNull Runnable action,
      boolean repeatable) {
    final Button button = createGridButton(label, description, textSizeSp);
    if (repeatable) {
      bindRepeatable(button, action);
    } else {
      button.setOnClickListener(ignored -> action.run());
    }
    final LayoutParams params = new LayoutParams(0, LayoutParams.MATCH_PARENT, 1f);
    params.setMargins(dp(3), dp(3), dp(3), dp(3));
    row.addView(button, params);
    mGridButtons.add(button);
    return button;
  }

  private void addColumnButton(
      @NonNull LinearLayout column, @NonNull String label, @NonNull Runnable action) {
    final Button button = createGridButton(label, label, 13.5f);
    button.setOnClickListener(ignored -> action.run());
    final LayoutParams params = new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f);
    params.setMargins(dp(3), dp(3), dp(3), dp(3));
    column.addView(button, params);
    mGridButtons.add(button);
  }

  private Button createGridButton(
      @NonNull String label, @NonNull String description, float textSizeSp) {
    final Button button = new Button(getContext());
    button.setText(label);
    button.setContentDescription(description);
    button.setTextSize(textSizeSp);
    button.setAllCaps(false);
    button.setSingleLine(true);
    button.setMinHeight(0);
    button.setMinimumHeight(0);
    button.setMinWidth(0);
    button.setMinimumWidth(0);
    button.setPadding(dp(4), 0, dp(4), 0);
    return button;
  }

  @SuppressLint("ClickableViewAccessibility")
  private void bindRepeatable(@NonNull View view, @NonNull Runnable action) {
    view.setOnClickListener(ignored -> action.run());
    view.setOnTouchListener(
        (v, event) -> {
          switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN -> {
              v.setPressed(true);
              stopRepeat();
              action.run();
              final Runnable repeatTask =
                  new Runnable() {
                    @Override
                    public void run() {
                      if (mActiveRepeat == this) {
                        action.run();
                        mRepeatHandler.postDelayed(this, REPEAT_INTERVAL_MS);
                      }
                    }
                  };
              mActiveRepeat = repeatTask;
              mRepeatHandler.postDelayed(repeatTask, REPEAT_START_DELAY_MS);
              return true;
            }
            case MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
              v.setPressed(false);
              stopRepeat();
              return true;
            }
            default -> {
              return false;
            }
          }
        });
  }

  private void stopRepeat() {
    mActiveRepeat = null;
    mRepeatHandler.removeCallbacksAndMessages(null);
  }

  @Override
  protected void onDetachedFromWindow() {
    stopRepeat();
    super.onDetachedFromWindow();
  }

  public void refreshTheme() {
    final Context context = getContext();
    final int textColor = AdvancedLtTheme.text(context);
    setBackgroundColor(AdvancedLtTheme.panelSurface(context));
    mCloseButton.setImageTintList(ColorStateList.valueOf(textColor));
    mUndoButton.setImageTintList(ColorStateList.valueOf(textColor));
    mRedoButton.setImageTintList(ColorStateList.valueOf(textColor));
    mTitle.setTextColor(textColor);
    mTopDivider.setBackgroundColor(
        AdvancedLtTheme.isDay(context) ? 0x40333333 : 0x40ffffff);
    updateButtonBackgrounds();
  }

  private void updateButtonBackgrounds() {
    final Context context = getContext();
    final int textColor = AdvancedLtTheme.text(context);
    for (Button button : mGridButtons) {
      final boolean selected = button == mSelectToggleButton && mSelecting;
      button.setBackground(AdvancedLtTheme.rounded(context, selected));
      button.setTextColor(selected ? AdvancedLtTheme.accent(context) : textColor);
    }
  }

  @Override
  public void setBottomOffset(int offset) {
    setPadding(0, 0, 0, mBaseBottomPadding + Math.max(0, offset));
  }

  private String tr(@NonNull String lithuanian, @NonNull String english) {
    return mLithuanian ? lithuanian : english;
  }

  private int dp(int value) {
    return Math.round(value * getResources().getDisplayMetrics().density);
  }
}
