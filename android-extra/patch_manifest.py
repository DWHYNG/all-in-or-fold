import sys
p=sys.argv[1];s=open(p).read()
r='''        <receiver android:name=".PortWidget" android:exported="false" android:label="All in or Fold">
            <intent-filter><action android:name="android.appwidget.action.APPWIDGET_UPDATE"/></intent-filter>
            <meta-data android:name="android.appwidget.provider" android:resource="@xml/port_widget_info"/>
        </receiver>
        <activity android:name=".WidgetConfig" android:exported="true" android:label="ตั้งค่า widget" android:excludeFromRecents="true" android:taskAffinity="" android:configChanges="orientation|screenSize|keyboardHidden" android:theme="@android:style/Theme.Material">
            <intent-filter><action android:name="android.appwidget.action.APPWIDGET_CONFIGURE"/></intent-filter>
        </activity>
        <service android:name=".WidgetListService" android:permission="android.permission.BIND_REMOTEVIEWS" android:exported="false"/>
        <service android:name=".PriceJob" android:permission="android.permission.BIND_JOB_SERVICE" android:exported="false"/>
'''
if '.PortWidget' not in s:
    s=s.replace('</application>',r+'    </application>',1)
if 'ACCESS_NETWORK_STATE' not in s:
    # Android 14+ rejects network-constrained jobs without this permission
    s=s.replace('</manifest>','    <uses-permission android:name="android.permission.ACCESS_NETWORK_STATE"/>\n</manifest>',1)
if 'RECEIVE_BOOT_COMPLETED' not in s:
    s=s.replace('</manifest>','    <uses-permission android:name="android.permission.RECEIVE_BOOT_COMPLETED"/>\n</manifest>',1)
open(p,'w').write(s)
