package com.flash.prayer;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * طرق حساب المواقيت المعتمدة عالميًا.
 *
 * الطريقة 0 (الجزائرية) لا تُحسب بالزوايا مباشرة بل من رزنامة وزارة الشؤون
 * الدينية الجزائرية (انظر {@link PrayerCalc#timesCalendar})، لأن التطبيق
 * مطابق لها يومًا بيوم. أما بقية الطرق فتُحسب فلكيًا بزواياها المعروفة عند
 * إحداثيات المستخدم، بلا احتياط المغرب وبلا فروق الولايات.
 */
final class CalcMethods {

    /** الأسماء الكاملة في نافذة الاختيار. */
    static final String[] NAMES = {
            "الجزائر — وزارة الشؤون الدينية",
            "أم القرى — السعودية",
            "الهيئة المصرية العامة للمساحة",
            "جامعة العلوم الإسلامية — كراتشي",
            "رابطة العالم الإسلامي",
            "ISNA — أمريكا الشمالية",
            "تركيا — ديانت",
            "فرنسا — UOIF"
    };

    /** أسماء قصيرة تُعرض في صفّ الإعدادات. */
    static final String[] SHORT = {
            "الجزائرية", "أم القرى", "المصرية", "كراتشي",
            "رابطة العالم الإسلامي", "ISNA", "تركيا", "فرنسا"
    };

    /** زاوية الفجر بالدرجات. */
    private static final double[] FAJR = {18.0, 18.5, 19.5, 18.0, 18.0, 15.0, 18.0, 12.0};
    /** زاوية العشاء؛ 0 يعني استخدام الدقائق بعد المغرب. */
    private static final double[] ISHA = {17.0, 0.0, 17.5, 18.0, 17.0, 15.0, 17.0, 12.0};
    /** دقائق العشاء بعد المغرب (أم القرى 90). */
    private static final int[] ISHA_MINUTES = {0, 90, 0, 0, 0, 0, 0, 0};
    /** ظل العصر: 1 مالكي/شافعي، 2 حنفي. */
    private static final int[] SHADOW = {1, 1, 1, 1, 1, 1, 1, 1};
    /** احتياط المغرب بالدقائق. */
    private static final int[] MAGHRIB_IHTIYAT = {3, 0, 0, 0, 0, 0, 0, 0};

    private CalcMethods() {}

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("prayer", Context.MODE_PRIVATE);
    }

    /** الطريقة المختارة (0 = الجزائرية). */
    static int get(Context c) {
        int m = prefs(c).getInt("calc_method", 0);
        return (m < 0 || m >= NAMES.length) ? 0 : m;
    }

    static void set(Context c, int method) {
        prefs(c).edit().putInt("calc_method", method).apply();
    }

    /** الاسم القصير للطريقة المختارة. */
    static String label(Context c) {
        return SHORT[get(c)];
    }

    /** سطر توضيحي تحت صفّ الاختيار. */
    static String note(Context c) {
        int m = get(c);
        if (m == 0) {
            return "مطابقة لرزنامة الوزارة يومًا بيوم: 18°/17°، ظل المثل، واحتياط المغرب 3 دقائق.";
        }
        String angles = ISHA_MINUTES[m] > 0
                ? "فجر " + trim(FAJR[m]) + "° · عشاء " + ISHA_MINUTES[m] + " دقيقة بعد المغرب"
                : "فجر " + trim(FAJR[m]) + "° · عشاء " + trim(ISHA[m]) + "°";
        return "حساب فلكي عند موقعك: " + angles + " · ظل المثل للعصر.";
    }

    private static String trim(double v) {
        if (v == Math.rint(v)) return String.valueOf((int) v);
        return String.valueOf(v);
    }

    /** المواقيت الستة حسب الطريقة المختارة: {الفجر، الشروق، الظهر، العصر، المغرب، العشاء}. */
    static double[] times(Context c, int y, int m, int d, double lat, double lon, double tz) {
        int k = get(c);
        if (k == 0) return PrayerCalc.timesCalendar(y, m, d, lat, lon, tz);
        return PrayerCalc.timesMethod(y, m, d, lat, lon, tz,
                FAJR[k], ISHA[k], ISHA_MINUTES[k], SHADOW[k], MAGHRIB_IHTIYAT[k]);
    }
}
