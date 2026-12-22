set -eu
pkg=com.mundi.iptvplayer
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb shell settings put system accelerometer_rotation 0
failed=0
adb shell wm size
specs="720x1280:213:1 720x1280:320:0"
if [ "$1" = 1080 ]; then specs="1080x1920:320:1"; fi
for spec in $specs; do
 IFS=: read -r size density rotation <<< "$spec"
 adb shell pm clear "$pkg"

 adb shell wm density "$density"
 adb shell settings put system user_rotation "$rotation"
 sleep 2
 dir=evidence/$size-$rotation
 mkdir -p "$dir"
 adb shell am instrument -w -e class "$pkg.VideoTest" -e screens yes -e size "$size" "$pkg.test/androidx.test.runner.AndroidJUnitRunner" | tee "$dir/result.txt"
 grep -q 'OK (1 test)' "$dir/result.txt" || failed=1
 for name in $(adb shell run-as "$pkg" ls files/screens | tr -d '\r'); do
   [[ "$name" =~ ^[a-z0-9]+\.jpg$ ]] || continue
   adb exec-out run-as "$pkg" cat "files/screens/$name" > "$dir/$name"
 done
done
exit "$failed"
