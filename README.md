# مواقيت الصلاة — Prayer Times

تطبيق أندرويد خفيف لمواقيت الصلاة في الجزائر (الولايات والبلديات)، بواجهة عربية/فرنسية/إنجليزية، وحساب محلي للمواقيت مع فروق رسمية لبعض البلديات، وقبلة، وتنبيهات أذان. تحديد الموقع التلقائي يستخدم أولًا GPS/شبكة الهاتف لتحديد البلدية بدقة، وإن تعذّر ذلك يرجع تلقائيًا إلى الموقع عبر الإنترنت (IP) الذي يحدد الولاية فقط.

## المكوّنات

- `AndroidManifest.xml` — تعريف التطبيق (`com.flash.prayer`).
- `src/com/flash/prayer/` — كود Java:
  - `MainActivity.java` — الواجهة الرئيسية.
  - `PrayerCalc.java`, `CalcMethods.java`, `OfficialDelta.java`, `HijriDate.java` — حسابات المواقيت والتاريخ الهجري.
  - `Notifications.java`, `PrayerReceiver.java`, `OngoingReceiver.java`, `BootReceiver.java`, `ToneService.java`, `SilentMode.java` — الإشعارات والأذان والتنبيهات.
  - `QiblaCompassView.java` — بوصلة القبلة.
  - `Communes.java`, `Wilayas.java`, `AppLanguage.java`, `Ornament.java`, `Guard.java` — بيانات البلديات، اللغات، والزخارف.
- `res/` — الموارد (التخطيطات، الصور، الأصوات، النصوص).
- `assets/fonts/` — الخطوط.
- `data/communes.json` — بيانات البلديات.
- `official/` — ملفات الفروق الرسمية وسكربتات توليدها.
- `build.sh` — بناء APK موقّع بدون Gradle (يتطلب aapt2/javac/d8/apksigner).

## البناء

يعتمد `build.sh` على مسارات بيئة البناء المحلية (Android SDK، Java 17، وأدوات aapt2 عبر qemu عند البناء على الهاتف). عدّل `APP_DIR` و`OUT_DIR` حسب بيئتك.

ملاحظة: مفتاح التوقيع (`prayer.jks`) غير مرفوع مع المستودع ويجب إنشاؤه/الاحتفاظ به محليًا، لأن التطبيق يتحقق من بصمة شهادة التوقيع.

## الترخيص

جميع الحقوق محفوظة لصاحب المشروع.
