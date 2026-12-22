#!/usr/bin/env bash
set -eu
# Only the disposable test AVD and generated test streams are used here.
if ! ./gradlew -PdeviceTest connectedDebugAndroidTest; then
  adb logcat -b crash -d | tail -100
  exit 1
fi
bash ci/screens.sh "$1"
