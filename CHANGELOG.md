# Changelog

جميع التغييرات المهمة في «مواقيت الصلاة» تُسجّل هنا. التنسيق مستوحى من [Keep a Changelog](https://keepachangelog.com/ar/1.1.0/).

## [2.10] — 2026-12-23

### Changed
- رفع الإصدار إلى 2.10 (`versionCode 117`) مع الحفاظ على نفس مفتاح التوقيع الرسمي.
- إصلاح `build.sh` لبيئة الهاتف: اختيار `android.jar` الأحدث المتاح، رفض البناء دون keystore، وعدم توليد مفتاح جديد تلقائيًا.

### Added
- توثيق مفتوح المصدر: README شامل مع لقطات شاشة، `docs/CALCULATION.md`، `CHANGELOG.md`، `CONTRIBUTING.md`، `LICENSE` (MIT للشيفرة) و`NOTICE` للأصول.
- قسم «الدعم» ورابط RedotPay الاختياري في README، وخطوات التحقق من بصمة توقيع APK.
- سكربت `scripts/check_repo.py` وGitHub Actions CI لفحص XML والبيانات والرزنامة والتوثيق.

### Fixed
- جعل `official/gen_delta.py` يعمل بمسارات نسبية دون مسارات محلية ثابتة.

## [2.09] — 2026-12-22

### Changed
- تحديث نصوص الدعم عبر RedotPay بالعملة الأوروبية (EUR).

## [2.08] — 2026-12-21

### Added
- تحديد الموقع التلقائي: GPS/شبكة الهاتف أولًا لتحديد البلدية، ثم الرجوع إلى عنوان الشبكة (IP) لتحديد الولاية عند تعذّره.
- ترويسة جديدة بإطار أخضر ذهبي.
- سهمان للزيادة والإنقاص في «الصامت بعد الأذان» و«تنبيه قبل الأذان».

### Changed
- تحسين موضع بطاقة «الصلاة القادمة»، ونص «متبقٍ…» أبيض، والتاريخ الميلادي ذهبي.

## [2.07] — 2026-12-20

### Added
- رمز QR محلي داخل نافذة الدعم عبر RedotPay.

## [2.06] — 2026-12-20

### Added
- زر دعم اختياري عبر RedotPay في الإعدادات.

## [2.05] — 2026-12-19

### Added
- الإصدار الأول المنشور: تطبيق مواقيت الصلاة للجزائر (58 ولاية و1541 بلدية)، 8 طرق حساب، بوصلة قبلة، تنبيهات أذان، تاريخ هجري، وثلاث لغات (العربية/الفرنسية/الإنجليزية) دون Gradle.

[2.10]: https://github.com/naouifaycal-crypto/prayer-times/releases/tag/v2.10
[2.09]: https://github.com/naouifaycal-crypto/prayer-times/releases/tag/v2.09
[2.08]: https://github.com/naouifaycal-crypto/prayer-times/releases/tag/v2.08
[2.07]: https://github.com/naouifaycal-crypto/prayer-times/releases/tag/v2.07
[2.06]: https://github.com/naouifaycal-crypto/prayer-times/releases/tag/v2.06
[2.05]: https://github.com/naouifaycal-crypto/prayer-times/releases/tag/v2.05
