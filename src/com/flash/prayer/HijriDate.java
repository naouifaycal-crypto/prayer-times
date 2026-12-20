package com.flash.prayer;

import android.os.Build;

/**
 * التاريخ الهجري: تقويم أم القرى على أندرويد 7+ (أدق)،
 * وخوارزمية حسابية احتياطية على الإصدارات الأقدم.
 */
public final class HijriDate {

    private HijriDate() {}

    private static final String[] MONTHS = {
            "محرم", "صفر", "ربيع الأول", "ربيع الثاني", "جمادى الأولى", "جمادى الثانية",
            "رجب", "شعبان", "رمضان", "شوال", "ذو القعدة", "ذو الحجة"
    };

    public static String format(int y, int m, int d) {
        if (Build.VERSION.SDK_INT >= 24) {
            try {
                java.util.Calendar g = java.util.Calendar.getInstance();
                g.clear();
                g.set(y, m - 1, d, 12, 0, 0);

                android.icu.util.IslamicCalendar cal = new android.icu.util.IslamicCalendar(
                        android.icu.util.TimeZone.getDefault(),
                        java.util.Locale.getDefault());
                cal.setCalculationType(
                        android.icu.util.IslamicCalendar.CalculationType.ISLAMIC_UMALQURA);
                cal.setTimeInMillis(g.getTimeInMillis());

                int hy = cal.get(android.icu.util.Calendar.YEAR);
                int hm = cal.get(android.icu.util.Calendar.MONTH) + 1;
                int hd = cal.get(android.icu.util.Calendar.DAY_OF_MONTH);
                if (hm >= 1 && hm <= 12 && hd >= 1 && hd <= 30) {
                    return hd + " " + MONTHS[hm - 1] + " " + hy + "هـ";
                }
            } catch (Throwable ignored) {
                // يعود إلى الحساب اليدوي أدناه.
            }
        }
        return PrayerCalc.hijri(y, m, d);
    }

    /** {اليوم، الشهر 1..12، السنة} الهجري. */
    public static int[] parts(int y, int m, int d) {
        if (Build.VERSION.SDK_INT >= 24) {
            try {
                java.util.Calendar g = java.util.Calendar.getInstance();
                g.clear();
                g.set(y, m - 1, d, 12, 0, 0);

                android.icu.util.IslamicCalendar cal = new android.icu.util.IslamicCalendar(
                        android.icu.util.TimeZone.getDefault(),
                        java.util.Locale.getDefault());
                cal.setCalculationType(
                        android.icu.util.IslamicCalendar.CalculationType.ISLAMIC_UMALQURA);
                cal.setTimeInMillis(g.getTimeInMillis());

                int hy = cal.get(android.icu.util.Calendar.YEAR);
                int hm = cal.get(android.icu.util.Calendar.MONTH) + 1;
                int hd = cal.get(android.icu.util.Calendar.DAY_OF_MONTH);
                if (hm >= 1 && hm <= 12 && hd >= 1 && hd <= 30) {
                    return new int[]{hd, hm, hy};
                }
            } catch (Throwable ignored) {
                // يعود إلى الحساب اليدوي أدناه.
            }
        }
        return PrayerCalc.hijriParts(y, m, d);
    }

    public static String monthName(int m) {
        if (m < 1 || m > 12) return "";
        return MONTHS[m - 1];
    }
}
