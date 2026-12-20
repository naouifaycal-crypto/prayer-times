package com.flash.prayer;

/**
 * حساب مواقيت الصلاة فلكيًا (بلا إنترنت).
 *
 * الطريقة: رزنامة وزارة الشؤون الدينية والأوقاف الجزائرية — المذهب المالكي
 *   الفجر 18° — العشاء 17° — العصر عند ظل المثل (ظل = 1، وهو مذهب مالك
 *   والشافعي؛ الحنفي هو الذي يستعمل ظل المثلين)
 *   الشروق والمغرب عند 0.833° تحت الأفق (انكسار + نصف قطر الشمس)
 *   مع احتياط بعد الحساب (العصر +1، المغرب +4، العشاء +1) وتقريب كل وقت
 *   إلى الدقيقة الموالية، كما في التقاويم المحلية.
 *
 * كل الأوقات تُرجع بالساعات المحلية (0..24) حسب المنطقة الزمنية المعطاة.
 * المعادلات من خوارزمية PrayTimes المعروفة، وتُعاد فيها زاوية الميل
 * عند كل وقت لتقليل الخطأ إلى أقل من دقيقة.
 */
public final class PrayerCalc {

    private PrayerCalc() {}

    public static final double FAJR_ANGLE = 18.0;
    public static final double ISHA_ANGLE = 17.0;
    public static final double HORIZON = 0.833;
    /** ظل العصر: 1 = المذهب المالكي (والشافعي) — الحنفي يستعمل 2. */
    public static final int ASR_SHADOW = 1;

    /** احتياط (دقائق) يُضاف بعد الحساب الفلكي كما في التقاويم المحلية. */
    public static final int ASR_IHTIYAT = 0;
    public static final int MAGHRIB_IHTIYAT = 3; // مطابق لرزنامة الوزارة (3 دقائق للمغرب)
    public static final int ISHA_IHTIYAT = 0;

    /** إحداثيات الجزائر العاصمة — نقطة الارتكاز في الرزنامة الرسمية. */
    public static final double ALGIERS_LAT = 36.7538;
    public static final double ALGIERS_LON = 3.0588;

    static double dtr(double d) { return Math.PI * d / 180.0; }
    static double rtd(double r) { return 180.0 * r / Math.PI; }

    static double fixAngle(double a) {
        a = a - 360.0 * Math.floor(a / 360.0);
        return a < 0 ? a + 360.0 : a;
    }

    public static double fixHour(double a) {
        a = a - 24.0 * Math.floor(a / 24.0);
        return a < 0 ? a + 24.0 : a;
    }

    /** اليوم اليولياني عند منتصف ليل التاريخ (0h UT). */
    static double julian(int y, int m, int d) {
        if (m <= 2) { y -= 1; m += 12; }
        double a = Math.floor(y / 100.0);
        double b = 2 - a + Math.floor(a / 4.0);
        return Math.floor(365.25 * (y + 4716)) + Math.floor(30.6001 * (m + 1)) + d + b - 1524.5;
    }

    /** {ميل الشمس بالدرجات، معادلة الزمن بالساعات} عند اللحظة اليوليانية jd. */
    static double[] sun(double jd) {
        double dd = jd - 2451545.0;
        double g = fixAngle(357.529 + 0.98560028 * dd);
        double q = fixAngle(280.459 + 0.98564736 * dd);
        double l = fixAngle(q + 1.915 * Math.sin(dtr(g)) + 0.020 * Math.sin(dtr(2 * g)));
        double e = 23.439 - 0.00000036 * dd;

        double decl = rtd(Math.asin(Math.sin(dtr(e)) * Math.sin(dtr(l))));
        double ra = fixHour(rtd(Math.atan2(
                Math.cos(dtr(e)) * Math.sin(dtr(l)), Math.cos(dtr(l)))) / 15.0);

        double eqt = q / 15.0 - ra;
        if (eqt > 12) eqt -= 24;
        if (eqt < -12) eqt += 24;
        return new double[]{decl, eqt};
    }

    /** منتصف النهار الشمسي بالساعة المحلية (بلا تعديل). */
    static double solarNoon(double jd, double lon, double tz, double guess) {
        double eqt = sun(jd + (guess - tz) / 24.0)[1];
        return fixHour(12.0 + tz - lon / 15.0 - eqt);
    }

