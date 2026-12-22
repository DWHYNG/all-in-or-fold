set -x
P=com.dwhyng.allinorfold
adb root; sleep 3; adb wait-for-device
adb install -r AIOF.apk
D=/data/data/$P/shared_prefs
adb shell mkdir -p $D; adb push ci_prefs.xml $D/aiof_widget.xml
U=$(adb shell stat -c %u /data/data/$P); adb shell chown -R $U:$U $D; adb shell restorecon -R $D; adb shell chmod 771 $D; adb shell chmod 660 $D/aiof_widget.xml
adb shell settings put global hide_error_dialogs 1; adb shell am broadcast -a android.intent.action.CLOSE_SYSTEM_DIALOGS; adb shell am force-stop com.google.android.apps.nexuslauncher; adb logcat -c; mkdir -p shots
for i in 7 8; do adb shell am start -S -W -n $P/.WidgetConfig --ei appWidgetId $i; sleep 4; adb exec-out screencap -p > shots/c$i.png; done
adb shell am start -S -W -n $P/.WidgetConfig --ei appWidgetId 5; sleep 3
adb shell input swipe 500 1900 500 900 300; sleep 2; adb exec-out screencap -p > shots/s1.png
adb shell input swipe 500 1900 500 700 300; sleep 2; adb exec-out screencap -p > shots/s2.png
tap() { adb shell uiautomator dump /sdcard/u.xml >/dev/null; adb pull /sdcard/u.xml u.xml >/dev/null; XY=$(python3 -c "
import re,sys
m=re.search(r'(?:text|content-desc)=\"%s\"[^>]*bounds=\"\[(\d+),(\d+)\]\[(\d+),(\d+)\]'%sys.argv[1],open('u.xml').read());a=list(map(int,m.groups()));print((a[0]+a[2])//2,(a[1]+a[3])//2)" "$1"); adb shell input tap $XY; sleep 1; }
tap ขาว; tap ขุ่น; adb exec-out screencap -p > shots/s3.png
tap บันทึก; sleep 1; adb shell cat $D/aiof_widget.xml | grep -E '_5"' > shots/saved.txt; adb shell dumpsys activity activities | grep -m1 topResumed >> shots/saved.txt
adb shell am broadcast -n $P/.PortWidget -a $P.WIDGET_REFRESH; sleep 25
adb shell cat $D/aiof_widget.xml > shots/after.xml
adb logcat -d | grep -E "AndroidRuntime|PortWidget|FATAL|RemoteViews" > shots/log.txt || true; tail -40 shots/log.txt; exit 0
