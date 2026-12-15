package com.anysoftkeyboard.ime;

import static org.mockito.ArgumentMatchers.any;

import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.InlineSuggestion;
import android.view.inputmethod.InlineSuggestionInfo;
import android.view.inputmethod.InlineSuggestionsResponse;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.inline.InlineContentView;
import androidx.core.util.Pair;
import com.anysoftkeyboard.AnySoftKeyboardBaseTest;
import com.anysoftkeyboard.AnySoftKeyboardRobolectricTestRunner;
import com.menny.android.anysoftkeyboard.R;
import java.util.Arrays;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import lt.klaviatura.advanced.AdvancedLtTheme;
import lt.klaviatura.advanced.AdvancedLtToolbarAction;
import net.evendanan.pixel.ScrollViewAsMainChild;
import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.Mockito;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;

@RunWith(AnySoftKeyboardRobolectricTestRunner.class)
@Config(sdk = Build.VERSION_CODES.S)
public class AnySoftKeyboardInlineSuggestionsTest extends AnySoftKeyboardBaseTest {
  private static InlineSuggestionsResponse mockResponse(InlineContentView... views) {
    return mockResponse(new String[0], views);
  }

  private static InlineSuggestionsResponse mockResponse(
      String[] hints, InlineContentView... views) {
    var response = Mockito.mock(InlineSuggestionsResponse.class);
    Mockito.doReturn(
            Arrays.stream(views)
                .map(v -> Pair.create(Mockito.mock(InlineSuggestion.class), v))
                .map(
                    p -> {
                      Mockito.doAnswer(
                              i -> {
                                Consumer<InlineContentView> callback = i.getArgument(3);
                                callback.accept(p.second);
                                return null;
                              })
                          .when(p.first)
                          .inflate(any(), any(), any(), any());

                      var info = Mockito.mock(InlineSuggestionInfo.class);
                      Mockito.doReturn("android:autofill:action").when(info).getType();
                      Mockito.doReturn("android:autofill").when(info).getSource();
                      Mockito.doReturn(false).when(info).isPinned();
                      Mockito.doReturn(hints).when(info).getAutofillHints();
                      Mockito.doReturn(info).when(p.first).getInfo();

                      return p.first;
                    })
                .collect(Collectors.toList()))
        .when(response)
        .getInlineSuggestions();
    return response;
  }

  @Test
  public void testActionStripNotAddedIfEmptySuggestions() {
    simulateOnStartInputFlow();
    Assert.assertNull(
        mAnySoftKeyboardUnderTest
            .getInputViewContainer()
            .findViewById(R.id.inline_suggestions_strip_root));
    Assert.assertFalse(mAnySoftKeyboardUnderTest.onInlineSuggestionsResponse(mockResponse()));
    Assert.assertNull(
        mAnySoftKeyboardUnderTest
            .getInputViewContainer()
            .findViewById(R.id.inline_suggestions_strip_root));
  }

  @Test
  public void testActionStripAdded() {
    simulateOnStartInputFlow();
    mAnySoftKeyboardUnderTest.onInlineSuggestionsResponse(
        mockResponse(Mockito.mock(InlineContentView.class)));
    Assert.assertNotNull(
        mAnySoftKeyboardUnderTest
            .getInputViewContainer()
            .findViewById(R.id.inline_suggestions_strip_root));
    TextView countText =
        mAnySoftKeyboardUnderTest
            .getInputViewContainer()
            .findViewById(R.id.inline_suggestions_strip_text);
    Assert.assertNotNull(countText);
    Assert.assertEquals("1", countText.getText().toString());
  }

