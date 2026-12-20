import sys
p = sys.argv[1]
s = open(p, encoding="utf-8").read()
perms = ["PACKAGE_USAGE_STATS", "SYSTEM_ALERT_WINDOW", "FOREGROUND_SERVICE",
         "FOREGROUND_SERVICE_SPECIAL_USE", "REQUEST_IGNORE_BATTERY_OPTIMIZATIONS"]
for q in perms:
    if "android.permission." + q not in s:
        s = s.replace("</manifest>", '    <uses-permission android:name="android.permission.%s" />\n</manifest>' % q, 1)
if "blk-queries" not in s:
    s = s.replace("</manifest>", '    <!-- blk-queries --><queries><intent><action android:name="android.intent.action.MAIN" /><category android:name="android.intent.category.LAUNCHER" /></intent></queries>\n</manifest>', 1)
if "BlockerService" not in s:
    comp = ('    <service android:name=".BlockerService" android:exported="false" android:foregroundServiceType="specialUse">\n'
            '        <property android:name="android.app.PROPERTY_SPECIAL_USE_FGS_SUBTYPE" android:value="app_blocker" />\n'
            '    </service>\n'
            '    <receiver android:name=".BootReceiver" android:exported="true">\n'
            '        <intent-filter>\n'
            '            <action android:name="android.intent.action.BOOT_COMPLETED" />\n'
            '            <action android:name="android.intent.action.MY_PACKAGE_REPLACED" />\n'
            '        </intent-filter>\n'
            '    </receiver>\n')
    s = s.replace("</application>", comp + "</application>", 1)
open(p, "w", encoding="utf-8").write(s)
print("manifest ok")