    /** زاوية الساعة بالساعات لارتفاع الشمس h (بالدرجات). NaN إن لم تصل. */
    static double hourAngle(double h, double lat, double decl) {
        double c = (Math.sin(dtr(h)) - Math.sin(dtr(lat)) * Math.sin(dtr(decl)))
                / (Math.cos(dtr(lat)) * Math.cos(dtr(decl)));
        if (c > 1.0 || c < -1.0) return Double.NaN;
        return rtd(Math.acos(c)) / 15.0;
    }

    /** ارتفاع الشمس عند العصر حسب ظل المعامل (1 = الشافعي). */
    static double asrAltitude(double lat, double decl) {
        return asrAltitude(lat, decl, ASR_SHADOW);
    }

    /** ارتفاع الشمس عند العصر بظل معطى (1 مالكي/شافعي، 2 حنفي). */
    static double asrAltitude(double lat, double decl, int shadow) {
        double f = shadow + Math.tan(dtr(Math.abs(lat - decl)));
        return rtd(Math.atan(1.0 / f));
    }

    /**
     * المواقيت الستة: {الفجر، الشروق، الظهر، العصر، المغرب، العشاء} بالساعات المحلية.
     */
    public static double[] times(int y, int m, int d, double lat, double lon, double tz) {
        return times(y, m, d, lat, lon, tz, FAJR_ANGLE, ISHA_ANGLE, 0,
                ASR_SHADOW, MAGHRIB_IHTIYAT);
    }

    /**
     * المواقيت بزوايا طريقة حساب معيّنة.
     *
     * @param ishaAngle   زاوية العشاء؛ إن كانت صفرًا استُخدم {@code ishaMinutes} بعد المغرب
     * @param ishaMinutes دقائق العشاء بعد المغرب (أم القرى 90)
     * @param shadow      ظل العصر (1 أو 2)
     */
    public static double[] times(int y, int m, int d, double lat, double lon, double tz,
                                 double fajrAngle, double ishaAngle, int ishaMinutes,
                                 int shadow, int maghribIhtiyat) {
        double jd = julian(y, m, d);

        // الظهر: تقدير أولي ثم تصحيح.
        double noon = solarNoon(jd, lon, tz, 12.0);
        noon = solarNoon(jd, lon, tz, noon);
        double declNoon = sun(jd + (noon - tz) / 24.0)[0];

        double sunrise = noon - angleTime(HORIZON, lat, jd, tz, noon - 6.0);
        double fajrHour = noon - angleTime(fajrAngle, lat, jd, tz, noon - 7.2);
        if (Double.isNaN(fajrHour)) fajrHour = sunrise - 1.5; // احتياط للعرض العالي

        double asrH = asrAltitude(lat, declNoon, shadow);
        double asr = noon + angleTime(-asrH, lat, jd, tz, noon + 3.6)
                + ASR_IHTIYAT / 60.0;
        double maghrib = noon + angleTime(HORIZON, lat, jd, tz, noon + 6.0)
                + maghribIhtiyat / 60.0;
        double isha;
        if (ishaMinutes > 0) {
            isha = maghrib + ishaMinutes / 60.0;
        } else {
            isha = noon + angleTime(ishaAngle, lat, jd, tz, noon + 7.2)
                    + ISHA_IHTIYAT / 60.0;
            if (Double.isNaN(isha)) isha = maghrib + 1.5; // احتياط للعرض العالي
        }

        return new double[]{
                fixHour(fajrHour), fixHour(sunrise), fixHour(noon),
                fixHour(asr), fixHour(maghrib), fixHour(isha)
        };
    }

    /**
     * مواقيت طريقة غير جزائرية جاهزة للعرض: كل وقت مقرَّب إلى الدقيقة
     * الموالية بنفس اصطلاح الرزنامة (سقف الدقيقة).
     */
    public static double[] timesMethod(int y, int m, int d, double lat, double lon, double tz,
                                       double fajrAngle, double ishaAngle, int ishaMinutes,
                                       int shadow, int maghribIhtiyat) {
        double[] t = times(y, m, d, lat, lon, tz, fajrAngle, ishaAngle, ishaMinutes,
                shadow, maghribIhtiyat);
        double[] h = new double[6];
        for (int i = 0; i < 6; i++) {
            int mins = (int) Math.ceil(t[i] * 60.0 - 1e-9);
            h[i] = (mins * 60.0 - 30.0) / 3600.0;
        }
        return h;
    }

    /* ------------------ مطابقة رزنامة وزارة الشؤون الدينية ------------------ */

