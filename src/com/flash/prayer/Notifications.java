package com.flash.prayer;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.media.AudioAttributes;
import android.net.Uri;
import android.os.Build;
import android.os.SystemClock;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.widget.RemoteViews;

import java.util.Calendar;
import java.util.TimeZone;

/**
 * جدولة تنبيه الصلاة القادمة وإظهار الإشعار.
 * تُجدول صلاة واحدة فقط، ثم يعيد المستقبِل جدولة التالية بعد كل إشعار،
 * حتى لا تتراكم المنبهات وتظل المواقيت مضبوطة بعد إعادة التشغيل.
 */
public final class Notifications {

    public static final String CHANNEL = "prayer_times_v2";
    private static final String VIBRATE_CHANNEL = "prayer_alert_vibration_v7";
    /** رنة قصيرة من النظام (حين يُطفأ تشغيل التطبيق للرنة). */
    private static final String RING_CHANNEL = "prayer_alert_ring_v7";
    /** رنة «التكبيرتان» من النظام (حين يُطفأ تشغيل التطبيق للرنة). */
    private static final String TAKBIR_CHANNEL = "prayer_alert_takbir_v7";
    /** رنة «الأذان الكامل» من النظام (حين يُطفأ تشغيل التطبيق للرنة). */
    private static final String ADHAN_CHANNEL = "prayer_alert_adhan_v7";
    /** قناة صامتة: الصوت يُشغَّل من ToneService على مسار المنبّه فيُسمع في الوضع الصامت. */
    private static final String SILENT_CHANNEL = "prayer_alert_silent_v7";
    /** تنبيه ما قبل الأذان برنة قصيرة. */
    private static final String PRE_RING_CHANNEL = "prayer_pre_ring_v1";
    /** تنبيه ما قبل الأذان باهتزاز (حين تكون طريقة التنبيه اهتزازًا). */
    private static final String PRE_VIBRATE_CHANNEL = "prayer_pre_vibrate_v1";
    private static final String[] OLD_ALERT_CHANNELS = {
            "prayer_alert_vibration_v5", "prayer_alert_sound_v5", "prayer_alert_silent_v5",
            "prayer_alert_vibration_v6", "prayer_alert_sound_v6", "prayer_alert_silent_v6"};
    public static final String OLD_CHANNEL = "prayer_times";
    /** قناة الإشعار الدائم (الصلاة القادمة) — صامتة وثابتة في شريط الإشعارات. */
    public static final String ONGOING_CHANNEL = "prayer_ongoing_v3";
    public static final int ONGOING_ID = 90;
    /** ذهبي لاسم الصلاة القادمة ووقتها. */
    private static final int C_GOLD = 0xFFFFD24A;
    /** أحمر للمتبقي والموقع. */
    private static final int C_RED = 0xFFFF5252;
    public static final String EXTRA_NAME = "prayer_name";
    /** علامة في النية: هذا منبه «قبل الأذان» لا الأذان نفسه. */
    public static final String EXTRA_PRE = "prayer_pre";
    /** عدد الدقائق المضبوط في منبه ما قبل الأذان. */
    public static final String EXTRA_PRE_MIN = "prayer_pre_min";
    /** وقت الأذان (ms) الذي يخصّه تنبيه ما قبل الأذان، لمنع التكرار. */
    public static final String EXTRA_PRE_AT = "prayer_pre_at";
    /** آخر أذان عُرض له تنبيه «قبل الأذان» (اسم الصلاة|وقت الأذان). */
    private static final String KEY_PRE_SHOWN = "pre_shown_key";
    /** معرّف إشعار ما قبل الأذان (مختلف عن إشعار الأذان 100). */
    public static final int PRE_ID = 101;

    /** يسجّل أن تنبيه «قبل الأذان» لهذا الوقت قد عُرض، حتى لا يتكرر عند إعادة الجدولة. */
    public static void markPreShown(Context c, String name, long adhanWhen) {
        if (adhanWhen <= 0) return;
        prefs(c).edit().putString(KEY_PRE_SHOWN, name + "|" + adhanWhen).apply();
    }

    /** نمط الاهتزاز: انتظار، ثم اهتزازتين قصيرتين. */
    private static final long[] VIBRATE = {0, 700, 350, 700};

    private Notifications() {}

    private static String language(Context c) {
        String value = prefs(c).getString("language", "ar");
        return "en".equals(value) || "fr".equals(value) ? value : "ar";
    }

