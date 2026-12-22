set -eu
file=${ANDROID_AVD_HOME:-$HOME/.android/avd}/test.avd/config.ini
if [ ! -f "$file" ]; then file=$(find "$HOME" -path '*/test.avd/config.ini' -print -quit); fi
sed -i -E '/^(hw.lcd.width|hw.lcd.height|skin.name|skin.path|hw.keyboard) *[=]/d' "$file"
printf '\nhw.lcd.width=%s\nhw.lcd.height=%s\nskin.name=%sx%s\nskin.path=_no_skin\nhw.keyboard=yes\n' "$1" "$2" "$1" "$2" >> "$file"
