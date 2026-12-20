package com.flash.prayer;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.media.AudioManager;
import android.os.Build;

/**
 * التحويل التلقائي إلى الوضع الصامت عند دخول وقت الصلاة لمدة يحدّدها المستخدم،
 * ثم إعادة صوت الهاتف كما كان.
 *
 * <p>يحتاج تغيير نمط الرنة (AudioManager.setRingerMode) إلى صلاحية الوصول
 * إلى سياسة الإشعارات (نفس صلاحية تجاوز «عدم الإزعاج»)، ويُتحقق منها قبل التنفيذ.
 * صوت الأذان نفسه لا يتأثر لأنّه يُشغَّل على مسار المنبّه (USAGE_ALARM).
 */
public final class SilentMode {

    /** إجراء منبه الإرجاع: يعيد صوت الهاتف بعد انتهاء المدة. */
    public static final String ACTION_RESTORE = "com.flash.prayer.SILENT_RESTORE";

    public static final int DEFAULT_MINUTES = 10;
    public static final int MIN_MINUTES = 1;
    public static final int MAX_MINUTES = 120;

    private static final String KEY_ENABLED = "mute_after_adhan";
    private static final String KEY_MINUTES = "mute_minutes";
    private static final String KEY_ACTIVE = "mute_active";
    private static final String KEY_PREV = "mute_prev_mode";
    private static final String KEY_UNTIL = "mute_until";
    private static final int RESTORE_REQUEST = 11;

    private SilentMode() {
    }

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("prayer", Context.MODE_PRIVATE);
    }

    /** هل خيار «الصامت بعد الأذان» مفعّل؟ */
    public static boolean enabled(Context c) {
        return prefs(c).getBoolean(KEY_ENABLED, false);
    }

    public static void setEnabled(Context c, boolean on) {
        prefs(c).edit().putBoolean(KEY_ENABLED, on).apply();
    }

    /** عدد الدقائق التي يبقى فيها الهاتف صامتًا بعد الأذان. */
    public static int minutes(Context c) {
        int m = prefs(c).getInt(KEY_MINUTES, DEFAULT_MINUTES);
        if (m < MIN_MINUTES) m = MIN_MINUTES;
        if (m > MAX_MINUTES) m = MAX_MINUTES;
        return m;
    }

    public static void setMinutes(Context c, int m) {
        if (m < MIN_MINUTES) m = MIN_MINUTES;
        if (m > MAX_MINUTES) m = MAX_MINUTES;
        prefs(c).edit().putInt(KEY_MINUTES, m).apply();
    }

    /** هل يستطيع التطبيق تغيير نمط الرنة؟ (صلاحية سياسة الإشعارات) */
    public static boolean canChange(Context c) {
        return Notifications.canBypassDnd(c);
    }

    private static AudioManager audio(Context c) {
        return (AudioManager) c.getSystemService(Context.AUDIO_SERVICE);
    }

    /** يُستدعى عند الأذان: يحوّل الهاتف إلى الصامت ويجدول الإرجاع بعد المدة المختارة. */
    public static void onAdhan(Context c) {
        if (!Guard.licensed(c) || !enabled(c) || !canChange(c)) return;
        AudioManager am = audio(c);
        if (am == null) return;

        SharedPreferences p = prefs(c);
        long now = System.currentTimeMillis();
        int prev;
        if (p.getBoolean(KEY_ACTIVE, false) && p.getLong(KEY_UNTIL, 0L) > now) {
            // فترة كتم سابقة ما زالت جارية: نحتفظ بالوضع الأصلي ونمدّد المدة.
            prev = p.getInt(KEY_PREV, AudioManager.RINGER_MODE_NORMAL);
        } else {
            prev = am.getRingerMode();
        }

        try {
            am.setRingerMode(AudioManager.RINGER_MODE_SILENT);
        } catch (Throwable t) {
            return; // تعذّر التغيير (صلاحية مسحوبة أو قيد من النظام)
        }

        long until = now + minutes(c) * 60000L;
        p.edit()
                .putBoolean(KEY_ACTIVE, true)
                .putInt(KEY_PREV, prev)
                .putLong(KEY_UNTIL, until)
                .apply();
        scheduleRestore(c, until);
    }

    /**
     * يعيد صوت الهاتف بعد انتهاء المدة. لا يتدخّل إن غيّر المستخدم الوضع
     * بنفسه أثناء المدة (مثلًا اختار الرنين يدويًا).
     */
    public static void restore(Context c) {
        SharedPreferences p = prefs(c);
        if (!p.getBoolean(KEY_ACTIVE, false)) return;
        int prev = p.getInt(KEY_PREV, AudioManager.RINGER_MODE_NORMAL);
        p.edit().remove(KEY_ACTIVE).remove(KEY_PREV).remove(KEY_UNTIL).apply();
        applyMode(c, prev, false);
    }

    /** إعادة فورية عند إطفاء الخيار أو إلغاء التنبيهات (تتجاوز شرط بقاء الصامت). */
    public static void forceRestore(Context c) {
        SharedPreferences p = prefs(c);
        boolean active = p.getBoolean(KEY_ACTIVE, false);
        int prev = p.getInt(KEY_PREV, AudioManager.RINGER_MODE_NORMAL);
        p.edit().remove(KEY_ACTIVE).remove(KEY_PREV).remove(KEY_UNTIL).apply();
        cancelRestore(c);
        if (active) applyMode(c, prev, true);
    }

    private static void applyMode(Context c, int mode, boolean force) {
        AudioManager am = audio(c);
        if (am == null) return;
        try {
            if (force || am.getRingerMode() == AudioManager.RINGER_MODE_SILENT) {
                am.setRingerMode(mode);
            }
        } catch (Throwable ignored) {
        }
    }

    /** بعد الإقلاع أو تغيير الوقت/المنطقة: يعيد الصوت إن انتهت المدة وإلا يعيد الجدولة. */
    public static void onBoot(Context c) {
        SharedPreferences p = prefs(c);
        if (!p.getBoolean(KEY_ACTIVE, false)) return;
        long until = p.getLong(KEY_UNTIL, 0L);
        if (until <= System.currentTimeMillis() || !enabled(c) || !canChange(c)) {
            restore(c);
            return;
        }
        scheduleRestore(c, until);
    }

    private static PendingIntent restoreIntent(Context c) {
        Intent i = new Intent(c, PrayerReceiver.class).setAction(ACTION_RESTORE);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) flags |= PendingIntent.FLAG_IMMUTABLE;
        return PendingIntent.getBroadcast(c, RESTORE_REQUEST, i, flags);
    }

    private static void cancelRestore(Context c) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am != null) am.cancel(restoreIntent(c));
    }

    private static void scheduleRestore(Context c, long when) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        PendingIntent pi = restoreIntent(c);
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !am.canScheduleExactAlarms()) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, when, pi);
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, when, pi);
            } else {
                am.setExact(AlarmManager.RTC_WAKEUP, when, pi);
            }
        } catch (Throwable t) {
            try {
                am.set(AlarmManager.RTC_WAKEUP, when, pi);
            } catch (Throwable ignored) {
            }
        }
    }
}
