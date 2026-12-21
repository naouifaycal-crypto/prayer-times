package com.flash.prayer;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.RippleDrawable;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * مواقيت الصلاة — الجزائر.
 * حساب فلكي محلي بلا إنترنت، مع اختيار البلدية أو تحديد الموقع (عبر الإنترنت ثم GPS)،
 * وإشعارات عند دخول وقت كل صلاة.
 */
public class MainActivity extends Activity {

    private static final String[] PRAYER_KEYS = {"fajr", "sunrise", "dhuhr", "asr", "maghrib", "isha"};
    private static final String[] PRAYER_LABELS = {"الفجر", "الشروق", "الظهر", "العصر", "المغرب", "العشاء"};
    /** رابط تبرع عام عبر RedotPay (لا يتطلب أي صلاحيات أو مفاتيح داخل التطبيق). */
    private static final String SUPPORT_URL = "https://p.redotpay.com/m/hq3YzH5Uao";

    private boolean dark;
    private int BG, SURFACE, TEXT, MUTED, FIELD, STROKE, PRIMARY, ON_PRIMARY, ACCENT;
    private static final int NEXT_A = 0xFF0B3B36;
    private static final int NEXT_B = 0xFF0E7C6F;
    private static final int NEXT_TEXT = 0xFFF0FDFA;
    private static final int NEXT_MUTED = 0xFFB8E6DD;

    private SharedPreferences prefs;
    private int wilaya = 15;
    private int commune = -1;
    private String appLanguage = "ar";

    private final LinkedHashMap<String, TextView> rowValues = new LinkedHashMap<>();
    private final LinkedHashMap<String, TextView> rowLabels = new LinkedHashMap<>();

    private TextView nextName, nextTime, countdown, dateLine, hijriLine, placeLine, timesTitle;
    private QiblaCompassView mainCompass;
    private TextView mainCompassStatus;
    private View nextCard;
    private Button backToday;
    /** اليوم المعروض: selDay == 0 يعني اليوم الحالي. */
    private int selYear, selMonth, selDay;
    private TextView locationValue, imsakValue, adjustValue, languageValue;
    private TextView calcValue, calcNote;
    private TextView appearanceValue;
    private Switch notifSwitch;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private Runnable ticker;
    private long nextAt;
    private String nextNameStr = "";
    private int lastDay = -1;
    private int ongoingMinute = -1;

    private ScrollView rootScroll;
    private Typeface ruqaaFace;
    private boolean refreshErrorShown;

