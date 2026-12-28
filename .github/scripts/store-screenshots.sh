#!/usr/bin/env bash
# Corre dentro do emulador do workflow "Capturas para a loja".
set -euo pipefail

PKG=com.fjvc.productify
APK=app/build/outputs/apk/debug/app-debug.apk
TEST_APK=app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk

adb wait-for-device
adb install -r -g "$APK"
adb install -r -g "$TEST_APK"

# Barra de estado limpa: 10:00, bateria cheia, rede cheia, sem notificações.
adb shell settings put global sysui_demo_allowed 1
adb shell am broadcast -a com.android.systemui.demo -e command enter
adb shell am broadcast -a com.android.systemui.demo -e command clock -e hhmm 1000
adb shell am broadcast -a com.android.systemui.demo -e command battery -e level 100 -e plugged false
adb shell am broadcast -a com.android.systemui.demo -e command network -e wifi show -e level 4
adb shell am broadcast -a com.android.systemui.demo -e command network -e mobile show -e datatype none -e level 4
adb shell am broadcast -a com.android.systemui.demo -e command notifications -e visible false

mkdir -p store-screenshots
for LOCALE in pt-PT en-US; do
  # Língua da app definida pelo sistema antes de o processo arrancar (mais fiável do que mudá-la dentro do teste).
  adb shell am force-stop "$PKG"
  adb shell cmd locale set-app-locales "$PKG" --user current --locales "$LOCALE"
  sleep 2
  adb shell am instrument -w \
    -e class com.fjvc.productify.store.StoreScreenshotsTest \
    -e storeScreenshots true \
    -e storeLocale "$LOCALE" \
    "$PKG.test/androidx.test.runner.AndroidJUnitRunner" | tee "store-screenshots/instrument-$LOCALE.txt"
  if grep -q "FAILURES!!!\|Process crashed" "store-screenshots/instrument-$LOCALE.txt"; then
    echo "::error::As capturas em $LOCALE falharam"; exit 1
  fi
  adb pull "/sdcard/Android/data/$PKG/files/store-screenshots/$LOCALE" "store-screenshots/$LOCALE"
done

adb shell am broadcast -a com.android.systemui.demo -e command exit
ls -R store-screenshots