    private static String tr(Context c, String value) {
        return AppLanguage.translate(language(c), value);
    }

    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("prayer", Context.MODE_PRIVATE);
    }

    public static boolean enabled(Context c) {
        return prefs(c).getBoolean("notif", true);
    }

    public static boolean soundEnabled(Context c) {
        return "sound".equals(prefs(c).getString("notif_mode", "vibrate"));
    }

    /** الرنة تُسمع في الوضع الصامت (تُشغّل على مسار المنبّه). مفعّلة افتراضيًا. */
    public static boolean alarmSilent(Context c) {
        return prefs(c).getBoolean("alarm_silent", true);
    }

    /** هل الأذان مفعّل لهذه الصلاة؟ (الفهرس: 0 فجر، 2 ظهر، 3 عصر، 4 مغرب، 5 عشاء). */
    public static boolean alertOn(Context c, int prayer) {
        return prefs(c).getBoolean("alert_" + prayer, true);
    }

    public static void setAlertOn(Context c, int prayer, boolean on) {
        prefs(c).edit().putBoolean("alert_" + prayer, on).apply();
    }

    /** هل مُنح التطبيق حق تجاوز «عدم الإزعاج»؟ */
    public static boolean canBypassDnd(Context c) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return true;
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        return nm != null && nm.isNotificationPolicyAccessGranted();
    }

    private static Uri prayerSound(Context c) {
        return Uri.parse("android.resource://" + c.getPackageName() + "/" + R.raw.prayer_tone);
    }

    private static Uri ringSound(Context c) {
        return Uri.parse("android.resource://" + c.getPackageName() + "/" + R.raw.prayer_ringtone);
    }

    private static Uri adhanSound(Context c) {
        return Uri.parse("android.resource://" + c.getPackageName() + "/" + R.raw.prayer_adhan);
    }

    /** الرنة المختارة: «الرنة» أو «التكبيرتان» أو «الأذان الكامل». */
    public static String toneChoice(Context c) {
        SharedPreferences p = prefs(c);
        String t = p.getString("tone_choice", null);
        if (t == null) return p.getBoolean("tone_adhan", false)
                ? ToneService.ADHAN : ToneService.TAKBIR;
        return t;
    }

    public static void setToneChoice(Context c, String tone) {
        prefs(c).edit().putString("tone_choice", tone).remove("tone_adhan").apply();
    }

    /** دقائق التنبيه قبل الأذان (0 = مُطفأ). */
    public static int preMinutes(Context c) {
        int m = prefs(c).getInt("pre_minutes", 0);
        return (m >= 1 && m <= 60) ? m : 0;
    }

    public static void setPreMinutes(Context c, int minutes) {
        prefs(c).edit().putInt("pre_minutes", minutes < 0 ? 0 : minutes).apply();
    }

    /** قناة تنبيه ما قبل الأذان حسب طريقة التنبيه المختارة. */
    private static String preChannelId(Context c) {
        return soundEnabled(c) ? PRE_RING_CHANNEL : PRE_VIBRATE_CHANNEL;
    }

    static double lat(Context c) {
        SharedPreferences p = prefs(c);
        int ci = p.getInt("commune", -1);
        if (p.getBoolean("precise", false) && ci >= 0 && ci < Communes.LAT.length) {
            return Communes.LAT[ci];
        }
        int w = p.getInt("wilaya", 15);
        if (w < 0 || w >= Wilayas.LAT.length) w = 15;
        return Wilayas.LAT[w];
    }

    static double lon(Context c) {
        SharedPreferences p = prefs(c);
        int ci = p.getInt("commune", -1);
        if (p.getBoolean("precise", false) && ci >= 0 && ci < Communes.LON.length) {
            return Communes.LON[ci];
        }
        int w = p.getInt("wilaya", 15);
        if (w < 0 || w >= Wilayas.LON.length) w = 15;
        return Wilayas.LON[w];
    }

    static double tz() {
        return TimeZone.getDefault().getOffset(System.currentTimeMillis()) / 3600000.0;
    }

    static double[] times(Context c, int y, int m, int d) {
        double[] raw = CalcMethods.times(c, y, m, d, lat(c), lon(c), tz());
        int[] o = new int[6];
        for (int i = 0; i < 6; i++) o[i] = prefs(c).getInt("off_" + i, 0);
        double[] r = new double[6];
        for (int i = 0; i < 6; i++) r[i] = PrayerCalc.fixHour(raw[i] + o[i] / 60.0);
        return r;
    }

    public static void ensureChannel(Context c) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return;
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        NotificationChannel vibration = new NotificationChannel(VIBRATE_CHANNEL,
                tr(c, "مواقيت الصلاة · اهتزاز"), NotificationManager.IMPORTANCE_HIGH);
        vibration.setDescription(tr(c, "تنبيه بالاهتزاز عند دخول وقت الصلاة"));
        vibration.setSound(null, null);
        vibration.enableVibration(true);
        vibration.setVibrationPattern(VIBRATE);
        vibration.enableLights(true);
        vibration.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        if (canBypassDnd(c)) vibration.setBypassDnd(true);
        nm.createNotificationChannel(vibration);

        NotificationChannel ring = new NotificationChannel(RING_CHANNEL,
                tr(c, "مواقيت الصلاة · رنة قصيرة"), NotificationManager.IMPORTANCE_HIGH);
        ring.setDescription(tr(c, "تنبيه برنة قصيرة عند دخول وقت الصلاة"));
        ring.setSound(ringSound(c), new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build());
        ring.enableVibration(false);
        ring.enableLights(true);
        ring.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        if (canBypassDnd(c)) ring.setBypassDnd(true);
        nm.createNotificationChannel(ring);

        NotificationChannel takbir = new NotificationChannel(TAKBIR_CHANNEL,
                tr(c, "مواقيت الصلاة · التكبيرتان"), NotificationManager.IMPORTANCE_HIGH);
        takbir.setDescription(tr(c, "تنبيه بالتكبيرتين عند دخول وقت الصلاة"));
        takbir.setSound(prayerSound(c), new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build());
        takbir.enableVibration(false);
        takbir.enableLights(true);
        takbir.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        if (canBypassDnd(c)) takbir.setBypassDnd(true);
        nm.createNotificationChannel(takbir);

        NotificationChannel adhanCh = new NotificationChannel(ADHAN_CHANNEL,
                tr(c, "مواقيت الصلاة · الأذان الكامل"), NotificationManager.IMPORTANCE_HIGH);
        adhanCh.setDescription(tr(c, "تنبيه بالأذان الكامل عند دخول وقت الصلاة"));
        adhanCh.setSound(adhanSound(c), new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build());
        adhanCh.enableVibration(false);
        adhanCh.enableLights(true);
        adhanCh.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        if (canBypassDnd(c)) adhanCh.setBypassDnd(true);
        nm.createNotificationChannel(adhanCh);

        // قناة صامتة تُستعمل حين يتولّى التطبيق تشغيل الرنة على مسار المنبّه
        NotificationChannel silent = new NotificationChannel(SILENT_CHANNEL,
                tr(c, "مواقيت الصلاة · رنة في الوضع الصامت"), NotificationManager.IMPORTANCE_HIGH);
        silent.setDescription(tr(c, "إشعار بلا صوت من النظام؛ الرنة يشغّلها التطبيق على مسار المنبّه"));
        silent.setSound(null, null);
        silent.enableVibration(false);
        silent.enableLights(true);
        silent.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        if (canBypassDnd(c)) silent.setBypassDnd(true);
        nm.createNotificationChannel(silent);

        NotificationChannel preRing = new NotificationChannel(PRE_RING_CHANNEL,
                tr(c, "مواقيت الصلاة · قبل الأذان"), NotificationManager.IMPORTANCE_HIGH);
        preRing.setDescription(tr(c, "تنبيه برنة قصيرة قبل دخول وقت الصلاة"));
        preRing.setSound(ringSound(c), new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build());
        preRing.enableVibration(true);
        preRing.setVibrationPattern(new long[]{0, 260, 220, 260});
        preRing.enableLights(true);
        preRing.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        if (canBypassDnd(c)) preRing.setBypassDnd(true);
        nm.createNotificationChannel(preRing);

        NotificationChannel preVibrate = new NotificationChannel(PRE_VIBRATE_CHANNEL,
                tr(c, "مواقيت الصلاة · قبل الأذان (اهتزاز)"), NotificationManager.IMPORTANCE_HIGH);
        preVibrate.setDescription(tr(c, "تنبيه بالاهتزاز قبل دخول وقت الصلاة"));
        preVibrate.setSound(null, null);
        preVibrate.enableVibration(true);
        preVibrate.setVibrationPattern(new long[]{0, 300, 220, 300});
        preVibrate.enableLights(true);
        preVibrate.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        if (canBypassDnd(c)) preVibrate.setBypassDnd(true);
        nm.createNotificationChannel(preVibrate);

        for (String old : OLD_ALERT_CHANNELS) {
            try {
                nm.deleteNotificationChannel(old);
            } catch (Exception ignored) {
            }
        }
        try {
            nm.deleteNotificationChannel(OLD_CHANNEL);
        } catch (Exception ignored) {
        }
    }

    /* ------------------- الإشعار الدائم: الصلاة القادمة ------------------- */

    static String placeName(Context c) {
        SharedPreferences p = prefs(c);
        int ci = p.getInt("commune", -1);
        if (ci >= 0 && ci < Communes.NAME.length) return Communes.NAME[ci];
        int w = p.getInt("wilaya", 15);
        if (w >= 0 && w < Wilayas.NAMES.length) return tr(c, Wilayas.NAMES[w]);
        return tr(c, "الجزائر");
    }

    /* ---------------- تحديث الإشعار الدائم كل دقيقة ---------------- */

    private static PendingIntent tickIntent(Context c) {
        Intent i = new Intent(c, OngoingReceiver.class);
        i.setAction("com.flash.prayer.ONGOING_TICK");
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) flags |= PendingIntent.FLAG_IMMUTABLE;
        return PendingIntent.getBroadcast(c, 5, i, flags);
    }

    /**
     * يجدول تحديثاً دقيقاً غير مُوقِظ (ELAPSED_REALTIME) كل 10 ثوانٍ.
     * لا يوقظ الجهاز أثناء نوم الشاشة (توفير للبطارية)، لكنه يُسلَّم فوراً عند
     * إضاءة الشاشة/الاستيقاظ لأن المنبهات غير المُوقِظة المتأخرة تُنفَّذ بمجرد أن
     * يصبح الجهاز مستيقظاً — فيُعاد ضبط عدّاد الإشعار الدائم بدل أن يبقى مجمّداً.
     */
    public static void scheduleOngoingTick(Context c) {
        if (!Guard.licensed(c)) return;
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        PendingIntent pi = tickIntent(c);
        if (!enabled(c)) {
            am.cancel(pi);
            return;
        }
        long at = SystemClock.elapsedRealtime() + 10000L;
        try {
            am.setExact(AlarmManager.ELAPSED_REALTIME, at, pi);
        } catch (SecurityException e) {
            // إن سُحبت صلاحية المنبهات الدقيقة: نكتفي بمنبه عادي غير مُوقِظ.
            am.set(AlarmManager.ELAPSED_REALTIME, at, pi);
        }
    }

    /** يحذف قنوات التنبيه ويُنشئها من جديد بالإعدادات الحالية (شاشة القفل مفعّلة). */
    public static void resetChannels(Context c) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationManager nm =
                    (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) return;
            try {
                nm.deleteNotificationChannel(RING_CHANNEL);
                nm.deleteNotificationChannel(TAKBIR_CHANNEL);
                nm.deleteNotificationChannel(ADHAN_CHANNEL);
                nm.deleteNotificationChannel(SILENT_CHANNEL);
                nm.deleteNotificationChannel(VIBRATE_CHANNEL);
                nm.deleteNotificationChannel(ONGOING_CHANNEL);
                nm.deleteNotificationChannel(PRE_RING_CHANNEL);
                nm.deleteNotificationChannel(PRE_VIBRATE_CHANNEL);
            } catch (Exception ignored) {
            }
        }
        ensureChannel(c);
        ensureOngoingChannel(c);
    }

    /** معرّف قناة تنبيه الأذان الحالية (صوت أو اهتزاز). */
    public static String alertChannelId(Context c) {
        if (!soundEnabled(c)) return VIBRATE_CHANNEL;
        if (alarmSilent(c)) return SILENT_CHANNEL;
        String t = toneChoice(c);
        if (ToneService.RING.equals(t)) return RING_CHANNEL;
        return ToneService.ADHAN.equals(t) ? ADHAN_CHANNEL : TAKBIR_CHANNEL;
    }

    public static void ensureOngoingChannel(Context c) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return;
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        // درجة DEFAULT (لا LOW) حتى يظهر الإشعار الدائم على شاشة القفل أيضًا،
        // لكن بلا صوت ولا اهتزاز لأن القناة بلا نغمة.
        NotificationChannel ch = new NotificationChannel(ONGOING_CHANNEL,
                tr(c, "الصلاة القادمة (إشعار دائم)"), NotificationManager.IMPORTANCE_DEFAULT);
        ch.setDescription(tr(c, "إشعار ثابت يبيّن الصلاة القادمة والوقت المتبقي لها، ويظهر على شاشة القفل"));
        ch.setSound(null, null);
        ch.setShowBadge(false);
        ch.enableVibration(false);
        ch.enableLights(false);
        ch.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        nm.createNotificationChannel(ch);
    }

    public static void hideOngoing(Context c) {
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null) nm.cancel(ONGOING_ID);
    }

    private static String leftText(long ms, String language) {
        if (ms < 0) ms = 0;
        long total = ms / 60000;
        long h = total / 60, m = total % 60;
        if ("en".equals(language)) {
            if (h <= 0) return m + (m == 1 ? " min" : " mins");
            if (m == 0) return h + (h == 1 ? " hour" : " hours");
            return h + (h == 1 ? " hour " : " hours ") + m + (m == 1 ? " min" : " mins");
        }
        if ("fr".equals(language)) {
            if (h <= 0) return m + " min";
            if (m == 0) return h + (h == 1 ? " heure" : " heures");
            return h + (h == 1 ? " heure " : " heures ") + m + " min";
        }
        if (h <= 0) return m + " دقيقة";
        if (m == 0) return h + " ساعة";
        return h + " ساعة و" + m + " دقيقة";
    }

    /** نصّ بلون واحد (يُحترم في شريط الإشعارات وشاشة القفل). */
    private static SpannableString tint(String text, int color) {
        SpannableString sp = new SpannableString(text);
        sp.setSpan(new ForegroundColorSpan(color), 0, sp.length(),
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return sp;
    }

    /** «متبقٍ …» واسم الموقع بالأحمر، والفاصل بينهما بلون النظام. */
    private static CharSequence remainingText(Context c, long ms, String place) {
        String lang = language(c);
        String prefix = "fr".equals(lang) ? "Restant " : "en".equals(lang) ? "Remaining " : "متبقٍ ";
        String a = prefix + leftText(ms, lang);
        String sep = " · ";
        SpannableString sp = new SpannableString(a + sep + place);
        sp.setSpan(new ForegroundColorSpan(C_RED), 0, a.length(),
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        sp.setSpan(new ForegroundColorSpan(C_RED), a.length() + sep.length(), sp.length(),
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return sp;
    }

    /** تخطيط الإشعار: عنوان ذهبي، وسطر المتبقي والموقع أحمر، بعدّاد حيّ. */
    private static RemoteViews ongoingView(Context c, String title, long when, String place) {
        RemoteViews rv = new RemoteViews(c.getPackageName(), R.layout.notif_ongoing);
        rv.setTextViewText(R.id.n_title, title);
        rv.setTextViewText(R.id.n_left, "fr".equals(language(c)) ? "Restant"
                : "en".equals(language(c)) ? "Remaining" : "متبقٍ");
        rv.setTextColor(R.id.n_title, C_GOLD);
        rv.setTextColor(R.id.n_left, C_RED);
        rv.setTextColor(R.id.n_chrono, C_RED);
        rv.setTextColor(R.id.n_place, C_RED);
        rv.setTextViewText(R.id.n_place, "· " + place);

        long left = Math.max(0, when - System.currentTimeMillis());
        long base = SystemClock.elapsedRealtime() + left;
        rv.setChronometer(R.id.n_chrono, base, null, true);
        rv.setChronometerCountDown(R.id.n_chrono, true);
        return rv;
    }

    /** يعرض/يحدّث الإشعار الدائم في شريط الإشعارات (لا يُزال بالسحب). */
    public static void showOngoing(Context c) {
        if (!Guard.licensed(c)) {
            hideOngoing(c);
            return;
        }
        if (!enabled(c)) {
            hideOngoing(c);
            return;
        }
        ensureOngoingChannel(c);
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;

        Calendar now = Calendar.getInstance();
        double[] t = times(c, now.get(Calendar.YEAR), now.get(Calendar.MONTH) + 1,
                now.get(Calendar.DAY_OF_MONTH));
        Calendar n = (Calendar) now.clone();
        n.add(Calendar.DAY_OF_MONTH, 1);
        double fajrNext = times(c, n.get(Calendar.YEAR), n.get(Calendar.MONTH) + 1,
                n.get(Calendar.DAY_OF_MONTH))[0];

        double nowH = now.get(Calendar.HOUR_OF_DAY) + now.get(Calendar.MINUTE) / 60.0
                + now.get(Calendar.SECOND) / 3600.0;
        double[] cand = {t[0], t[2], t[3], t[4], t[5]};
        String[] names = {"الفجر", "الظهر", "العصر", "المغرب", "العشاء"};
        int idx = -1;
        double best = Double.MAX_VALUE;
        for (int i = 0; i < cand.length; i++) {
            if (cand[i] > nowH + 2.0 / 3600.0 && cand[i] - nowH < best) {
                best = cand[i] - nowH;
                idx = i;
            }
        }
        double at;
        String name;
        if (idx >= 0) {
            at = cand[idx];
            name = names[idx];
        } else {
            at = 24.0 + fajrNext;
            name = "الفجر";
        }

        Calendar base = (Calendar) now.clone();
        base.set(Calendar.HOUR_OF_DAY, 0);
        base.set(Calendar.MINUTE, 0);
        base.set(Calendar.SECOND, 0);
        base.set(Calendar.MILLISECOND, 0);
        long when = base.getTimeInMillis() + Math.round(at * 3600000.0);
        if (when <= System.currentTimeMillis()) when += 86400000L;

        Intent open = new Intent(c, MainActivity.class);
        open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) flags |= PendingIntent.FLAG_IMMUTABLE;
        PendingIntent pi = PendingIntent.getActivity(c, 3, open, flags);

        Notification.Builder b;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            b = new Notification.Builder(c, ONGOING_CHANNEL);
        } else {
            b = new Notification.Builder(c);
        }
        String displayName = tr(c, name);
        String title = "fr".equals(language(c)) ? "Prochaine prière : " + displayName + " " + PrayerCalc.fmt(at)
                : "en".equals(language(c)) ? "Next prayer: " + displayName + " " + PrayerCalc.fmt(at)
                : "الصلاة القادمة: " + displayName + " " + PrayerCalc.fmt(at);

        b.setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                .setContentTitle(tint(title, C_GOLD))
                .setContentText(remainingText(c, when - System.currentTimeMillis(), placeName(c)))
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setContentIntent(pi)
                .setCategory(Notification.CATEGORY_STATUS)
                .setColor(0xFFE7C46A)
                .setVisibility(Notification.VISIBILITY_PUBLIC);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            // تخطيط مخصّص: النظام لا يحترم ألوان النصّ المُلوّن (Spannable) داخل الإشعار،
            // فنتحكّم بالألوان عبر TextViews في RemoteViews، مع عدّاد حيّ Chronometer.
            b.setWhen(0).setShowWhen(false);
            b.setStyle(new Notification.DecoratedCustomViewStyle());
            RemoteViews rv = ongoingView(c, title, when, placeName(c));
            b.setCustomContentView(rv);
            b.setCustomBigContentView(rv);
        } else {
            b.setShowWhen(false);
        }
        nm.notify(ONGOING_ID, b.build());
    }

    /** يجدول منبه الصلاة القادمة (الفجر/الظهر/العصر/المغرب/العشاء). */
    public static void scheduleNext(Context c) {
        if (!Guard.licensed(c)) return;
        ensureChannel(c);
        scheduleOngoingTick(c);
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;

        PendingIntent old = broadcast(c);
        am.cancel(old);
        am.cancel(preBroadcast(c));
        if (!enabled(c)) return;

        Calendar now = Calendar.getInstance();
        double[] t = times(c, now.get(Calendar.YEAR), now.get(Calendar.MONTH) + 1,
                now.get(Calendar.DAY_OF_MONTH));
        Calendar n = (Calendar) now.clone();
        n.add(Calendar.DAY_OF_MONTH, 1);
        double nowH = now.get(Calendar.HOUR_OF_DAY) + now.get(Calendar.MINUTE) / 60.0
                + now.get(Calendar.SECOND) / 3600.0;

        double[] cand = {t[0], t[2], t[3], t[4], t[5]};
        String[] names = {"الفجر", "الظهر", "العصر", "المغرب", "العشاء"};
        int[] pidx = {0, 2, 3, 4, 5};

        int idx = -1;
        double best = Double.MAX_VALUE;
        for (int i = 0; i < cand.length; i++) {
            if (!alertOn(c, pidx[i])) continue;
            if (cand[i] > nowH + 2.0 / 3600.0 && cand[i] - nowH < best) {
                best = cand[i] - nowH;
                idx = i;
            }
        }

        double at;
        String name;
        if (idx >= 0) {
            at = cand[idx];
            name = names[idx];
        } else {
            // أول صلاة مفعّلة غدًا (وليس الفجر بالضرورة)
            double[] t2 = times(c, n.get(Calendar.YEAR), n.get(Calendar.MONTH) + 1,
                    n.get(Calendar.DAY_OF_MONTH));
            double[] c2 = {t2[0], t2[2], t2[3], t2[4], t2[5]};
            int j = -1;
            double b2 = Double.MAX_VALUE;
            for (int i = 0; i < c2.length; i++) {
                if (!alertOn(c, pidx[i])) continue;
                if (c2[i] < b2) {
                    b2 = c2[i];
                    j = i;
                }
            }
            if (j < 0) {
                am.cancel(broadcast(c));
                return; // لا صلاة مفعّلة
            }
            at = 24.0 + c2[j];
            name = names[j];
        }

        Calendar base = (Calendar) now.clone();
        base.set(Calendar.HOUR_OF_DAY, 0);
        base.set(Calendar.MINUTE, 0);
        base.set(Calendar.SECOND, 0);
        base.set(Calendar.MILLISECOND, 0);
        long when = base.getTimeInMillis() + Math.round(at * 3600000.0);
        if (when <= System.currentTimeMillis()) when += 24L * 3600 * 1000;

        Intent i = new Intent(c, PrayerReceiver.class).putExtra(EXTRA_NAME, name);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) flags |= PendingIntent.FLAG_IMMUTABLE;
        PendingIntent pi = PendingIntent.getBroadcast(c, 1, i, flags);
        scheduleExact(c, am, when, pi);
        schedulePre(c, am, when, name);
    }

    /** جدولة منبه دقيق على نمط منبه الساعة (أكثر ثباتًا مع وضع توفير الطاقة). */
    private static void scheduleExact(Context c, AlarmManager am, long when, PendingIntent pi) {
        try {
            Intent open = new Intent(c, MainActivity.class);
            open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            int f = PendingIntent.FLAG_UPDATE_CURRENT;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) f |= PendingIntent.FLAG_IMMUTABLE;
            PendingIntent show = PendingIntent.getActivity(c, 9, open, f);
            am.setAlarmClock(new AlarmManager.AlarmClockInfo(when, show), pi);
            return;
        } catch (Throwable ignored) {
        }
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !am.canScheduleExactAlarms()) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, when, pi);
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, when, pi);
            } else {
                am.setExact(AlarmManager.RTC_WAKEUP, when, pi);
            }
        } catch (SecurityException e) {
            am.set(AlarmManager.RTC_WAKEUP, when, pi);
        }
    }

    /** يجدول منبه «قبل الأذان» إن كان الخيار مفعّلًا وبقي وقت كافٍ لهذه الصلاة. */
    private static void schedulePre(Context c, AlarmManager am, long adhanWhen, String name) {
        am.cancel(preBroadcast(c));
        int pre = preMinutes(c);
        if (pre <= 0 || !enabled(c)) return;
        // إن كان تنبيه «قبل الأذان» قد ظهر فعلًا لهذه الصلاة فلا نعيده عند إعادة الجدولة.
        if ((name + "|" + adhanWhen).equals(prefs(c).getString(KEY_PRE_SHOWN, ""))) return;
        long now = System.currentTimeMillis();
        if (adhanWhen <= now + 25000L) return; // لا وقت كافٍ لهذه الصلاة
        long when = adhanWhen - pre * 60000L;
        int shown = pre;
        if (when <= now + 1000L) {
            // ضُبط التنبيه بعد دخول نافذته (أو أُعيدت الجدولة خلالها): نبّه فورًا بالمتبقي الفعلي.
            when = now + 500L;
            shown = (int) Math.max(1L, Math.round((adhanWhen - now) / 60000.0));
            if (shown > pre) shown = pre;
        }

        Intent i = new Intent(c, PrayerReceiver.class)
                .setAction("com.flash.prayer.PRE")
                .putExtra(EXTRA_NAME, name)
                .putExtra(EXTRA_PRE, true)
                .putExtra(EXTRA_PRE_MIN, shown)
                .putExtra(EXTRA_PRE_AT, adhanWhen);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) flags |= PendingIntent.FLAG_IMMUTABLE;
        PendingIntent pi = PendingIntent.getBroadcast(c, 7, i, flags);
        scheduleExact(c, am, when, pi);
    }

    public static void cancel(Context c) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am != null) {
            am.cancel(broadcast(c));
            am.cancel(preBroadcast(c));
            am.cancel(tickIntent(c));
        }
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null) nm.cancel(PRE_ID);
    }

    private static PendingIntent broadcast(Context c) {
        Intent i = new Intent(c, PrayerReceiver.class);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) flags |= PendingIntent.FLAG_IMMUTABLE;
        return PendingIntent.getBroadcast(c, 1, i, flags);
    }

    private static PendingIntent preBroadcast(Context c) {
        Intent i = new Intent(c, PrayerReceiver.class).setAction("com.flash.prayer.PRE");
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) flags |= PendingIntent.FLAG_IMMUTABLE;
        return PendingIntent.getBroadcast(c, 7, i, flags);
    }

    /** إشعار «قبل الأذان»: يظهر قبل الوقت المحدد ولا يمنع أذان الصلاة نفسه. */
    public static void showPre(Context c, String name, int minutes) {
        if (!Guard.licensed(c) || !enabled(c)) return;
        ensureChannel(c);
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;

        Calendar now = Calendar.getInstance();
        double[] t = times(c, now.get(Calendar.YEAR), now.get(Calendar.MONTH) + 1,
                now.get(Calendar.DAY_OF_MONTH));
        String time = "";
        if (name.equals("الفجر")) time = PrayerCalc.fmt(t[0]);
        else if (name.equals("الظهر")) time = PrayerCalc.fmt(t[2]);
        else if (name.equals("العصر")) time = PrayerCalc.fmt(t[3]);
        else if (name.equals("المغرب")) time = PrayerCalc.fmt(t[4]);
        else if (name.equals("العشاء")) time = PrayerCalc.fmt(t[5]);

        Intent open = new Intent(c, MainActivity.class);
        open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) flags |= PendingIntent.FLAG_IMMUTABLE;
        PendingIntent pi = PendingIntent.getActivity(c, 4, open, flags);

        String lang = language(c);
        String title, body;
        if ("en".equals(lang)) {
            title = tr(c, name) + " in " + minutes + (minutes == 1 ? " minute" : " minutes");
            body = time.isEmpty() ? tr(c, "استعد للصلاة") : "Adhan at " + time;
        } else if ("fr".equals(lang)) {
            title = tr(c, name) + " dans " + minutes + " min";
            body = time.isEmpty() ? tr(c, "استعد للصلاة") : "Adhan à " + time;
        } else {
            title = "بعد " + minutes + " دقيقة: أذان " + name;
            body = time.isEmpty() ? "استعد للصلاة" : "الأذان " + time;
        }

        Notification.Builder b;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            b = new Notification.Builder(c, preChannelId(c));
        } else {
            b = new Notification.Builder(c);
        }
        b.setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                .setContentTitle(title)
                .setContentText(body)
                .setAutoCancel(true)
                .setShowWhen(false)
                .setContentIntent(pi)
                .setCategory(Notification.CATEGORY_REMINDER)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setDefaults(Notification.DEFAULT_LIGHTS);
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            b.setPriority(Notification.PRIORITY_HIGH);
            if (soundEnabled(c)) b.setSound(ringSound(c));
            else b.setVibrate(new long[]{0, 300, 220, 300});
        }
        nm.notify(PRE_ID, b.build());
    }

    public static void show(Context c, String name) {
        if (!Guard.licensed(c)) return;
        ensureChannel(c);
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        // إشعار «قبل الأذان» انتهى دوره بدخول الوقت
        nm.cancel(PRE_ID);

        Calendar now = Calendar.getInstance();
        double[] t = times(c, now.get(Calendar.YEAR), now.get(Calendar.MONTH) + 1,
                now.get(Calendar.DAY_OF_MONTH));
        String time = "";
        if (name.equals("الفجر")) time = PrayerCalc.fmt(t[0]);
        else if (name.equals("الظهر")) time = PrayerCalc.fmt(t[2]);
        else if (name.equals("العصر")) time = PrayerCalc.fmt(t[3]);
        else if (name.equals("المغرب")) time = PrayerCalc.fmt(t[4]);
        else if (name.equals("العشاء")) time = PrayerCalc.fmt(t[5]);

        Intent open = new Intent(c, MainActivity.class);
        open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) flags |= PendingIntent.FLAG_IMMUTABLE;
        PendingIntent pi = PendingIntent.getActivity(c, 2, open, flags);

        Notification.Builder b;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            b = new Notification.Builder(c, alertChannelId(c));
        } else {
            b = new Notification.Builder(c);
        }
        b.setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                .setContentTitle("fr".equals(language(c)) ? "Heure de la prière : " + tr(c, name)
                        : "en".equals(language(c)) ? "Time for " + tr(c, name)
                        : "حان وقت صلاة " + name)
                .setContentText(time.isEmpty() ? tr(c, "الجزائر")
                        : "fr".equals(language(c)) ? "Heure : " + time
                        : "en".equals(language(c)) ? "Time: " + time : "الوقت: " + time)
                .setAutoCancel(true)
                .setContentIntent(pi)
                .setCategory(Notification.CATEGORY_ALARM)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setDefaults(Notification.DEFAULT_LIGHTS)
                .setFullScreenIntent(pi, true);
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            b.setPriority(Notification.PRIORITY_MAX);
            if (soundEnabled(c) && !alarmSilent(c)) {
                String tone = toneChoice(c);
                b.setSound(ToneService.ADHAN.equals(tone) ? adhanSound(c)
                        : ToneService.RING.equals(tone) ? ringSound(c) : prayerSound(c));
            }
            else if (!soundEnabled(c)) b.setVibrate(VIBRATE);
        }
        nm.notify(100, b.build());
    }
}
