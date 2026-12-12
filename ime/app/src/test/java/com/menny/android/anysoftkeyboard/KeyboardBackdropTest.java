package com.menny.android.anysoftkeyboard;

import android.app.Activity;
import android.app.Dialog;
import android.view.WindowManager;
import com.anysoftkeyboard.AnySoftKeyboardRobolectricTestRunner;
import com.anysoftkeyboard.keyboards.views.KeyboardViewContainerView;
import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.Mockito;
import org.robolectric.Robolectric;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowDialog;

@RunWith(AnySoftKeyboardRobolectricTestRunner.class)
@Config(sdk = 32)
public class KeyboardBackdropTest {
  @Test
  public void backdropTracksKeyboardBoundsAndClosesWhenBlurIsDisabled() {
    try (var controller = Robolectric.buildActivity(Activity.class).setup()) {
      Activity activity = controller.get();
      KeyboardViewContainerView container = new KeyboardViewContainerView(activity);
      activity.setContentView(container);
      container.layout(0, 300, 360, 500);
      WindowManager manager = Mockito.mock(WindowManager.class);
      Mockito.when(manager.isCrossWindowBlurEnabled()).thenReturn(true);
      KeyboardBackdrop backdrop = new KeyboardBackdrop(container, manager);
      Dialog dialog = ShadowDialog.getLatestDialog();
      Assert.assertTrue(dialog.isShowing());
      WindowManager.LayoutParams params = dialog.getWindow().getAttributes();
      Assert.assertEquals(WindowManager.LayoutParams.TYPE_APPLICATION_MEDIA, params.type);
      Assert.assertTrue((params.flags & WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE) != 0);
      Assert.assertTrue((params.flags & WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE) != 0);
      Assert.assertEquals(360, params.width);
      Assert.assertEquals(200, params.height);
      container.layout(0, 250, 360, 500);
      Assert.assertEquals(250, dialog.getWindow().getAttributes().height);
      Mockito.when(manager.isCrossWindowBlurEnabled()).thenReturn(false);
      backdrop.refresh();
      Assert.assertFalse(dialog.isShowing());
      backdrop.close();
      Mockito.verify(manager).removeCrossWindowBlurEnabledListener(Mockito.any());
    }
  }
}