  @Test
  public void autofillSharesToolbarAndReleasesWidthWhenCleared() {
    simulateOnStartInputFlow();
    var container = mAnySoftKeyboardUnderTest.getInputViewContainer();
    var toolbar = new AdvancedLtToolbarAction(
        () -> {}, () -> {}, () -> {}, () -> {}, () -> {});
    container.addStripAction(toolbar, false);
    var toolsView = container.getChildAt(container.getChildCount() - 1);
    var suggestions = mockResponse(Mockito.mock(InlineContentView.class));
    mAnySoftKeyboardUnderTest.onInlineSuggestionsResponse(suggestions);
    container.measure(
        View.MeasureSpec.makeMeasureSpec(400, View.MeasureSpec.EXACTLY),
        View.MeasureSpec.makeMeasureSpec(1000, View.MeasureSpec.AT_MOST));
    container.layout(0, 0, 400, container.getMeasuredHeight());
    View autofill = container.findViewById(R.id.inline_suggestions_strip_root);
    Assert.assertEquals(View.VISIBLE, toolsView.getVisibility());
    Assert.assertTrue(autofill.getWidth() > 0);
    ImageView icon = autofill.findViewById(R.id.inline_suggestions_strip_icon);
    TextView count = autofill.findViewById(R.id.inline_suggestions_strip_text);
    Assert.assertEquals(AdvancedLtTheme.text(container.getContext()),
        icon.getImageTintList().getDefaultColor());
    Assert.assertEquals(icon.getImageTintList().getDefaultColor(), count.getCurrentTextColor());
    Assert.assertEquals(autofill.getTop(), toolsView.getTop());
    Assert.assertEquals(autofill.getLeft(), toolsView.getRight());
    int heightWithAutofill = container.getMeasuredHeight();
    Assert.assertEquals(0, toolsView.getLeft());

    Assert.assertFalse(mAnySoftKeyboardUnderTest.onInlineSuggestionsResponse(mockResponse()));
    container.measure(
        View.MeasureSpec.makeMeasureSpec(400, View.MeasureSpec.EXACTLY),
        View.MeasureSpec.makeMeasureSpec(1000, View.MeasureSpec.AT_MOST));
    Assert.assertNull(container.findViewById(R.id.inline_suggestions_strip_root));
    Assert.assertEquals(View.VISIBLE, toolsView.getVisibility());
    Assert.assertEquals(400, toolsView.getMeasuredWidth());
    Assert.assertEquals(heightWithAutofill, container.getMeasuredHeight());
  }

  @Test
  public void autofillIconAndCountFollowAllKeyboardThemes() {
    simulateOnStartInputFlow();
    var container = mAnySoftKeyboardUnderTest.getInputViewContainer();
    var factory = com.menny.android.anysoftkeyboard.AnyApplication
        .getKeyboardThemeFactory(container.getContext());
    mAnySoftKeyboardUnderTest.onInlineSuggestionsResponse(
        mockResponse(Mockito.mock(InlineContentView.class)));
    ImageView icon = container.findViewById(R.id.inline_suggestions_strip_icon);
    TextView count = container.findViewById(R.id.inline_suggestions_strip_text);
    for (String id : new String[] {AdvancedLtTheme.DAY, AdvancedLtTheme.NIGHT,
        AdvancedLtTheme.STEVE_LIGHT, AdvancedLtTheme.STEVE_DARK,
        AdvancedLtTheme.MATERIAL_YOU_LIGHT, AdvancedLtTheme.MATERIAL_YOU_DARK}) {
      factory.setAddOnEnabled(id, true);
      Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
      Assert.assertEquals(id, factory.getEnabledAddOn().getId());
      int color = AdvancedLtTheme.text(container.getContext());
      Assert.assertEquals(id, color, icon.getImageTintList().getDefaultColor());
      Assert.assertEquals(id, color, count.getCurrentTextColor());
    }
  }

  @Test
  public void passwordAutofillKeepsWordSuggestionControls() {
    simulateOnStartInputFlow();
    var container = mAnySoftKeyboardUnderTest.getInputViewContainer();
    var controls = new lt.klaviatura.advanced.AdvancedLtSuggestionActions(
        () -> {}, (index, word) -> {});
    controls.attach(container);
    controls.setSuggestions(Arrays.asList("labas", "labai"));
    View more = container.getChildAt(container.getChildCount() - 1);
    var response = mockResponse(new String[] {View.AUTOFILL_HINT_PASSWORD},
        Mockito.mock(InlineContentView.class), Mockito.mock(InlineContentView.class),
        Mockito.mock(InlineContentView.class));
    Assert.assertTrue(mAnySoftKeyboardUnderTest.onInlineSuggestionsResponse(response));
    container.measure(View.MeasureSpec.makeMeasureSpec(400, View.MeasureSpec.EXACTLY),
        View.MeasureSpec.makeMeasureSpec(1000, View.MeasureSpec.AT_MOST));
    container.layout(0, 0, 400, container.getMeasuredHeight());
    View autofill = container.findViewById(R.id.inline_suggestions_strip_root);
    Assert.assertEquals(View.VISIBLE, more.getVisibility());
    Assert.assertEquals(autofill.getTop(), more.getTop());
    Assert.assertEquals(autofill.getLeft(), more.getRight());
    Assert.assertEquals(View.VISIBLE, container.getCandidateView().getVisibility());
    controls.detach();
  }

