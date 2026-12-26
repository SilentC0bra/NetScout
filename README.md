# NetScout 4.3.0 | نت سكاوت

[العربية](#arabic) · [English](#english) · [ملاحظات 4.3.0 / Release notes](RELEASE-NOTES.md)

<a id="arabic"></a>
## العربية

NetScout صندوق أدوات مجاني ومفتوح المصدر لأندرويد، يساعدك على فهم شبكة الواي فاي: كيف هو الاتصال، وما الأجهزة التي أمكن اكتشافها، وأي التطبيقات تستهلك البيانات. لا يحتاج إلى حساب ولا يعرض إعلانات. استخدم أدوات الفحص فقط على أجهزتك أو على شبكات لديك إذن بفحصها.

### التحميل والتحديث

| ما المتوفر؟ | التفاصيل |
| --- | --- |
| أحدث APK منشور على GitHub | [`NetScout-4.3.0.apk`](https://github.com/SilentC0bra/NetScout/releases/download/v4.3.0/NetScout-4.3.0.apk) من إصدار [v4.3.0](https://github.com/SilentC0bra/NetScout/releases/tag/v4.3.0). رقم البناء **119**. |
| السورس | علامة [v4.3.0](https://github.com/SilentC0bra/NetScout/releases/tag/v4.3.0) تشير إلى سورس هذا الإصدار. |
| التوافق | أندرويد **8.0 أو أحدث** (`minSdk 26`، `targetSdk 35`)، ومعرّف التطبيق `com.amir.netscout`. بعض الميزات تحتاج Wi-Fi أو Bluetooth LE وصلاحياتها. |

حمّل الملف الموقّع من قسم Assets وثبّته فوق النسخة الرسمية الحالية من دون حذفها. لا تستخدم بناء Debug أو ملفاً غير موقّع للتحديث.

### الجديد في 4.3.0

- بطاقة صحة الواي فاي مع آخر فحص وسجل السرعة وزمن الاستجابة وتشخيص الاتصال.
- قائمة أجهزة موثوقة لكل شبكة مع تصدير واستيراد نسخة مشفّرة.
- النجمة الذهبية للأدوات المفضلة المثبّتة أعلى القائمة، وجدول أسبوعي للجدار الناري.
- خريطة حرارية للإشارة على مخطط ترسمه أو تستورده، ونقل ملفات عبر QR بموافقة المستلم.

[ملاحظات الإصدار](RELEASE-NOTES.md).

### ماذا يفعل التطبيق؟

#### الأجهزة ولوحة الشبكة

- **نظرة عامة على الشبكة:** تعرض اسم الشبكة عند توفره، وعنوان IP، والبوابة، وDNS، وقوة الإشارة وسرعة الرابط وتردده. وتعرض صفحة Wi-Fi عناوين IPv6 التي يبلّغ بها أندرويد والبوابة إن وجدت. سرعة الرابط ليست سرعة الإنترنت الفعلية.
- **اكتشاف الأجهزة:** يفحص نطاق IPv4 المحلي على شبكة Wi-Fi. يستخدم الاستجابة المحلية، وأسماء الأجهزة من DNS العكسي وmDNS وNetBIOS، وإعلانات SSDP/UPnP عندما تكون متاحة. يمكنك البحث في القائمة، إضافة أسماء وملاحظات، ومراجعة أول وآخر ظهور. نوع الجهاز والشركة المصنّعة تقديران، وليس كل جهاز يرد على الفحص.
- **الأجهزة الموثوقة والتنبيهات:** لكل شبكة واي فاي قائمة خاصة بها. بعد تعريف أجهزتك، يمكن للفحص الدوري الاختياري تنبيهك إلى جهاز غير معروف، وهذا ليس دليلاً على اختراق. يمكنك تصدير نسخة مشفّرة بكلمة مرور أو استيرادها. من الإعدادات يمكنك نسخ القائمة القديمة إلى الشبكة الحالية.
- **خريطة الشبكة ومركز الأمان والسجل:** رسم للأجهزة المكتشفة، وليس خريطة دقيقة للأسلاك أو نقاط الوصول. يجمع مركز الأمان حالة قائمة الثقة، آخر فحص، الأجهزة غير المعروفة وحالة الجدار الناري. يعرض السجل ظهور الأجهزة وعينات حركة البيانات. تعرض أداة الشاشة الرئيسية آخر عدد للأجهزة وآخر سرعة تنزيل محفوظة، ويبدأ زر الإعدادات السريعة فحصاً للأجهزة.

#### Wi-Fi والإنترنت

- **محلّل Wi-Fi:** يعرض الشبكات القريبة وقوة الإشارة والتردد ونوع الحماية، مع أداة منفصلة لاقتراح قناة. النتائج ليست ضماناً أن القناة المقترحة ستكون الأسرع.
- **خريطة الإشارة والسرعة:** سجّل قياسات في مواقع تختارها، مثل غرف البيت، لتقارن قوة الإشارة وسرعة التنزيل بينها. ويمكنك رسم مخطط طابق أو استيراد صورة له وعرض قياسات الإشارة عليه كخريطة حرارية.
- **اختبار السرعة:** يقيس التنزيل والرفع وزمن الاستجابة، ويحفظ النتائج في رسم بياني. يعرض أيضاً عنوان IP العام. يمكنك تفعيل اختبار مجدول كل 6 أو 24 ساعة على Wi-Fi متصل بالإنترنت وغير محسوب الاستهلاك؛ الوقت التقريبي يحدده أندرويد.

#### الحماية وأدوات التشخيص

- **جدار ناري محلي:** يستخدم VPN داخل الجهاز لحجب الإنترنت عن تطبيقات تختارها، طوال الوقت أو وفق جدول أسبوعي، مع سجل لبعض المحاولات المحجوبة. يوجد وضع منفصل لتصفية نطاقات DNS؛ لا يعمل الوضعان معاً.
- **استهلاك البيانات:** يعرض تقديرات أندرويد لاستهلاك Wi-Fi والجوال حسب التطبيق (اليوم، 7 أيام، 30 يوماً)، مع حد اختياري لتنبيهك إلى استهلاك بيانات الجوال.
- **أدوات الشبكة:** Ping وTraceroute وDNS وWHOIS، وفحص TCP وHTTP، ومعاينة شهادات TLS، وعرض تعريف الخدمة إن قدمته، ومقارنة استجابة DNS، وحاسبة شبكات IPv4 الفرعية، وWake-on-LAN، واستعلام IP، ومقياس حركة البيانات المباشرة، ومولّد كلمات مرور.
- **فحص الراوتر:** يعطي مؤشرات عن خدمات ظاهرة من الشبكة المحلية، مثل Telnet وFTP وUPnP. ليس تدقيقاً أمنياً شاملاً ولا يغيّر إعدادات الراوتر.
- **Bluetooth والرادار والكاميرات:** تعرض أداة BLE الإعلانات القريبة. يشير الرادار إلى إعلانات تشبه بعض المتعقبات (AirTag وTile وSmartTag) وإلى أنماط Wi-Fi قد تكون مريبة، مثل نفس الاسم مع أنواع حماية مختلفة. هذه مؤشرات وليست إثباتاً للتعقب. يرشّح مكتشف الكاميرات أجهزة IP وكاميرات ومسجلات متوافقة اعتماداً على نتائج الشبكة المحلية، ولا يحاول تسجيل الدخول أو مشاهدة البث.

#### مشاركة الملفات والتقارير والتخزين

- **مشاركة محلية:** يرسل ويستقبل الملفات بين أجهزة NetScout على نفس الشبكة، مع قبول يدوي لكل عملية وحد 2 GiB للملف. لا تخلط بين هذه الوظيفة وبين إرسال ملفات عبر الإنترنت أو تخزين سحابي. يمكنك بدء النقل عبر رمز QR، ويجب أن يقبل المستلم الملف قبل استلامه.
- **التقارير:** مشاركة قائمة الأجهزة بصيغة CSV أو PDF، أو مشاركة لوحة HTML عن الشبكة والقياسات. النسخ المصدّرة ليست قاعدة بيانات التطبيق المشفّرة.
- **القفل والخصوصية:** قفل برمز PIN، وتخزين محلي مشفّر بقاعدة SQLCipher، مع ترحيل الإعدادات والأجهزة المعروفة من التخزين القديم. يحمي Android Keystore مفتاح التخزين؛ رمز PIN يقفل الواجهة وليس هو مفتاح قاعدة البيانات. النسخ الاحتياطي التلقائي لأندرويد معطّل. لا توجد مزامنة سحابية. بعض الوظائف الاختيارية تتصل بخدمات خارجية، منها Cloudflare لاختبار السرعة وبعض استعلامات DNS، وipinfo.io لاستعلام IP العام.
- **الشركات والواجهة:** جدول IEEE محلي يضم 54,779 بادئة MAC مع البحث دون إنترنت. لا يرسل التطبيق عناوين MAC إلى خدمة بحث عن الشركات. الواجهة تتبع لغة الجهاز بالعربية أو الإنجليزية أو الفرنسية مع دعم اتجاه العربية، وتدعم الوضع الفاتح والداكن وألواناً قابلة للتغيير. بعض مخرجات التشخيص نصوص خام وقد تظهر بالإنجليزية.

### صلاحيات أندرويد ولماذا تُستخدم

| الصلاحية أو إعداد النظام | الاستخدام |
| --- | --- |
| الإنترنت، حالة الشبكة وWi-Fi، وفحص Wi-Fi وحركة multicast | الاتصال بالشبكة، معلومات الرابط، وطلب الفحص واكتشاف الأجهزة ومشاركة الملفات محلياً. |
| الموقع التقريبي أو الدقيق | يطلبه أندرويد لقراءة بيانات Wi-Fi والمسح، خصوصاً الدقيق في أندرويد 10 فأحدث. قد يلزم تفعيل خدمات الموقع من إعدادات الجهاز. بعض أجهزة أندرويد الأقدم تتطلب الموقع لفحص BLE أيضاً. لا تحتاج إلى إرسال موقع GPS إلى خادم لاستخدام الفحص. |
| Bluetooth أو Nearby devices | قراءة إعلانات BLE. على أندرويد 12 فأحدث يُطلب إذن فحص Bluetooth (`BLUETOOTH_SCAN`). |
| الإشعارات | لتنبيهات الأجهزة غير المعروفة واستهلاك الجوال. على أندرويد 13 فأحدث يُطلب إذن الإشعارات. يبيّن النظام أيضاً حالة VPN عند عمله. |
| موافقة VPN وخدمة تعمل في المقدّمة | تشغيل الجدار الناري المحلي. لا يحتاجها فحص الشبكة العادي، ولا يدعم الجدار وضع Always-on. |
| رؤية التطبيقات وإذن Usage access | رؤية التطبيقات لاختيار ما يُحجب. Usage access إذن منفصل في إعدادات أندرويد لقراءة إحصاءات الجوال وWi-Fi؛ لا يحتاجه الجدار لحجب تطبيق مختار. |
| الكاميرا | لمسح رمز QR عند استلام ملف. |
| منتقي ملفات أندرويد والمشاركة | الوصول إلى الملف الذي تختاره أو تصدير تقرير. لا يطلب التطبيق وصولاً عاماً إلى كل ملفات الهاتف. |

### حدود مهمة

- فحص الأجهزة ليس فحصاً لكل الأجهزة على الشبكة. عزل العملاء، الأجهزة النائمة، عناوين MAC العشوائية وقيود أندرويد قد تخفي أجهزة أو أسماء أو شركات. عرض IPv6 ليس فحص أجهزة IPv6.
- قد يحدّ أندرويد من تكرار فحص Wi-Fi ويؤخّر مهام الخلفية. بعض سلوك الجدار الناري والخلفية لا يزال يحتاج اختباراً ميدانياً على الأجهزة الحديثة.
- أندرويد يسمح عادةً بوجود VPN واحد نشط لكل مستخدم أو ملف شخصي. وضع تصفية نطاقات DNS لا يغطي بالضرورة DNS الخاص بالتطبيقات أو الاتصالات عبر IP مباشرة. التحذيرات والتقارير مؤشرات وليست ضماناً للأمان.

<a id="english"></a>
## English

NetScout is a free, open-source Android toolbox for understanding your Wi-Fi connection, seeing which devices it can discover, and checking how apps use data. It has no account requirement or ads. Use discovery and diagnostic tools only on your devices or networks you have permission to check.

### Download and update

| What is available? | Details |
| --- | --- |
| Latest APK on GitHub | [`NetScout-4.3.0.apk`](https://github.com/SilentC0bra/NetScout/releases/download/v4.3.0/NetScout-4.3.0.apk) from [v4.3.0](https://github.com/SilentC0bra/NetScout/releases/tag/v4.3.0). Build number **119**. |
| Source | The [v4.3.0](https://github.com/SilentC0bra/NetScout/releases/tag/v4.3.0) tag points to the source for this release. |
| Compatibility | **Android 8.0 or newer** (`minSdk 26`, `targetSdk 35`); app ID `com.amir.netscout`. Some tools need Wi-Fi or Bluetooth LE and their related permissions. |

Download the signed APK from Assets and install it over your existing official copy without uninstalling. Do not update a release build with a debug or unsigned APK.

### What's new in 4.3.0

- Wi-Fi health card with last scan, speed and latency history, and connection diagnostics.
- Per-network trusted-device lists with encrypted backup import and export.
- Gold stars for favorites pinned to the top of Tools, and weekly firewall scheduling.
- Wi-Fi heatmaps on drawn or imported floor plans, and QR file transfer with receiver acceptance.

[Release notes](RELEASE-NOTES.md).

### Features

#### Devices and network dashboard

- **Network overview:** Shows the Wi-Fi name when available, IP address, gateway, DNS, signal strength, link speed, and frequency. The Wi-Fi screen also displays IPv6 addresses and any IPv6 gateway reported by Android. Link speed is not measured internet speed.
- **Device discovery:** Checks the local IPv4 range on Wi-Fi. It uses local reachability, reverse DNS, mDNS, NetBIOS, and SSDP/UPnP information when available. Search the list, add names and notes, and see when a device was first and last seen. Device type and vendor are estimates; not every device is discoverable.
- **Trusted devices and alerts:** Each Wi-Fi network has its own list. After marking your known devices, optional background checks can alert you to unknown devices; an alert is not proof of intrusion. Export or import a password-encrypted backup. From Settings, you can copy your old list into the active network.
- **Topology, Security Center, and history:** Topology draws a map from scan results, not the physical network layout. Security Center summarizes your trusted-device list, scan status, unknown devices, and firewall status. History shows device sightings and saved traffic samples. The home-screen widget shows the last device count and download speed; the Quick Settings tile can start a device scan.

#### Wi-Fi and internet

- **Wi-Fi analyzer:** Displays nearby networks, signal, frequency, and reported security. A separate tool suggests a channel; it does not guarantee better performance.
- **Signal and speed map:** Save readings at spots you choose, such as rooms in your home, and compare signal strength or download speed between them. Draw or import a floor plan to view signal measurements as a heatmap.
- **Speed test:** Measures download, upload, and latency, charts saved results, and shows your public IP. Optional tests can run every 6 or 24 hours on validated, unmetered Wi-Fi. Android decides when scheduled work runs.

#### Firewall, safety checks, and diagnostics

- **Local app firewall:** Uses Android's VPN service on the device to block selected apps, continuously or on a weekly schedule, and shows a log of some blocked attempts. A separate DNS mode filters selected domains. The two modes do not run together.
- **Data usage:** Shows Android's estimates for per-app Wi-Fi and mobile use today, over 7 days, or over 30 days. An optional mobile-data threshold can trigger a notification.
- **Network tools:** Ping, traceroute, DNS, WHOIS, TCP port and HTTP checks, TLS certificate inspection, service banner viewing, DNS response benchmarking, an IPv4 subnet calculator, Wake-on-LAN, IP lookup, a live traffic meter, and a password generator.
- **Router check:** Reports signs of services visible from your LAN, such as Telnet, FTP, and UPnP. It is not a full security audit and does not change your router settings.
- **Bluetooth, radar, and camera finder:** The BLE scanner lists nearby advertisements. Radar flags some advertisements that resemble known tracker types (AirTag, Tile, and SmartTag) and Wi-Fi patterns such as the same network name with different security settings. These are clues, not proof of tracking. The camera finder marks likely IP cameras and compatible recorders on the local network. It does not try to sign in or view footage.

#### Files, reports, and storage

- **Local file sharing:** Send and receive files between NetScout devices on the same network. Each file requires manual acceptance and is limited to 2 GiB. This is not online file sharing or cloud storage. You can start a transfer by QR, and the receiver must accept before receiving the file.
- **Reports:** Share the device list as CSV or PDF, or share an HTML dashboard covering the network and measurements. Exports are separate from the encrypted app database.
- **PIN and privacy:** Includes an app PIN lock and local SQLCipher storage, with migration of settings and known devices from older storage. Android Keystore protects the storage key. The PIN gates access to the interface; it is not the database key. Automatic Android backup is disabled. There is no cloud sync. Some optional tools contact external services, including Cloudflare for speed tests and some DNS functions, and ipinfo.io for public IP lookup.
- **Vendor lookup and interface:** The bundled IEEE table has 54,779 MAC prefixes and is queried offline, without sending MAC addresses to a lookup service. The interface follows the device language in Arabic, English, or French, supports Arabic right-to-left layout, and offers light and dark modes and changeable accents. Some raw diagnostic output is still in English.

### Android permissions and why they are used

| Permission or Android setting | Why NetScout uses it |
| --- | --- |
| Internet, network and Wi-Fi state, Wi-Fi scan and multicast access | Network connections, link information, scan requests, device discovery, and local file sharing. |
| Approximate or precise location | Android ties access to Wi-Fi scan data to location permission. Android 10 and newer require precise location for the nearby Wi-Fi scan; Location services may need to be on. Older Android releases can also require location for BLE scanning. Scanning does not require sending your GPS position to a server. |
| Bluetooth or Nearby devices | Read BLE advertisements. Android 12 and newer use `BLUETOOTH_SCAN`. |
| Notifications | Show unknown-device and mobile-data alerts; Android 13 and newer ask for notification permission. Android also shows VPN status while the firewall is active. |
| VPN approval and foreground service | Run the local firewall. This is not required for ordinary device scans. Always-on VPN is not supported by this firewall. |
| App visibility and Usage access | App visibility lets you select apps for blocking. Usage access is a separate Android setting for reading Wi-Fi and mobile statistics; it is not needed to block a selected app. |
| Camera | Scan a QR code when receiving a file. |
| Android file picker and share sheet | Access a file you select or pass an export to an app you choose. NetScout does not request broad access to all files. |

### Known limits

- Discovery cannot guarantee a complete inventory. Client isolation, sleeping devices, randomized MAC addresses, and Android restrictions can hide devices or their details. IPv6 display is not IPv6 device discovery.
- Android can throttle nearby Wi-Fi scans and delay background tasks. Some firewall and background behavior still needs testing on newer hardware and Android versions.
- Android generally allows one active VPN per user or profile. DNS filtering may miss app-specific DNS and direct IP connections. Alerts and reports are clues, not guarantees.

## Build from source | البناء من المصدر

**Requirements / المتطلبات:** JDK 17 · Gradle 8.9 · Android SDK Platform 36 · Android SDK Build Tools 34.0.0 and 35.0.0 (CI).

```sh
git clone https://github.com/SilentC0bra/NetScout.git
cd NetScout
gradle --no-daemon testDebugUnitTest lintRelease assembleDebug
```

**Debug APK / ملف التطوير:** `app/build/outputs/apk/debug/`. This APK is for testing, not for replacing an installed release. هذا الملف للاختبار، وليس لتحديث النسخة الرسمية.

**CI / الفحص الآلي:** GitHub Actions runs tests, lint, and a debug build on pull requests or manual dispatch. The workflow does not publish a release. The published workflow does not sign builds with the original release key. Never commit signing keys or credentials. تشغيل الاختبارات وبناء نسخة التطوير لا ينشران إصداراً عاماً. راجع [قائمة التحقق قبل التحديث / upgrade checklist](UPGRADE-QA.md).

### Project structure | بنية المشروع

| Path | What is there / المحتوى |
| --- | --- |
| `app/src/main/java/com/amir/netscout/` | App entry points, networking utilities, storage, sharing, widgets, and background monitor / نقطة تشغيل التطبيق وأدوات الشبكة والتخزين والمشاركة والأداة والمراقبة بالخلفية. |
| `app/src/main/java/com/amir/netscout/feature/` | Screens and logic for devices, Wi-Fi, speed, maps, trusted devices, firewall, PIN, settings, and other tools / شاشات ووظائف الأجهزة والواي فاي والسرعة والخرائط والجدار الناري والقفل والإعدادات. |
| `app/src/main/java/com/amir/netscout/ui/` and `storage/` | Shared Compose UI and encrypted storage implementation / مكونات الواجهة المشتركة والتخزين المشفّر. |
| `app/src/main/res/` and `app/src/main/assets/` | Localized strings, layouts, icons, and the offline vendor table / الترجمات والتخطيطات والأيقونات وجدول الشركات المحلي. |
| `app/src/test/` | JVM tests for Wi-Fi scan state, local ranges, firewall timing, and DNS rules / اختبارات منطق الفحص والنطاقات والجدولة وقواعد DNS. |
| `.github/workflows/build.yml` and `scripts/` | CI workflow and vendor table maintenance / البناء الآلي وصيانة جدول الشركات. |

**Stack / التقنيات:** Kotlin · Jetpack Compose / Material 3 · Coroutines · WorkManager · SQLCipher · Android Keystore.

**License / الترخيص:** NetScout's source is licensed under [MIT](LICENSE). Dependencies keep their licenses. For IEEE attribution, see the [vendor data source](scripts/OUI-SOURCE.md). لتوثيق التغييرات راجع [سجل التغييرات / changelog](CHANGELOG.md).
