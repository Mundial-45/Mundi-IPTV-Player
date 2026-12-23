set -eu
pkg=com.mundi.iptvplayer
adb install prior.apk
adb shell am start -W -n "$pkg/.Main"
sleep 2
adb shell dumpsys package "$pkg" > before
grep 'versionCode=30 ' before
grep -E 'firstInstallTime=|userId=' before > identity
test -s identity
adb shell appops set "$pkg" VIBRATE ignore
adb install -r upgrade.apk
adb shell dumpsys package "$pkg" > after
grep 'versionCode=31 ' after
grep -E 'firstInstallTime=|userId=' after > identity2
diff identity identity2
adb shell appops get "$pkg" VIBRATE | grep -i ignore
adb shell am start -W -n "$pkg/.Main"
sleep 3
adb shell pidof "$pkg"
adb install -r lite.apk
adb shell am start -W -n "$pkg/.Main"
sleep 2
adb shell pidof "$pkg"
adb shell dumpsys package "$pkg" | grep -E 'firstInstallTime=|userId=' > identity3
diff identity identity3
adb install -r upgrade.apk
adb shell am start -W -n "$pkg/.Main"
sleep 2
adb shell pidof "$pkg"
adb shell appops get "$pkg" VIBRATE | grep -i ignore
