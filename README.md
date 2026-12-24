# مواقيت الصلاة — Prayer Times

<div dir="rtl">

تطبيق أندرويد خفيف ومجاني لمواقيت الصلاة في الجزائر: **58 ولاية و1541 بلدية**، حساب محلي دقيق، واجهة عربية/فرنسية/إنجليزية، قبلة، وتنبيهات أذان — **بدون إعلانات ولا حسابات ولا تتبّع**.

[![Release](https://img.shields.io/github/v/release/naouifaycal-crypto/prayer-times?label=release)](https://github.com/naouifaycal-crypto/prayer-times/releases/latest)
[![CI](https://github.com/naouifaycal-crypto/prayer-times/actions/workflows/ci.yml/badge.svg)](https://github.com/naouifaycal-crypto/prayer-times/actions/workflows/ci.yml)
[![Android 5.0+](https://img.shields.io/badge/Android-5.0%2B-3ddc84.svg?logo=android&logoColor=white)](#البناء-من-المصدر)
[![Java + XML](https://img.shields.io/badge/Java%20%2B%20XML-no%20Gradle-orange.svg)](#البناء-من-المصدر)
[![License: MIT](https://img.shields.io/badge/code-MIT-blue.svg)](LICENSE)

</div>

<p align="center">
  <img src="docs/screenshots/home.jpg" width="210" alt="الشاشة الرئيسية — المواقيت والصلاة القادمة">
  <img src="docs/screenshots/qibla.jpg" width="210" alt="بوصلة القبلة">
  <img src="docs/screenshots/calendar.jpg" width="210" alt="التاريخ الميلادي والهجري">
  <img src="docs/screenshots/settings.jpg" width="210" alt="الإعدادات">
</p>

## المزايا

- **مواقيت محلية بلا إنترنت** بعد اختيار الموقع، بحساب فلكي دقيق وطريقة جزائرية مطابقة لرزنامة وزارة الشؤون الدينية والأوقاف يومًا بيوم (بيانات الرزنامة 2026–2027، مع رجوع تلقائي للحساب الفلكي خارج نطاقها).
- **8 طرق حساب**: الجزائر (الوزارة)، أم القرى، الهيئة المصرية العامة للمساحة، كراتشي، رابطة العالم الإسلامي، ISNA، تركيا (ديانت)، فرنسا (UOIF).
- **58 ولاية و1541 بلدية** مع إحداثياتها، وتصحيح فروق الولايات عن الجزائر العاصمة كما في الرزنامة الرسمية.
- **تحديد الموقع التلقائي**: أولًا GPS/شبكة الهاتف لتحديد البلدية بدقة، وإن تعذّر يرجع تلقائيًا إلى تحديد الولاية عبر عنوان الشبكة (IP).
- **بوصلة القبلة** باتجاه الكعبة المشرفة.
- **تنبيهات الأذان**: أذان كامل، تنبيه قبل الأذان، «الصامت بعد الأذان»، استعادة الجدولة بعد إعادة التشغيل، وتعديل سلس بالسهمين.
- **التاريخ الميلادي والهجري** (تقويم أم القرى على أندرويد 7+ مع خوارزمية احتياطية)، وعدّاد «متبقٍ…» للصلاة القادمة.
- **ثلاث لغات** (العربية، الفرنسية، الإنجليزية) ووضع فاتح/داكن/حسب النظام.
- **خفيف ونظيف**: Java/XML فقط دون Gradle أو مكتبات إعلانات أو تتبّع؛ لا يحتاج حسابًا.

## التحميل

أحدث نسخة جاهزة: **[الإصدار v2.10 — PrayerTimes-v2.10.apk](https://github.com/naouifaycal-crypto/prayer-times/releases/latest)**

- الحزمة: `com.flash.prayer` — الإصدار 2.10 (`versionCode 117`) — أندرويد 5.0+.
- التحديثات المستقبلية الرسمية موقّعة دائمًا بنفس المفتاح؛ بصمة شهادة التوقيع (SHA-256):
  `acc423ca94f5f64c0dc49174b2c40f2c5052012f925d4de7807789b33527a87b`.
- للتحقق من توقيع النسخة التي حمّلتها (يجب أن تظهر نفس البصمة أعلاه):

  ```bash
  apksigner verify --print-certs PrayerTimes-v2.10.apk | grep SHA-256
  # أو بأداة APKForge:
  apkforge inspect PrayerTimes-v2.10.apk
  ```

- لتفعيل تنبيهات دقيقة على أندرويد 12+ فعّل إذن الإشعارات و«المنبهات والتذكيرات»، وعلى بعض الشركات (Xiaomi/Huawei/Oppo…) اسمح بالتشغيل في الخلفية.

## طرق الحساب

| # | الطريقة | الفجر | العشاء | ملاحظات |
|---|---|---|---|---|
| 0 | **الجزائر — وزارة الشؤون الدينية** | 18° | 17° | ظل المثل (مالكي)، احتياط المغرب، ومطابقة الرزنامة مع فروق البلديات |
| 1 | أم القرى — السعودية | 18.5° | 90 دقيقة بعد المغرب | |
| 2 | الهيئة المصرية العامة للمساحة | 19.5° | 17.5° | |
| 3 | جامعة العلوم الإسلامية — كراتشي | 18° | 18° | |
| 4 | رابطة العالم الإسلامي | 18° | 17° | |
| 5 | ISNA — أمريكا الشمالية | 15° | 15° | |
| 6 | تركيا — ديانت | 18° | 17° | |
| 7 | فرنسا — UOIF | 12° | 12° | |

تفاصيل المعادلات والاحتياط وفروق الولايات في [`docs/CALCULATION.md`](docs/CALCULATION.md).

## البناء من المصدر

المشروع **بدون Gradle**: `build.sh` يشغّل أدوات أندرويد القياسية مباشرة (`aapt2` ← `javac` ← `d8` ← `zipalign` ← `apksigner`).

**المتطلبات:** JDK 17+ (`javac`)، وأدوات Android SDK (`aapt2`، `d8`، `apksigner`، و`zipalign` مستحسن)، و`zip`، وملف `android.jar`، ومفتاح توقيع.

```bash
# 1) أخبر build.sh بمكان android.jar إن لم يجده تلقائيًا
export ANDROID_JAR=/path/to/android.jar

# 2) ضع مفتاح التوقيع الخاص بك وحدّد كلمات المرور عبر متغيرات البيئة
export PRAYER_KEYSTORE=/path/to/prayer.jks
export KEY_ALIAS=prayer
read -rs PRAYER_KS_PASS && export PRAYER_KS_PASS

# 3) ابنِ وتحقّق
./build.sh
# الناتج: build/PrayerTimes-v<versionName>.apk
```

> **ملاحظة مهمة:** `Guard.java` يتحقق من أن التطبيق موقّع بمفتاح المالك الأصلي (`acc423ca…`)، لذلك النسخ المبنية من المصدر بمفتاح آخر سترفض العمل عند التشغيل. هذا مقصود لحماية النسخ الرسمية؛ للمساهمة أو التجربة المحلية عدّل `Guard.java` أو استخدم مفتاحك الخاص.

### بديل: أداة APKForge

يمكن أيضًا بناء المشروع بأداة [APKForge](https://github.com/naouifaycal-crypto/apkforge) (مشروع شقيق من نفس المطوّر):

```bash
export APKFORGE_KS_PASS='…'
apkforge build . --ks /path/to/prayer.jks --alias prayer --out dist/PrayerTimes-v2.10.apk
```

## بنية المشروع

```
├── AndroidManifest.xml          تعريف التطبيق (com.flash.prayer) والأذونات والمكوّنات
├── build.sh                     بناء وتوقيع APK بدون Gradle
├── src/com/flash/prayer/
│   ├── MainActivity.java        الواجهة الرئيسية والتنقّل
│   ├── PrayerCalc.java          الحساب الفلكي وطريقة الرزنامة الجزائرية
│   ├── CalcMethods.java         الطرق الثمانية وإعداداتها
│   ├── OfficialDelta.java       تصحيحات الجزائر العاصمة من الرزنامة الرسمية
│   ├── HijriDate.java           التاريخ الهجري
│   ├── QiblaCompassView.java    بوصلة القبلة
│   ├── Notifications*.java      الجدولة والأذان والتنبيهات
│   ├── PrayerReceiver.java      استقبال المنبهات والتنبيهات
│   ├── BootReceiver.java        إعادة الجدولة بعد الإقلاع
│   ├── ToneService.java         تشغيل صوت الأذان + إدارة التركيز
│   ├── SilentMode.java          «الصامت بعد الأذان»
│   ├── Communes.java / Wilayas.java / data/communes.json
│   ├── AppLanguage.java         الترجمة (ar/fr/en)
│   ├── Ornament.java            الزخارف والواجهة
│   ├── DonateQrView.java        زر الدعم الاختياري
│   └── Guard.java               التحقق من شهادة التوقيع الرسمية
├── res/                         التخطيطات والألوان والصور والأصوات
├── assets/fonts/                الخطوط
├── official/                    ملفات توليد فروق الرزنامة
├── docs/                        لقطات الشاشة وشرح الحساب
├── store/                       نصوص وأصول النشر على المتاجر
└── scripts/check_repo.py        فحوص سلامة المستودع (تُشغّل في CI)
```

## الخصوصية

- **لا إعلانات، لا تحليلات، لا حسابات، ولا مكتبات تتبّع.**
- الإعدادات والموقع والتنبيهات تُخزَّن محليًا على الجهاز فقط.
- الإنترنت يُستخدم فقط:
  1. لتحديد **الولاية** عبر عنوان الشبكة عند تعذّر GPS/الشبكة (`ipwho.is` ثم `ipinfo.io` كبديل).
  2. لفتح صفحة الدعم الاختيارية في المتصفح إذا ضغطت زر الدعم.
- الأذونات المطلوبة كلها وظيفية: الموقع، الإشعارات، المنبهات الدقيقة، التشغيل بعد الإقلاع، الاهتزاز، التركيز/الصوت، والوسائط لتشغيل الأذان.

## الدعم

التطبيق مجاني بالكامل ولا يحتوي إعلانات أو اشتراكات، ودعمه اختياري تمامًا ولا يفعّل أي ميزة إضافية. إن رغبت في المساهمة في استمرار التطوير، يمكنك الدعم عبر **RedotPay** (نفس الرابط المتوفر داخل التطبيق في شاشة «حول التطبيق»):

**[https://p.redotpay.com/m/hq3YzH5Uao](https://p.redotpay.com/m/hq3YzH5Uao)**

## المساهمة

المساهمات مرحّب بها! اقرأ [`CONTRIBUTING.md`](CONTRIBUTING.md)، وشغّل الفحوص محليًا:

```bash
python3 scripts/check_repo.py
```

## الترخيص

- **الشيفرة المصدرية** (`src/`، `scripts/`، `official/`): رخصة [MIT](LICENSE) © 2026 ناوي فيصل (Faycal Naoui).
- **الأصول المضمّنة** (الصور والأصوات والخطوط في `res/` و`assets/`): تبقى ملكًا لأصحابها وغير مشمولة برخصة MIT؛ راجع [`NOTICE`](NOTICE) قبل إعادة الاستخدام.
- التطبيق الرسمي واسمه وشعاره علامات تعود لصاحب المشروع.

## English overview

**Prayer Times** is a lightweight, ad-free Android prayer-times app for Algeria: 58 wilayas and 1,541 communes, 8 calculation methods (default: Algerian Ministry of Religious Affairs calendar), trilingual UI (Arabic/French/English), qibla compass, adhan notifications, Hijri date and an offline-first local calculator. Built with plain Java/XML — no Gradle. Download the latest APK from [Releases](https://github.com/naouifaycal-crypto/prayer-times/releases/latest). Optional support via [RedotPay](https://p.redotpay.com/m/hq3YzH5Uao). Source code is MIT-licensed; bundled assets are excluded (see [`NOTICE`](NOTICE)).
