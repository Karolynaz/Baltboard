package lt.klaviatura.advanced;

import android.view.inputmethod.ExtractedText;
import android.view.inputmethod.InputConnection;
import android.view.inputmethod.SurroundingText;
import com.anysoftkeyboard.AnySoftKeyboardRobolectricTestRunner;
import com.menny.android.anysoftkeyboard.SoftKeyboard;
import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.Mockito;
import org.robolectric.annotation.Config;
import org.robolectric.util.ReflectionHelpers;

@RunWith(AnySoftKeyboardRobolectricTestRunner.class)
@Config(sdk = 32)
public class AdvancedLtEditorSnapshotTest {
  @Test
  public void surroundingTextRequiresKnownOffset() {
    InputConnection connection = Mockito.mock(InputConnection.class);
    Mockito.when(connection.getSurroundingText(0, 0, 0))
        .thenReturn(new SurroundingText("abc", 0, 3, -1), new SurroundingText("abc", 0, 3, 5));
    var parameter = ReflectionHelpers.ClassParameter.from(InputConnection.class, connection);
    Assert.assertNull(ReflectionHelpers.callStaticMethod(SoftKeyboard.class, "editorSnapshot", parameter));
    ExtractedText snapshot = ReflectionHelpers.callStaticMethod(SoftKeyboard.class, "editorSnapshot", parameter);
    Assert.assertEquals(5, snapshot.startOffset);
    Assert.assertEquals(3, snapshot.selectionEnd);
    Assert.assertEquals("abc", snapshot.text.toString());
  }
}
