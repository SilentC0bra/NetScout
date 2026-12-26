# NetScout 4.2.1 | نت سكاوت

[العربية](#arabic) · [English](#english) · [Release notes](RELEASE-NOTES.md)

<a id="arabic"></a>
## العربية

NetScout تطبيق مجاني ومفتوح المصدر لأندرويد 8.0 أو أحدث (`com.amir.netscout`). يعرض معلومات شبكة الواي فاي، ويساعدك على متابعة أجهزتك، وقياس سرعة الاتصال، والتحكم في وصول تطبيقات مختارة إلى الإنترنت. لا يحتاج إلى حساب ولا يعرض إعلانات. استخدم أدوات الفحص على الشبكات التي تملكها أو لديك إذن بفحصها.

### التحميل والتحديث

- **أحدث APK منشور على GitHub:** [`NetScout-4.2-18.apk`](https://github.com/SilentC0bra/NetScout/releases/download/v4.2/NetScout-4.2-18.apk) من [الإصدار v4.2](https://github.com/SilentC0bra/NetScout/releases/tag/v4.2). رقم النسخة داخل الملف هو **4.2**. لا يتضمن إصلاح الواي فاي الموجود في 4.2.1.
- **السورس هنا هو 4.2.1.** لا توجد نسخة 4.2.1 قابلة للتنزيل من GitHub حالياً. إذا ثبّتَّ النسخة الموقّعة من 4.2.1، لا تستبدلها بالملف الأقدم.
- عند توفر تحديث رسمي موقّع بنفس المفتاح، ثبّته فوق النسخة الحالية من دون حذفها. لا تستخدم بناء Debug أو APK غير موقّع لتحديث نسخة الإصدار.

### الجديد في 4.2.1

- في تبويب **Wi-Fi**، اضغط **Scan**. يظهر تقدّم الفحص وينتظر التطبيق نتيجة أندرويد بدلاً من عرض القائمة القديمة على أنها نتيجة جديدة.
- إذا تعذّر الفحص، يبيّن التطبيق الحالة ويميّز النتائج المحفوظة. شغّل Wi-Fi وخدمات الموقع، وامنح التطبيق إذن الموقع الدقيق إذا طلبه أندرويد.
- رسائل الفحص متوفرة بالعربية والإنجليزية والفرنسية. راجع [ملاحظات 4.2.1](RELEASE-NOTES.md) للتفاصيل.

### حدود معروفة

- أندرويد قد يحدّ من تكرار فحص Wi-Fi، وقد يؤخّر المهام المجدولة بسبب إعدادات البطارية. عناوين MAC قد لا تكون متاحة. عرض معلومات IPv6 لا يعني اكتشاف الأجهزة عبر IPv6.
- حجب التطبيقات وتصفية نطاقات DNS وضعان منفصلان. تصفية النطاقات لا تغطي بالضرورة DNS الخاص بالتطبيقات أو الاتصال المباشر بعناوين IP. يستخدم اختبار السرعة وبعض أدوات DNS خدمة Cloudflare، ويستخدم استعلام IP العام خدمة ipinfo.io.
- ملف قائمة الأجهزة الموثوقة المصدَّر غير مشفّر. لا تزال بعض حالات الجدار الناري والعمل في الخلفية غير مختبرة على الإصدارات الحديثة من أندرويد.

<a id="english"></a>
## English

NetScout is a free, open-source network toolbox for Android 8.0 and newer (`com.amir.netscout`). It shows Wi-Fi details, helps you keep track of your devices, measures connection speed, and lets you block internet access for selected apps. No account or ads. Use discovery tools only on networks you own or have permission to check.

### Download and update

- **Latest APK on GitHub:** [`NetScout-4.2-18.apk`](https://github.com/SilentC0bra/NetScout/releases/download/v4.2/NetScout-4.2-18.apk) from the [v4.2 release](https://github.com/SilentC0bra/NetScout/releases/tag/v4.2). The APK identifies itself as **4.2** and does not include the 4.2.1 Wi-Fi fix.
- **This source tree is 4.2.1.** There is no 4.2.1 APK on GitHub yet. If you already have the signed 4.2.1 build, do not replace it with the older download.
- When an official update signed with the same key is available, install it over your existing copy without uninstalling. Do not use a debug or unsigned APK to update a release build.

### What's new in 4.2.1

- In the **Wi-Fi** tab, tap **Scan**. NetScout shows progress and waits for Android to report completion instead of presenting the old list as a fresh result.
- When scanning cannot finish, NetScout shows the status and labels saved results. Turn on Wi-Fi and Location, and grant precise location access when Android asks for it.
- Scan messages are available in Arabic, English, and French. See the [4.2.1 notes](RELEASE-NOTES.md) for details.

### Known limits

- Android can limit how often Wi-Fi scans run, hide MAC addresses, and delay scheduled work to save battery. IPv6 details do not include IPv6 device discovery.
- App blocking and DNS domain filtering are separate modes. Domain filtering may not cover app-specific DNS or direct IP connections. Cloudflare handles speed tests and some DNS tools; ipinfo.io handles public IP lookups.
- Trusted-device exports are not encrypted. Some firewall and background behavior is still unverified on newer Android versions.

## Build from source | البناء من المصدر

Use JDK 17, Gradle 8.9, Android SDK Platform 36, and Android SDK Build Tools 35.0.0.

```sh
gradle --no-daemon testDebugUnitTest lintRelease assembleDebug
```

The debug APK is under `app/build/outputs/apk/debug/`. GitHub Actions runs checks for pull requests or on manual dispatch. It does not publish releases. See the [upgrade checklist](UPGRADE-QA.md) before signing or distributing an update.

## License | الترخيص

NetScout source code is licensed under [MIT](LICENSE). Dependencies keep their own licenses. See [the bundled vendor data source](scripts/OUI-SOURCE.md) for IEEE attribution.
