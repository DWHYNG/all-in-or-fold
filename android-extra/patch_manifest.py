import sys
p=sys.argv[1];s=open(p).read()
r='''        <receiver android:name=".PortWidget" android:exported="false" android:label="All in or Fold">
            <intent-filter><action android:name="android.appwidget.action.APPWIDGET_UPDATE"/></intent-filter>
            <meta-data android:name="android.appwidget.provider" android:resource="@xml/port_widget_info"/>
        </receiver>
'''
if '.PortWidget' not in s:
    s=s.replace('</application>',r+'    </application>',1)
open(p,'w').write(s)