    /**
     * صفحات الرزنامة الرسمية (1448هـ): أول يوم ميلادي وعدد أيام الصفحة.
     * فرق كل ولاية عن الجزائر العاصمة يُطبع في أسفل كل صفحة، وهو ثابت داخل
     * الشهر الهجري، ويُحسب عند منتصف الصفحة.
     */
    private static final int[] PAGE_Y = {2026, 2026, 2026, 2026, 2026, 2026, 2026, 2027, 2027, 2027, 2027, 2027};
    private static final int[] PAGE_M = {6, 7, 8, 9, 10, 11, 12, 1, 2, 3, 4, 5};
    private static final int[] PAGE_D = {16, 16, 14, 13, 12, 11, 11, 9, 8, 10, 8, 8};
    private static final int[] PAGE_N = {30, 29, 30, 29, 30, 30, 29, 30, 30, 29, 30, 29};

    /** اليوم برقم صحيح منذ 1970-01-01 (خوارزمية days_from_civil). */
    public static int toEpochDay(int y, int m, int d) {
        int yy = m <= 2 ? y - 1 : y;
        int era = (yy >= 0 ? yy : yy - 399) / 400;
        int yoe = yy - era * 400;
        int doy = (153 * (m + (m > 2 ? -3 : 9)) + 2) / 5 + d - 1;
        int doe = yoe * 365 + yoe / 4 - yoe / 100 + doy;
        return era * 146097 + doe - 719468;
    }

    private static final int EPOCH_START = toEpochDay(PAGE_Y[0], PAGE_M[0], PAGE_D[0]);

    /** رقم صفحة الرزنامة التي يقع فيها اليوم، أو -1 خارج مداها. */
    static int pageOf(int y, int m, int d) {
        int e = toEpochDay(y, m, d) - EPOCH_START;
        int acc = 0;
        for (int p = 0; p < PAGE_N.length; p++) {
            if (e >= acc && e < acc + PAGE_N[p]) return p;
            acc += PAGE_N[p];
        }
        return -1;
    }

    /** يوم الارتكاز (منتصف الصفحة) الذي تُحسب عنده فروق الولايات. */
    private static int[] refDay(int p) {
        int acc = 0;
        for (int i = 0; i < p; i++) acc += PAGE_N[i];
        int ref = acc + (PAGE_N[p] - 1) / 2;
        // إلى تاريخ ميلادي
        int e = EPOCH_START + ref;
        int z = e + 719468;
        int era = (z >= 0 ? z : z - 146096) / 146097;
        int doe = z - era * 146097;
        int yoe = (doe - doe / 1460 + doe / 36524 - doe / 146096) / 365;
        int yy = yoe + era * 400;
        int doy = doe - (365 * yoe + yoe / 4 - yoe / 100);
        int mp = (5 * doy + 2) / 153;
        int dd = doy - (153 * mp + 2) / 5 + 1;
        int mm = mp + (mp < 10 ? 3 : -9);
        return new int[]{mm <= 2 ? yy + 1 : yy, mm, dd};
    }

    /** الوقت المطبوع بالدقائق: سقف(الوقت الفلكي + الاحتياط). */
    static int[] ruleMinutes(int y, int m, int d, double lat, double lon, double tz) {
        double[] t = times(y, m, d, lat, lon, tz);
        int[] r = new int[6];
        for (int i = 0; i < 6; i++) r[i] = (int) Math.ceil(t[i] * 60.0 - 1e-9);
        return r;
    }

    /** مواقيت الجزائر العاصمة كما هي مطبوعة في الرزنامة (دقائق). */
    static int[] algiersMinutes(int y, int m, int d, double tz) {
        int[] r = ruleMinutes(y, m, d, ALGIERS_LAT, ALGIERS_LON, tz);
        int[] dl = OfficialDelta.get(toEpochDay(y, m, d) - EPOCH_START);
        if (dl != null) {
            for (int i = 0; i < 6; i++) r[i] += dl[i];
        }
        return r;
    }