  @Test
  public void startingAnotherEditorClearsPreviousInlineAction() {
    simulateOnStartInputFlow();
    var container = mAnySoftKeyboardUnderTest.getInputViewContainer();
    mAnySoftKeyboardUnderTest.onInlineSuggestionsResponse(
        mockResponse(Mockito.mock(InlineContentView.class)));
    Assert.assertNotNull(container.findViewById(R.id.inline_suggestions_strip_root));

    mAnySoftKeyboardUnderTest.onStartInput(createEditorInfoTextWithSuggestionsForSetUp(), true);
    Assert.assertNull(container.findViewById(R.id.inline_suggestions_strip_root));
  }

  @Test
  public void emptyResponseClosesExpandedAutofillPanel() {
    simulateOnStartInputFlow();
    var container = mAnySoftKeyboardUnderTest.getInputViewContainer();
    // The provider can withdraw a suggestion while its content is still loading.
    var response = mockResponse((InlineContentView) null);
    var pending = response.getInlineSuggestions().get(0);
    Mockito.doNothing().when(pending).inflate(any(), any(), any(), any());
    mAnySoftKeyboardUnderTest.onInlineSuggestionsResponse(response);
    container.findViewById(R.id.inline_suggestions_strip_root).performClick();
    Assert.assertEquals(View.GONE, container.findViewById(R.id.inline_suggestions_list).getVisibility());
    Assert.assertEquals(View.VISIBLE, ((View) mAnySoftKeyboardUnderTest.getInputView()).getVisibility());

    Assert.assertFalse(mAnySoftKeyboardUnderTest.onInlineSuggestionsResponse(mockResponse()));
    Assert.assertNull(container.findViewById(R.id.inline_suggestions_list));
    Assert.assertEquals(View.VISIBLE, ((View) mAnySoftKeyboardUnderTest.getInputView()).getVisibility());
    Assert.assertEquals(View.VISIBLE, container.getCandidateView().getVisibility());
  }

  @Test
  public void failedAutofillViewsRestoreKeyboardWithoutAnotherResponse() {
    simulateOnStartInputFlow();
    var container = mAnySoftKeyboardUnderTest.getInputViewContainer();
    mAnySoftKeyboardUnderTest.onInlineSuggestionsResponse(mockResponse((InlineContentView) null, (InlineContentView) null));
    container.findViewById(R.id.inline_suggestions_strip_root).performClick();
    Assert.assertNull(container.findViewById(R.id.inline_suggestions_list));
    Assert.assertEquals(View.VISIBLE, ((View) mAnySoftKeyboardUnderTest.getInputView()).getVisibility());
    Assert.assertEquals(View.VISIBLE, container.getCandidateView().getVisibility());
  }

  @Test
  public void testActionStripAddedForGeneric() {
    simulateOnStartInputFlow();
    mAnySoftKeyboardUnderTest.onInlineSuggestionsResponse(
        mockResponse(Mockito.mock(InlineContentView.class)));
    ImageView icon =
        mAnySoftKeyboardUnderTest
            .getInputViewContainer()
            .findViewById(R.id.inline_suggestions_strip_icon);
    Assert.assertEquals(
        R.drawable.advanced_lt_ic_autofill,
        Shadows.shadowOf(icon.getDrawable()).getCreatedFromResId());
  }

  @Test
  public void testActionStripAddedForUnknown() {
    simulateOnStartInputFlow();
    mAnySoftKeyboardUnderTest.onInlineSuggestionsResponse(
        mockResponse(
            new String[] {"I", "do", "not", "know"}, Mockito.mock(InlineContentView.class)));
    ImageView icon =
        mAnySoftKeyboardUnderTest
            .getInputViewContainer()
            .findViewById(R.id.inline_suggestions_strip_icon);
    Assert.assertEquals(
        R.drawable.advanced_lt_ic_autofill,
        Shadows.shadowOf(icon.getDrawable()).getCreatedFromResId());
  }

