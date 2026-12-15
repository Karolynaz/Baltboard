#!/usr/bin/env bash
# Run from any directory with JDK 21 and the Android SDK configured.
set -euo pipefail
cd "$(dirname "$0")/.."
"${GRADLE_BIN:-./gradlew}" --max-workers=4 --console=plain --continue \
  -PbaltboardPreview :ime:app:assemblePersonal :ime:app:testDebugUnitTest \
  --tests 'lt.klaviatura.advanced.*' \
  --tests 'com.anysoftkeyboard.keyboards.BaltboardFieldLayoutTest' \
  --tests "com.anysoftkeyboard.ime.AnySoftKeyboardInlineSuggestionsTest" \
  --tests "com.anysoftkeyboard.ime.AnySoftKeyboardToolbarVisibilityTest" \
  --tests "com.anysoftkeyboard.keyboards.views.KeyboardViewContainerViewTest" \
  --tests "com.anysoftkeyboard.keyboards.GenericKeyboardTest" \
  --tests 'com.anysoftkeyboard.ime.AnySoftKeyboardExistingWordTest' \
  --tests 'com.anysoftkeyboard.AnySoftKeyboardSelectionModificationTest' \
  --tests 'com.anysoftkeyboard.AnySoftKeyboardTypingCorruptionTest' \
  --tests 'com.anysoftkeyboard.ime.AnySoftKeyboardSuggestionsTest' \
  --tests 'com.anysoftkeyboard.AnySoftKeyboardTest' \
  --tests 'com.anysoftkeyboard.ime.AnySoftKeyboardClipboardTest' \
  --tests 'com.anysoftkeyboard.dictionaries.content.AndroidUserDictionaryTest' \
  --tests 'com.anysoftkeyboard.dictionaries.sqlite.*' \
  --tests 'com.anysoftkeyboard.dictionaries.prefsprovider.UserDictionaryPrefsProviderTest'

test -s ime/app/build/outputs/apk/personal/app-personal.apk
results=ime/app/build/test-results/testDebugUnitTest
for suite in AdvancedLtTextCaptureTest BaltboardBackupManagerTest BaltboardUserDictionaryStoreTest AdvancedLtSettingsActivityTest QuickSettingsViewTest; do
  grep -Eq 'tests="[1-9][0-9]*"' "$results/TEST-lt.klaviatura.advanced.$suite.xml"
done
echo 'Complete the device checks in docs/tobulinimo-planas.lt.md before release.'
