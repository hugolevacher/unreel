#!/usr/bin/env bash
# Run after an Instagram update, phone connected over adb. shortcut: tap positions are for a 1080x2340 screen, change them for another phone.
last(){ adb logcat -d -s Unreel | grep -v beginning | tail -1 | sed 's/.*Unreel *: //'; }
# stop before any blind tap: every step must be on the screen it expects
want(){ l=$(last); case "$l" in *"$2"*) echo "ok   $1: $l";; *) echo "FAIL $1: $l (stopped)"; echo "crashes: $(adb logcat -d -s AndroidRuntime:E | grep -c 'Process: io.github.hugolevacher.unreel')"; exit 1;; esac; }
t(){ adb shell input tap $1 $2; sleep ${3:-1.5}; }
adb shell input keyevent HOME; sleep 1; adb shell am force-stop com.instagram.android; adb logcat -c; adb shell am start -n com.instagram.android/.activity.MainTabActivity >/dev/null 2>&1; sleep 4
for i in 1 2 3; do case "$(last)" in *"cover home"*) break;; esac; adb shell input keyevent BACK; sleep 1; adb shell am start -n com.instagram.android/.activity.MainTabActivity >/dev/null 2>&1; sleep 1.5; done
want home "cover home"
adb shell input swipe 540 1900 540 900 200; sleep 1; want "swipe on cover does nothing" "cover home [0,660]"
adb shell input swipe 540 600 540 300 300; sleep 1; want "swipe on stories row stays covered" "cover home"; sleep 1.5; want "and returns to the top" "cover home [0,660]"
t 540 1500 3; want "tap on cover opens Following" "cover none"
adb shell input keyevent BACK; sleep 1.5; want "back" "cover home [0,660]"
t 756 2214; want search "cover search"
t 500 210; want "search field" "cover none"
adb shell input text nasa; sleep 1; want "typed" "cover none"
adb shell input keyevent BACK; sleep 0.5; adb shell input keyevent BACK; sleep 1; want "back to search" "cover search"
t 540 2214; want "dm tab" "cover none"
t 324 2214 2.5; adb logcat -d -s Unreel | grep -c 'reel closed' | sed 's/^/reels closed: /'
echo "crashes: $(adb logcat -d -s AndroidRuntime:E | grep -c 'Process: io.github.hugolevacher.unreel')"