    private boolean locating;
    private int locateSeq;
    private LocationManager lm;
    private ImageView headerPin;
    private android.animation.ObjectAnimator pinAnim;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // حماية الحقوق: لا يعمل التطبيق إلا نسخة موقّعة بمفتاح المالك.
        if (!Guard.licensed(this)) {
            showBlocked();
            return;
        }
        prefs = getSharedPreferences("prayer", MODE_PRIVATE);
        appLanguage = prefs.getString("language", "ar");
        if (!"ar".equals(appLanguage) && !"en".equals(appLanguage) && !"fr".equals(appLanguage)) {
            appLanguage = "ar";
        }
        wilaya = prefs.getInt("wilaya", 15);
        if (wilaya < 0 || wilaya >= Wilayas.NAMES.length) wilaya = 15;
        commune = prefs.getInt("commune", -1);
        if (commune < 0 || commune >= Communes.NAME.length) commune = -1;
        boolean phoneDark = (getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        String appearance = prefs.getString("appearance_mode", "system");
        dark = "dark".equals(appearance) ||
                (!"light".equals(appearance) && phoneDark);
        palette();

        restoreBrowseDate();

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(BG);
        scroll.setFillViewport(true);
        rootScroll = scroll;

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        content.setPadding(0, 0, 0, 0);
        scroll.addView(content, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        addHeader(content);
        addNextCard(content);
        addBackToday(content);
        addTimesCard(content);

        setContentView(scroll);
        applyRuqaaTree(scroll);
        applySystemBars();

        // أول تشغيل: اطلب إذن الإشعارات إن كانت مفعّلة (أندرويد 13+).
        if (prefs.getBoolean("notif", true) && !prefs.getBoolean("askedNotif", false)) {
            prefs.edit().putBoolean("askedNotif", true).apply();
            handler.postDelayed(new Runnable() {
                @Override
                public void run() {
                    askNotificationPermission();
                }
            }, 700);
        }
    }

    private void palette() {
        if (dark) {
            BG = Color.parseColor("#0B1113");
            SURFACE = Color.parseColor("#131B1E");
            TEXT = Color.parseColor("#E8F0F2");
            MUTED = Color.parseColor("#93A6AC");
            FIELD = Color.parseColor("#182226");
            STROKE = Color.parseColor("#243237");
            PRIMARY = Color.parseColor("#2DD4BF");
            ON_PRIMARY = Color.parseColor("#04211E");
            ACCENT = Color.parseColor("#E7C46A");
        } else {
            BG = Color.parseColor("#F4F7F9");
            SURFACE = Color.parseColor("#FFFFFF");
            TEXT = Color.parseColor("#10201F");
            MUTED = Color.parseColor("#5A6B70");
            FIELD = Color.parseColor("#EFF4F5");
            STROKE = Color.parseColor("#DDE7E8");
            PRIMARY = Color.parseColor("#0F766E");
            ON_PRIMARY = Color.parseColor("#FFFFFF");
            ACCENT = Color.parseColor("#B07C16");
        }
    }

    private static int withAlpha(int color, int alpha) {
        return (color & 0x00FFFFFF) | (alpha << 24);
    }

    /** لون ظلّ النص فوق الصورة: أسود في الوضع الليلي وأبيض في النهاري. */
    private int shadowColor() {
        return dark ? 0xCC000000 : 0xAAFFFFFF;
    }

    /* ----------------------------- الواجهة ----------------------------- */

    private void addHeader(LinearLayout parent) {
        // إطار الترويسة الجديد (صورة المستخدم) حول الرزنامة والإعدادات واسم التطبيق والموقع.
        FrameLayout wrap = new FrameLayout(this);
        ImageView gold = new ImageView(this);
        gold.setImageResource(R.drawable.header_banner);
        gold.setScaleType(ImageView.ScaleType.FIT_XY);
        wrap.addView(gold, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout frame = new LinearLayout(this);
        frame.setOrientation(LinearLayout.HORIZONTAL);
        frame.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        frame.setGravity(Gravity.CENTER_VERTICAL);
        frame.setPadding(dp(44), 0, dp(44), 0);
        wrap.addView(frame, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        int screenW = getResources().getDisplayMetrics().widthPixels;
        if (screenW <= 0) screenW = dp(360);
        int headerH = Math.round(screenW * 115f / 621f);
        LinearLayout.LayoutParams frameLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, headerH);
        frameLp.topMargin = 0;
        parent.addView(wrap, frameLp);

        ImageView cal = imageButton(R.drawable.ic_calendar, "الرزنامة",
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        showCalendar();
                    }
                });
        LinearLayout.LayoutParams calLp = new LinearLayout.LayoutParams(dp(36), dp(36));
        calLp.setMarginEnd(dp(4));
        frame.addView(cal, calLp);

        LinearLayout center = new LinearLayout(this);
        center.setOrientation(LinearLayout.VERTICAL);
        center.setGravity(Gravity.CENTER);
        center.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        frame.addView(center);

        TextView title = ruqaaView(new TextView(this));
        title.setText("مواقيت الصلاة");
        title.setTextColor(dark ? 0xFFF1DC9F : 0xFF7C0F49);
        title.setTextSize(18);
        title.setIncludeFontPadding(false);
        title.setGravity(Gravity.CENTER);
        title.setTypeface(ruqaa());
        center.addView(title);

        LinearLayout placeRow = new LinearLayout(this);
        placeRow.setOrientation(LinearLayout.HORIZONTAL);
        placeRow.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        placeRow.setGravity(Gravity.CENTER);
        placeRow.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        // الضغط على الدبّوس أو اسم الموقع يحدّد الموقع تلقائيًا دون فتح الإعدادات.
        placeRow.setBackground(ripple(Color.TRANSPARENT, 16, 0, 0));
        placeRow.setContentDescription("تحديد موقعي تلقائيًا");
        placeRow.setClickable(true);
        placeRow.setFocusable(true);
        placeRow.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                locate();
            }
        });

        ImageView pin = new ImageView(this);
        pin.setImageResource(R.drawable.ic_location);
        pin.setScaleType(ImageView.ScaleType.FIT_CENTER);
        // الدبّوس ذهبي في الوضع الليلي وعنابي في النهاري
        pin.setColorFilter(dark ? 0xFFE7C46A : 0xFF7C0F49, android.graphics.PorterDuff.Mode.SRC_IN);
        headerPin = pin;
        placeRow.addView(pin, new LinearLayout.LayoutParams(dp(15), dp(15)));

        placeLine = ruqaaView(new TextView(this));
        placeLine.setText(placeText());
        placeLine.setTextColor(dark ? 0xFFE6D6AE : 0xFF6E4257);
        placeLine.setTextSize(12);
        placeLine.setIncludeFontPadding(false);
        placeLine.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams placeLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        placeLp.setMarginStart(dp(4));
        placeRow.addView(placeLine, placeLp);
        center.addView(placeRow);
        // توسيع منطقة اللمس حول الدبّوس والموقع دون تغيير مقاسات الترويسة.
        placeRow.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
            @Override
            public void onLayoutChange(View v, int left, int top, int right, int bottom,
                                       int oldLeft, int oldTop, int oldRight, int oldBottom) {
                expandTouchArea(frame, placeRow, dp(22), 0, dp(22), dp(26));
            }
        });

        ImageView gear = imageButton(dark ? R.drawable.ic_gear_gold : R.drawable.ic_gear_plum, "الإعدادات",
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        showSettings();
                    }
                });
        LinearLayout.LayoutParams gearLp = new LinearLayout.LayoutParams(dp(38), dp(38));
        gearLp.setMarginStart(dp(4));
        frame.addView(gear, gearLp);

        LinearLayout dateRow = new LinearLayout(this);
        dateRow.setOrientation(LinearLayout.HORIZONTAL);
        dateRow.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        dateRow.setGravity(Gravity.CENTER_VERTICAL);
        dateRow.setPadding(0, dp(1), 0, 0);

        dateRow.addView(dayArrow(R.drawable.ic_arrow_right, -1));

        dateLine = ruqaaView(new TextView(this));
        dateLine.setTextColor(ACCENT);
        dateLine.setTextSize(13);
        dateLine.setGravity(Gravity.CENTER);
        dateLine.setShadowLayer(6, 0, 1, shadowColor());
        dateLine.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        dateRow.addView(dateLine);

        dateRow.addView(dayArrow(R.drawable.ic_arrow_left, 1));
        parent.addView(dateRow);

        // التاريخ الهجري تحت الميلادي، متمركزًا.
        hijriLine = ruqaaView(new TextView(this));
        hijriLine.setTextColor(ACCENT);
        hijriLine.setTextSize(14);
        hijriLine.setGravity(Gravity.CENTER);
        hijriLine.setTypeface(ruqaa());
        hijriLine.setShadowLayer(6, 0, 1, shadowColor());
        hijriLine.setPadding(0, dp(2), 0, 0);
        parent.addView(hijriLine, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // الدعاء في موضع كان فيه الحبل الأزرق (أُزيل ليصعد ما بعده)
        TextView dua = ruqaaView(new TextView(this));
        dua.setText("ربنا اغفر لي ولوالدي وللمؤمنين يوم يقوم الحساب");
        dua.setTextColor(TEXT);
        dua.setTextSize(18);
        dua.setGravity(Gravity.CENTER);
        dua.setShadowLayer(3, 0, 1, shadowColor());
        LinearLayout.LayoutParams duaLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        duaLp.topMargin = dp(3);
        duaLp.bottomMargin = 0;
        parent.addView(dua, duaLp);
    }

    private void addNextCard(LinearLayout parent) {
        FrameLayout card = new FrameLayout(this);

        ImageView art = new ImageView(this);
        art.setImageResource(R.drawable.next_frame);
        art.setScaleType(ImageView.ScaleType.FIT_XY);
        card.addView(art, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        int w = getResources().getDisplayMetrics().widthPixels;
        if (w <= 0) w = dp(300);
        int h = Math.round(w * 470f / 900f);

        LinearLayout inner = new LinearLayout(this);
        inner.setOrientation(LinearLayout.VERTICAL);
        inner.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        inner.setGravity(Gravity.CENTER);
        inner.setPadding(Math.round(w * 0.21f), Math.round(h * 0.17f),
                Math.round(w * 0.21f), Math.round(h * 0.30f));
        card.addView(inner, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        TextView cap = ruqaaView(new TextView(this));
        cap.setText("الصلاة القادمة");
        cap.setTextColor(0xFFFFFFFF);
        cap.setTextSize(12);
        cap.setGravity(Gravity.CENTER);
        cap.setTypeface(ruqaa());
        cap.setShadowLayer(4, 0, 1, 0xAA000000);
        inner.addView(cap);

        LinearLayout line = new LinearLayout(this);
        line.setOrientation(LinearLayout.HORIZONTAL);
        line.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        line.setGravity(Gravity.CENTER);

        nextName = ruqaaView(new TextView(this));
        nextName.setText("—");
        nextName.setTextColor(Color.WHITE);
        nextName.setTextSize(23);
        nextName.setGravity(Gravity.CENTER);
        nextName.setTypeface(ruqaa());
        nextName.setShadowLayer(5, 0, 1, 0xAA000000);
        LinearLayout.LayoutParams nameLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        nameLp.setMarginEnd(dp(10));
        line.addView(nextName, nameLp);

        nextTime = ruqaaView(new TextView(this));
        nextTime.setText("--:--");
        nextTime.setTextColor(Color.WHITE);
        nextTime.setTextSize(26);
        nextTime.setGravity(Gravity.CENTER);
        nextTime.setTypeface(ruqaa());
        nextTime.setFontFeatureSettings("tnum");
        nextTime.setShadowLayer(5, 0, 1, 0xAA000000);
        line.addView(nextTime);

        inner.addView(line);

        countdown = ruqaaView(new TextView(this));
        countdown.setText("—");
        // أبيض متناسق مع وقت الصلاة واسمها فوق أزرق البطاقة
        countdown.setTextColor(Color.WHITE);
        countdown.setTextSize(15);
        countdown.setGravity(Gravity.CENTER);
        countdown.setFontFeatureSettings("tnum");
        countdown.setShadowLayer(5, 0, 1, 0xCC000000);
        LinearLayout.LayoutParams cdLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cdLp.topMargin = dp(5);
        cdLp.bottomMargin = dp(2);
        inner.addView(countdown, cdLp);
        // رفع «متبقٍ …» 2مم وحده (12dp) داخل مكانه؛ العنوان والوقت لا يتحركان
        countdown.setTranslationY(-dp(12));

        nextCard = card;
        LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, h);
        // مسافة أوضح تحت إطار الترويسة حتى لا تلامسه بطاقة الصلاة القادمة
        cardLp.topMargin = dp(16);
        cardLp.bottomMargin = dp(3);
        parent.addView(card, cardLp);
    }

    private void addBackToday(LinearLayout parent) {
        backToday = ruqaaView(new Button(this));
        backToday.setText("العودة إلى مواقيت اليوم");
        backToday.setTextSize(13);
        backToday.setAllCaps(false);
        backToday.setTextColor(ON_PRIMARY);
        backToday.setBackground(ripple(PRIMARY, 14, 0, 0));
        backToday.setPadding(dp(12), dp(10), dp(12), dp(10));
        backToday.setVisibility(View.GONE);
        backToday.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                selDay = 0;
                persistBrowseDate();
                refreshAll();
            }
        });
        parent.addView(backToday, lp(dp(12)));
    }

    private void addTimesCard(LinearLayout parent) {
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);

        TextView t = ruqaaView(new TextView(this));
        t.setText("مواقيت اليوم");
        t.setTextSize(16);
        t.setTextColor(dark ? 0xFFF1DC9F : 0xFF8A6A1F);
        t.setGravity(Gravity.CENTER);
        t.setTypeface(ruqaa());
        if (dark) t.setShadowLayer(4, 0, 1, 0x88000000);
        t.setPadding(0, 0, 0, dp(2));
        timesTitle = t;
        wrap.addView(t);

        String[][] items = {
                {"fajr", "الفجر"}, {"sunrise", "الشروق"},
                {"dhuhr", "الظهر"}, {"asr", "العصر"},
                {"maghrib", "المغرب"}, {"isha", "العشاء"},
                {"midnight", "منتصف الليل"}, {"third", "الثلث الأخير"}
        };
        int rowW = getResources().getDisplayMetrics().widthPixels;
        for (int i = 0; i < items.length; i += 2) {
            timeRow(wrap, items[i][0], items[i][1],
                    i + 1 < items.length ? items[i + 1][0] : null,
                    i + 1 < items.length ? items[i + 1][1] : null, rowW);
        }

        double[] q = qiblaInfo();
        mainCompass = new QiblaCompassView(this, q[2], q[0], q[1], dark, appLanguage, true);
        mainCompass.setContentDescription(AppLanguage.translate(appLanguage, "اتجاه القبلة"));
        mainCompass.setBackground(ripple(Color.TRANSPARENT, 60, 0, 0));
        mainCompass.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showQiblaDialog(); }
        });
        LinearLayout.LayoutParams qiblaLp = new LinearLayout.LayoutParams(dp(120), dp(120));
        qiblaLp.gravity = Gravity.CENTER_HORIZONTAL;
        qiblaLp.topMargin = 0;
        qiblaLp.bottomMargin = 0;
        wrap.addView(mainCompass, qiblaLp);

        mainCompassStatus = ruqaaView(new TextView(this));
        mainCompassStatus.setText(defaultRugLabel(q[2]));
        mainCompassStatus.setTextColor(MUTED);
        mainCompassStatus.setTextSize(11);
        mainCompassStatus.setGravity(Gravity.CENTER);
        mainCompassStatus.setPadding(0, 0, 0, dp(2));
        wrap.addView(mainCompassStatus);

        final String[] lastRugStatus = {""};
        mainCompass.setListener(new QiblaCompassView.Listener() {
            @Override
            public void onCompassUpdate(float headingDeg, int accuracyLevel,
                                        boolean magneticInterference, boolean isAligned) {
                if (mainCompassStatus == null || mainCompass == null) return;
                String s = mainCompass.formatRugStatus(
                        headingDeg, accuracyLevel, magneticInterference, isAligned);
                if (!s.equals(lastRugStatus[0])) {
                    lastRugStatus[0] = s;
                    mainCompassStatus.setText(s);
                    mainCompassStatus.setTextColor(magneticInterference ? 0xFFD97706
                            : isAligned ? 0xFF27A96B : MUTED);
                }
            }
        });

        parent.addView(wrap, lp(dp(8)));
    }

    private double[] qiblaInfo() {
        boolean autoSource = isAutoSource();
        boolean hasCommune = commune >= 0 && commune < Communes.LAT.length
                && commune < Communes.LON.length;
        double lat = (autoSource && hasCommune) || precise() && hasCommune
                ? Communes.LAT[commune] : Wilayas.LAT[wilaya];
        double lon = (autoSource && hasCommune) || precise() && hasCommune
                ? Communes.LON[commune] : Wilayas.LON[wilaya];
        double phi = Math.toRadians(lat), phiK = Math.toRadians(21.4225);
        double delta = Math.toRadians(39.8262 - lon);
        double bearing = (Math.toDegrees(Math.atan2(Math.sin(delta),
                Math.cos(phi) * Math.tan(phiK) - Math.sin(phi) * Math.cos(delta))) + 360) % 360;
        return new double[]{lat, lon, bearing};
    }

    private String defaultRugLabel(double bearing) {
        int deg = (int) Math.round(bearing) % 360;
        if ("fr".equals(appLanguage)) return "Qibla " + deg + "°";
        if ("en".equals(appLanguage)) return "Qibla " + deg + "°";
        return "القبلة " + deg + "°";
    }

    private void showQiblaDialog() {
        double[] q = qiblaInfo();
        final double lat = q[0], lon = q[1], bearing = q[2];
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER);
        box.setPadding(dp(20), dp(12), dp(20), dp(8));
        TextView bearingText = ruqaaView(new TextView(this));
        bearingText.setText(AppLanguage.translate(appLanguage, "اتجاه القبلة من الشمال")
                + "  " + Math.round(bearing) + "°");
        bearingText.setTextColor(TEXT);
        bearingText.setTextSize(18);
        bearingText.setGravity(Gravity.CENTER);
        bearingText.setPadding(0, 0, 0, dp(10));
        box.addView(bearingText);
        final QiblaCompassView compass = new QiblaCompassView(this, bearing, lat, lon, dark,
                appLanguage);
        box.addView(compass, new LinearLayout.LayoutParams(dp(250), dp(250)));
        final TextView hint = ruqaaView(new TextView(this));
        hint.setText(AppLanguage.translate(appLanguage, "حرّك الهاتف لمتابعة مؤشر القبلة"));
        hint.setTextColor(MUTED);
        hint.setTextSize(13);
        hint.setGravity(Gravity.CENTER);
        hint.setPadding(0, dp(8), 0, 0);
        box.addView(hint);
        final String[] lastStatus = {""};
        compass.setListener(new QiblaCompassView.Listener() {
            @Override
            public void onCompassUpdate(float headingDeg, int accuracyLevel,
                                        boolean magneticInterference, boolean isAligned) {
                String status = compass.formatStatus(headingDeg, accuracyLevel, magneticInterference);
                if (!status.equals(lastStatus[0])) {
                    lastStatus[0] = status;
                    hint.setText(status);
                    hint.setTextColor(magneticInterference ? 0xFFD97706
                            : isAligned ? 0xFF27A96B : MUTED);
                }
            }
        });
        AlertDialog dialog = new AlertDialog.Builder(this, dialogTheme())
                .setTitle(AppLanguage.translate(appLanguage, "اتجاه القبلة"))
                .setView(box).setPositiveButton(AppLanguage.translate(appLanguage, "حسنًا"), null).create();
        dialog.setOnShowListener(new DialogInterface.OnShowListener() {
            @Override public void onShow(DialogInterface d) {
                if (mainCompass != null) mainCompass.stop();
                compass.start();
            }
        });
        dialog.setOnDismissListener(new DialogInterface.OnDismissListener() {
            @Override public void onDismiss(DialogInterface d) {
                compass.stop();
                if (mainCompass != null) mainCompass.start();
            }
        });
        showRuqaaDialog(dialog);
    }

    private void addLocationCard(LinearLayout parent) {
        LinearLayout card = card("الموقع");

        LinearLayout line = new LinearLayout(this);
        line.setOrientation(LinearLayout.HORIZONTAL);
        line.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        line.setGravity(Gravity.CENTER_VERTICAL);

        TextView label = ruqaaView(new TextView(this));
        label.setText("البلدية");
        label.setTextColor(MUTED);
        label.setTextSize(13);
        label.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        locationValue = ruqaaView(new TextView(this));
        locationValue.setText(placeLabel());
        locationValue.setTextColor(TEXT);
        locationValue.setTextSize(16);
        locationValue.setTypeface(ruqaa());
        locationValue.setGravity(Gravity.END);

        line.addView(label);
        line.addView(locationValue);
        card.addView(line, lpTop(dp(4)));

        Button choose = ruqaaView(new Button(this));
        choose.setText("اختيار البلدية");
        choose.setTextSize(15);
        choose.setAllCaps(false);
        choose.setTextColor(ON_PRIMARY);
        choose.setBackground(ripple(PRIMARY, 14, 0, 0));
        choose.setPadding(dp(16), dp(12), dp(16), dp(12));
        choose.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                choosePlace();
            }
        });
        card.addView(choose, lpTop(dp(12)));

        Button gps = ruqaaView(new Button(this));
        gps.setText("تحديد موقعي تلقائيًا");
        gps.setTextSize(15);
        gps.setAllCaps(false);
        gps.setTextColor(PRIMARY);
        gps.setBackground(ripple(Color.TRANSPARENT, 14, 1, PRIMARY));
        gps.setPadding(dp(16), dp(12), dp(16), dp(12));
        gps.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                locate();
            }
        });
        card.addView(gps, lpTop(dp(8)));

        LinearLayout precLine = new LinearLayout(this);
        precLine.setOrientation(LinearLayout.HORIZONTAL);
        precLine.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        precLine.setGravity(Gravity.CENTER_VERTICAL);
        precLine.setPadding(0, dp(14), 0, 0);

        LinearLayout precTexts = new LinearLayout(this);
        precTexts.setOrientation(LinearLayout.VERTICAL);
        precTexts.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView p1 = ruqaaView(new TextView(this));
        p1.setText("دقة البلدية");
        p1.setTextColor(TEXT);
        p1.setTextSize(15);
        precTexts.addView(p1);

        TextView p2 = ruqaaView(new TextView(this));
        p2.setText("مطفأ: توقيت مقر الولاية كما في رزنامة الوزارة. مفعّل: إحداثيات البلدية بالضبط");
        p2.setTextColor(MUTED);
        p2.setTextSize(11);
        p2.setLineSpacing(0, 1.4f);
        p2.setPadding(0, dp(2), 0, 0);
        precTexts.addView(p2);

        final Switch prec = ruqaaView(new Switch(this));
        prec.setChecked(precise());
        prec.setContentDescription("دقة البلدية");
        prec.setOnCheckedChangeListener(new android.widget.CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(android.widget.CompoundButton buttonView, boolean isChecked) {
                prefs.edit().putBoolean("precise", isChecked).apply();
                refreshAll();
                Notifications.scheduleNext(MainActivity.this);
            }
        });

        precLine.addView(precTexts);
        precLine.addView(prec);
        card.addView(precLine);

        parent.addView(card, lp(dp(12)));
    }

    private void addNotifCard(LinearLayout parent) {
        LinearLayout card = card("التنبيهات");

        LinearLayout notifLine = new LinearLayout(this);
        notifLine.setOrientation(LinearLayout.HORIZONTAL);
        notifLine.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        notifLine.setGravity(Gravity.CENTER_VERTICAL);
        notifLine.setPadding(0, dp(10), 0, 0);

        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView t1 = ruqaaView(new TextView(this));
        t1.setText("تنبيهات الصلاة");
        t1.setTextColor(TEXT);
        t1.setTextSize(15);
        texts.addView(t1);

        TextView t2 = ruqaaView(new TextView(this));
        t2.setText("إشعار عند دخول وقت كل صلاة");
        t2.setTextColor(MUTED);
        t2.setTextSize(11);
        t2.setPadding(0, dp(2), 0, 0);
        texts.addView(t2);

        notifSwitch = ruqaaView(new Switch(this));
        notifSwitch.setChecked(prefs.getBoolean("notif", true));
        notifSwitch.setContentDescription("تنبيهات الصلاة");
        notifSwitch.setOnCheckedChangeListener(new android.widget.CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(android.widget.CompoundButton buttonView, boolean isChecked) {
                prefs.edit().putBoolean("notif", isChecked).apply();
                if (isChecked) {
                    askNotificationPermission();
                    askExactAlarm();
                    Notifications.scheduleNext(MainActivity.this);
                    ongoingMinute = -1;
                    Notifications.showOngoing(MainActivity.this);
                    toast("سيتم التنبيه عند دخول وقت كل صلاة");
                } else {
                    Notifications.cancel(MainActivity.this);
                    Notifications.hideOngoing(MainActivity.this);
                    SilentMode.forceRestore(MainActivity.this);
                    toast("أُوقفت التنبيهات");
                }
            }
        });

        notifLine.addView(texts);
        notifLine.addView(notifSwitch);
        card.addView(notifLine);

        LinearLayout modeLine = new LinearLayout(this);
        modeLine.setOrientation(LinearLayout.HORIZONTAL);
        modeLine.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        modeLine.setGravity(Gravity.CENTER_VERTICAL);
        modeLine.setPadding(0, dp(8), 0, 0);

        LinearLayout modeTexts = new LinearLayout(this);
        modeTexts.setOrientation(LinearLayout.VERTICAL);
        modeTexts.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView modeTitle = ruqaaView(new TextView(this));
        modeTitle.setText("طريقة التنبيه");
        modeTitle.setTextColor(TEXT);
        modeTitle.setTextSize(14);
        modeTexts.addView(modeTitle);
        final TextView modeCaption = ruqaaView(new TextView(this));
        modeCaption.setText(Notifications.soundEnabled(this)
                ? "الرنة المرفقة" : "اهتزاز عند كل صلاة");
        modeCaption.setTextColor(MUTED);
        modeCaption.setTextSize(11);
        modeCaption.setPadding(0, dp(2), 0, 0);
        modeTexts.addView(modeCaption);

        Switch modeSwitch = ruqaaView(new Switch(this));
        modeSwitch.setChecked(Notifications.soundEnabled(this));
        modeSwitch.setContentDescription("التبديل بين الرنة والاهتزاز");
        modeSwitch.setOnCheckedChangeListener(new android.widget.CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(android.widget.CompoundButton buttonView, boolean isChecked) {
                prefs.edit().putString("notif_mode", isChecked ? "sound" : "vibrate").apply();
                modeCaption.setText(isChecked ? "الرنة المرفقة" : "اهتزاز عند كل صلاة");
                applyRuqaaTree(modeCaption);
                Notifications.scheduleNext(MainActivity.this);
                toast(isChecked ? "سيُستخدم صوت الرنة عند كل صلاة" : "سيكون التنبيه بالاهتزاز");
            }
        });
        modeLine.addView(modeTexts);
        modeLine.addView(modeSwitch);
        card.addView(modeLine);

        // الرنة في الوضع الصامت (تُشغّل على مسار المنبّه)
        LinearLayout silentLine = new LinearLayout(this);
        silentLine.setOrientation(LinearLayout.HORIZONTAL);
        silentLine.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        silentLine.setGravity(Gravity.CENTER_VERTICAL);
        silentLine.setPadding(0, dp(8), 0, 0);

        LinearLayout silentTexts = new LinearLayout(this);
        silentTexts.setOrientation(LinearLayout.VERTICAL);
        silentTexts.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView silentTitle = ruqaaView(new TextView(this));
        silentTitle.setText("الرنة في الوضع الصامت");
        silentTitle.setTextColor(TEXT);
        silentTitle.setTextSize(14);
        silentTexts.addView(silentTitle);
        final TextView silentCaption = ruqaaView(new TextView(this));
        silentCaption.setText(Notifications.alarmSilent(this)
                ? "تُسمع حتى لو كان الهاتف صامتًا أو في عدم الإزعاج"
                : "تتبع درجة صوت الهاتف");
        silentCaption.setTextColor(MUTED);
        silentCaption.setTextSize(11);
        silentCaption.setPadding(0, dp(2), 0, 0);
        silentTexts.addView(silentCaption);

        Switch silentSwitch = ruqaaView(new Switch(this));
        silentSwitch.setChecked(Notifications.alarmSilent(this));
        silentSwitch.setContentDescription("الرنة في الوضع الصامت");
        silentSwitch.setOnCheckedChangeListener(new android.widget.CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(android.widget.CompoundButton buttonView, boolean isChecked) {
                prefs.edit().putBoolean("alarm_silent", isChecked).apply();
                silentCaption.setText(isChecked
                        ? "تُسمع حتى لو كان الهاتف صامتًا أو في عدم الإزعاج"
                        : "تتبع درجة صوت الهاتف");
                applyRuqaaTree(silentCaption);
                Notifications.resetChannels(MainActivity.this);
                Notifications.scheduleNext(MainActivity.this);
                toast(isChecked ? "ستُسمع الرنة في الوضع الصامت" : "ستتبع الرنة درجة صوت الهاتف");
            }
        });
        silentLine.addView(silentTexts);
        silentLine.addView(silentSwitch);
        card.addView(silentLine);

        // «الصامت بعد الأذان»: يحوّل الهاتف للصامت عند الأذان لمدة يختارها المستخدم ثم يعيد الصوت
        LinearLayout muteLine = new LinearLayout(this);
        muteLine.setOrientation(LinearLayout.HORIZONTAL);
        muteLine.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        muteLine.setGravity(Gravity.CENTER_VERTICAL);
        muteLine.setPadding(0, dp(12), 0, 0);

        LinearLayout muteTexts = new LinearLayout(this);
        muteTexts.setOrientation(LinearLayout.VERTICAL);
        muteTexts.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView muteTitle = ruqaaView(new TextView(this));
        muteTitle.setText("الصامت بعد الأذان");
        muteTitle.setTextColor(TEXT);
        muteTitle.setTextSize(14);
        muteTexts.addView(muteTitle);
        final TextView muteCaption = ruqaaView(new TextView(this));
        muteCaption.setTextColor(MUTED);
        muteCaption.setTextSize(11);
        muteCaption.setPadding(0, dp(2), 0, 0);
        muteTexts.addView(muteCaption);
        muteLine.addView(muteTexts);

        final Switch muteSwitch = ruqaaView(new Switch(this));
        muteSwitch.setChecked(SilentMode.enabled(this));
        muteSwitch.setContentDescription("الصامت بعد الأذان");
        muteLine.addView(muteSwitch);
        card.addView(muteLine);

        final LinearLayout mutePill = new LinearLayout(this);
        mutePill.setOrientation(LinearLayout.HORIZONTAL);
        mutePill.setGravity(Gravity.CENTER_VERTICAL);
        mutePill.setMinimumHeight(dp(46));

        final ImageView muteMinus = stepArrow(false, "إنقاص دقائق الصامت بعد الأذان");

        final TextView muteVal = ruqaaView(new TextView(this));
        muteVal.setTextSize(14);
        muteVal.setGravity(Gravity.CENTER);
        muteVal.setSingleLine(true);
        muteVal.setClickable(true);
        muteVal.setFocusable(true);
        muteVal.setMinHeight(dp(46));
        muteVal.setContentDescription("تعديل دقائق الصامت بعد الأذان");

        final ImageView mutePlus = stepArrow(true, "زيادة دقائق الصامت بعد الأذان");

        final boolean muteRtl = "ar".equals(appLanguage);
        mutePill.addView(muteRtl ? mutePlus : muteMinus,
                new LinearLayout.LayoutParams(dp(58), ViewGroup.LayoutParams.MATCH_PARENT));
        mutePill.addView(muteVal, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        mutePill.addView(muteRtl ? muteMinus : mutePlus,
                new LinearLayout.LayoutParams(dp(58), ViewGroup.LayoutParams.MATCH_PARENT));
        card.addView(mutePill, lpTop(dp(8)));

        final Runnable updateMuteUi = new Runnable() {
            @Override
            public void run() {
                int m = SilentMode.minutes(MainActivity.this);
                boolean on = SilentMode.enabled(MainActivity.this);
                int fg = PRIMARY;
                muteMinus.setBackground(ripple(Color.TRANSPARENT, 20, 0, 0));
                muteVal.setBackground(ripple(Color.TRANSPARENT, 20, 0, 0));
                mutePlus.setBackground(ripple(Color.TRANSPARENT, 20, 0, 0));
                muteMinus.setColorFilter(fg, android.graphics.PorterDuff.Mode.SRC_IN);
                muteVal.setTextColor(fg);
                mutePlus.setColorFilter(fg, android.graphics.PorterDuff.Mode.SRC_IN);
                muteMinus.setEnabled(m > SilentMode.MIN_MINUTES);
                muteMinus.setAlpha(m > SilentMode.MIN_MINUTES ? 1f : 0.35f);
                mutePlus.setEnabled(m < SilentMode.MAX_MINUTES);
                mutePlus.setAlpha(m < SilentMode.MAX_MINUTES ? 1f : 0.35f);
                muteVal.setText(muteValueLabel(m));
                muteCaption.setText(muteCaptionLabel(m, on));
                applyRuqaaTree(muteVal);
                applyRuqaaTree(muteCaption);
            }
        };
        updateMuteUi.run();

        muteSwitch.setOnCheckedChangeListener(new android.widget.CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(android.widget.CompoundButton buttonView, boolean isChecked) {
                SilentMode.setEnabled(MainActivity.this, isChecked);
                if (isChecked) {
                    if (!SilentMode.canChange(MainActivity.this)) {
                        try {
                            startActivity(new Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS));
                            toast("اسمح للتطبيق ثم ارجع — يُضبط تلقائيًا");
                        } catch (Exception e) {
                            toast("الإعدادات ← الإشعارات ← عدم الإزعاج ← الصلاحيات");
                        }
                    }
                    toast(muteOnToast(SilentMode.minutes(MainActivity.this)));
                } else {
                    SilentMode.forceRestore(MainActivity.this);
                    toast("أُلغي الصامت التلقائي بعد الأذان");
                }
                updateMuteUi.run();
            }
        });
        muteMinus.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                stepMuteMinutes(-1, updateMuteUi);
            }
        });
        muteMinus.setOnLongClickListener(new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View v) {
                stepMuteMinutes(-5, updateMuteUi);
                return true;
            }
        });
        mutePlus.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                stepMuteMinutes(1, updateMuteUi);
            }
        });
        mutePlus.setOnLongClickListener(new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View v) {
                stepMuteMinutes(5, updateMuteUi);
                return true;
            }
        });
        muteVal.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                editMuteMinutes(updateMuteUi);
            }
        });

        // تنبيه قبل الأذان بدقائق (زر واحد فيه + و - لضبط الدقائق من 0 إلى 60)
        TextView preTitle = ruqaaView(new TextView(this));
        preTitle.setText("تنبيه قبل الأذان");
        preTitle.setTextColor(TEXT);
        preTitle.setTextSize(14);
        preTitle.setPadding(0, dp(12), 0, 0);
        card.addView(preTitle);

        final TextView preCaption = ruqaaView(new TextView(this));
        preCaption.setTextColor(MUTED);
        preCaption.setTextSize(11);
        preCaption.setPadding(0, dp(2), 0, 0);
        card.addView(preCaption);

        final LinearLayout prePill = new LinearLayout(this);
        prePill.setOrientation(LinearLayout.HORIZONTAL);
        prePill.setGravity(Gravity.CENTER_VERTICAL);
        prePill.setMinimumHeight(dp(46));

        final ImageView preMinus = stepArrow(false, "إنقاص دقائق التنبيه");

        final TextView preVal = ruqaaView(new TextView(this));
        preVal.setTextSize(14);
        preVal.setGravity(Gravity.CENTER);
        preVal.setSingleLine(true);
        preVal.setClickable(true);
        preVal.setFocusable(true);
        preVal.setMinHeight(dp(46));
        preVal.setContentDescription("تعديل دقائق التنبيه قبل الأذان");

        final ImageView prePlus = stepArrow(true, "زيادة دقائق التنبيه");

        boolean rtl = "ar".equals(appLanguage);
        prePill.addView(rtl ? prePlus : preMinus,
                new LinearLayout.LayoutParams(dp(58), ViewGroup.LayoutParams.MATCH_PARENT));
        prePill.addView(preVal, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        prePill.addView(rtl ? preMinus : prePlus,
                new LinearLayout.LayoutParams(dp(58), ViewGroup.LayoutParams.MATCH_PARENT));
        card.addView(prePill, lpTop(dp(8)));

        final Runnable updatePreUi = new Runnable() {
            @Override
            public void run() {
                int m = Notifications.preMinutes(MainActivity.this);
                int fg = PRIMARY;
                preMinus.setBackground(ripple(Color.TRANSPARENT, 20, 0, 0));
                preVal.setBackground(ripple(Color.TRANSPARENT, 20, 0, 0));
                prePlus.setBackground(ripple(Color.TRANSPARENT, 20, 0, 0));
                preMinus.setColorFilter(fg, android.graphics.PorterDuff.Mode.SRC_IN);
                preVal.setTextColor(fg);
                prePlus.setColorFilter(fg, android.graphics.PorterDuff.Mode.SRC_IN);
                preMinus.setEnabled(m > 0);
                preMinus.setAlpha(m > 0 ? 1f : 0.35f);
                prePlus.setEnabled(m < 60);
                prePlus.setAlpha(m < 60 ? 1f : 0.35f);
                preVal.setText(preValueLabel(m));
                preCaption.setText(preCaptionLabel(m));
                applyRuqaaTree(preVal);
                applyRuqaaTree(preCaption);
            }
        };
        updatePreUi.run();

        preMinus.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                stepPreMinutes(-1, updatePreUi);
            }
        });
        preMinus.setOnLongClickListener(new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View v) {
                stepPreMinutes(-5, updatePreUi);
                return true;
            }
        });
        prePlus.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                stepPreMinutes(1, updatePreUi);
            }
        });
        prePlus.setOnLongClickListener(new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View v) {
                stepPreMinutes(5, updatePreUi);
                return true;
            }
        });
        preVal.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                editPreMinutes(updatePreUi);
            }
        });

        // اختيار الرنة: رنة قصيرة، أو التكبيرتان، أو الأذان الكامل — كل واحدة تُختبر وحدها
        TextView toneTitle = ruqaaView(new TextView(this));
        toneTitle.setText("الرنة");
        toneTitle.setTextColor(TEXT);
        toneTitle.setTextSize(14);
        toneTitle.setPadding(0, dp(12), 0, 0);
        card.addView(toneTitle);

        final String[] toneKeys = {ToneService.RING, ToneService.TAKBIR, ToneService.ADHAN};
        final String[] toneNames = {"رنة قصيرة", "التكبيرتان", "الأذان الكامل"};
        final String[] toneCaps = {"رنة قصيرة (ثانيتان)", "التكبيرتان (13 ثانية)",
                "الأذان الكامل (2:16)"};

        final TextView toneCaption = ruqaaView(new TextView(this));
        toneCaption.setText(toneCaps[toneIndex(toneKeys, Notifications.toneChoice(this))]);
        toneCaption.setTextColor(MUTED);
        toneCaption.setTextSize(11);
        toneCaption.setPadding(0, dp(2), 0, 0);
        card.addView(toneCaption);

        LinearLayout toneRow = new LinearLayout(this);
        toneRow.setOrientation(LinearLayout.HORIZONTAL);
        toneRow.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        toneRow.setPadding(0, dp(8), 0, 0);

        final Button[] toneBtns = new Button[3];
        for (int k = 0; k < toneKeys.length; k++) {
            final int which = k;
            Button b = ruqaaView(new Button(this));
            b.setText(toneNames[k]);
            b.setTextSize(12);
            b.setSingleLine(true);
            b.setAllCaps(false);
            b.setPadding(dp(2), dp(10), dp(2), dp(10));
            toneBtns[k] = b;
            b.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    Notifications.setToneChoice(MainActivity.this, toneKeys[which]);
                    styleToneButtons(toneBtns, which);
                    toneCaption.setText(toneCaps[which]);
                    applyRuqaaTree(toneCaption);
                    Notifications.resetChannels(MainActivity.this);
                    Notifications.scheduleNext(MainActivity.this);
                    ToneService.start(MainActivity.this, toneKeys[which]);
                    toast("الرنة: " + toneNames[which]);
                }
            });
            LinearLayout.LayoutParams lpBtn = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lpBtn.setMarginStart(k == 0 ? 0 : dp(5));
            toneRow.addView(b, lpBtn);
        }
        styleToneButtons(toneBtns, toneIndex(toneKeys, Notifications.toneChoice(this)));
        card.addView(toneRow);

        LinearLayout dndRow = new LinearLayout(this);
        dndRow.setOrientation(LinearLayout.HORIZONTAL);
        dndRow.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        dndRow.setPadding(0, dp(8), 0, 0);

        Button dndBtn = ruqaaView(new Button(this));
        dndBtn.setText(Notifications.canBypassDnd(this) ? "تجاوز عدم الإزعاج ✓" : "السماح بتجاوز عدم الإزعاج");
        dndBtn.setTextSize(13);
        dndBtn.setAllCaps(false);
        dndBtn.setTextColor(PRIMARY);
        dndBtn.setBackground(ripple(Color.TRANSPARENT, 14, 1, PRIMARY));
        dndBtn.setPadding(dp(10), dp(10), dp(10), dp(10));
        dndBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (Notifications.canBypassDnd(MainActivity.this)) {
                    toast("مسموح: التنبيه يظهر ويتجاوز عدم الإزعاج");
                    return;
                }
                try {
                    startActivity(new Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS));
                    toast("اسمح للتطبيق ثم ارجع — يُضبط تلقائيًا");
                } catch (Exception e) {
                    toast("الإعدادات ← الإشعارات ← عدم الإزعاج ← الصلاحيات");
                }
            }
        });
        dndRow.addView(dndBtn, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        card.addView(dndRow);

        // الأذان لكل صلاة من الصلوات الخمس
        TextView perTitle = ruqaaView(new TextView(this));
        perTitle.setText("الأذان لكل صلاة");
        perTitle.setTextColor(TEXT);
        perTitle.setTextSize(14);
        perTitle.setPadding(0, dp(12), 0, 0);
        card.addView(perTitle);

        TextView perCaption = ruqaaView(new TextView(this));
        perCaption.setText("الصلوات الخمس فقط — الشروق بلا أذان");
        perCaption.setTextColor(MUTED);
        perCaption.setTextSize(11);
        perCaption.setPadding(0, dp(2), 0, 0);
        card.addView(perCaption);

        final int[] pIdx = {0, 2, 3, 4, 5};
        final String[] pNames = {"الفجر", "الظهر", "العصر", "المغرب", "العشاء"};
        for (int k = 0; k < pIdx.length; k++) {
            final int prayer = pIdx[k];
            final String pName = pNames[k];
            LinearLayout prow = new LinearLayout(this);
            prow.setOrientation(LinearLayout.HORIZONTAL);
            prow.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
            prow.setGravity(Gravity.CENTER_VERTICAL);
            prow.setPadding(0, dp(6), 0, 0);

            TextView plabel = ruqaaView(new TextView(this));
            plabel.setText(pName);
            plabel.setTextColor(TEXT);
            plabel.setTextSize(13);
            plabel.setLayoutParams(new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            prow.addView(plabel);

            Switch pswitch = ruqaaView(new Switch(this));
            pswitch.setChecked(Notifications.alertOn(this, prayer));
            pswitch.setContentDescription("أذان " + pName);
            pswitch.setOnCheckedChangeListener(new android.widget.CompoundButton.OnCheckedChangeListener() {
                @Override
                public void onCheckedChanged(android.widget.CompoundButton buttonView, boolean isChecked) {
                    Notifications.setAlertOn(MainActivity.this, prayer, isChecked);
                    Notifications.scheduleNext(MainActivity.this);
                    toast(isChecked ? "سيُؤذَّن لصلاة " + pName : "أُوقف أذان " + pName);
                }
            });
            prow.addView(pswitch);
            card.addView(prow);
        }

        // أزرار شاشة القفل (يحتاجها أندرويد 14+ للسماح بإشعار ملء الشاشة)
        LinearLayout lockRow = new LinearLayout(this);
        lockRow.setOrientation(LinearLayout.HORIZONTAL);
        lockRow.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        lockRow.setPadding(0, dp(10), 0, 0);

        Button lockBtn = ruqaaView(new Button(this));
        lockBtn.setText("إعدادات شاشة القفل");
        lockBtn.setTextSize(13);
        lockBtn.setAllCaps(false);
        lockBtn.setTextColor(PRIMARY);
        lockBtn.setBackground(ripple(Color.TRANSPARENT, 14, 1, PRIMARY));
        lockBtn.setPadding(dp(10), dp(10), dp(10), dp(10));
        lockBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openLockScreenSettings();
            }
        });
        lockRow.addView(lockBtn, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        boolean needFull = false;
        if (Build.VERSION.SDK_INT >= 34) {
            android.app.NotificationManager m =
                    (android.app.NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            needFull = m != null && !m.canUseFullScreenIntent();
        }
        if (needFull) {
            Button fsBtn = ruqaaView(new Button(this));
            fsBtn.setText("السماح بملء الشاشة");
            fsBtn.setTextSize(13);
            fsBtn.setAllCaps(false);
            fsBtn.setTextColor(ON_PRIMARY);
            fsBtn.setBackground(ripple(PRIMARY, 14, 0, 0));
            fsBtn.setPadding(dp(10), dp(10), dp(10), dp(10));
            fsBtn.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    openFullScreenSettings();
                }
            });
            LinearLayout.LayoutParams fsLp = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            fsLp.setMarginStart(dp(8));
            lockRow.addView(fsBtn, fsLp);
        }
        card.addView(lockRow);

        LinearLayout lockRow2 = new LinearLayout(this);
        lockRow2.setOrientation(LinearLayout.HORIZONTAL);
        lockRow2.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        lockRow2.setPadding(0, dp(8), 0, 0);

        Button appBtn = ruqaaView(new Button(this));
        appBtn.setText("إعدادات التطبيق");
        appBtn.setTextSize(13);
        appBtn.setAllCaps(false);
        appBtn.setTextColor(PRIMARY);
        appBtn.setBackground(ripple(Color.TRANSPARENT, 14, 1, PRIMARY));
        appBtn.setPadding(dp(10), dp(10), dp(10), dp(10));
        appBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openAppSettings();
            }
        });
        lockRow2.addView(appBtn, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        Button resetBtn = ruqaaView(new Button(this));
        resetBtn.setText("إصلاح شاشة القفل");
        resetBtn.setTextSize(13);
        resetBtn.setAllCaps(false);
        resetBtn.setTextColor(PRIMARY);
        resetBtn.setBackground(ripple(Color.TRANSPARENT, 14, 1, PRIMARY));
        resetBtn.setPadding(dp(10), dp(10), dp(10), dp(10));
        resetBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Notifications.resetChannels(MainActivity.this);
                Notifications.scheduleNext(MainActivity.this);
                Notifications.showOngoing(MainActivity.this);
                toast("أُعيد إنشاء قنوات التنبيه: شاشة القفل مفعّلة. أعد فتح التطبيق إن بقي الإشعار قديمًا.");
            }
        });
        LinearLayout.LayoutParams resetLp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        resetLp.setMarginStart(dp(8));
        lockRow2.addView(resetBtn, resetLp);
        card.addView(lockRow2);

        parent.addView(card, lp(dp(12)));
    }

    /** شاشة تُعرض إن كانت النسخة معدّلة أو موقّعة بمفتاح غير مفتاح المالك. */
    private void showBlocked() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        box.setGravity(Gravity.CENTER);
        box.setBackgroundColor(0xFF0B1113);
        box.setPadding(dp(28), dp(28), dp(28), dp(28));

        TextView t = ruqaaView(new TextView(this));
        t.setText("نسخة غير مرخّصة");
        t.setTextSize(22);
        t.setTextColor(0xFFFFD678);
        t.setGravity(Gravity.CENTER);
        t.setTypeface(ruqaa());
        box.addView(t);

        TextView d = ruqaaView(new TextView(this));
        d.setText("هذا التطبيق محمي بحقوق ناوي فيصل.\n"
                + "يعمل فقط إذا كان موقّعًا بمفتاح المالك؛ أي تعديل على التطبيق "
                + "أو إعادة توقيعه بمفتاح آخر يُعطّله.");
        d.setTextSize(14);
        d.setTextColor(0xFFE8F0F2);
        d.setGravity(Gravity.CENTER);
        d.setLineSpacing(0, 1.6f);
        d.setPadding(0, dp(16), 0, 0);
        box.addView(d);

        setContentView(box);
    }

    /** رقم إصدار التطبيق كما هو في البيان. */
    /** خطّ الرقعة المرفق في assets (Aref Ruqaa)، مع بديل عريض إن فشل التحميل. */
    private Typeface ruqaa() {
        if (ruqaaFace == null) {
            try {
                ruqaaFace = Typeface.createFromAsset(getAssets(), "fonts/ruqaa.ttf");
            } catch (Throwable t) {
                ruqaaFace = Typeface.create("sans-serif", Typeface.BOLD);
            }
        }
        return ruqaaFace;
    }

    /** يطبّق الخط المضمّن على جميع عناصر النص، بما فيها الأزرار ومفاتيح الإعدادات. */
    private <T extends TextView> T ruqaaView(T view) {
        view.setTypeface(ruqaa());
        return view;
    }

    private String appVersion() {
        try {
            android.content.pm.PackageInfo pi =
                    getPackageManager().getPackageInfo(getPackageName(), 0);
            long code = Build.VERSION.SDK_INT >= 28 ? pi.getLongVersionCode() : pi.versionCode;
            return pi.versionName + " (" + code + ")";
        } catch (Throwable t) {
            return "—";
        }
    }

    /** صفحة التطبيق في إعدادات النظام (الإشعارات، البدء التلقائي، البطارية). */
    private void openAppSettings() {
        try {
            startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    android.net.Uri.parse("package:" + getPackageName())));
        } catch (Throwable t) {
            toast("الإعدادات ← التطبيقات ← مواقيت الصلاة");
        }
    }

    /** إعدادات إشعارات التطبيق: إظهار المحتوى على شاشة القفل. */
    private void openLockScreenSettings() {
        try {
            Intent i;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                i = new Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName())
                        .putExtra(Settings.EXTRA_CHANNEL_ID, Notifications.alertChannelId(this));
            } else {
                i = new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName());
            }
            startActivity(i);
        } catch (Throwable t) {
            toast("الإعدادات ← التطبيقات ← مواقيت الصلاة ← الإشعارات");
        }
    }

    /** إذن إشعارات ملء الشاشة (أندرويد 14+). */
    private void openFullScreenSettings() {
        if (Build.VERSION.SDK_INT < 34) return;
        try {
            startActivity(new Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,
                    android.net.Uri.parse("package:" + getPackageName())));
        } catch (Throwable t) {
            openLockScreenSettings();
        }
    }

    private void addAdjustCard(LinearLayout parent) {
        LinearLayout card = card("الإمساك والتصحيح");

        imsakValue = settingRow(card, "دقائق الإمساك", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                editImsak();
            }
        });

        adjustValue = settingRow(card, "تصحيح المواقيت (دقائق)", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                editOffsets();
            }
        });

        Button share = ruqaaView(new Button(this));
        share.setText("مشاركة مواقيت اليوم");
        share.setTextSize(14);
        share.setAllCaps(false);
        share.setTextColor(PRIMARY);
        share.setBackground(ripple(Color.TRANSPARENT, 12, 1, PRIMARY));
        share.setPadding(dp(12), dp(10), dp(12), dp(10));
        share.setMinHeight(dp(48));
        share.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                shareToday();
            }
        });
        card.addView(share, lpTop(dp(12)));

        parent.addView(card, lp(dp(12)));
    }

    private void addCalcCard(LinearLayout parent) {
        LinearLayout card = card("طريقة حساب المواقيت");
        calcValue = settingRow(card, "الطريقة", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showCalcDialog();
            }
        });
        calcValue.setText(CalcMethods.label(this));

        calcNote = ruqaaView(new TextView(this));
        calcNote.setText(CalcMethods.note(this));
        calcNote.setTextColor(MUTED);
        calcNote.setTextSize(12);
        calcNote.setLineSpacing(dp(3), 1f);
        calcNote.setPadding(0, 0, 0, dp(8));
        card.addView(calcNote, lpTop(dp(6)));

        parent.addView(card, lp(dp(12)));
    }

    /** نافذة اختيار طريقة الحساب؛ التغيير يُعيد حساب الشاشة والتنبيهات فورًا. */
    private void showCalcDialog() {
        AlertDialog dialog = new AlertDialog.Builder(this, dialogTheme())
                .setTitle("طريقة حساب المواقيت")
                .setSingleChoiceItems(CalcMethods.NAMES, CalcMethods.get(this),
                        new DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(DialogInterface d, int which) {
                                d.dismiss();
                                if (which < 0 || which >= CalcMethods.NAMES.length) return;
                                if (which == CalcMethods.get(MainActivity.this)) return;
                                CalcMethods.set(MainActivity.this, which);
                                if (calcValue != null) calcValue.setText(CalcMethods.label(MainActivity.this));
                                if (calcNote != null) calcNote.setText(CalcMethods.note(MainActivity.this));
                                refreshAll();
                                Notifications.scheduleNext(MainActivity.this);
                                toast("طريقة الحساب: " + CalcMethods.label(MainActivity.this));
                            }
                        })
                .setNegativeButton("إلغاء", null)
                .create();
        showRuqaaDialog(dialog);
    }

    private void addAppearanceCard(LinearLayout parent) {
        LinearLayout card = card("مظهر التطبيق");
        appearanceValue = settingRow(card, "الوضع", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showAppearanceDialog();
            }
        });
        appearanceValue.setText(appearanceLabel(
                prefs.getString("appearance_mode", "system")));
        parent.addView(card, lp(dp(12)));
    }

    private void addLanguageCard(LinearLayout parent) {
        LinearLayout card = card("لغة التطبيق");
        languageValue = settingRow(card, "اللغة", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showLanguageDialog();
            }
        });
        languageValue.setText(languageLabel(appLanguage));
        parent.addView(card, lp(dp(12)));
    }

    private String languageLabel(String code) {
        if ("en".equals(code)) return "English";
        if ("fr".equals(code)) return "Français";
        return "العربية";
    }

    private void showLanguageDialog() {
        final String[] codes = {"ar", "en", "fr"};
        final String[] labels = {"العربية", "English", "Français"};
        int selected = "en".equals(appLanguage) ? 1 : "fr".equals(appLanguage) ? 2 : 0;
        AlertDialog dialog = new AlertDialog.Builder(this, dialogTheme())
                .setTitle("لغة التطبيق")
                .setSingleChoiceItems(labels, selected, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        if (which < 0 || which >= codes.length) return;
                        prefs.edit().putString("language", codes[which]).apply();
                        dialog.dismiss();
                        recreate();
                    }
                })
                .setNegativeButton("إلغاء", null)
                .create();
        showRuqaaDialog(dialog);
    }

    private String appearanceLabel(String mode) {
        if ("light".equals(mode)) return "فاتح";
        if ("dark".equals(mode)) return "داكن";
        return "حسب إعدادات الهاتف";
    }

    private void showAppearanceDialog() {
        final String[] modes = {"light", "dark", "system"};
        final String[] labels = {"فاتح", "داكن", "حسب إعدادات الهاتف"};
        String current = prefs.getString("appearance_mode", "system");
        int selected = 2;
        for (int i = 0; i < modes.length; i++) {
            if (modes[i].equals(current)) selected = i;
        }
        AlertDialog dialog = new AlertDialog.Builder(this, dialogTheme())
                .setTitle("مظهر التطبيق")
                .setSingleChoiceItems(labels, selected, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        if (which < 0 || which >= modes.length) return;
                        prefs.edit().putString("appearance_mode", modes[which]).apply();
                        dialog.dismiss();
                        recreate();
                    }
                })
                .setNegativeButton("إلغاء", null)
                .create();
        showRuqaaDialog(dialog);
    }

    private void addAbout(LinearLayout parent) {
        LinearLayout card = card("حول المواقيت");

        TextView method = ruqaaView(new TextView(this));
        method.setText("طريقة حساب الوقت الجزائرية:\n"
                + "• المذهب المالكي (العصر عند ظل المثل، لا المثلين).\n"
                + "• زاوية الفجر: 18°\n"
                + "• زاوية العشاء: 17°\n"
                + "• المنطقة الزمنية: Africa/Algiers\n"
                + "• الشروق والمغرب عند 0.833° تحت الأفق، مع احتياط: العصر +1، "
                + "المغرب +4، العشاء +1 دقيقة، وفق رزنامة وزارة الشؤون الدينية والأوقاف.");
        method.setTextColor(TEXT);
        method.setTextSize(12);
        method.setLineSpacing(0, 1.5f);
        method.setPadding(0, dp(8), 0, 0);
        card.addView(method);

        TextView note = ruqaaView(new TextView(this));
        note.setText("المواقيت تُحسب لمقر الولاية المختارة، كما في رزنامة الوزارة ومواقيت المساجد؛ "
                + "و«دقة البلدية» تحسبها لإحداثيات البلدية نفسها. قد تختلف دقيقة عن تقويم مسجدك؛ "
                + "استخدم «تصحيح المواقيت» للمطابقة. "
                + "منتصف الليل والثلث الأخير محسوبان من المغرب إلى فجر اليوم التالي. "
                + "الإشعارات تحتاج السماح بها، وقد يؤخرها توفير الطاقة إن كان مفعّلًا.");
        note.setTextColor(MUTED);
        note.setTextSize(11);
        note.setLineSpacing(0, 1.6f);
        note.setPadding(0, dp(8), 0, 0);
        card.addView(note);

        TextView ver = ruqaaView(new TextView(this));
        ver.setText("الإصدار " + appVersion());
        ver.setTextColor(ACCENT);
        ver.setTextSize(11);
        ver.setGravity(Gravity.CENTER);
        ver.setPadding(0, dp(10), 0, 0);
        card.addView(ver);

        TextView rights = ruqaaView(new TextView(this));
        rights.setText("© 2026 ناوي فيصل — جميع الحقوق محفوظة.\n"
                + "لا يجوز تعديل التطبيق أو إعادة توزيعه باسم آخر.");
        rights.setTextColor(MUTED);
        rights.setTextSize(11);
        rights.setGravity(Gravity.CENTER);
        rights.setPadding(0, dp(10), 0, 0);
        card.addView(rights);

        TextView contact = ruqaaView(new TextView(this));
        contact.setText("الاتصال بالمطور: naoui.faycal@gmail.com");
        contact.setTextColor(PRIMARY);
        contact.setTextSize(12);
        contact.setGravity(Gravity.CENTER);
        contact.setPadding(0, dp(10), 0, 0);
        contact.setClickable(true);
        contact.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                try {
                    Intent email = new Intent(Intent.ACTION_SENDTO,
                            android.net.Uri.parse("mailto:naoui.faycal@gmail.com"));
                    startActivity(email);
                } catch (Throwable t) {
                    toast("لا يوجد تطبيق بريد مثبت");
                }
            }
        });
        card.addView(contact);

        parent.addView(card, lp(dp(4)));
    }

    /** بطاقة دعم اختيارية: تفتح رابط تبرع عام في المتصفح دون أي صلاحيات إضافية. */
    private void addSupportCard(LinearLayout parent) {
        LinearLayout card = card("ادعم التطبيق");

        TextView note = ruqaaView(new TextView(this));
        note.setText("إن أحببت دعم استمرار تطوير التطبيق وصيانته، يمكنك التبرع عبر RedotPay "
                + "بالعملة الأوروبية (EUR). التبرع اختياري ولا يغيّر أي ميزة في التطبيق.");
        note.setTextColor(MUTED);
        note.setTextSize(12);
        note.setLineSpacing(0, 1.5f);
        note.setPadding(0, dp(6), 0, 0);
        card.addView(note);

        Button donate = ruqaaView(new Button(this));
        donate.setText("تبرع عبر RedotPay");
        donate.setTextSize(15);
        donate.setAllCaps(false);
        donate.setTextColor(ON_PRIMARY);
        donate.setBackground(ripple(PRIMARY, 14, 0, 0));
        donate.setPadding(dp(16), dp(12), dp(16), dp(12));
        donate.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showSupportDialog();
            }
        });
        card.addView(donate, lpTop(dp(12)));

        parent.addView(card, lp(dp(12)));
    }

    private void showSupportDialog() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        box.setPadding(dp(20), dp(8), dp(20), dp(4));

        TextView msg = ruqaaView(new TextView(this));
        msg.setText("افتح الرابط في المتصفح للتبرع بأمان عبر RedotPay بالعملة الأوروبية (EUR).");
        msg.setTextColor(TEXT);
        msg.setTextSize(13);
        msg.setLineSpacing(0, 1.5f);
        box.addView(msg);

        DonateQrView qr = new DonateQrView(this);
        qr.setContentDescription(AppLanguage.translate(appLanguage, "رمز QR للتبرع"));
        LinearLayout.LayoutParams qrLp = new LinearLayout.LayoutParams(dp(200), dp(200));
        qrLp.gravity = Gravity.CENTER_HORIZONTAL;
        qrLp.topMargin = dp(12);
        box.addView(qr, qrLp);

        TextView scan = ruqaaView(new TextView(this));
        scan.setText("أو امسح رمز QR من هاتف آخر للتبرع عبر RedotPay بالعملة الأوروبية (EUR).");
        scan.setTextColor(MUTED);
        scan.setTextSize(11);
        scan.setGravity(Gravity.CENTER);
        scan.setPadding(0, dp(6), 0, 0);
        box.addView(scan);

        final TextView link = ruqaaView(new TextView(this));
        link.setText(SUPPORT_URL);
        link.setTextColor(PRIMARY);
        link.setTextSize(12);
        link.setPadding(0, dp(10), 0, 0);
        link.setTextIsSelectable(true);
        link.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openSupportUrl();
            }
        });
        box.addView(link);

        ScrollView sc = new ScrollView(this);
        sc.addView(box);

        AlertDialog dialog = new AlertDialog.Builder(this, dialogTheme())
                .setTitle("الدعم عبر RedotPay")
                .setView(sc)
                .setPositiveButton("فتح صفحة الدفع", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int which) {
                        openSupportUrl();
                    }
                })
                .setNeutralButton("نسخ الرابط", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int which) {
                        copySupportLink();
                    }
                })
                .setNegativeButton("إغلاق", null)
                .create();
        showRuqaaDialog(dialog);
    }

    private void openSupportUrl() {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, android.net.Uri.parse(SUPPORT_URL)));
        } catch (Throwable t) {
            toast("لا يوجد متصفح مثبت");
        }
    }

    private void copySupportLink() {
        try {
            android.content.ClipboardManager cm =
                    (android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
            if (cm != null) {
                cm.setPrimaryClip(android.content.ClipData.newPlainText("RedotPay", SUPPORT_URL));
                toast("تم نسخ رابط الدعم");
            }
        } catch (Throwable t) {
            // تجاهل بصمت
        }
    }

    /** نافذة إعدادات المواقيت: الموقع والتنبيهات والإمساك والتصحيح. */
    private void showSettings() {
        ScrollView sc = new ScrollView(this);
        sc.setFillViewport(true);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        box.setPadding(dp(6), dp(4), dp(6), dp(4));

        addLocationCard(box);
        addLanguageCard(box);
        addAppearanceCard(box);
        addNotifCard(box);
        addCalcCard(box);
        addAdjustCard(box);
        addSupportCard(box);
        addAbout(box);
        sc.addView(box);

        final AlertDialog d = new AlertDialog.Builder(this, dialogTheme())
                .setTitle("إعدادات المواقيت")
                .setView(sc)
                .setPositiveButton("تم", null)
                .create();
        d.setOnDismissListener(new DialogInterface.OnDismissListener() {
            @Override
            public void onDismiss(DialogInterface dialog) {
                locationValue = null;
                imsakValue = null;
                adjustValue = null;
                appearanceValue = null;
                languageValue = null;
                calcValue = null;
                calcNote = null;
                notifSwitch = null;
            }
        });
        showRuqaaDialog(d);
        android.view.Window dw = d.getWindow();
        if (dw != null) {
            dw.setLayout(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
        }
    }

    /* ----------------------------- الصفوف ----------------------------- */

    /** صفّ فيه وقتان، كل وقت في إطاره المزخرف المستقل. */
    private void timeRow(LinearLayout parent, String key1, String label1,
                         String key2, String label2, int rowW) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);

        int tileW = (rowW - dp(12)) / 2;

        row.addView(timeTile(key1, label1, tileW), tileLp(tileW));
        if (key2 != null) {
            row.addView(timeTile(key2, label2, tileW), tileLp(tileW));
        } else {
            LinearLayout.LayoutParams empty = new LinearLayout.LayoutParams(0,
                    Math.round((rowW - dp(12)) / 2 * 126f / 635f), 1f);
            row.addView(new View(this), empty);
        }

        LinearLayout.LayoutParams lpRow = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lpRow.bottomMargin = dp(2);
        parent.addView(row, lpRow);
    }

    private LinearLayout.LayoutParams tileLp(int tileW) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0,
                Math.round(tileW * 126f / 635f), 1f);
        int half = dp(3);
        p.setMargins(half, 0, half, 0);
        return p;
    }

    /** وقت واحد داخل إطار المالك المزخرف. */
    private View timeTile(String key, String label, int tileW) {
        FrameLayout f = new FrameLayout(this);

        ImageView art = new ImageView(this);
        art.setImageResource(R.drawable.row_frame);
        art.setScaleType(ImageView.ScaleType.FIT_XY);
        f.addView(art, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout inner = new LinearLayout(this);
        inner.setOrientation(LinearLayout.HORIZONTAL);
        inner.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        inner.setGravity(Gravity.CENTER_VERTICAL);
        inner.setPadding(Math.round(tileW * 0.13f), 0, Math.round(tileW * 0.13f), 0);
        f.addView(inner, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        TextView l = ruqaaView(new TextView(this));
        l.setText(label);
        l.setTextSize(12f);
        l.setTextColor(0xFFE7F4EE);
        l.setTypeface(ruqaa());
        l.setShadowLayer(3, 0, 1, 0x88000000);
        l.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView v = ruqaaView(new TextView(this));
        v.setText("--:--");
        v.setTextSize(17);
        v.setTextColor(Color.WHITE);
        v.setTypeface(ruqaa());
        v.setFontFeatureSettings("tnum");
        v.setGravity(Gravity.END);
        v.setShadowLayer(4, 0, 1, 0x88000000);

        inner.addView(l);
        inner.addView(v);

        rowLabels.put(key, l);
        rowValues.put(key, v);
        return f;
    }

    private void divider(LinearLayout parent) {
        View d = new View(this);
        d.setBackgroundColor(STROKE);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(1));
        p.topMargin = dp(2);
        p.bottomMargin = dp(2);
        parent.addView(d, p);
    }

    private TextView settingRow(LinearLayout parent, String label, View.OnClickListener click) {
        LinearLayout line = new LinearLayout(this);
        line.setOrientation(LinearLayout.HORIZONTAL);
        line.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        line.setGravity(Gravity.CENTER_VERTICAL);
        line.setPadding(0, dp(12), 0, dp(12));
        line.setBackground(ripple(Color.TRANSPARENT, 10, 0, 0));
        line.setClickable(true);
        line.setOnClickListener(click);

        TextView l = ruqaaView(new TextView(this));
        l.setText(label);
        l.setTextColor(TEXT);
        l.setTextSize(14);
        l.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView v = ruqaaView(new TextView(this));
        v.setText("—");
        v.setTextColor(PRIMARY);
        v.setTextSize(14);
        v.setTypeface(ruqaa());
        v.setFontFeatureSettings("tnum");

        line.addView(l);
        line.addView(v);
        parent.addView(line);
        return v;
    }

    /* ----------------------------- الحساب ----------------------------- */

    /** إحداثيات الحساب: مقر الولاية (كما في رزنامة الوزارة) أو البلدية عند تفعيل الدقة. */
    private double lat() {
        if (precise() && commune >= 0 && commune < Communes.LAT.length) return Communes.LAT[commune];
        return Wilayas.LAT[wilaya];
    }

    private double lon() {
        if (precise() && commune >= 0 && commune < Communes.LON.length) return Communes.LON[commune];
        return Wilayas.LON[wilaya];
    }

    private boolean precise() {
        return prefs.getBoolean("precise", false);
    }

    private static double tz() {
        return java.util.TimeZone.getDefault().getOffset(System.currentTimeMillis()) / 3600000.0;
    }

    private int[] offsets() {
        int[] o = new int[6];
        for (int i = 0; i < 6; i++) o[i] = prefs.getInt("off_" + i, 0);
        return o;
    }

    private double[] display(double[] raw) {
        int[] o = offsets();
        double[] r = new double[6];
        for (int i = 0; i < 6; i++) r[i] = PrayerCalc.fixHour(raw[i] + o[i] / 60.0);
        return r;
    }

    private double[] timesFor(int y, int m, int d) {
        return display(CalcMethods.times(this, y, m, d, lat(), lon(), tz()));
    }

    private void refreshAll() {
        try {
            refreshAllInner();
            if (rootScroll != null) applyRuqaaTree(rootScroll);
            refreshErrorShown = false;
        } catch (Throwable t) {
            if (!refreshErrorShown) {
                refreshErrorShown = true;
                toast("تعذر تحديث الشاشة: " + t);
            }
        }
    }

    private void refreshAllInner() {
        Calendar now = Calendar.getInstance();
        lastDay = now.get(Calendar.DAY_OF_MONTH);

        Calendar view = viewDate();
        int y = view.get(Calendar.YEAR), m = view.get(Calendar.MONTH) + 1,
                d = view.get(Calendar.DAY_OF_MONTH);

        double[] t = timesFor(y, m, d);
        Calendar n = (Calendar) view.clone();
        n.add(Calendar.DAY_OF_MONTH, 1);
        double fajrNext = PrayerCalc.fixHour(timesFor(n.get(Calendar.YEAR),
                n.get(Calendar.MONTH) + 1, n.get(Calendar.DAY_OF_MONTH))[0]);

        int imsakMin = prefs.getInt("imsak", 10);
        double imsak = PrayerCalc.fixHour(t[0] - imsakMin / 60.0);
        double night = 24.0 + fajrNext - t[4];
        if (night < 0) night += 24;
        double midnight = PrayerCalc.fixHour(t[4] + night / 2.0);
        double third = PrayerCalc.fixHour(t[4] + night * 2.0 / 3.0);

        setRow("imsak", imsak);
        setRow("fajr", t[0]);
        setRow("sunrise", t[1]);
        setRow("dhuhr", t[2]);
        setRow("asr", t[3]);
        setRow("maghrib", t[4]);
        setRow("isha", t[5]);
        setRow("midnight", midnight);
        setRow("third", third);

        String dayLabel = dayName(view.get(Calendar.DAY_OF_WEEK)) + " " + d + " "
                + monthName(m) + " " + y;
        dateLine.setText(dayLabel);
        hijriLine.setText(AppLanguage.translate(appLanguage, "الموافق ") + hijriDate(y, m, d));
        String shownDay = dayName(view.get(Calendar.DAY_OF_WEEK)) + " " + d + " " + monthName(m);
        if (isToday()) timesTitle.setText(AppLanguage.translate(appLanguage, "مواقيت اليوم"));
        else if ("fr".equals(appLanguage)) timesTitle.setText("Horaires du " + shownDay);
        else if ("en".equals(appLanguage)) timesTitle.setText("Prayer times · " + shownDay);
        else timesTitle.setText("مواقيت " + shownDay);
        backToday.setVisibility(isToday() ? View.GONE : View.VISIBLE);
        nextCard.setVisibility(isToday() ? View.VISIBLE : View.GONE);

        placeLine.setText(placeText());
        if (mainCompass != null) {
            double[] q = qiblaInfo();
            mainCompass.setLocation(q[2], q[0], q[1]);
        }
        if (imsakValue != null) imsakValue.setText("fr".equals(appLanguage)
                ? imsakMin + " min · " + PrayerCalc.fmt(imsak)
                : "en".equals(appLanguage) ? imsakMin + " min · " + PrayerCalc.fmt(imsak)
                : imsakMin + " د · " + PrayerCalc.fmt(imsak));

        int totalOff = 0;
        for (int o : offsets()) totalOff += Math.abs(o);
        if (adjustValue != null) adjustValue.setText(AppLanguage.translate(appLanguage,
                totalOff == 0 ? "غير معدّل" : "مخصّص"));

        if (!isToday()) {
            highlight(null);
            return;
        }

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
        if (idx >= 0) {
            at = cand[idx];
            nextNameStr = names[idx];
        } else {
            at = 24.0 + fajrNext;
            nextNameStr = "الفجر";
        }

        Calendar base = (Calendar) now.clone();
        base.set(Calendar.HOUR_OF_DAY, 0);
        base.set(Calendar.MINUTE, 0);
        base.set(Calendar.SECOND, 0);
        base.set(Calendar.MILLISECOND, 0);
        nextAt = base.getTimeInMillis() + Math.round(at * 3600000.0);

        nextName.setText(nextNameStr);
        nextTime.setText(PrayerCalc.fmt(at));
        highlight(nextNameStr);
        updateCountdown();
    }

    private void setRow(String key, double hour) {
        TextView v = rowValues.get(key);
        if (v != null) v.setText(PrayerCalc.fmt(hour));
    }

    private void highlight(String name) {
        String key = null;
        if ("الفجر".equals(name)) key = "fajr";
        else if ("الظهر".equals(name)) key = "dhuhr";
        else if ("العصر".equals(name)) key = "asr";
        else if ("المغرب".equals(name)) key = "maghrib";
        else if ("العشاء".equals(name)) key = "isha";

        for (Map.Entry<String, TextView> e : rowValues.entrySet()) {
            boolean on = e.getKey().equals(key);
            e.getValue().setTextColor(on ? 0xFFFFE08A : Color.WHITE);
            TextView l = rowLabels.get(e.getKey());
            if (l != null) {
                l.setTextColor(on ? 0xFFFFE08A : 0xFFE7F4EE);
                l.setTypeface(ruqaa());
            }
        }
    }

    private void updateCountdown() {
        if (!isToday()) return;
        long left = nextAt - System.currentTimeMillis();
        if (left <= 0) {
            refreshAll();
            return;
        }
        String duration = PrayerCalc.fmtDuration(left);
        String prayer = AppLanguage.translate(appLanguage, nextNameStr);
        if ("fr".equals(appLanguage)) countdown.setText("Temps restant " + duration + " — " + prayer);
        else if ("en".equals(appLanguage)) countdown.setText("Remaining " + duration + " — " + prayer);
        else countdown.setText("متبقٍ " + duration + " — وقت " + nextNameStr);
    }

    /** يحدّث الإشعار الدائم مرة كل دقيقة. */
    private void maybeUpdateOngoing() {
        int m = Calendar.getInstance().get(Calendar.MINUTE);
        if (m == ongoingMinute) return;
        ongoingMinute = m;
        Notifications.showOngoing(this);
    }

    private String dayName(int dow) {
        String[] d = {"", "الأحد", "الاثنين", "الثلاثاء", "الأربعاء", "الخميس", "الجمعة", "السبت"};
        return (dow >= 1 && dow <= 7) ? AppLanguage.translate(appLanguage, d[dow]) : "";
    }

    private String monthName(int m) {
        String[] n = {"", "جانفي", "فيفري", "مارس", "أفريل", "ماي", "جوان",
                "جويلية", "أوت", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر"};
        return (m >= 1 && m <= 12) ? AppLanguage.translate(appLanguage, n[m]) : "";
    }

    private String hijriDate(int y, int m, int d) {
        if ("ar".equals(appLanguage)) return HijriDate.format(y, m, d);
        int[] parts = HijriDate.parts(y, m, d);
        return parts[0] + " " + AppLanguage.translate(appLanguage, HijriDate.monthName(parts[1]))
                + " " + parts[2] + " " + AppLanguage.translate(appLanguage, "هـ");
    }

    private String prayerTimesLine(double[] times) {
        String[] names = {"الفجر", "الظهر", "العصر", "المغرب", "العشاء"};
        int[] indexes = {0, 2, 3, 4, 5};
        StringBuilder line = new StringBuilder();
        for (int i = 0; i < names.length; i++) {
            if (i > 0) line.append("  ·  ");
            line.append(AppLanguage.translate(appLanguage, names[i])).append(" ")
                    .append(PrayerCalc.fmt(times[indexes[i]]));
        }
        return line.toString();
    }

    /* --------------------------- تقليب الأيام --------------------------- */

    private View dayArrow(int res, final int delta) {
        ImageView b = new ImageView(this);
        b.setImageResource(res);
        b.setScaleType(ImageView.ScaleType.FIT_CENTER);
        b.setContentDescription(delta < 0 ? "اليوم السابق" : "اليوم التالي");
        b.setAdjustViewBounds(false);
        if (dark) b.setColorFilter(0xFF6FD8C2); // نسخة أفتح لتبقى واضحة على الخلفية الداكنة
        b.setBackground(ripple(0x1FFFFFFF, 20, 0, 0));
        b.setPadding(dp(5), dp(5), dp(5), dp(5));
        b.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Calendar cur = viewDate();
                cur.add(Calendar.DAY_OF_MONTH, delta);
                setSelected(cur.get(Calendar.YEAR), cur.get(Calendar.MONTH) + 1,
                        cur.get(Calendar.DAY_OF_MONTH));
            }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(34), dp(34));
        // إزاحة للداخل بمقدار حشوة إطار الرأس (34dp) لتقع الأسهم تحت أيقونتَي
        // الرزنامة (يمينًا) والإعدادات (يسارًا) تمامًا.
        if (delta < 0) {
            lp.setMargins(0, 0, dp(36), 0);   // سهم اليوم السابق: يمين الشاشة
        } else {
            lp.setMargins(dp(36), 0, 0, 0);   // سهم اليوم التالي: يسار الشاشة
        }
        b.setLayoutParams(lp);
        return b;
    }

    private boolean isToday() {
        return selDay == 0;
    }

    private Calendar viewDate() {
        Calendar c = Calendar.getInstance();
        if (selDay > 0) {
            c.set(selYear, selMonth - 1, selDay, 12, 0, 0);
            c.set(Calendar.MILLISECOND, 0);
        }
        return c;
    }

    private void setSelected(int y, int m, int d) {
        Calendar t = Calendar.getInstance();
        if (t.get(Calendar.YEAR) == y && t.get(Calendar.MONTH) + 1 == m
                && t.get(Calendar.DAY_OF_MONTH) == d) {
            selDay = 0;
        } else {
            selYear = y;
            selMonth = m;
            selDay = d;
        }
        persistBrowseDate();
        refreshAll();
    }

    /** يحفظ اليوم المعروض حتى لا يضيع عند إغلاق التطبيق والعودة إليه في نفس اليوم. */
    private void persistBrowseDate() {
        if (prefs == null) return;
        prefs.edit()
                .putInt("browseY", selDay > 0 ? selYear : 0)
                .putInt("browseM", selDay > 0 ? selMonth : 0)
                .putInt("browseD", selDay > 0 ? selDay : 0)
                .putLong("browseAt", System.currentTimeMillis())
                .apply();
    }

    private void restoreBrowseDate() {
        selYear = selMonth = selDay = 0;
        int y = prefs.getInt("browseY", 0), m = prefs.getInt("browseM", 0),
                d = prefs.getInt("browseD", 0);
        long at = prefs.getLong("browseAt", 0);
        if (d <= 0 || !sameDay(at, System.currentTimeMillis()) || !validDate(y, m, d)) {
            prefs.edit().remove("browseY").remove("browseM").remove("browseD")
                    .remove("browseAt").apply();
            return;
        }
        selYear = y;
        selMonth = m;
        selDay = d;
    }

    private static boolean sameDay(long a, long b) {
        Calendar ca = Calendar.getInstance();
        ca.setTimeInMillis(a);
        Calendar cb = Calendar.getInstance();
        cb.setTimeInMillis(b);
        return ca.get(Calendar.YEAR) == cb.get(Calendar.YEAR)
                && ca.get(Calendar.DAY_OF_YEAR) == cb.get(Calendar.DAY_OF_YEAR);
    }

    private boolean validDate(int y, int m, int d) {
        if (y < 2000 || y > 2100 || m < 1 || m > 12 || d < 1) return false;
        Calendar c = Calendar.getInstance();
        c.set(y, m - 1, 1);
        return d <= c.getActualMaximum(Calendar.DAY_OF_MONTH);
    }

    private void selectDate(int y, int m, int d) {
        setSelected(y, m, d);
        Calendar c = viewDate();
        toast(selDay == 0
                ? "مواقيت اليوم"
                : "فتحنا مواقيت " + dayName(c.get(Calendar.DAY_OF_WEEK)) + " "
                + c.get(Calendar.DAY_OF_MONTH) + " " + monthName(c.get(Calendar.MONTH) + 1));
        if (rootScroll != null) {
            rootScroll.post(new Runnable() {
                @Override
                public void run() {
                    rootScroll.fullScroll(View.FOCUS_UP);
                }
            });
        }
    }

    /* --------------------------- الرزنامة --------------------------- */

    private int calYear, calMonth;
    private LinearLayout calBox;
    private AlertDialog calDialog;
    private ScrollView calScroll;
    private View calRow;

    private void showCalendar() {
        Calendar v = viewDate();
        calYear = v.get(Calendar.YEAR);
        calMonth = v.get(Calendar.MONTH) + 1;

        ScrollView sc = new ScrollView(this);
        sc.setFillViewport(true);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        box.setPadding(dp(10), dp(2), dp(10), dp(4));
        sc.addView(box);

        final AlertDialog d = new AlertDialog.Builder(this, dialogTheme())
                .setTitle("رزنامة المواقيت")
                .setView(sc)
                .setPositiveButton("تم", null)
                .create();

        calBox = box;
        calScroll = sc;
        calDialog = d;
        calRow = null;
        fillCalendar(box, d);
        showRuqaaDialog(d);
    }

    /** اختيار يوم من الرزنامة مع البقاء داخل الرزنامة (بلا إغلاق). */
    private void calSelect(int y, int m, int d) {
        calSelect(y, m, d, true);
    }

    private void calSelect(int y, int m, int d, final boolean showTop) {
        setSelected(y, m, d);
        Calendar c = viewDate();
        calYear = c.get(Calendar.YEAR);
        calMonth = c.get(Calendar.MONTH) + 1;
        handler.post(new Runnable() {
            @Override
            public void run() {
                renderCalendar(showTop);
            }
        });
    }

    /** يعيد بناء محتوى الرزنامة بعد تغيير اليوم. */
    private void renderCalendar(final boolean showTop) {
        if (calBox == null || calDialog == null) return;
        fillCalendar(calBox, calDialog);
        if (calScroll == null) return;
        calScroll.post(new Runnable() {
            @Override
            public void run() {
                if (showTop) {
                    calScroll.fullScroll(View.FOCUS_UP);
                } else if (calRow != null) {
                    int top = calRow.getTop() - dp(70);
                    calScroll.smoothScrollTo(0, Math.max(0, top));
                }
            }
        });
    }

    private Button dayStep(String label, final int delta) {
        Button b = ruqaaView(new Button(this));
        b.setText(label);
        b.setTextSize(11);
        b.setAllCaps(false);
        b.setTextColor(PRIMARY);
        b.setBackground(ripple(Color.TRANSPARENT, 10, 0, 0));
        b.setPadding(dp(6), dp(2), dp(6), dp(2));
        b.setMinWidth(0);
        b.setMinHeight(0);
        b.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Calendar c = viewDate();
                c.add(Calendar.DAY_OF_MONTH, delta);
                calSelect(c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1,
                        c.get(Calendar.DAY_OF_MONTH));
            }
        });
        return b;
    }

    /** شريط اليوم المحدد: التاريخ ومواقيته، مع سهْمَي تقليب اليوم. */
    private void addSelectedStrip(LinearLayout box) {
        Calendar sv = viewDate();
        int y = sv.get(Calendar.YEAR), m = sv.get(Calendar.MONTH) + 1,
                d = sv.get(Calendar.DAY_OF_MONTH);
        double[] t = timesFor(y, m, d);

        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setBackground(ripple(dark ? 0xFF17323A : 0xFFE6F2F1, 12, 0, 0));
        wrap.setPadding(dp(8), dp(6), dp(8), dp(7));

        LinearLayout nav = new LinearLayout(this);
        nav.setOrientation(LinearLayout.HORIZONTAL);
        nav.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        nav.setGravity(Gravity.CENTER_VERTICAL);
        nav.addView(dayStep("السابق ›", -1));

        TextView name = ruqaaView(new TextView(this));
        String todayPrefix = isToday() ? ("fr".equals(appLanguage) ? "Aujourd’hui — "
                : "en".equals(appLanguage) ? "Today — " : "اليوم — ") : "";
        name.setText(todayPrefix + dayName(sv.get(Calendar.DAY_OF_WEEK))
                + " " + d + " " + monthName(m) + " " + y);
        name.setTextColor(ACCENT);
        name.setTextSize(12.5f);
        name.setGravity(Gravity.CENTER);
        name.setTypeface(ruqaa());
        name.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        nav.addView(name);
        nav.addView(dayStep("‹ التالي", 1));
        wrap.addView(nav);

        TextView hdate = ruqaaView(new TextView(this));
        hdate.setText(hijriDate(y, m, d));
        hdate.setTextColor(ACCENT);
        hdate.setTextSize(10.5f);
        hdate.setGravity(Gravity.CENTER);
        hdate.setPadding(0, dp(1), 0, 0);
        wrap.addView(hdate);

        TextView times = ruqaaView(new TextView(this));
        times.setText(prayerTimesLine(t));
        times.setTextColor(TEXT);
        times.setTextSize(11.5f);
        times.setGravity(Gravity.CENTER);
        times.setFontFeatureSettings("tnum");
        times.setPadding(0, dp(3), 0, 0);
        wrap.addView(times);

        LinearLayout holder = new LinearLayout(this);
        holder.setPadding(0, dp(6), 0, dp(2));
        holder.addView(wrap, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        box.addView(holder);
        applyRuqaaTree(box);
    }

    private void fillCalendar(final LinearLayout box, final AlertDialog d) {
        box.removeAllViews();
        calRow = null;

        Calendar today = Calendar.getInstance();
        Calendar shown = viewDate();
        boolean sameMonth = shown.get(Calendar.YEAR) == calYear
                && shown.get(Calendar.MONTH) + 1 == calMonth;

        // شريط الشهر
        LinearLayout nav = new LinearLayout(this);
        nav.setOrientation(LinearLayout.HORIZONTAL);
        nav.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        nav.setGravity(Gravity.CENTER_VERTICAL);
        nav.addView(monthBtn("الشهر السابق", -1, box, d));

        TextView ttl = ruqaaView(new TextView(this));
        int[] hmParts = HijriDate.parts(calYear, calMonth, 15);
        String greg = monthName(calMonth) + " " + calYear;
        String hij = hmParts[1] == 0 ? ""
                : AppLanguage.translate(appLanguage, HijriDate.monthName(hmParts[1])) + " "
                + hmParts[2] + AppLanguage.translate(appLanguage, "هـ");
        android.text.SpannableStringBuilder ttlSpan =
                new android.text.SpannableStringBuilder(greg);
        if (!hij.isEmpty()) {
            int st = ttlSpan.length();
            ttlSpan.append("\n").append(hij);
            ttlSpan.setSpan(new android.text.style.RelativeSizeSpan(0.66f),
                    st + 1, ttlSpan.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            ttlSpan.setSpan(new android.text.style.ForegroundColorSpan(ACCENT),
                    st + 1, ttlSpan.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        ttl.setText(ttlSpan);
        ttl.setTextColor(TEXT);
        ttl.setTextSize(16);
        ttl.setTypeface(ruqaa());
        ttl.setGravity(Gravity.CENTER);
        ttl.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        nav.addView(ttl);
        nav.addView(monthBtn("الشهر التالي", 1, box, d));
        box.addView(nav);

        Button todayBtn = ruqaaView(new Button(this));
        todayBtn.setText("اليوم");
        todayBtn.setTextSize(12);
        todayBtn.setAllCaps(false);
        todayBtn.setTextColor(PRIMARY);
        todayBtn.setBackground(ripple(Color.TRANSPARENT, 10, 1, PRIMARY));
        todayBtn.setPadding(dp(12), dp(5), dp(12), dp(5));
        todayBtn.setMinHeight(0);
        todayBtn.setMinWidth(0);
        todayBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Calendar now = Calendar.getInstance();
                calSelect(now.get(Calendar.YEAR), now.get(Calendar.MONTH) + 1,
                        now.get(Calendar.DAY_OF_MONTH));
            }
        });
        LinearLayout todayRow = new LinearLayout(this);
        todayRow.setGravity(Gravity.CENTER);
        todayRow.setPadding(0, dp(6), 0, dp(4));
        todayRow.addView(todayBtn);
        box.addView(todayRow);

        addSelectedStrip(box);

        // أيام الأسبوع
        String[] dow = {"الأحد", "الاثنين", "الثلاثاء", "الأربعاء", "الخميس", "الجمعة", "السبت"};
        LinearLayout weekHead = new LinearLayout(this);
        weekHead.setOrientation(LinearLayout.HORIZONTAL);
        weekHead.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        for (int i = 0; i < dow.length; i++) {
            TextView t = ruqaaView(new TextView(this));
            t.setText(dow[i]);
            t.setTextSize(8.5f);
            t.setTextColor(MUTED);
            t.setGravity(Gravity.CENTER);
            t.setLayoutParams(new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            weekHead.addView(t);
        }
        box.addView(weekHead);

        // شبكة الشهر
        Calendar first = Calendar.getInstance();
        first.set(calYear, calMonth - 1, 1);
        int startDow = first.get(Calendar.DAY_OF_WEEK); // 1 = الأحد
        int days = first.getActualMaximum(Calendar.DAY_OF_MONTH);

        LinearLayout week = newWeek();
        for (int i = 1; i < startDow; i++) week.addView(blankCell());
        int col = startDow - 1;
        for (int day = 1; day <= days; day++) {
            final int fd = day;
            boolean sel = sameMonth && shown.get(Calendar.DAY_OF_MONTH) == day;
            boolean now = today.get(Calendar.YEAR) == calYear
                    && today.get(Calendar.MONTH) + 1 == calMonth
                    && today.get(Calendar.DAY_OF_MONTH) == day;
            int[] hp = HijriDate.parts(calYear, calMonth, day);
            TextView cell = calCell(String.valueOf(day),
                    hp[0] > 0 ? String.valueOf(hp[0]) : "", sel, now);
            cell.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    try {
                        calSelect(calYear, calMonth, fd);
                    } catch (Throwable t) {
                        toast("تعذر فتح اليوم: " + t);
                    }
                }
            });
            week.addView(cell);
            col++;
            if (col == 7) {
                box.addView(week);
                week = newWeek();
                col = 0;
            }
        }
        if (col > 0) {
            for (int i = col; i < 7; i++) week.addView(blankCell());
            box.addView(week);
        }

        // جدول مواقيت الشهر
        TextView pick = ruqaaView(new TextView(this));
        pick.setText("اضغط على يوم في الشبكة أو في الجدول لمعاينة مواقيته هنا، ثم «تم» للخروج");
        pick.setTextSize(10.5f);
        pick.setTextColor(MUTED);
        pick.setGravity(Gravity.CENTER);
        pick.setPadding(0, dp(12), 0, 0);
        box.addView(pick);

        LinearLayout th = new LinearLayout(this);
        th.setOrientation(LinearLayout.HORIZONTAL);
        th.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        th.setPadding(0, dp(12), 0, dp(2));
        String[] cols = {"اليوم", "الفجر", "الشروق", "الظهر", "العصر", "المغرب", "العشاء"};
        for (int i = 0; i < cols.length; i++) {
            TextView t = ruqaaView(new TextView(this));
            t.setText(cols[i]);
            t.setTextSize(9);
            t.setTextColor(ACCENT);
            t.setGravity(Gravity.CENTER);
            t.setTypeface(ruqaa());
            t.setLayoutParams(i == 0 ? dayColParams() : timeColParams());
            th.addView(t);
        }
        box.addView(th);

        for (int day = 1; day <= days; day++) {
            final int fd = day;
            double[] t = timesFor(calYear, calMonth, day);
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
            row.setPadding(0, dp(3), 0, dp(3));
            boolean sel = sameMonth && shown.get(Calendar.DAY_OF_MONTH) == day;
            if (sel) {
                GradientDrawable g = new GradientDrawable();
                g.setColor(dark ? 0xFF17323A : 0xFFE6F2F1);
                g.setCornerRadius(dp(8));
                row.setBackground(g);
                calRow = row;
            }
            String[] vals = {String.valueOf(day), PrayerCalc.fmt(t[0]), PrayerCalc.fmt(t[1]),
                    PrayerCalc.fmt(t[2]), PrayerCalc.fmt(t[3]), PrayerCalc.fmt(t[4]),
                    PrayerCalc.fmt(t[5])};
            for (int i = 0; i < vals.length; i++) {
                TextView tv = ruqaaView(new TextView(this));
                tv.setText(vals[i]);
                tv.setTextSize(9.5f);
                tv.setTextColor(i == 0 ? MUTED : TEXT);
                tv.setGravity(Gravity.CENTER);
                tv.setFontFeatureSettings("tnum");
                tv.setLayoutParams(i == 0 ? dayColParams() : timeColParams());
                row.addView(tv);
            }
            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    try {
                        calSelect(calYear, calMonth, fd, false);
                    } catch (Throwable t) {
                        toast("تعذر فتح اليوم: " + t);
                    }
                }
            });
            box.addView(row);
        }
        applyRuqaaTree(box);
    }

    private LinearLayout newWeek() {
        LinearLayout w = new LinearLayout(this);
        w.setOrientation(LinearLayout.HORIZONTAL);
        w.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        return w;
    }

    private TextView blankCell() {
        TextView t = ruqaaView(new TextView(this));
        t.setText("");
        t.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        return t;
    }

    private TextView calCell(String text, String hijriDay, boolean selected, boolean today) {
        TextView t = ruqaaView(new TextView(this));
        android.text.SpannableStringBuilder sb =
                new android.text.SpannableStringBuilder(text);
        if (hijriDay != null && !hijriDay.isEmpty()) {
            int st = sb.length();
            sb.append("\n").append(hijriDay);
            sb.setSpan(new android.text.style.RelativeSizeSpan(0.60f),
                    st + 1, sb.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            sb.setSpan(new android.text.style.ForegroundColorSpan(
                            selected ? 0xCC04211E : ACCENT),
                    st + 1, sb.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        t.setText(sb);
        t.setTextSize(13);
        t.setGravity(Gravity.CENTER);
        t.setPadding(0, dp(5), 0, dp(5));
        t.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(dp(20));
        if (selected) {
            g.setColor(PRIMARY);
            t.setBackground(g);
            t.setTextColor(ON_PRIMARY);
            t.setTypeface(ruqaa());
        } else if (today) {
            g.setColor(Color.TRANSPARENT);
            g.setStroke(dp(1), PRIMARY);
            t.setBackground(g);
            t.setTextColor(PRIMARY);
        } else {
            t.setTextColor(TEXT);
            t.setBackground(ripple(Color.TRANSPARENT, 20, 0, 0));
        }
        return t;
    }

    private Button monthBtn(String label, final int delta,
                            final LinearLayout box, final AlertDialog d) {
        Button b = ruqaaView(new Button(this));
        b.setText(label);
        b.setTextSize(11);
        b.setAllCaps(false);
        b.setTextColor(PRIMARY);
        b.setBackground(ripple(Color.TRANSPARENT, 10, 0, 0));
        b.setPadding(dp(8), dp(5), dp(8), dp(5));
        b.setMinHeight(0);
        b.setMinWidth(0);
        b.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                calMonth += delta;
                if (calMonth < 1) {
                    calMonth = 12;
                    calYear--;
                } else if (calMonth > 12) {
                    calMonth = 1;
                    calYear++;
                }
                fillCalendar(box, d);
            }
        });
        return b;
    }

    private LinearLayout.LayoutParams dayColParams() {
        return new LinearLayout.LayoutParams(dp(30), ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    private LinearLayout.LayoutParams timeColParams() {
        return new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
    }

    /* ----------------------------- الأحداث ----------------------------- */

    @Override
    protected void onResume() {
        super.onResume();
        refreshAll();
        if (mainCompass != null) mainCompass.start();
        if (locating) startPinPulse();
        Notifications.scheduleNext(this);
        ongoingMinute = -1;
        Notifications.showOngoing(this);
        ticker = new Runnable() {
            @Override
            public void run() {
                Calendar c = Calendar.getInstance();
                if (c.get(Calendar.DAY_OF_MONTH) != lastDay) refreshAll();
                else updateCountdown();
                maybeUpdateOngoing();
                handler.postDelayed(this, 1000);
            }
        };
        handler.postDelayed(ticker, 1000);
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (mainCompass != null) mainCompass.stop();
        stopPinPulse();
        if (ticker != null) handler.removeCallbacks(ticker);
        ticker = null;
    }

    /* ----------------------------- الإعدادات ----------------------------- */

    /** زر رمزي دائري (رزنامة/إعدادات). */
    /** سهم زيادة/إنقاص من صورة المستخدم؛ السهم الأساسي يشير لليمين ويُعكس للإنقاص. */
    private ImageView stepArrow(boolean pointsRight, String desc) {
        ImageView v = new ImageView(this);
        v.setImageResource(R.drawable.ic_step_arrow);
        v.setScaleType(ImageView.ScaleType.FIT_CENTER);
        v.setScaleX(pointsRight ? 1f : -1f);
        v.setPadding(dp(18), dp(12), dp(18), dp(12));
        v.setClickable(true);
        v.setFocusable(true);
        v.setContentDescription(desc);
        return v;
    }

    /** زر أيقونة صورة واضحة (بدل الرموز النصية). */
    private ImageView imageButton(int res, String label, View.OnClickListener click) {
        ImageView b = new ImageView(this);
        b.setImageResource(res);
        b.setScaleType(ImageView.ScaleType.FIT_CENTER);
        b.setContentDescription(AppLanguage.translate(appLanguage, label));
        // بلا خلفية ظاهرة: تبقى دوائر اللمس الشفافة فقط عند الضغط
        b.setBackground(ripple(Color.TRANSPARENT, 18, 0, 0));
        b.setPadding(dp(2), dp(2), dp(2), dp(2));
        b.setOnClickListener(click);
        return b;
    }

    private TextView iconButton(String glyph, int color, View.OnClickListener click) {
        TextView b = ruqaaView(new TextView(this));
        b.setText(glyph);
        b.setTextSize(18);
        b.setTextColor(color);
        b.setGravity(Gravity.CENTER);
        b.setBackground(ripple(withAlpha(color, 0x1F), 20, 0, 0));
        b.setPadding(dp(10), 0, dp(10), 0);
        b.setOnClickListener(click);
        return b;
    }

    /** هل حُدِّد الموقع تلقائيًا (عبر الإنترنت أو GPS)؟ */
    private boolean isAutoSource() {
        String s = prefs.getString("src", "");
        return "gps".equals(s) || "net".equals(s);
    }

    /** سطر الموقع: رمز دبّوس عند تحديد الموقع تلقائيًا. */
    private String placeText() {
        return placeLabel();
    }

    private String placeLabel() {
        boolean gps = isAutoSource();
        if (commune >= 0 && commune < Communes.NAME.length) {
            if (gps) return Communes.NAME[commune];
            return Communes.NAME[commune] + " — "
                    + AppLanguage.translate(appLanguage, Wilayas.NAMES[Communes.WILAYA[commune]]);
        }
        String province = AppLanguage.translate(appLanguage, Wilayas.NAMES[wilaya]);
        if (gps) return province;
        if ("fr".equals(appLanguage)) return province + " (chef-lieu)";
        if ("en".equals(appLanguage)) return province + " (wilaya center)";
        return province + " (مقر الولاية)";
    }

    /** تطبيع الاسم العربي للبحث: إزالة التشكيل والتطويل وتوحيد الحروف. */
    private static String normAr(String s) {
        if (s == null) return "";
        s = s.replace("\u0640", "");
        StringBuilder b = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (ch >= '\u064B' && ch <= '\u0652') continue;
            if (ch == '\u0670') continue;
            switch (ch) {
                case 'أ': case 'إ': case 'آ': case '\u0671': ch = 'ا'; break;
                case 'ى': ch = 'ي'; break;
                case 'ة': ch = 'ه'; break;
                case 'ؤ': ch = 'و'; break;
                case 'ئ': ch = 'ي'; break;
                default: break;
            }
            b.append(ch);
        }
        return b.toString().trim();
    }

    private void choosePlace() {
        AlertDialog dialog = new AlertDialog.Builder(this, dialogTheme())
                .setTitle("اختر الولاية")
                .setSingleChoiceItems(Wilayas.NAMES, wilaya, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        dialog.dismiss();
                        chooseCommune(which);
                    }
                })
                .setNegativeButton("إلغاء", null)
                .create();
        showRuqaaDialog(dialog);
    }

    private void chooseCommune(final int w) {
        if (w < 0 || w >= Wilayas.NAMES.length) return;
        final int n = Communes.count(w);
        final int[] ids = new int[n];
        for (int i = 0; i < n; i++) ids[i] = Communes.at(w, i);

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(12), dp(8), dp(12), dp(4));

        final EditText search = ruqaaView(new EditText(this));
        search.setHint("ابحث باسم البلدية");
        search.setSingleLine(true);
        search.setTextSize(16);
        search.setInputType(InputType.TYPE_CLASS_TEXT);
        box.addView(search);

        final ArrayList<String> labels = new ArrayList<>();
        final ArrayList<Integer> shown = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            labels.add(Communes.NAME[ids[i]]);
            shown.add(i);
        }
        final ListView list = new ListView(this);
        final ArrayAdapter<String> adapter = new ArrayAdapter<>(this,
                android.R.layout.simple_list_item_1, labels);
        list.setAdapter(adapter);
        int h = Math.max(dp(200), getResources().getDisplayMetrics().heightPixels * 42 / 100);
        box.addView(list, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, h));

        final AlertDialog[] holder = new AlertDialog[1];
        list.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int pos, long id) {
                if (pos < 0 || pos >= shown.size()) return;
                int ci = ids[shown.get(pos)];
                prefs.edit().putInt("wilaya", w)
                        .putInt("commune", ci)
                        .putString("src", "commune")
                        .remove("lat")
                        .remove("lon")
                        .apply();
                wilaya = w;
                commune = ci;
                if (holder[0] != null) holder[0].dismiss();
                refreshAll();
                Notifications.scheduleNext(MainActivity.this);
            }
        });

        search.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}

            @Override
            public void onTextChanged(CharSequence s, int a, int b, int c) {
                String q = normAr(s.toString());
                labels.clear();
                shown.clear();
                for (int i = 0; i < n; i++) {
                    String nm = Communes.NAME[ids[i]];
                    if (q.isEmpty() || normAr(nm).contains(q)) {
                        labels.add(nm);
                        shown.add(i);
                    }
                }
                adapter.notifyDataSetChanged();
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });

        holder[0] = new AlertDialog.Builder(this, dialogTheme())
                .setTitle("بلديات " + Wilayas.NAMES[w].trim())
                .setView(box)
                .setNegativeButton("رجوع", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        choosePlace();
                    }
                })
                .create();
        showRuqaaDialog(holder[0]);
    }

    private void stepPreMinutes(int delta, Runnable updateUi) {
        int next = Notifications.preMinutes(this) + delta;
        if (next < 0) next = 0;
        if (next > 60) next = 60;
        Notifications.setPreMinutes(this, next);
        Notifications.scheduleNext(this);
        updateUi.run();
    }

    private void editPreMinutes(final Runnable updateUi) {
        final EditText input = ruqaaView(new EditText(this));
        input.setInputType(InputType.TYPE_CLASS_NUMBER);
        input.setText(String.valueOf(Notifications.preMinutes(this)));
        input.setSelectAllOnFocus(true);
        input.setContentDescription("تعديل دقائق التنبيه قبل الأذان");

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(8), dp(20), 0);
        TextView hint = ruqaaView(new TextView(this));
        hint.setText("كم دقيقة قبل الأذان؟ (0 – 60)");
        hint.setTextSize(13);
        hint.setTextColor(MUTED);
        hint.setPadding(0, 0, 0, dp(8));
        box.addView(hint);
        box.addView(input);

        AlertDialog dialog = new AlertDialog.Builder(this, dialogTheme())
                .setTitle("تنبيه قبل الأذان")
                .setView(box)
                .setNegativeButton("إلغاء", null)
                .setPositiveButton("حفظ", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        int v = parseInt(input.getText().toString(), 0);
                        if (v < 0) v = 0;
                        if (v > 60) v = 60;
                        Notifications.setPreMinutes(MainActivity.this, v);
                        Notifications.scheduleNext(MainActivity.this);
                        updateUi.run();
                    }
                })
                .create();
        showRuqaaDialog(dialog);
    }

    private String preValueLabel(int m) {
        if (m <= 0) return "مغلق";
        if ("ar".equals(appLanguage)) return m + " د";
        return m + " min";
    }

    private String muteValueLabel(int m) {
        if ("ar".equals(appLanguage)) return m + " د";
        return m + " min";
    }

    private String muteCaptionLabel(int m, boolean on) {
        if (!on) {
            if ("fr".equals(appLanguage)) return "Désactivé — pas de passage automatique en silencieux";
            if ("en".equals(appLanguage)) return "Off — no automatic silent mode";
            return "مغلق — لا تحويل تلقائي إلى الصامت";
        }
        if ("fr".equals(appLanguage)) {
            return "Passe en silencieux à l’adhan pendant " + m + (m == 1 ? " minute" : " minutes");
        }
        if ("en".equals(appLanguage)) {
            return "Goes silent at the adhan for " + m + (m == 1 ? " minute" : " minutes");
        }
        if (m == 1) return "يصبح الهاتف صامتًا عند الأذان لدقيقة واحدة";
        if (m == 2) return "يصبح الهاتف صامتًا عند الأذان لدقيقتين";
        if (m <= 10) return "يصبح الهاتف صامتًا عند الأذان لمدة " + m + " دقائق";
        return "يصبح الهاتف صامتًا عند الأذان لمدة " + m + " دقيقة";
    }

    private String muteOnToast(int m) {
        if ("fr".equals(appLanguage)) return "Mode silencieux activé à l’adhan pendant " + m + " min";
        if ("en".equals(appLanguage)) return "Phone will go silent at the adhan for " + m + " min";
        return "سيصبح الهاتف صامتًا عند الأذان لمدة " + m + " دقيقة";
    }

    private void stepMuteMinutes(int delta, Runnable updateUi) {
        int next = SilentMode.minutes(this) + delta;
        if (next < SilentMode.MIN_MINUTES) next = SilentMode.MIN_MINUTES;
        if (next > SilentMode.MAX_MINUTES) next = SilentMode.MAX_MINUTES;
        SilentMode.setMinutes(this, next);
        updateUi.run();
    }

    private void editMuteMinutes(final Runnable updateUi) {
        final EditText input = ruqaaView(new EditText(this));
        input.setInputType(InputType.TYPE_CLASS_NUMBER);
        input.setText(String.valueOf(SilentMode.minutes(this)));
        input.setSelectAllOnFocus(true);
        input.setContentDescription("تعديل دقائق الصامت بعد الأذان");

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(8), dp(20), 0);
        TextView hint = ruqaaView(new TextView(this));
        hint.setText("كم دقيقة يبقى الهاتف صامتًا بعد الأذان؟ (1 – 120)");
        hint.setTextSize(13);
        hint.setTextColor(MUTED);
        hint.setPadding(0, 0, 0, dp(8));
        box.addView(hint);
        box.addView(input);

        AlertDialog dialog = new AlertDialog.Builder(this, dialogTheme())
                .setTitle("مدة الصامت بعد الأذان")
                .setView(box)
                .setNegativeButton("إلغاء", null)
                .setPositiveButton("حفظ", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        int v = parseInt(input.getText().toString(), SilentMode.minutes(MainActivity.this));
                        if (v < SilentMode.MIN_MINUTES) v = SilentMode.MIN_MINUTES;
                        if (v > SilentMode.MAX_MINUTES) v = SilentMode.MAX_MINUTES;
                        SilentMode.setMinutes(MainActivity.this, v);
                        updateUi.run();
                    }
                })
                .create();
        showRuqaaDialog(dialog);
    }

    private String preCaptionLabel(int m) {
        if (m <= 0) return "مغلق — لا تنبيه قبل الأذان";
        if ("fr".equals(appLanguage)) {
            return m == 1 ? "1 minute avant l’adhan" : m + " minutes avant l’adhan";
        }
        if ("en".equals(appLanguage)) {
            return m == 1 ? "1 minute before the adhan" : m + " minutes before the adhan";
        }
        if (m == 1) return "قبل الأذان بدقيقة واحدة";
        if (m == 2) return "قبل الأذان بدقيقتين";
        if (m <= 10) return "قبل الأذان بـ " + m + " دقائق";
        return "قبل الأذان بـ " + m + " دقيقة";
    }

    private void editImsak() {
        final EditText input = ruqaaView(new EditText(this));
        input.setInputType(InputType.TYPE_CLASS_NUMBER);
        input.setText(String.valueOf(prefs.getInt("imsak", 10)));
        input.setSelectAllOnFocus(true);
        input.setContentDescription("دقائق الإمساك قبل الفجر");

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(8), dp(20), 0);
        TextView hint = ruqaaView(new TextView(this));
        hint.setText("كم دقيقة قبل الفجر يبدأ الإمساك؟ (0 – 60)");
        hint.setTextSize(13);
        hint.setTextColor(MUTED);
        hint.setPadding(0, 0, 0, dp(8));
        box.addView(hint);
        box.addView(input);

        AlertDialog dialog = new AlertDialog.Builder(this, dialogTheme())
                .setTitle("دقائق الإمساك")
                .setView(box)
                .setNegativeButton("إلغاء", null)
                .setPositiveButton("حفظ", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        int v = parseInt(input.getText().toString(), 10);
                        if (v < 0) v = 0;
                        if (v > 60) v = 60;
                        prefs.edit().putInt("imsak", v).apply();
                        refreshAll();
                    }
                })
                .create();
        showRuqaaDialog(dialog);
    }

    private void editOffsets() {
        final EditText[] inputs = new EditText[6];
        int[] current = offsets();

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(8), dp(20), 0);

        TextView hint = ruqaaView(new TextView(this));
        hint.setText("أضف أو اطرح دقائق لكل وقت حتى يطابق تقويم مسجدك (من -30 إلى +30).");
        hint.setTextSize(12);
        hint.setTextColor(MUTED);
        hint.setLineSpacing(0, 1.4f);
        hint.setPadding(0, 0, 0, dp(8));
        box.addView(hint);

        for (int i = 0; i < 6; i++) {
            TextView l = ruqaaView(new TextView(this));
            l.setText(PRAYER_LABELS[i]);
            l.setTextSize(13);
            l.setTextColor(MUTED);
            l.setPadding(0, dp(8), 0, dp(2));
            box.addView(l);

            EditText e = ruqaaView(new EditText(this));
            e.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_SIGNED);
            e.setText(String.valueOf(current[i]));
            e.setSingleLine(true);
            e.setTextSize(16);
            e.setContentDescription("تصحيح وقت " + PRAYER_LABELS[i]);
            box.addView(e);
            inputs[i] = e;
        }

        ScrollView sc = new ScrollView(this);
        sc.addView(box);

        AlertDialog dialog = new AlertDialog.Builder(this, dialogTheme())
                .setTitle("تصحيح المواقيت")
                .setView(sc)
                .setNegativeButton("إلغاء", null)
                .setPositiveButton("حفظ", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        SharedPreferences.Editor ed = prefs.edit();
                        for (int i = 0; i < 6; i++) {
                            int v = parseInt(inputs[i].getText().toString(), 0);
                            if (v < -30) v = -30;
                            if (v > 30) v = 30;
                            ed.putInt("off_" + i, v);
                        }
                        ed.apply();
                        refreshAll();
                        Notifications.scheduleNext(MainActivity.this);
                    }
                })
                .create();
        showRuqaaDialog(dialog);
    }

    /* ----------------------------- الموقع ----------------------------- */

    /** خدمات تحديد الموقع الجغرافي عبر الإنترنت (IP) — تُجرَّب بالترتيب. */
    private static final String[] GEO_IP_URLS = {
            "https://ipwho.is/",
            "https://ipinfo.io/json"
    };

    /** هل الإحداثيات ضمن النطاق الجغرافي التقريبي للجزائر؟ */
    private static boolean inAlgeria(double lat, double lon) {
        return lat > 18.5 && lat < 37.5 && lon > -9.0 && lon < 12.2;
    }

    /**
     * تحديد الموقع عبر الإنترنت (IP) دون الحاجة إلى GPS أو إذن الموقع.
     * يعيد {lat, lon} أو null إذا تعذّر الاتصال أو كانت النتيجة خارج الجزائر.
     */
    private static double[] onlineLocation() {
        for (String endpoint : GEO_IP_URLS) {
            HttpURLConnection conn = null;
            try {
                conn = (HttpURLConnection) new URL(endpoint).openConnection();
                conn.setConnectTimeout(3000);
                conn.setReadTimeout(3000);
                conn.setRequestMethod("GET");
                conn.setRequestProperty("Accept", "application/json");
                conn.setRequestProperty("User-Agent", "PrayerTimes/2.08 (Android)");
                if (conn.getResponseCode() != 200) continue;
                InputStream in = conn.getInputStream();
                ByteArrayOutputStream buf = new ByteArrayOutputStream();
                byte[] chunk = new byte[2048];
                int n;
                while ((n = in.read(chunk)) > 0 && buf.size() < 65536) {
                    buf.write(chunk, 0, Math.min(n, 65536 - buf.size()));
                }
                in.close();
                JSONObject o = new JSONObject(buf.toString("UTF-8"));
                double lat = Double.NaN, lon = Double.NaN;
                if (o.has("latitude") && o.has("longitude")) {
                    // ipwho.is: {"success":true,"latitude":...,"longitude":...}
                    if (o.has("success") && !o.optBoolean("success", true)) continue;
                    lat = o.optDouble("latitude", Double.NaN);
                    lon = o.optDouble("longitude", Double.NaN);
                } else if (o.has("loc")) {
                    // ipinfo.io: {"loc":"36.0739,4.7614"}
                    String[] parts = o.optString("loc", "").split(",");
                    if (parts.length == 2) {
                        lat = Double.parseDouble(parts[0].trim());
                        lon = Double.parseDouble(parts[1].trim());
                    }
                }
                if (!Double.isNaN(lat) && !Double.isNaN(lon)
                        && inAlgeria(lat, lon)) {
                    return new double[]{lat, lon};
                }
            } catch (Exception ignored) {
                // نجرّب الخدمة التالية ثم نرجع إلى GPS
            } finally {
                if (conn != null) conn.disconnect();
            }
        }
        return null;
    }

    /**
     * تحديد الموقع: أولًا عبر GPS/شبكة الهاتف (دقيق إلى مستوى البلدية)،
     * وإن تعذّر (إذن مرفوض، خدمة مغلقة، مهلة) يرجع تلقائيًا إلى الإنترنت (IP).
     * ملاحظة: تحديد الموقع عبر IP دقيق إلى مستوى الولاية فقط، لذا يكتفي بتعيين الولاية.
     */
    private void locate() {
        if (locating) {
            toast("جارٍ تحديد الموقع…");
            return;
        }
        final int seq = ++locateSeq;
        locating = true;
        startPinPulse();
        toast("جارٍ تحديد الموقع…");
        locateGps(seq);
    }

    /** تحديد الموقع عبر الإنترنت (IP) — يُستدعى تلقائيًا عند فشل GPS/الشبكة المحلية. */
    private void locateOnline(final int seq) {
        if (!locating) {
            locating = true;
            startPinPulse();
            toast("جارٍ تحديد الموقع…");
        }
        new Thread(new Runnable() {
            @Override
            public void run() {
                final double[] net = onlineLocation();
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (!locating || seq != locateSeq) return;
                        if (net != null) {
                            applyOnlineLocation(net[0], net[1]);
                        } else {
                            locating = false;
                            stopPinPulse();
                            toast("تعذر تحديد الموقع — اختر ولايتك يدويًا");
                        }
                    }
                });
            }
        }, "locate-online").start();
    }

    /** المسار المحلي (GPS / شبكة الهاتف) — الأولوية لأنه الأدق لتحديد البلدية. */
    private void locateGps(final int seq) {
        if (!locating) {
            locating = true;
            startPinPulse();
            toast("جارٍ تحديد الموقع…");
        }
        if (Build.VERSION.SDK_INT >= 23
                && checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
            locating = false;
            stopPinPulse();
            requestPermissions(new String[]{
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION}, 42);
            return;
        }
        lm = (LocationManager) getSystemService(Context.LOCATION_SERVICE);
        if (lm == null) {
            locateOnline(seq);
            return;
        }

        boolean gpsOn = false, netOn = false;
        try {
            gpsOn = lm.isProviderEnabled(LocationManager.GPS_PROVIDER);
            netOn = lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER);
        } catch (Exception ignored) {
        }
        if (!gpsOn && !netOn) {
            locateOnline(seq);
            return;
        }

        Location best = null;
        try {
            for (String p : new String[]{LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER}) {
                if (!lm.isProviderEnabled(p)) continue;
                Location l = lm.getLastKnownLocation(p);
                if (l == null) continue;
                if (best == null || l.getTime() > best.getTime()) best = l;
            }
        } catch (SecurityException ignored) {
        }

        if (best != null && System.currentTimeMillis() - best.getTime() < 6L * 3600 * 1000) {
            applyLocation(best.getLatitude(), best.getLongitude(), "gps");
            return;
        }

        final LocationListener listener = new LocationListener() {
            @Override
            public void onLocationChanged(Location l) {
                if (!locating || seq != locateSeq) return;
                try {
                    lm.removeUpdates(this);
                } catch (Exception ignored) {
                }
                applyLocation(l.getLatitude(), l.getLongitude(), "gps");
            }

            @Override
            public void onStatusChanged(String provider, int status, Bundle extras) {}

            @Override
            public void onProviderEnabled(String provider) {}

            @Override
            public void onProviderDisabled(String provider) {}
        };

        try {
            if (netOn) {
                lm.requestSingleUpdate(LocationManager.NETWORK_PROVIDER, listener, Looper.getMainLooper());
            }
            if (gpsOn) {
                lm.requestSingleUpdate(LocationManager.GPS_PROVIDER, listener, Looper.getMainLooper());
            }
        } catch (SecurityException e) {
            try {
                lm.removeUpdates(listener);
            } catch (Exception ignored) {
            }
            locateOnline(seq);
            return;
        }

        handler.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (!locating || seq != locateSeq) return;
                try {
                    lm.removeUpdates(listener);
                } catch (Exception ignored) {
                }
                locateOnline(seq);
            }
        }, 25000);
    }

    /** نبض خفيف لدبّوس الترويسة أثناء تحديد الموقع. */
    private void startPinPulse() {
        if (headerPin == null) return;
        stopPinPulse();
        pinAnim = android.animation.ObjectAnimator.ofFloat(headerPin, View.ALPHA, 1f, 0.3f);
        pinAnim.setDuration(450);
        pinAnim.setRepeatMode(android.animation.ValueAnimator.REVERSE);
        pinAnim.setRepeatCount(android.animation.ValueAnimator.INFINITE);
        pinAnim.start();
    }

    private void stopPinPulse() {
        if (pinAnim != null) {
            pinAnim.cancel();
            pinAnim = null;
        }
        if (headerPin != null) headerPin.setAlpha(1f);
    }

    private void applyLocation(double lat, double lon, String src) {
        locating = false;
        stopPinPulse();
        int ci = Communes.nearest(lat, lon);
        int nearest = Communes.WILAYA[ci];
        prefs.edit()
                .putInt("wilaya", nearest)
                .putInt("commune", ci)
                .putString("src", src)
                .remove("lat")
                .remove("lon")
                .apply();
        wilaya = nearest;
        commune = ci;
        refreshAll();
        Notifications.scheduleNext(this);
        toast("تم تحديد موقعك — " + Communes.NAME[ci] + " (توقيت " + Wilayas.NAMES[nearest] + ")");
    }

    /**
     * نتيجة تحديد الموقع عبر الإنترنت (IP) تقريبية على مستوى المدينة/الولاية،
     * لذا تُعيَّن الولاية فقط دون تخمين بلدية بعيدة؛ يختار المستخدم بلديته يدويًا.
     */
    private void applyOnlineLocation(double lat, double lon) {
        locating = false;
        stopPinPulse();
        int w = Wilayas.nearest(lat, lon);
        prefs.edit()
                .putInt("wilaya", w)
                .putInt("commune", -1)
                .putString("src", "net")
                .remove("lat")
                .remove("lon")
                .apply();
        wilaya = w;
        commune = -1;
        refreshAll();
        Notifications.scheduleNext(this);
        toast(AppLanguage.translate(appLanguage, "تم تحديد الولاية عبر الإنترنت — ")
                + AppLanguage.translate(appLanguage, Wilayas.NAMES[w])
                + " (" + AppLanguage.translate(appLanguage,
                "اختر بلديتك يدويًا لدقة أكبر") + ")");
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == 42) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                locateGps(++locateSeq);
            } else {
                locateOnline(++locateSeq);
            }
        } else if (requestCode == 43) {
            Notifications.scheduleNext(this);
        }
    }

    private void askNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission("android.permission.POST_NOTIFICATIONS")
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 43);
        }
    }

    private void askExactAlarm() {
        if (Build.VERSION.SDK_INT < 31) return;
        android.app.AlarmManager am = (android.app.AlarmManager)
                getSystemService(Context.ALARM_SERVICE);
        if (am == null || am.canScheduleExactAlarms()) return;
        try {
            Intent i = new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM);
            i.setData(android.net.Uri.parse("package:" + getPackageName()));
            startActivity(i);
            toast("اسمح بـ «المنبهات والتذكيرات» لتعمل المواقيت في وقتها");
        } catch (Exception ignored) {
        }
    }

    /* ----------------------------- أدوات ----------------------------- */

    private void shareToday() {
        StringBuilder b = new StringBuilder();
        b.append(AppLanguage.translate(appLanguage, "مواقيت الصلاة — ")).append(placeLabel())
                .append("\n").append(dateLine.getText()).append("\n");
        String[] labels = {"الفجر", "الشروق", "الظهر", "العصر", "المغرب", "العشاء",
                "منتصف الليل الشرعي", "الثلث الأخير من الليل"};
        String[] keys = {"fajr", "sunrise", "dhuhr", "asr", "maghrib", "isha",
                "midnight", "third"};
        for (int i = 0; i < keys.length; i++) {
            TextView v = rowValues.get(keys[i]);
            if (v != null) b.append(AppLanguage.translate(appLanguage, labels[i]))
                    .append(": ").append(v.getText()).append("\n");
        }
        if ("fr".equals(appLanguage)) b.append("\n— Horaires de prière (Algérie)");
        else if ("en".equals(appLanguage)) b.append("\n— Prayer Times (Algeria)");
        else b.append("\n— مواقيت الصلاة (الجزائر)");
        if ("fr".equals(appLanguage)) b.append("\n© 2026 Faycal Naoui — Tous droits réservés.");
        else if ("en".equals(appLanguage)) b.append("\n© 2026 Faycal Naoui — All rights reserved.");
        else b.append("\n© 2026 ناوي فيصل — جميع الحقوق محفوظة");

        Intent i = new Intent(Intent.ACTION_SEND);
        i.setType("text/plain");
        i.putExtra(Intent.EXTRA_TEXT, b.toString());
        startActivity(Intent.createChooser(i, AppLanguage.translate(appLanguage, "مشاركة المواقيت")));
    }

    private int dialogTheme() {
        return dark ? android.R.style.Theme_Material_Dialog_Alert
                : android.R.style.Theme_Material_Light_Dialog_Alert;
    }

    private void applySystemBars() {
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !dark) {
            View decor = getWindow().getDecorView();
            int flags = decor.getSystemUiVisibility();
            flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
            }
            decor.setSystemUiVisibility(flags);
        }
    }

    private Ornament ornament(int type, int color) {
        Ornament o = new Ornament(this);
        o.type(type).color(color);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                type == Ornament.STAR ? dp(15) : ViewGroup.LayoutParams.MATCH_PARENT,
                dp(type == Ornament.STAR ? 15 : 20));
        if (type == Ornament.LINE) {
            p.topMargin = dp(2);
            p.bottomMargin = dp(2);
        }
        o.setLayoutParams(p);
        return o;
    }

    /** بطاقة عنوانها في الوسط بين زخرفتين إسلاميتين صغيرتين. */
    private LinearLayout ornateCard(String title) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(withAlpha(SURFACE, dark ? 0xEA : 0xEE));
        bg.setCornerRadius(dp(18));
        bg.setStroke(dp(1), STROKE);
        c.setBackground(bg);
        c.setPadding(dp(16), dp(12), dp(16), dp(14));

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setPadding(0, 0, 0, dp(2));

        TextView t = ruqaaView(new TextView(this));
        t.setText(title);
        t.setTextSize(15);
        t.setTextColor(TEXT);
        t.setTypeface(ruqaa());
        t.setGravity(Gravity.CENTER);
        t.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        timesTitle = t;

        LinearLayout.LayoutParams side = new LinearLayout.LayoutParams(dp(15), dp(15));
        head.addView(ornament(Ornament.STAR, ACCENT), side);
        head.addView(t);
        LinearLayout.LayoutParams side2 = new LinearLayout.LayoutParams(dp(15), dp(15));
        head.addView(ornament(Ornament.STAR, ACCENT), side2);
        c.addView(head);
        return c;
    }

    private LinearLayout card(String title) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(withAlpha(SURFACE, dark ? 0xEA : 0xEE));
        bg.setCornerRadius(dp(18));
        bg.setStroke(dp(1), STROKE);
        c.setBackground(bg);
        c.setPadding(dp(16), dp(14), dp(16), dp(14));

        TextView t = ruqaaView(new TextView(this));
        t.setText(title);
        t.setTextSize(15);
        t.setTextColor(TEXT);
        t.setTypeface(ruqaa());
        c.addView(t);
        return c;
    }

    private static int toneIndex(String[] keys, String tone) {
        for (int i = 0; i < keys.length; i++) {
            if (keys[i].equals(tone)) return i;
        }
        return 1;
    }

    /** تلوين أزرار الرنة: المختار ممتلئ، والباقي بإطار. */
    private void styleToneButtons(Button[] btns, int selectedIdx) {
        for (int i = 0; i < btns.length; i++) {
            boolean selected = i == selectedIdx;
            if (selected) {
                btns[i].setBackground(ripple(PRIMARY, 14, 0, PRIMARY));
                btns[i].setTextColor(0xFF0E1319);
            } else {
                btns[i].setBackground(ripple(Color.TRANSPARENT, 14, 1, PRIMARY));
                btns[i].setTextColor(PRIMARY);
            }
        }
    }

    /** يوسّع منطقة لمس عنصر داخل حاويته دون تغيير المقاسات الظاهرة. */
    private void expandTouchArea(ViewGroup host, View target,
                                 int left, int top, int right, int bottom) {
        if (host == null || target == null
                || target.getWidth() == 0 || target.getHeight() == 0) return;
        android.graphics.Rect r = new android.graphics.Rect(
                0, 0, target.getWidth(), target.getHeight());
        host.offsetDescendantRectToMyCoords(target, r);
        r.left = Math.max(0, r.left - left);
        r.top = Math.max(0, r.top - top);
        r.right = Math.min(host.getWidth(), r.right + right);
        r.bottom = Math.min(host.getHeight(), r.bottom + bottom);
        host.setTouchDelegate(new android.view.TouchDelegate(r, target));
    }

    private RippleDrawable ripple(int fill, int radiusDp, int strokeDp, int strokeColor) {
        GradientDrawable content = new GradientDrawable();
        content.setColor(fill);
        content.setCornerRadius(dp(radiusDp));
        if (strokeDp > 0) content.setStroke(dp(strokeDp), strokeColor);
        GradientDrawable mask = new GradientDrawable();
        mask.setColor(Color.WHITE);
        mask.setCornerRadius(dp(radiusDp));
        int rippleColor = dark ? 0x33FFFFFF : 0x1F0F766E;
        return new RippleDrawable(ColorStateList.valueOf(rippleColor), content, mask);
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private LinearLayout.LayoutParams lp(int bottomMargin) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.bottomMargin = bottomMargin;
        return p;
    }

    private LinearLayout.LayoutParams lpTop(int topMargin) {
        LinearLayout.LayoutParams p = lp(0);
        p.topMargin = topMargin;
        return p;
    }

    private static int parseInt(String s, int def) {
        if (s == null) return def;
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= '\u0660' && c <= '\u0669') b.append((char) ('0' + (c - '\u0660')));
            else if (c >= '\u06F0' && c <= '\u06F9') b.append((char) ('0' + (c - '\u06F0')));
            else if (c == '-' || Character.isDigit(c)) b.append(c);
        }
        if (b.length() == 0 || b.toString().equals("-")) return def;
        try {
            return Integer.parseInt(b.toString());
        } catch (NumberFormatException e) {
            return def;
        }
    }

    /** يطبّق خط الرقعة أيضًا على عناوين وأزرار ومحتوى النوافذ القياسية. */
    private void showRuqaaDialog(AlertDialog dialog) {
        dialog.show();
        android.view.Window window = dialog.getWindow();
        if (window != null) applyRuqaaTree(window.getDecorView());
    }

    private void applyRuqaaTree(View view) {
        CharSequence description = view.getContentDescription();
        if (description != null && description.length() > 0) {
            String translatedDescription = AppLanguage.translate(appLanguage, description.toString());
            if (!translatedDescription.equals(description.toString())) {
                view.setContentDescription(translatedDescription);
            }
        }
        if (view instanceof TextView) {
            TextView text = (TextView) view;
            text.setTypeface(ruqaa());
            CharSequence current = text.getText();
            if (current != null && current.length() > 0
                    && !"العربية".contentEquals(current)
                    && !"English".contentEquals(current)
                    && !"Français".contentEquals(current)) {
                String translated = AppLanguage.translate(appLanguage, current.toString());
                if (!translated.equals(current.toString())) text.setText(translated);
            }
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            group.setLayoutDirection("ar".equals(appLanguage)
                    ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
            for (int i = 0; i < group.getChildCount(); i++) {
                applyRuqaaTree(group.getChildAt(i));
            }
        }
    }

    private void toast(String s) {
        Toast.makeText(this, AppLanguage.translate(appLanguage, s), Toast.LENGTH_SHORT).show();
    }
}