    /**
     * المواقيت كما تُطبع في رزنامة الوزارة الرسمية: مواقيت الجزائر العاصمة
     * المطبوعة + فرق الولاية عن الجزائر (عدد صحيح من الدقائق ثابت في الشهر).
     */
    public static double[] timesCalendar(int y, int m, int d, double lat, double lon, double tz) {
        int[] base = algiersMinutes(y, m, d, tz);
        boolean isAlgiers = Math.abs(lat - ALGIERS_LAT) < 1e-9 && Math.abs(lon - ALGIERS_LON) < 1e-9;
        int p = pageOf(y, m, d);
        int[] out = new int[6];
        if (isAlgiers || p < 0) {
            // العاصمة كما هي، أو يوم خارج الرزنامة: نرجع للفرق اليومي المقرَّب
            if (isAlgiers) {
                System.arraycopy(base, 0, out, 0, 6);
            } else {
                double[] w = times(y, m, d, lat, lon, tz);
                double[] al = times(y, m, d, ALGIERS_LAT, ALGIERS_LON, tz);
                for (int i = 0; i < 6; i++) {
                    out[i] = base[i] + (int) Math.ceil((w[i] - al[i]) * 60.0 - 1e-9);
                }
            }
        } else {
            int[] r = refDay(p);
            double[] ra = times(r[0], r[1], r[2], ALGIERS_LAT, ALGIERS_LON, tz);
            double[] rw = times(r[0], r[1], r[2], lat, lon, tz);
            for (int i = 0; i < 6; i++) {
                out[i] = base[i] + (int) Math.ceil((rw[i] - ra[i]) * 60.0 - 1e-9);
            }
        }
        double[] h = new double[6];
        for (int i = 0; i < 6; i++) h[i] = (out[i] * 60.0 - 30.0) / 3600.0; // ceil في fmt يعيد الدقيقة نفسها
        return h;
    }

    /**
     * زاوية الساعة بالساعات لارتفاع الشمس -angle، مع حساب الميل عند
     * اللحظة التقريبية للوقت المطلوب.
     */
    private static double angleTime(double angle, double lat, double jd, double tz,
                                    double approxHour) {
        double decl = sun(jd + (approxHour - tz) / 24.0)[0];
        double ha = hourAngle(-angle, lat, decl);
        if (Double.isNaN(ha)) return Double.NaN;
        return ha;
    }

    /** تنسيق ساعة عشرية إلى HH:MM بتقريب إلى الدقيقة الموالية (كما في الرزنامة). */
    public static String fmt(double h) {
        if (Double.isNaN(h)) return "--:--";
        long sec = Math.round(h * 3600.0);
        int total = (int) ((sec + 59) / 60);
        total = ((total % 1440) + 1440) % 1440;
        return String.format(java.util.Locale.US, "%02d:%02d", total / 60, total % 60);
    }

    /** تنسيق ثوانٍ متبقية إلى HH:MM:SS. */
    public static String fmtDuration(long ms) {
        if (ms < 0) ms = 0;
        long s = ms / 1000;
        return String.format(java.util.Locale.US, "%02d:%02d:%02d",
                s / 3600, (s % 3600) / 60, s % 60);
    }

    /* ------------------------- التاريخ الهجري ------------------------- */

    private static final String[] HIJRI_MONTHS = {
            "محرم", "صفر", "ربيع الأول", "ربيع الثاني", "جمادى الأولى", "جمادى الثانية",
            "رجب", "شعبان", "رمضان", "شوال", "ذو القعدة", "ذو الحجة"
    };

    /** {اليوم، الشهر، السنة} الهجري بخوارزمية الكويت (دقة ±يوم واحد). */
    public static int[] hijriParts(int y, int m, int d) {
        int jd = (int) Math.floor(julian(y, m, d) + 0.5);
        int l = jd - 1948440 + 10632;
        int n = (l - 1) / 10631;
        l = l - 10631 * n + 354;
        int j = ((10985 - l) / 5316) * ((50 * l) / 17719)
                + (l / 5670) * ((43 * l) / 15238);
        l = l - ((30 - j) / 15) * ((17719 * j) / 50)
                - (j / 16) * ((15238 * j) / 43) + 29;
        int month = (24 * l) / 709;
        int day = l - (709 * month) / 24;
        int year = 30 * n + j - 30;
        if (month < 1 || month > 12 || day < 1 || day > 30) return new int[]{0, 0, 0};
        return new int[]{day, month, year};
    }

    /** التاريخ الهجري بخوارزمية الكويت (دقة ±يوم واحد). */
    public static String hijri(int y, int m, int d) {
        int[] p = hijriParts(y, m, d);
        if (p[1] == 0) return "";
        return p[0] + " " + HIJRI_MONTHS[p[1] - 1] + " " + p[2] + "هـ";
    }
}
