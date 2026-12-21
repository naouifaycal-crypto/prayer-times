package com.flash.prayer;

import java.util.HashMap;
import java.util.Map;

/** واجهة التطبيق بثلاث لغات؛ أسماء الأماكن تبقى بأسمائها المحلية. */
public final class AppLanguage {
    private static final Map<String, String[]> TEXT = new HashMap<>();

    static {
        add("ادعم التطبيق", "Support the app", "Soutenir l’application");
        add("إن أحببت دعم استمرار تطوير التطبيق وصيانته، يمكنك التبرع عبر RedotPay (USDT/USDC أو أي محفظة مدعومة). التبرع اختياري ولا يغيّر أي ميزة في التطبيق.",
                "If you would like to support the ongoing development and maintenance of the app, you can donate via RedotPay (USDT/USDC or any supported wallet). Donation is optional and does not change any feature in the app.",
                "Si vous souhaitez soutenir le développement et la maintenance de l’application, vous pouvez faire un don via RedotPay (USDT/USDC ou tout portefeuille pris en charge). Le don est facultatif et ne modifie aucune fonctionnalité de l’application.");
        add("تبرع عبر RedotPay", "Donate via RedotPay", "Faire un don via RedotPay");
        add("الدعم عبر RedotPay", "Support via RedotPay", "Soutien via RedotPay");
        add("افتح الرابط في المتصفح للتبرع بأمان عبر RedotPay أو أي محفظة مدعومة.",
                "Open the link in your browser to donate securely via RedotPay or any supported wallet.",
                "Ouvrez le lien dans votre navigateur pour faire un don en toute sécurité via RedotPay ou tout portefeuille pris en charge.");
        add("رمز QR للتبرع", "Donation QR code", "Code QR de don");
        add("أو امسح رمز QR من هاتف آخر للتبرع عبر RedotPay.",
                "Or scan the QR code from another phone to donate via RedotPay.",
                "Ou scannez le code QR depuis un autre téléphone pour faire un don via RedotPay.");
        add("فتح صفحة الدفع", "Open payment page", "Ouvrir la page de paiement");
        add("نسخ الرابط", "Copy link", "Copier le lien");
        add("إغلاق", "Close", "Fermer");
        add("تم نسخ رابط الدعم", "Support link copied", "Lien de soutien copié");
        add("لا يوجد متصفح مثبت", "No browser installed", "Aucun navigateur installé");
        add("اتجاه القبلة", "Qibla direction", "Direction de la qibla");
        add("غيث", "Ghaïth", "Ghaïth");
        add("اتجاه القبلة من الشمال", "Qibla direction from north", "Direction de la qibla depuis le nord");
        add("حرّك الهاتف لمتابعة مؤشر القبلة", "Move your phone to follow the Qibla pointer", "Déplacez le téléphone pour suivre l’indicateur de la qibla");
        add("حسنًا", "OK", "OK");
        add("مواقيت الصلاة", "Prayer Times", "Horaires de prière");
        add("مواقيت اليوم", "Today's prayer times", "Horaires du jour");
        add("إعدادات المواقيت", "Prayer time settings", "Paramètres des horaires");
        add("الثلث الأخير من الليل", "Last third of the night", "Dernier tiers de la nuit");
        add("منتصف الليل الشرعي", "Islamic midnight", "Minuit islamique");
        add("الشهر", "Month", "Mois");
        add("الصلاة القادمة", "Next prayer", "Prochaine prière");
        add("الرزنامة", "Calendar", "Calendrier");
        add("الإعدادات", "Settings", "Paramètres");
        add("موقعك", "Your location", "Votre emplacement");
        add("الموقع", "Location", "Emplacement");
        add("اختيار البلدية", "Choose municipality", "Choisir la commune");
        add("تحديد موقعي تلقائيًا", "Detect my location", "Détecter ma position");
        add("دقة البلدية", "Municipality-level times", "Horaires de la commune");
        add("مطفأ: توقيت مقر الولاية كما في رزنامة الوزارة. مفعّل: إحداثيات البلدية بالضبط",
                "Off: wilaya-center times, as in the ministry calendar. On: exact municipality coordinates.",
                "Désactivé : horaires du chef-lieu, selon le calendrier ministériel. Activé : coordonnées exactes de la commune.");
        add("التنبيهات", "Alerts", "Alertes");
        add("تنبيهات الصلاة", "Prayer alerts", "Alertes de prière");
        add("إشعار عند دخول وقت كل صلاة", "Notify at each prayer time", "Notifier à chaque heure de prière");
        add("طريقة التنبيه", "Alert method", "Mode d’alerte");
        add("التبديل بين الرنة والاهتزاز", "Switch between ringtone and vibration", "Choisir sonnerie ou vibration");
        add("اهتزاز عند كل صلاة", "Vibrate at each prayer", "Vibrer à chaque prière");
        add("رنة قصيرة", "Short ringtone", "Sonnerie courte");
        add("التكبيرتان", "Two takbirs", "Deux takbirs");
        add("الأذان الكامل", "Full adhan", "Adhan complet");
        add("رنة قصيرة (ثانيتان)", "Short ringtone (2 seconds)", "Sonnerie courte (2 secondes)");
        add("التكبيرتان (13 ثانية)", "Two takbirs (13 seconds)", "Deux takbirs (13 secondes)");
        add("الأذان الكامل (2:16)", "Full adhan (2:16)", "Adhan complet (2:16)");
        add("تنبيه قبل الأذان", "Alert before the adhan", "Alerte avant l’adhan");
        add("إنقاص دقائق التنبيه", "Decrease alert minutes", "Diminuer les minutes d’alerte");
        add("زيادة دقائق التنبيه", "Increase alert minutes", "Augmenter les minutes d’alerte");
        add("تعديل دقائق التنبيه قبل الأذان", "Edit pre-adhan alert minutes", "Modifier les minutes avant l’adhan");
        add("كم دقيقة قبل الأذان؟ (0 – 60)", "How many minutes before the adhan? (0–60)", "Combien de minutes avant l’adhan ? (0–60)");
        add("مغلق", "Off", "Désactivé");
        add("5 د", "5 m", "5 min");
        add("10 د", "10 m", "10 min");
        add("15 د", "15 m", "15 min");
        add("20 د", "20 m", "20 min");
        add("30 د", "30 m", "30 min");
        add("مغلق — لا تنبيه قبل الأذان", "Off — no alert before the adhan", "Désactivé — aucune alerte avant l’adhan");
        add("قبل الأذان بـ 5 دقائق", "5 minutes before the adhan", "5 minutes avant l’adhan");
        add("قبل الأذان بـ 10 دقائق", "10 minutes before the adhan", "10 minutes avant l’adhan");
        add("قبل الأذان بـ 15 دقيقة", "15 minutes before the adhan", "15 minutes avant l’adhan");
        add("قبل الأذان بـ 20 دقيقة", "20 minutes before the adhan", "20 minutes avant l’adhan");
        add("قبل الأذان بـ 30 دقيقة", "30 minutes before the adhan", "30 minutes avant l’adhan");
        add("أُوقف التنبيه قبل الأذان", "Pre-adhan alert is off", "Alerte avant l’adhan désactivée");
        add("استعد للصلاة", "Prepare for prayer", "Préparez-vous à la prière");
        add("مواقيت الصلاة · قبل الأذان", "Prayer Times · Before the adhan", "Horaires de prière · Avant l’adhan");
        add("مواقيت الصلاة · قبل الأذان (اهتزاز)", "Prayer Times · Before the adhan (vibrate)", "Horaires de prière · Avant l’adhan (vibration)");
        add("تنبيه برنة قصيرة قبل دخول وقت الصلاة", "Short ringtone shortly before the prayer time", "Sonnerie courte juste avant l’heure de la prière");
        add("تنبيه بالاهتزاز قبل دخول وقت الصلاة", "Vibration shortly before the prayer time", "Vibration juste avant l’heure de la prière");
        add("الرنة في الوضع الصامت", "Ringtone in silent mode", "Sonnerie en mode silencieux");
        add("تُسمع حتى لو كان الهاتف صامتًا أو في عدم الإزعاج", "Play even in silent or Do Not Disturb mode", "Jouer même en mode silencieux ou Ne pas déranger");
        add("السماح بتجاوز عدم الإزعاج", "Allow bypassing Do Not Disturb", "Autoriser le contournement de Ne pas déranger");
        add("تجاوز عدم الإزعاج ✓", "Do Not Disturb bypass enabled ✓", "Contournement de Ne pas déranger activé ✓");
        add("السماح بملء الشاشة", "Allow full-screen alerts", "Autoriser les alertes plein écran");
        add("إعدادات شاشة القفل", "Lock screen settings", "Paramètres de l’écran de verrouillage");
        add("إعدادات التطبيق", "App settings", "Paramètres de l’application");
        add("إصلاح شاشة القفل", "Fix lock screen alerts", "Corriger les alertes de l’écran verrouillé");
        add("الأذان لكل صلاة", "Adhan for each prayer", "Adhan pour chaque prière");
        add("الصلوات الخمس فقط — الشروق بلا أذان", "Five prayers only — no adhan at sunrise", "Cinq prières uniquement — pas d’adhan au lever du soleil");
        add("الإمساك والتصحيح", "Imsak and adjustments", "Imsak et corrections");
        add("دقائق الإمساك", "Imsak minutes", "Minutes d’imsak");
        add("تصحيح المواقيت (دقائق)", "Prayer time adjustment (minutes)", "Correction des horaires (minutes)");
        add("مشاركة مواقيت اليوم", "Share today's prayer times", "Partager les horaires du jour");
        add("مشاركة المواقيت", "Share prayer times", "Partager les horaires");
        add("مظهر التطبيق", "App appearance", "Apparence de l’application");
        add("الوضع", "Mode", "Mode");
        add("فاتح", "Light", "Clair");
        add("داكن", "Dark", "Sombre");
        add("حسب إعدادات الهاتف", "Use phone settings", "Selon le téléphone");
        add("لغة التطبيق", "App language", "Langue de l’application");
        add("اللغة", "Language", "Langue");
        add("الرنة", "Ringtone", "Sonnerie");
        add("العربية", "Arabic", "Arabe");
        add("English", "English", "Anglais");
        add("Français", "French", "Français");
        add("حول المواقيت", "About prayer times", "À propos des horaires");
        add("طريقة حساب الوقت الجزائرية:", "Algerian calculation method:", "Méthode de calcul algérienne :");
        add("طريقة حساب الوقت الجزائرية:\n• المذهب المالكي (العصر عند ظل المثل، لا المثلين).\n• زاوية الفجر: 18°\n• زاوية العشاء: 17°\n• المنطقة الزمنية: Africa/Algiers\n• الشروق والمغرب عند 0.833° تحت الأفق، مع احتياط: العصر +1، المغرب +4، العشاء +1 دقيقة، وفق رزنامة وزارة الشؤون الدينية والأوقاف.",
                "Algerian calculation method:\n• Maliki method (Asr when the shadow equals the object's height).\n• Fajr angle: 18°\n• Isha angle: 17°\n• Time zone: Africa/Algiers\n• Sunrise and sunset use 0.833° below the horizon. Adjustments: Asr +1, Maghrib +4, Isha +1 minute, following the Ministry calendar.",
                "Méthode de calcul algérienne :\n• Méthode malékite (Asr lorsque l’ombre égale la hauteur de l’objet).\n• Angle du Fajr : 18°\n• Angle de l’Isha : 17°\n• Fuseau horaire : Africa/Algiers\n• Lever et coucher du soleil à 0,833° sous l’horizon. Ajustements : Asr +1, Maghrib +4, Isha +1 minute, selon le calendrier du ministère.");
        add("• المذهب المالكي (العصر عند ظل المثل، لا المثلين).", "• Maliki method (Asr when the shadow equals the object's height).", "• Méthode malékite (Asr lorsque l’ombre égale la hauteur de l’objet).");
        add("• زاوية الفجر: 18°", "• Fajr angle: 18°", "• Angle du Fajr : 18°");
        add("• زاوية العشاء: 17°", "• Isha angle: 17°", "• Angle de l’Isha : 17°");
        add("• المنطقة الزمنية: Africa/Algiers", "• Time zone: Africa/Algiers", "• Fuseau horaire : Africa/Algiers");
        add("• الشروق والمغرب عند 0.833° تحت الأفق، مع احتياط: العصر +1، المغرب +4، العشاء +1 دقيقة، وفق رزنامة وزارة الشؤون الدينية والأوقاف.",
                "• Sunrise and sunset use 0.833° below the horizon. Adjustments: Asr +1, Maghrib +4, Isha +1 minute, following the Ministry calendar.",
                "• Lever et coucher du soleil à 0,833° sous l’horizon. Ajustements : Asr +1, Maghrib +4, Isha +1 minute, selon le calendrier du ministère.");
        add("المواقيت تُحسب لمقر الولاية المختارة، كما في رزنامة الوزارة ومواقيت المساجد؛ و«دقة البلدية» تحسبها لإحداثيات البلدية نفسها. قد تختلف دقيقة عن تقويم مسجدك؛ استخدم «تصحيح المواقيت» للمطابقة. منتصف الليل والثلث الأخير محسوبان من المغرب إلى فجر اليوم التالي. الإشعارات تحتاج السماح بها، وقد يؤخرها توفير الطاقة إن كان مفعّلًا.",
                "Times are calculated for the selected wilaya center, as in the ministry and mosque calendars. Municipality-level times use the municipality's coordinates. Times may differ by a minute from your mosque; use Prayer time adjustment to match it. Midnight and the last third are calculated from Maghrib to the next Fajr. Allow notifications; battery optimization may delay them.",
                "Les horaires sont calculés pour le chef-lieu de la wilaya, comme dans les calendriers du ministère et des mosquées. L’option Commune utilise ses coordonnées exactes. Un écart d’une minute est possible ; utilisez Correction des horaires pour l’ajuster. Minuit et le dernier tiers sont calculés de Maghrib au Fajr suivant. Autorisez les notifications ; l’optimisation de la batterie peut les retarder.");
        add("لا يجوز تعديل التطبيق أو إعادة توزيعه باسم آخر.", "Do not modify or redistribute this app under another name.", "Ne modifiez pas et ne redistribuez pas cette application sous un autre nom.");
        add("نسخة غير مرخّصة", "Unlicensed copy", "Copie non autorisée");
        add("هذا التطبيق محمي بحقوق ناوي فيصل.\nيعمل فقط إذا كان موقّعًا بمفتاح المالك؛ أي تعديل على التطبيق أو إعادة توقيعه بمفتاح آخر يُعطّله.",
                "This app is protected by Faycal Naoui's rights.\nIt only works when signed with the owner's key. Modifying or re-signing it with another key disables it.",
                "Cette application est protégée par les droits de Faycal Naoui.\nElle fonctionne uniquement si elle est signée avec la clé du propriétaire. Toute modification ou nouvelle signature avec une autre clé la désactive.");
        add("رزنامة المواقيت", "Prayer calendar", "Calendrier des prières");
        add("الشهر السابق", "Previous month", "Mois précédent");
        add("الشهر التالي", "Next month", "Mois suivant");
        add("اليوم", "Today", "Aujourd’hui");
        add("اليوم السابق", "Previous day", "Jour précédent");
        add("اليوم التالي", "Next day", "Jour suivant");
        add("اليوم — ", "Today — ", "Aujourd’hui — ");
        add("السابق ›", "Previous ›", "Précédent ›");
        add("‹ التالي", "‹ Next", "‹ Suivant");
        add("اضغط على يوم في الشبكة أو في الجدول لمعاينة مواقيته هنا، ثم «تم» للخروج", "Tap a day in the calendar or table to preview its times here, then Done to close.", "Touchez un jour dans le calendrier ou le tableau pour afficher ses horaires ici, puis Terminé pour fermer.");
        add("اختر الولاية", "Choose wilaya", "Choisir la wilaya");
        add("ابحث باسم البلدية", "Search municipalities", "Rechercher une commune");
        add("بلديات ", "Municipalities of ", "Communes de ");
        add("دقائق الإمساك قبل الفجر", "Imsak minutes before Fajr", "Minutes d’imsak avant Fajr");
        add("كم دقيقة قبل الفجر يبدأ الإمساك؟ (0 – 60)", "How many minutes before Fajr should imsak begin? (0–60)", "Combien de minutes avant Fajr commencer l’imsak ? (0–60)");
        add("أضف أو اطرح دقائق لكل وقت حتى يطابق تقويم مسجدك (من -30 إلى +30).", "Add or subtract minutes from each time to match your mosque calendar (-30 to +30).", "Ajoutez ou retirez des minutes à chaque horaire pour correspondre au calendrier de votre mosquée (-30 à +30).");
        add("تصحيح المواقيت", "Adjust prayer times", "Corriger les horaires");
        add("حفظ", "Save", "Enregistrer");
        add("إلغاء", "Cancel", "Annuler");
        add("رجوع", "Back", "Retour");
        add("تم", "Done", "Terminé");
        add("العودة إلى مواقيت اليوم", "Return to today's times", "Revenir aux horaires du jour");
        add("البلدية", "Municipality", "Commune");
        add("تتبع درجة صوت الهاتف", "Follow phone volume", "Suivre le volume du téléphone");
        add("ستتبع الرنة درجة صوت الهاتف", "The ringtone will follow phone volume", "La sonnerie suivra le volume du téléphone");
        add("ستُسمع الرنة في الوضع الصامت", "The ringtone will play in silent mode", "La sonnerie sera jouée en mode silencieux");
        add("ستتبع الرنة درجة صوت الهاتف", "The ringtone will follow phone volume", "La sonnerie suivra le volume du téléphone");
        add("سيُستخدم صوت الرنة عند كل صلاة", "Use the ringtone at each prayer", "Utiliser la sonnerie à chaque prière");
        add("سيكون التنبيه بالاهتزاز", "Alerts will vibrate", "Les alertes vibreront");
        add("سيتم التنبيه عند دخول وقت كل صلاة", "Alert at each prayer time", "Alerter à chaque heure de prière");
        add("أُوقفت التنبيهات", "Alerts are off", "Alertes désactivées");
        add("الرنة المرفقة", "Included ringtone", "Sonnerie intégrée");
        add("الرنة: ", "Ringtone: ", "Sonnerie : ");
        add("متبقٍ ", "Remaining ", "Restant ");
        add("متبقٍ", "Remaining", "Restant");
        add("تنبيه بالاهتزاز عند دخول وقت الصلاة", "Vibrate when a prayer time begins", "Vibrer au début de l’heure de prière");
        add("تنبيه برنة قصيرة عند دخول وقت الصلاة", "Play a short ringtone when a prayer time begins", "Jouer une sonnerie courte au début de l’heure de prière");
        add("تنبيه بالتكبيرتين عند دخول وقت الصلاة", "Play two takbirs when a prayer time begins", "Jouer deux takbirs au début de l’heure de prière");
        add("تنبيه بالأذان الكامل عند دخول وقت الصلاة", "Play the full adhan when a prayer time begins", "Jouer l’adhan complet au début de l’heure de prière");
        add("إشعار بلا صوت من النظام؛ الرنة يشغّلها التطبيق على مسار المنبّه", "Silent system notification; the app plays the ringtone through the alarm stream", "Notification système silencieuse ; l’application joue la sonnerie via le canal alarme");
        add("الصلاة القادمة (إشعار دائم)", "Next prayer (ongoing notification)", "Prochaine prière (notification persistante)");
        add("إشعار ثابت يبيّن الصلاة القادمة والوقت المتبقي لها، ويظهر على شاشة القفل", "Persistent lock-screen notification showing the next prayer and time remaining", "Notification persistante sur l’écran verrouillé indiquant la prochaine prière et le temps restant");
        add("مواقيت الصلاة · اهتزاز", "Prayer Times · Vibration", "Horaires de prière · Vibration");
        add("مواقيت الصلاة · رنة قصيرة", "Prayer Times · Short ringtone", "Horaires de prière · Sonnerie courte");
        add("مواقيت الصلاة · التكبيرتان", "Prayer Times · Two takbirs", "Horaires de prière · Deux takbirs");
        add("مواقيت الصلاة · الأذان الكامل", "Prayer Times · Full adhan", "Horaires de prière · Adhan complet");
        add("مواقيت الصلاة · رنة في الوضع الصامت", "Prayer Times · Ringtone in silent mode", "Horaires de prière · Sonnerie en mode silencieux");
        add("الوقت", "Time", "Heure");
        add("الجزائر", "Algeria", "Algérie");
        add("الوقت: ", "Time: ", "Heure : ");
        add("حان وقت صلاة ", "Time for ", "Heure de la prière : ");
        add("الموافق ", "Hijri date: ", "Date hégirienne : ");
        add("غير معدّل", "Unadjusted", "Non corrigé");
        add("مخصّص", "Customized", "Personnalisé");
        add("مقر الولاية", "wilaya center", "chef-lieu de la wilaya");
        add("جارٍ تحديد الموقع…", "Finding your location…", "Localisation en cours…");
        add("خدمة الموقع غير متاحة على هذا الجهاز", "Location service is unavailable on this device", "Le service de localisation n’est pas disponible sur cet appareil");
        add("لا يوجد إذن لاستخدام الموقع", "Location permission is not granted", "L’autorisation de localisation n’est pas accordée");
        add("تعذر تحديد الموقع — اختر ولايتك يدويًا", "Could not detect your location — choose your wilaya manually", "Position introuvable — choisissez votre wilaya manuellement");
        add("بدون إذن الموقع اختر ولايتك يدويًا", "Without location permission, choose your wilaya manually", "Sans autorisation de localisation, choisissez votre wilaya manuellement");
        add("اسمح بـ «المنبهات والتذكيرات» لتعمل المواقيت في وقتها", "Allow Alarms & reminders so prayer times work on schedule", "Autorisez Alarmes et rappels pour respecter les horaires");
        add("مسموح: التنبيه يظهر ويتجاوز عدم الإزعاج", "Allowed: alerts appear and bypass Do Not Disturb", "Autorisé : les alertes s’affichent et contournent Ne pas déranger");
        add("اسمح للتطبيق ثم ارجع — يُضبط تلقائيًا", "Allow access, then return — it will be set automatically", "Autorisez l’accès puis revenez — le réglage sera automatique");
        add("تُشغّل الآن", "Playing now", "Lecture en cours");
        add("الاتصال بالمطور: naoui.faycal@gmail.com", "Contact the developer: naoui.faycal@gmail.com", "Contacter le développeur : naoui.faycal@gmail.com");
        add("لا يوجد تطبيق بريد مثبت", "No email app is installed", "Aucune application de messagerie n’est installée");
        add("مواقيت الصلاة — ", "Prayer times — ", "Horaires de prière — ");
        add(" (مقر الولاية)", " (wilaya center)", " (chef-lieu de la wilaya)");
        add("الإصدار ", "Version ", "Version ");
        add("• الشروق والمغرب عند 0.833° تحت الأفق، مع احتياط: العصر +1، المغرب +4، العشاء +1 دقيقة، وفق رزنامة وزارة الشؤون الدينية والأوقاف.",
                "• Sunrise and sunset use 0.833° below the horizon. Adjustments: Asr +1, Maghrib +4, Isha +1 minute, following the Ministry calendar.",
                "• Lever et coucher du soleil à 0,833° sous l’horizon. Ajustements : Asr +1, Maghrib +4, Isha +1 minute, selon le calendrier du ministère.");
        add("© 2026 ناوي فيصل — جميع الحقوق محفوظة.\nلا يجوز تعديل التطبيق أو إعادة توزيعه باسم آخر.",
                "© 2026 Faycal Naoui — All rights reserved.\nDo not modify or redistribute this app under another name.",
                "© 2026 Faycal Naoui — Tous droits réservés.\nNe modifiez pas et ne redistribuez pas cette application sous un autre nom.");
        add("إصلاح شاشة القفل", "Fix lock screen alerts", "Corriger les alertes de l’écran verrouillé");
        add("الإعدادات ← الإشعارات ← عدم الإزعاج ← الصلاحيات", "Settings → Notifications → Do Not Disturb → Permissions", "Paramètres → Notifications → Ne pas déranger → Autorisations");
        add("الإعدادات ← التطبيقات ← مواقيت الصلاة", "Settings → Apps → Prayer Times", "Paramètres → Applications → Horaires de prière");
        add("الإعدادات ← التطبيقات ← مواقيت الصلاة ← الإشعارات", "Settings → Apps → Prayer Times → Notifications", "Paramètres → Applications → Horaires de prière → Notifications");
        add("ستُسمع الرنة في الوضع الصامت", "The ringtone will play in silent mode", "La sonnerie sera jouée en mode silencieux");
        add("سيُستخدم صوت الرنة عند كل صلاة", "Use the ringtone at each prayer", "Utiliser la sonnerie à chaque prière");
        add("سيكون التنبيه بالاهتزاز", "Alerts will vibrate", "Les alertes vibreront");
        add("سيتم التنبيه عند دخول وقت كل صلاة", "Alert at each prayer time", "Alerter à chaque heure de prière");
        add("أُوقفت التنبيهات", "Alerts are off", "Alertes désactivées");
        add("الرنة المرفقة", "Included ringtone", "Sonnerie intégrée");
        add("تعذر تحديث الشاشة: ", "Could not refresh the screen: ", "Impossible d’actualiser l’écran : ");
        add("تعذر فتح اليوم: ", "Could not open the day: ", "Impossible d’ouvrir le jour : ");
        add("تم تحديد موقعك — ", "Location detected — ", "Position détectée — ");
        add("تم تحديد الولاية عبر الإنترنت — ", "Wilaya detected online — ", "Wilaya détectée en ligne — ");
        add("اختر بلديتك يدويًا لدقة أكبر", "Choose your municipality manually for more accuracy", "Choisissez votre commune manuellement pour plus de précision");
        add("جارٍ تحديد الموقع…", "Finding your location…", "Localisation en cours…");
        add("الصامت بعد الأذان", "Silent after the adhan", "Silencieux après l’adhan");
        add("إنقاص دقائق الصامت بعد الأذان", "Decrease silent minutes after the adhan", "Diminuer les minutes de silencieux après l’adhan");
        add("زيادة دقائق الصامت بعد الأذان", "Increase silent minutes after the adhan", "Augmenter les minutes de silencieux après l’adhan");
        add("تعديل دقائق الصامت بعد الأذان", "Edit silent minutes after the adhan", "Modifier les minutes de silencieux après l’adhan");
        add("كم دقيقة يبقى الهاتف صامتًا بعد الأذان؟ (1 – 120)", "How many minutes should the phone stay silent after the adhan? (1–120)", "Combien de minutes le téléphone reste-t-il en silencieux après l’adhan ? (1–120)");
        add("مدة الصامت بعد الأذان", "Silent duration after the adhan", "Durée du silencieux après l’adhan");
        add("أُلغي الصامت التلقائي بعد الأذان", "Automatic silent mode after the adhan is off", "Le mode silencieux automatique après l’adhan est désactivé");
        add("الرنة في الوضع الصامت", "Ringtone in silent mode", "Sonnerie en mode silencieux");
        add("تُسمع حتى لو كان الهاتف صامتًا أو في عدم الإزعاج", "Play even in silent or Do Not Disturb mode", "Jouer même en mode silencieux ou Ne pas déranger");
        add("أُعيد إنشاء قنوات التنبيه: شاشة القفل مفعّلة. أعد فتح التطبيق إن بقي الإشعار قديمًا.", "Alert channels recreated: lock screen is enabled. Reopen the app if the old notification remains.", "Canaux d’alerte recréés : l’écran verrouillé est activé. Rouvrez l’application si l’ancienne notification persiste.");
        add("العودة إلى مواقيت اليوم", "Return to today's times", "Revenir aux horaires du jour");
        add("أذان ", "Adhan: ", "Adhan : ");
        add("سيُؤذَّن لصلاة ", "Adhan will play for ", "L’adhan sera joué pour ");
        add("أُوقف أذان ", "Adhan stopped for ", "Adhan arrêté pour ");
        add("غير معدّل", "Unadjusted", "Non corrigé");
        add("مخصّص", "Customized", "Personnalisé");
        add("د · ", "min · ", "min · ");
        add(" (مقر الولاية)", " (wilaya center)", " (chef-lieu de la wilaya)");

        String[] prayersAr = {"الفجر", "الشروق", "الظهر", "العصر", "المغرب", "العشاء", "منتصف الليل", "الثلث الأخير"};
        String[] prayersEn = {"Fajr", "Sunrise", "Dhuhr", "Asr", "Maghrib", "Isha", "Midnight", "Last third"};
        String[] prayersFr = {"Fajr", "Lever du soleil", "Dhuhr", "Asr", "Maghrib", "Isha", "Minuit", "Dernier tiers"};
        for (int i = 0; i < prayersAr.length; i++) add(prayersAr[i], prayersEn[i], prayersFr[i]);

        String[] daysAr = {"الأحد", "الاثنين", "الثلاثاء", "الأربعاء", "الخميس", "الجمعة", "السبت"};
        String[] daysEn = {"Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday"};
        String[] daysFr = {"dimanche", "lundi", "mardi", "mercredi", "jeudi", "vendredi", "samedi"};
        for (int i = 0; i < daysAr.length; i++) add(daysAr[i], daysEn[i], daysFr[i]);

        String[] monthsAr = {"جانفي", "فيفري", "مارس", "أفريل", "ماي", "جوان", "جويلية", "أوت", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر"};
        String[] monthsEn = {"January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December"};
        String[] monthsFr = {"janvier", "février", "mars", "avril", "mai", "juin", "juillet", "août", "septembre", "octobre", "novembre", "décembre"};
        for (int i = 0; i < monthsAr.length; i++) add(monthsAr[i], monthsEn[i], monthsFr[i]);

        String[] hijriAr = {"محرم", "صفر", "ربيع الأول", "ربيع الثاني", "جمادى الأولى", "جمادى الثانية", "رجب", "شعبان", "رمضان", "شوال", "ذو القعدة", "ذو الحجة"};
        String[] hijriEn = {"Muharram", "Safar", "Rabi al-Awwal", "Rabi al-Thani", "Jumada al-Awwal", "Jumada al-Thani", "Rajab", "Sha'ban", "Ramadan", "Shawwal", "Dhu al-Qi'dah", "Dhu al-Hijjah"};
        String[] hijriFr = {"Mouharram", "Safar", "Rabi al-Awwal", "Rabi al-Thani", "Joumada al-Oula", "Joumada al-Thania", "Rajab", "Chaabane", "Ramadan", "Chawwal", "Dhou al-Qi'da", "Dhou al-Hijja"};
        for (int i = 0; i < hijriAr.length; i++) add(hijriAr[i], hijriEn[i], hijriFr[i]);
        add("هـ", "AH", "H");

        String[] wilayaAr = Wilayas.NAMES;
        String[] wilayaEn = {"Adrar", "Chlef", "Laghouat", "Oum El Bouaghi", "Batna", "Béjaïa", "Biskra", "Béchar", "Blida", "Bouira", "Tamanrasset", "Tébessa", "Tlemcen", "Tiaret", "Tizi Ouzou", "Algiers", "Djelfa", "Jijel", "Sétif", "Saïda", "Skikda", "Sidi Bel Abbès", "Annaba", "Guelma", "Constantine", "Médéa", "Mostaganem", "M'Sila", "Mascara", "Ouargla", "Oran", "El Bayadh", "Illizi", "Bordj Bou Arréridj", "Boumerdès", "El Tarf", "Tindouf", "Tissemsilt", "El Oued", "Khenchela", "Souk Ahras", "Tipaza", "Mila", "Aïn Defla", "Naâma", "Aïn Témouchent", "Ghardaïa", "Relizane", "Timimoun", "Bordj Badji Mokhtar", "Ouled Djellal", "Béni Abbès", "In Salah", "In Guezzam", "Touggourt", "Djanet", "El M'Ghair", "El Meniaa"};
        String[] wilayaFr = {"Adrar", "Chlef", "Laghouat", "Oum El Bouaghi", "Batna", "Béjaïa", "Biskra", "Béchar", "Blida", "Bouira", "Tamanrasset", "Tébessa", "Tlemcen", "Tiaret", "Tizi Ouzou", "Alger", "Djelfa", "Jijel", "Sétif", "Saïda", "Skikda", "Sidi Bel Abbès", "Annaba", "Guelma", "Constantine", "Médéa", "Mostaganem", "M'Sila", "Mascara", "Ouargla", "Oran", "El Bayadh", "Illizi", "Bordj Bou Arréridj", "Boumerdès", "El Tarf", "Tindouf", "Tissemsilt", "El Oued", "Khenchela", "Souk Ahras", "Tipaza", "Mila", "Aïn Defla", "Naâma", "Aïn Témouchent", "Ghardaïa", "Relizane", "Timimoun", "Bordj Badji Mokhtar", "Ouled Djellal", "Béni Abbès", "In Salah", "In Guezzam", "Touggourt", "Djanet", "El M'Ghair", "El Meniaa"};
        for (int i = 0; i < wilayaAr.length && i < wilayaEn.length; i++) add(wilayaAr[i], wilayaEn[i], wilayaFr[i]);
    }

    private AppLanguage() {}

    private static void add(String ar, String en, String fr) {
        TEXT.put(ar, new String[]{ar, en, fr});
    }

    public static String translate(String language, String value) {
        if (value == null || "ar".equals(language)) return value;
        String[] translated = TEXT.get(value);
        if (translated != null) return translated["fr".equals(language) ? 2 : 1];
        if (value.startsWith("بلديات ")) return prefix(language, "Municipalities of ", "Communes de ") + translate(language, value.substring(7));
        if (value.startsWith("تصحيح وقت ")) return prefix(language, "Adjust ", "Corriger ") + translate(language, value.substring(10));
        if (value.startsWith("مواقيت ")) return prefix(language, "Prayer times · ", "Horaires de prière · ") + translate(language, value.substring(7));
        if (value.startsWith("فتحنا مواقيت ")) return prefix(language, "Viewing prayer times for ", "Horaires de prière du ") + translate(language, value.substring(13));
        if (value.startsWith("الإصدار ")) return prefix(language, "Version ", "Version ") + value.substring(8);
        if (value.startsWith("تعذر تحديث الشاشة: ")) return prefix(language, "Could not refresh the screen: ", "Impossible d’actualiser l’écran : ") + value.substring(19);
        if (value.startsWith("تعذر فتح اليوم: ")) return prefix(language, "Could not open the day: ", "Impossible d’ouvrir le jour : ") + value.substring(16);
        if (value.startsWith("تم تحديد موقعك — ")) return prefix(language, "Location detected — ", "Position détectée — ") + value.substring(17);
        if (value.startsWith("الرنة: ")) return prefix(language, "Ringtone: ", "Sonnerie : ") + translate(language, value.substring(7));
        if (value.startsWith("أذان ")) return prefix(language, "Adhan: ", "Adhan : ") + translate(language, value.substring(5));
        return value;
    }

    private static String prefix(String language, String en, String fr) {
        return "fr".equals(language) ? fr : en;
    }

    public static String[] wilayas(String language) {
        String[] names = new String[Wilayas.NAMES.length];
        for (int i = 0; i < names.length; i++) names[i] = translate(language, Wilayas.NAMES[i]);
        return names;
    }
}