  @Test
  public void testActionStripAddedForAi() {
    simulateOnStartInputFlow();
    mAnySoftKeyboardUnderTest.onInlineSuggestionsResponse(
        mockResponse(new String[] {"aiai", "newFeature"}, Mockito.mock(InlineContentView.class)));
    ImageView icon =
        mAnySoftKeyboardUnderTest
            .getInputViewContainer()
            .findViewById(R.id.inline_suggestions_strip_icon);
    Assert.assertEquals(
        R.drawable.ic_inline_suggestions_ai,
        Shadows.shadowOf(icon.getDrawable()).getCreatedFromResId());
  }

  @Test
  public void testActionStripAddedForSmartReply() {
    simulateOnStartInputFlow();
    mAnySoftKeyboardUnderTest.onInlineSuggestionsResponse(
        mockResponse(new String[] {"aiai", "smartReply"}, Mockito.mock(InlineContentView.class)));
    ImageView icon =
        mAnySoftKeyboardUnderTest
            .getInputViewContainer()
            .findViewById(R.id.inline_suggestions_strip_icon);
    Assert.assertEquals(
        R.drawable.ic_inline_suggestions_ai_reply,
        Shadows.shadowOf(icon.getDrawable()).getCreatedFromResId());

    mAnySoftKeyboardUnderTest.onInlineSuggestionsResponse(
        mockResponse(new String[] {"smartReply"}, Mockito.mock(InlineContentView.class)));
    icon =
        mAnySoftKeyboardUnderTest
            .getInputViewContainer()
            .findViewById(R.id.inline_suggestions_strip_icon);
    Assert.assertEquals(
        R.drawable.ic_inline_suggestions_ai_reply,
        Shadows.shadowOf(icon.getDrawable()).getCreatedFromResId());
  }

  @Test
  public void testCreatesCorrectRequest() {
    simulateOnStartInputFlow();
    var request = mAnySoftKeyboardUnderTest.onCreateInlineSuggestionsRequest(new Bundle());
    Assert.assertNotNull(request);
    var specs = request.getInlinePresentationSpecs();
    Assert.assertEquals(1, specs.size());
  }

  @Test
  public void testShowsSuggestionsOnClickAction() {
    simulateOnStartInputFlow();
    var inlineView1 = Mockito.mock(InlineContentView.class);
    var inlineView2 = Mockito.mock(InlineContentView.class);
    mAnySoftKeyboardUnderTest.onInlineSuggestionsResponse(mockResponse(inlineView1, inlineView2));
    var rootView =
        mAnySoftKeyboardUnderTest
            .getInputViewContainer()
            .findViewById(R.id.inline_suggestions_strip_root);
    TextView countText =
        mAnySoftKeyboardUnderTest
            .getInputViewContainer()
            .findViewById(R.id.inline_suggestions_strip_text);
    Assert.assertEquals("2", countText.getText().toString());

    Assert.assertNull(
        mAnySoftKeyboardUnderTest
            .getInputViewContainer()
            .findViewById(R.id.inline_suggestions_list));

    Shadows.shadowOf(rootView).getOnClickListener().onClick(rootView);
    // removed icon from action strip
    Assert.assertNull(
        mAnySoftKeyboardUnderTest
            .getInputViewContainer()
            .findViewById(R.id.inline_suggestions_strip_root));

    var scroller =
        (ScrollViewAsMainChild)
            mAnySoftKeyboardUnderTest
                .getInputViewContainer()
                .findViewById(R.id.inline_suggestions_list);
    Assert.assertNotNull(scroller);
    Assert.assertEquals(2, scroller.getItemsCount());

    Assert.assertEquals(
        View.GONE, ((View) mAnySoftKeyboardUnderTest.getInputView()).getVisibility());
  }

