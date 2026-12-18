package com.anysoftkeyboard.ime;

import android.content.Context;
import android.os.Build;
import android.os.Bundle;
import android.util.Size;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.InlineSuggestion;
import android.view.inputmethod.InlineSuggestionsRequest;
import android.view.inputmethod.InlineSuggestionsResponse;
import android.view.inputmethod.EditorInfo;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.inline.InlinePresentationSpec;
import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.RequiresApi;
import androidx.arch.core.util.Function;
import androidx.autofill.inline.UiVersions;
import androidx.autofill.inline.v1.InlineSuggestionUi;
import com.anysoftkeyboard.base.utils.Logger;
import com.anysoftkeyboard.keyboards.views.AnyKeyboardView;
import com.anysoftkeyboard.keyboards.views.KeyboardViewContainerView;
import com.menny.android.anysoftkeyboard.R;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.evendanan.pixel.ScrollViewAsMainChild;

public abstract class AnySoftKeyboardInlineSuggestions extends AnySoftKeyboardSuggestions {

  private final InlineSuggestionsAction mInlineSuggestionAction;

  public AnySoftKeyboardInlineSuggestions() {
    super();
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      mInlineSuggestionAction =
          new InlineSuggestionsAction(this::showSuggestions, this::removeActionStrip);
    } else {
      mInlineSuggestionAction = new InlineSuggestionsAction(l -> null, this::removeActionStrip);
    }
  }

  @Override
  public void onStartInput(EditorInfo attribute, boolean restarting) {
    clearInlineSuggestions();
    super.onStartInput(attribute, restarting);
  }

  @Override
  public void onFinishInputView(boolean finishingInput) {
    super.onFinishInputView(finishingInput);
    clearInlineSuggestions();
  }

  @Override
  protected boolean handleCloseRequest() {
    return super.handleCloseRequest() || cleanUpInlineLayouts(true);
  }

  @Override
  protected boolean hasStuffToClose() {
    return super.hasStuffToClose() || isInlineSuggestionsShowing();
  }

  protected boolean isInlineSuggestionsShowing() {
    final var inputViewContainer = getInputViewContainer();
    return inputViewContainer != null
        && inputViewContainer.findViewById(R.id.inline_suggestions_list) != null;
  }

  @RequiresApi(Build.VERSION_CODES.R)
  @Nullable
  @Override
  public InlineSuggestionsRequest onCreateInlineSuggestionsRequest(@NonNull Bundle uiExtras) {
    final var inputViewContainer = getInputViewContainer();
    if (inputViewContainer == null) return null;
    // min size is a thumb
    final Size smallestSize =
        new Size(
            getResources().getDimensionPixelOffset(R.dimen.inline_suggestion_min_width),
            getResources().getDimensionPixelOffset(R.dimen.inline_suggestion_min_height));
    // max size is the keyboard
    final int maxWidth = Math.max(
        smallestSize.getWidth(),
        inputViewContainer.getWidth() > 0
            ? inputViewContainer.getWidth()
            : getResources().getDisplayMetrics().widthPixels);
    final Size biggestSize =
        new Size(
            maxWidth,
            getResources().getDimensionPixelOffset(R.dimen.inline_suggestion_max_height));

    UiVersions.StylesBuilder stylesBuilder = UiVersions.newStylesBuilder();

    InlineSuggestionUi.Style style = InlineSuggestionUi.newStyleBuilder().build();
    stylesBuilder.addStyle(style);

    Bundle stylesBundle = stylesBuilder.build();

    InlinePresentationSpec spec =
        new InlinePresentationSpec.Builder(smallestSize, biggestSize)
            .setStyle(stylesBundle)
            .build();

    List<InlinePresentationSpec> specList = new ArrayList<>();
    specList.add(spec);

    InlineSuggestionsRequest.Builder builder = new InlineSuggestionsRequest.Builder(specList);

    return builder
        .setMaxSuggestionCount(InlineSuggestionsRequest.SUGGESTION_COUNT_UNLIMITED)
        .build();
  }

  @RequiresApi(Build.VERSION_CODES.R)
  @Override
  public boolean onInlineSuggestionsResponse(@NonNull InlineSuggestionsResponse response) {
    final List<InlineSuggestion> inlineSuggestions = response.getInlineSuggestions();
    if (inlineSuggestions.isEmpty()) {
      clearInlineSuggestions();
      return false;
    }

    final var container = getInputViewContainer();
    if (container == null) return false;
    mInlineSuggestionAction.onNewSuggestions(inlineSuggestions);
    container.addStripAction(mInlineSuggestionAction, true);
    container.setActionsStripVisibility(true);
    return true;
  }

  private void clearInlineSuggestions() {
    cleanUpInlineLayouts(true);
    removeActionStrip();
  }

  private void removeActionStrip() {
    final var container = getInputViewContainer();
    if (container != null) container.removeStripAction(mInlineSuggestionAction);
  }

  private boolean cleanUpInlineLayouts(boolean reshowStandardKeyboard) {
    var inputViewContainer = getInputViewContainer();
    if (inputViewContainer != null) {
      if (inputViewContainer.findViewById(R.id.inline_suggestions_list)
          instanceof ScrollViewAsMainChild lister) {
        if (reshowStandardKeyboard && lister.getVisibility() == View.VISIBLE
            && getInputView() instanceof View standardKeyboardView) {
          standardKeyboardView.setVisibility(View.VISIBLE);
        }
        lister.removeAllListItems();
        inputViewContainer.removeView(lister);
        updateBackCallbackState();
        return true;
      }
    }
    return false;
  }

  @RequiresApi(Build.VERSION_CODES.R)
  private Void showSuggestions(List<InlineSuggestion> inlineSuggestions) {
    cleanUpInlineLayouts(false);

    var inputViewContainer = getInputViewContainer();
    if (inputViewContainer == null || !(getInputView() instanceof AnyKeyboardView actualInputView)) {
      return null;
    }
    Context viewContext = inputViewContainer.getContext();
    var lister =
        (ScrollViewAsMainChild)
            LayoutInflater.from(viewContext)
                .inflate(R.layout.inline_suggestions_list, inputViewContainer, false);
    actualInputView.resetInputView();
    var params = lister.getLayoutParams();
    params.height = inputViewContainer.getHeight();
    params.width = inputViewContainer.getWidth();
    lister.setLayoutParams(params);
    lister.setBackground(actualInputView.getBackground());
    lister.setVisibility(View.GONE);
    inputViewContainer.addView(lister);

    // inflating all inline-suggestion view and pushing into the linear-layout
    // I could not find a way to use RecyclerView for this
    var size =
        new Size(
            actualInputView.getWidth(),
            getResources().getDimensionPixelOffset(R.dimen.inline_suggestion_min_height));

    // breaking suggestions to priority
    var pinned = new ArrayList<InlineSuggestion>();
    var notPinned = new ArrayList<InlineSuggestion>();
    for (InlineSuggestion inlineSuggestion : inlineSuggestions) {
      if (inlineSuggestion.getInfo().isPinned()) pinned.add(inlineSuggestion);
      else notPinned.add(inlineSuggestion);
    }
    int[] failed = {0};
    final int expected = inlineSuggestions.size();
    Runnable onUnavailable = () -> {
      if (++failed[0] == expected && lister.getParent() == getInputViewContainer()) {
        cleanUpInlineLayouts(true);
      }
    };
    for (InlineSuggestion inlineSuggestion : pinned) {
      addInlineSuggestionToList(viewContext, lister, size, inlineSuggestion, onUnavailable);
    }
    for (InlineSuggestion inlineSuggestion : notPinned) {
      addInlineSuggestionToList(viewContext, lister, size, inlineSuggestion, onUnavailable);
    }

    updateBackCallbackState();
    return null;
  }

  @RequiresApi(Build.VERSION_CODES.R)
  private void addInlineSuggestionToList(
      @NonNull Context viewContext,
      @NonNull ScrollViewAsMainChild lister,
      @NonNull Size size,
      @NonNull InlineSuggestion inlineSuggestion,
      @NonNull Runnable onUnavailable) {
    var info = inlineSuggestion.getInfo();
    Logger.i(
        "ASK_Suggestion",
        "Suggestion source '%s', is pinned %s, type '%s', hints '%s'",
        info.getSource(),
        info.isPinned(),
        info.getType(),
        info.getAutofillHints() == null ? "" : String.join(",", info.getAutofillHints()));
    inlineSuggestion.inflate(
        viewContext,
        size,
        getMainExecutor(),
        v -> {
          if (lister.getParent() == null || lister.getParent() != getInputViewContainer()) return;
          if (v == null) {
            onUnavailable.run();
            return;
          }
          if (lister.getVisibility() != View.VISIBLE) {
            final View keyboard = (View) getInputView();
            if (keyboard == null || keyboard.getVisibility() != View.VISIBLE) {
              cleanUpInlineLayouts(false);
              return;
            }
            keyboard.setVisibility(View.GONE);
            lister.setVisibility(View.VISIBLE);
          }
          v.setOnClickListener(v1 -> cleanUpInlineLayouts(true));
          lister.addListItem(v);
        });
  }

  static class InlineSuggestionsAction implements KeyboardViewContainerView.StripActionProvider {
    private final Function<List<InlineSuggestion>, Void> mShowSuggestionsFunction;
    private final Runnable mRemoveStripAction;
    private final List<InlineSuggestion> mCurrentSuggestions;
    @Nullable private TextView mSuggestionsCount;
    private ImageView mSuggestionTypeIcon;
    private io.reactivex.disposables.Disposable mThemeSubscription;

    InlineSuggestionsAction(
        Function<List<InlineSuggestion>, Void> showSuggestionsFunction,
        Runnable removeStripAction) {
      mShowSuggestionsFunction = showSuggestionsFunction;
      mRemoveStripAction = removeStripAction;
      mCurrentSuggestions = new ArrayList<>();
    }

    @Override
    public @NonNull View inflateActionView(@NonNull ViewGroup parent) {
      View root =
          LayoutInflater.from(parent.getContext())
              .inflate(R.layout.inline_suggestions_available_action, parent, false);

      root.setOnClickListener(
          view -> {
            Logger.d(TAG, "auto-fill action icon clicked");
            mShowSuggestionsFunction.apply(mCurrentSuggestions);
            mRemoveStripAction.run();
          });

      mSuggestionsCount = root.findViewById(R.id.inline_suggestions_strip_text);
      mSuggestionTypeIcon = root.findViewById(R.id.inline_suggestions_strip_icon);
      if (mThemeSubscription != null) mThemeSubscription.dispose();
      mThemeSubscription = com.anysoftkeyboard.theme.KeyboardThemeFactory
          .observeCurrentTheme(parent.getContext())
          .subscribe(
              theme -> {
                int color = lt.klaviatura.advanced.AdvancedLtTheme.isLightTheme(theme.getId())
                    ? android.graphics.Color.rgb(51, 51, 51) : android.graphics.Color.WHITE;
                if (mSuggestionTypeIcon != null) {
                  mSuggestionTypeIcon.setImageTintList(
                      android.content.res.ColorStateList.valueOf(color));
                }
                if (mSuggestionsCount != null) {
                  mSuggestionsCount.setTextColor(color);
                }
              },
              com.anysoftkeyboard.rx.GenericOnError.onError("InlineSuggestionsAction theme"));
      updateSuggestionsCountView();
      return root;
    }

    @Override
    public void onRemoved() {
      mCurrentSuggestions.clear();
      if (mThemeSubscription != null) mThemeSubscription.dispose();
      mThemeSubscription = null;
      mSuggestionTypeIcon = null;
      mSuggestionsCount = null;
    }

    void onNewSuggestions(List<InlineSuggestion> suggestions) {
      mCurrentSuggestions.clear();
      mCurrentSuggestions.addAll(suggestions);
      updateSuggestionsCountView();
    }

    private void updateSuggestionsCountView() {
      if (mSuggestionsCount == null) return;

      mSuggestionsCount.setText(
          String.format(Locale.getDefault(), "%d", mCurrentSuggestions.size()));
      if (mCurrentSuggestions.size() > 0 && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        // taking the type for the icon
        var hints = mCurrentSuggestions.get(0).getInfo().getAutofillHints();
        var icon = IconType.Generic;
        if (hints != null) {
          for (String hint : hints) {
            switch (hint) {
              case "aiai" -> {
                if (icon.priority < IconType.AI.priority) {
                  icon = IconType.AI;
                }
              }
              case "smartReply" -> {
                if (icon.priority < IconType.SMART_REPLY.priority) {
                  icon = IconType.SMART_REPLY;
                }
              }
            }
          }
        }
        mSuggestionTypeIcon.setImageResource(icon.drawable);
      }
    }
  }

  private static enum IconType {
    Generic(0, R.drawable.advanced_lt_ic_autofill),
    AI(1, R.drawable.ic_inline_suggestions_ai),
    SMART_REPLY(2, R.drawable.ic_inline_suggestions_ai_reply);

    public final int priority;
    public final int drawable;

    IconType(int priority, @DrawableRes int drawable) {
      this.priority = priority;
      this.drawable = drawable;
    }
  }
}