  @Test
  public void testPrioritizePinnedSuggestions() {
    simulateOnStartInputFlow();
    var inlineView1 = Mockito.mock(InlineContentView.class);
    var inlineView2 = Mockito.mock(InlineContentView.class);
    var inlineView3Pinned = Mockito.mock(InlineContentView.class);
    var inlineView4 = Mockito.mock(InlineContentView.class);
    var inlineView5Pinned = Mockito.mock(InlineContentView.class);

    var response =
        mockResponse(inlineView1, inlineView2, inlineView3Pinned, inlineView4, inlineView5Pinned);
    var inlineSuggestion3 = response.getInlineSuggestions().get(2).getInfo();
    Mockito.doReturn(true).when(inlineSuggestion3).isPinned();
    var inlineSuggestion5 = response.getInlineSuggestions().get(4).getInfo();
    Mockito.doReturn(true).when(inlineSuggestion5).isPinned();

    mAnySoftKeyboardUnderTest.onInlineSuggestionsResponse(response);
    var rootView =
        mAnySoftKeyboardUnderTest
            .getInputViewContainer()
            .findViewById(R.id.inline_suggestions_strip_root);
    Shadows.shadowOf(rootView).getOnClickListener().onClick(rootView);
    var scroller =
        (ScrollViewAsMainChild)
            mAnySoftKeyboardUnderTest
                .getInputViewContainer()
                .findViewById(R.id.inline_suggestions_list);

    Assert.assertNotNull(scroller);
    Assert.assertEquals(5, scroller.getItemsCount());

    var itemsHolder = (ViewGroup) scroller.getChildAt(0);

    Assert.assertSame(inlineView3Pinned, itemsHolder.getChildAt(0));
    Assert.assertSame(inlineView5Pinned, itemsHolder.getChildAt(1));
    Assert.assertSame(inlineView1, itemsHolder.getChildAt(2));
    Assert.assertSame(inlineView2, itemsHolder.getChildAt(3));
    Assert.assertSame(inlineView4, itemsHolder.getChildAt(4));
  }

  @Test
  public void testClosesInlineSuggestionsOnPick() {
    simulateOnStartInputFlow();
    var inlineView1 = Mockito.mock(InlineContentView.class);
    var inlineView2 = Mockito.mock(InlineContentView.class);
    mAnySoftKeyboardUnderTest.onInlineSuggestionsResponse(mockResponse(inlineView1, inlineView2));
    var rootView =
        mAnySoftKeyboardUnderTest
            .getInputViewContainer()
            .findViewById(R.id.inline_suggestions_strip_root);

    Shadows.shadowOf(rootView).getOnClickListener().onClick(rootView);

    var lister =
        (ScrollViewAsMainChild)
            mAnySoftKeyboardUnderTest
                .getInputViewContainer()
                .findViewById(R.id.inline_suggestions_list);

    Assert.assertEquals(
        View.GONE, ((View) mAnySoftKeyboardUnderTest.getInputView()).getVisibility());

    Assert.assertEquals(2, lister.getItemsCount());

    Mockito.verify(inlineView1).setOnClickListener(Mockito.notNull());
    Mockito.verify(inlineView2).setOnClickListener(Mockito.notNull());

    /*due to inability to test InlineContentView, I have to remove the following checks*/
    //        clickCaptor.getValue().onClick(inlineView1);
    //
    //        Assert.assertEquals(0, lister.getChildCount());
    //        Assert.assertEquals(
    //                View.VISIBLE, ((View)
    // mAnySoftKeyboardUnderTest.getInputView()).getVisibility());
    //        Assert.assertNull(
    //                mAnySoftKeyboardUnderTest
    //                        .getInputViewContainer()
    //                        .findViewById(R.id.inline_suggestions_scroller));
  }

  @Test
  public void onCreateInlineSuggestionsRequestFallsBackWhenContainerHasZeroWidth() {
    simulateOnStartInputFlow();
    var container = mAnySoftKeyboardUnderTest.getInputViewContainer();
    container.layout(0, 0, 0, 0);
    var request = mAnySoftKeyboardUnderTest.onCreateInlineSuggestionsRequest(new Bundle());
    Assert.assertNotNull(request);
    var spec = request.getInlinePresentationSpecs().get(0);
    Assert.assertTrue(spec.getMaxSize().getWidth() >= spec.getMinSize().getWidth());
  }

  @Test
  public void showSuggestionsHandlesNullAutofillHints() {
    simulateOnStartInputFlow();
    var inlineView = Mockito.mock(InlineContentView.class);
    var response = mockResponse((String[]) null, inlineView);
    Assert.assertTrue(mAnySoftKeyboardUnderTest.onInlineSuggestionsResponse(response));
    var rootView =
        mAnySoftKeyboardUnderTest
            .getInputViewContainer()
            .findViewById(R.id.inline_suggestions_strip_root);
    Shadows.shadowOf(rootView).getOnClickListener().onClick(rootView);
    var lister =
        (ScrollViewAsMainChild)
            mAnySoftKeyboardUnderTest
                .getInputViewContainer()
                .findViewById(R.id.inline_suggestions_list);
    Assert.assertEquals(1, lister.getItemsCount());
  }
}
