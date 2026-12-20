package com.flash.prayer;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.hardware.GeomagneticField;
import android.os.Build;
import android.os.SystemClock;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.view.Display;
import android.view.Surface;
import android.view.View;

/**
 * بوصلة قبلة احترافية مرسومة بالكود:
 * <ul>
 *   <li>دوّار مدرّج كل درجتين، وأرقام كل ٣٠°، وجهات ش/ج/ق/غ بخط الرقعة يدور نحو الشمال الحقيقي.</li>
 *   <li>الشمال الحقيقي: تصحيح الانحراف المغناطيسي حسب الموقع والتاريخ، ومعالجة دوران الشاشة والميلان.</li>
 *   <li>تنعيم دائري زمني للاتجاه (بلا ارتجاف) واهتزاز خفيف عند محاذاة القبلة بدقة.</li>
 *   <li>مؤشّر خطّي ثابت أعلى القرص للقراءة، وعقرب ذهبي برمز الكعبة.</li>
 *   <li>كشف التداخل المغناطيسي وتنبيه «حرّك الهاتف على شكل ٨» عند ضعف دقة المستشعر.</li>
 * </ul>
 */
final class QiblaCompassView extends View implements SensorEventListener {

    interface Listener {
        void onCompassUpdate(float headingDeg, int accuracyLevel, boolean magneticInterference, boolean aligned);
    }

    private static final int BRASS = 0xFFB8912F;
    private static final int BRASS_DARK = 0xFF7A5D18;
    private static final int GOLD = 0xFFD9B44A;
    private static final int GOLD_LIGHT = 0xFFF3DA94;
    /** هامش المحاذاة بالدرجات (الدخول عند ±2.5° والخروج عند ±4° لمنع الارتعاش على الحافة). */
    private static final float ALIGN_ENTER_DEG = 2.5f;
    private static final float ALIGN_EXIT_DEG = 4.0f;
    /** ثابت الزمن للتنعيم بالثواني: متّسق مهما اختلف تردّد المستشعر. */
    private static final float SMOOTH_TAU_SEC = 0.09f;
    /** معامل التنعيم المسبق للمتسارع والمغناطيس في حال غياب مستشعر الدوران. */
    private static final float VECTOR_ALPHA = 0.15f;
    /** حدود المجال المغناطيسي الأرضي الطبيعي بالميكروتسلا (20..75 µT). */
    private static final float MAG_MIN_UT = 20f;
    private static final float MAG_MAX_UT = 75f;
    /** ميلان رسمة السجادة الأصلي في qibla_rug.png مع عقارب الساعة (بالدرجات) ومركزها النسبي. */
    private static final float RUG_TILT_DEG = 28.6564f;
    private static final float RUG_PIVOT_X = 0.5446f;
    private static final float RUG_PIVOT_Y = 0.4730f;
    private static final float RUG_RADIUS_RATIO = 0.51083f;

    private final SensorManager sensors;
    private final Sensor rotation, accelSensor, magnetSensor;
    private double qiblaBearing;
    private float declination;
    private final boolean dark;
    private final boolean rugMode;
    private final String language;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bmpPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Bitmap rugBitmap;
    private final Typeface face;
    private final Vibrator vibrator;
    private final float density;
    private Listener listener;

    private float heading;
    private float shown = -1f;
    private boolean haveHeading;
    private boolean aligned;
    private boolean weakRotEstimate;
    private boolean magInterference;
    private int rotAccuracy = SensorManager.SENSOR_STATUS_ACCURACY_HIGH;
    private int magAccuracy = SensorManager.SENSOR_STATUS_ACCURACY_HIGH;
    private long lastBuzz;
    private long lastUpdateMs;

    private final float[] matrix = new float[9];
    private final float[] displayMatrix = new float[9];
    private final float[] tiltMatrix = new float[9];
    private final float[] rotVec = new float[4];
    private final float[] orientation = new float[3];
    private final float[] accel = new float[3], magnet = new float[3];
    private boolean haveAccel, haveMagnet;

    QiblaCompassView(Context context, double bearing, double lat, double lon,
                     boolean darkMode, String lang) {
        this(context, bearing, lat, lon, darkMode, lang, false);
    }

    QiblaCompassView(Context context, double bearing, double lat, double lon,
                     boolean darkMode, String lang, boolean rug) {
        super(context);
        qiblaBearing = bearing;
        declination = new GeomagneticField((float) lat, (float) lon,
                0, System.currentTimeMillis()).getDeclination();
        dark = darkMode;
        rugMode = rug;
        language = lang;
        face = loadFace(context);
        density = getResources().getDisplayMetrics().density;
        vibrator = (Vibrator) context.getSystemService(Context.VIBRATOR_SERVICE);
        sensors = (SensorManager) context.getSystemService(Context.SENSOR_SERVICE);
        rotation = sensors == null ? null : sensors.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR);
        accelSensor = sensors == null ? null : sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
        magnetSensor = sensors == null ? null : sensors.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD);
        rugBitmap = rug ? BitmapFactory.decodeResource(getResources(), R.drawable.qibla_rug) : null;
        if (!rug) setLayerType(View.LAYER_TYPE_SOFTWARE, null);
    }

    void setLocation(double bearing, double lat, double lon) {
        qiblaBearing = bearing;
        declination = new GeomagneticField((float) lat, (float) lon,
                0, System.currentTimeMillis()).getDeclination();
        invalidate();
    }

    void setListener(Listener l) {
        listener = l;
    }

    /** خط الرقعة المضمّن؛ وإن تعذّر تحميله نعود إلى الخط العريض الافتراضي. */
    private static Typeface loadFace(Context context) {
        try {
            return Typeface.createFromAsset(context.getAssets(), "fonts/ruqaa.ttf");
        } catch (Throwable t) {
            return Typeface.DEFAULT_BOLD;
        }
    }

    void start() {
        if (sensors == null) return;
        if (rotation != null) {
            sensors.registerListener(this, rotation, SensorManager.SENSOR_DELAY_GAME);
            if (magnetSensor != null) {
                sensors.registerListener(this, magnetSensor, SensorManager.SENSOR_DELAY_UI);
            }
        } else {
            if (accelSensor != null) sensors.registerListener(this, accelSensor, SensorManager.SENSOR_DELAY_GAME);
            if (magnetSensor != null) sensors.registerListener(this, magnetSensor, SensorManager.SENSOR_DELAY_GAME);
        }
    }

    void stop() { if (sensors != null) sensors.unregisterListener(this); }

    @Override public void onSensorChanged(SensorEvent event) {
        int type = event.sensor.getType();
        if (type == Sensor.TYPE_ROTATION_VECTOR) {
            rotAccuracy = event.accuracy;
            weakRotEstimate = event.values.length >= 5 && event.values[4] > 0.44f;
            float[] vec = event.values;
            if (vec.length > 4) {
                System.arraycopy(vec, 0, rotVec, 0, 4);
                vec = rotVec;
            }
            SensorManager.getRotationMatrixFromVector(matrix, vec);
            setHeading(computeHeadingFromMatrix());
        } else if (type == Sensor.TYPE_MAGNETIC_FIELD) {
            magAccuracy = event.accuracy;
            float bx = event.values[0], by = event.values[1], bz = event.values[2];
            float strength = (float) Math.sqrt(bx * bx + by * by + bz * bz);
            boolean interference = strength < MAG_MIN_UT || strength > MAG_MAX_UT;
            boolean interferenceChanged = interference != magInterference;
            magInterference = interference;
            if (rotation == null) {
                lowPass(event.values, magnet, haveMagnet);
                haveMagnet = true;
                if (haveAccel && SensorManager.getRotationMatrix(matrix, null, accel, magnet)) {
                    setHeading(computeHeadingFromMatrix());
                }
            } else if (interferenceChanged) {
                notifyListener();
                invalidate();
            }
        } else if (type == Sensor.TYPE_ACCELEROMETER) {
            lowPass(event.values, accel, haveAccel);
            haveAccel = true;
            if (haveMagnet && SensorManager.getRotationMatrix(matrix, null, accel, magnet)) {
                setHeading(computeHeadingFromMatrix());
            }
        }
    }

    private static void lowPass(float[] src, float[] dst, boolean initialized) {
        if (!initialized) {
            System.arraycopy(src, 0, dst, 0, 3);
            return;
        }
        for (int i = 0; i < 3; i++) {
            dst[i] += VECTOR_ALPHA * (src[i] - dst[i]);
        }
    }

    /** يطبّق دوران الشاشة ويعالج إمالة الهاتف العمودية لمنع قفزات الاتجاه. */
    private float computeHeadingFromMatrix() {
        Display d = getDisplay();
        int rot = d == null ? Surface.ROTATION_0 : d.getRotation();
        float[] active = matrix;
        if (rot == Surface.ROTATION_90) {
            SensorManager.remapCoordinateSystem(matrix,
                    SensorManager.AXIS_MINUS_Y, SensorManager.AXIS_X, displayMatrix);
            active = displayMatrix;
        } else if (rot == Surface.ROTATION_180) {
            SensorManager.remapCoordinateSystem(matrix,
                    SensorManager.AXIS_MINUS_X, SensorManager.AXIS_MINUS_Y, displayMatrix);
            active = displayMatrix;
        } else if (rot == Surface.ROTATION_270) {
            SensorManager.remapCoordinateSystem(matrix,
                    SensorManager.AXIS_Y, SensorManager.AXIS_MINUS_X, displayMatrix);
            active = displayMatrix;
        }
        if (Math.abs(active[7]) > 0.707f) {
            int yAxis = active[7] > 0f ? SensorManager.AXIS_MINUS_Z : SensorManager.AXIS_Z;
            SensorManager.remapCoordinateSystem(active, SensorManager.AXIS_X, yAxis, tiltMatrix);
            active = tiltMatrix;
        }
        SensorManager.getOrientation(active, orientation);
        return orientation[0];
    }

    /** يحوّل زاوية المستشعر إلى اتجاه الشمال الحقيقي ثم ينعّمها دائريًا بزمن ثابت. */
    private void setHeading(float magneticRadians) {
        float target = (float) ((Math.toDegrees(magneticRadians) + declination + 360.0) % 360.0);
        long now = SystemClock.elapsedRealtime();
        if (shown < 0f) {
            shown = target;
        } else {
            float dt = Math.max(0.005f, Math.min(0.2f, (now - lastUpdateMs) / 1000f));
            float alpha = 1f - (float) Math.exp(-dt / SMOOTH_TAU_SEC);
            float diff = delta(target, shown);
            shown = (shown + diff * alpha + 360f) % 360f;
        }
        lastUpdateMs = now;
        heading = shown;
        haveHeading = true;

        float toQibla = delta((float) qiblaBearing, heading);
        float absDiff = Math.abs(toQibla);
        boolean nowAligned = aligned ? absDiff <= ALIGN_EXIT_DEG : absDiff <= ALIGN_ENTER_DEG;
        if (nowAligned && !aligned) buzz();
        aligned = nowAligned;

        notifyListener();
        invalidate();
    }

    @Override public void onAccuracyChanged(Sensor sensor, int accuracy) {
        if (sensor == null) return;
        int type = sensor.getType();
        if (type == Sensor.TYPE_ROTATION_VECTOR) rotAccuracy = accuracy;
        else if (type == Sensor.TYPE_MAGNETIC_FIELD) magAccuracy = accuracy;
        notifyListener();
        invalidate();
    }

    private int effectiveAccuracy() {
        int acc = rotation != null
                ? Math.min(rotAccuracy, magnetSensor != null ? magAccuracy : rotAccuracy)
                : magAccuracy;
        if (weakRotEstimate && acc > SensorManager.SENSOR_STATUS_ACCURACY_LOW) {
            acc = SensorManager.SENSOR_STATUS_ACCURACY_LOW;
        }
        return acc;
    }

    private boolean isWeakAccuracy() {
        return effectiveAccuracy() <= SensorManager.SENSOR_STATUS_ACCURACY_LOW;
    }

    private void notifyListener() {
        if (listener != null && haveHeading) {
            listener.onCompassUpdate(heading, effectiveAccuracy(), magInterference, aligned);
        }
    }

    String formatStatus(float headingDeg, int accuracyLevel, boolean interference) {
        int deg = Math.round(headingDeg) % 360;
        String acc;
        if ("fr".equals(language)) {
            acc = interference ? "interférence magnétique"
                    : accuracyLevel >= SensorManager.SENSOR_STATUS_ACCURACY_HIGH ? "précision élevée ✓"
                    : accuracyLevel == SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM ? "précision moyenne"
                    : "calibrer en 8";
            return "Cap : " + deg + "° · " + acc;
        }
        if ("en".equals(language)) {
            acc = interference ? "magnetic interference"
                    : accuracyLevel >= SensorManager.SENSOR_STATUS_ACCURACY_HIGH ? "high accuracy ✓"
                    : accuracyLevel == SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM ? "medium accuracy"
                    : "calibrate (figure 8)";
            return "Heading: " + deg + "° · " + acc;
        }
        acc = interference ? "تداخل مغناطيسي"
                : accuracyLevel >= SensorManager.SENSOR_STATUS_ACCURACY_HIGH ? "دقة عالية ✓"
                : accuracyLevel == SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM ? "دقة متوسطة"
                : "تحتاج معايرة (شكل ٨)";
        return "اتجاهك: " + deg + "° · " + acc;
    }

    String formatRugStatus(float headingDeg, int accuracyLevel, boolean interference, boolean isAligned) {
        int qibla = (int) Math.round(qiblaBearing) % 360;
        int deg = Math.round(headingDeg) % 360;
        if ("fr".equals(language)) {
            if (interference) return "Interférence magnétique — éloignez le métal";
            if (accuracyLevel <= SensorManager.SENSOR_STATUS_ACCURACY_LOW) return "Qibla " + qibla + "° · Bougez en 8";
            if (isAligned) return "Face à la Qibla ✓ · " + qibla + "°";
            return "Qibla " + qibla + "° · Cap " + deg + "°";
        }
        if ("en".equals(language)) {
            if (interference) return "Magnetic interference — move away from metal";
            if (accuracyLevel <= SensorManager.SENSOR_STATUS_ACCURACY_LOW) return "Qibla " + qibla + "° · Figure-8 calibrate";
            if (isAligned) return "Facing the Qibla ✓ · " + qibla + "°";
            return "Qibla " + qibla + "° · Heading " + deg + "°";
        }
        if (interference) return "تداخل مغناطيسي — ابتعد عن المعادن";
        if (accuracyLevel <= SensorManager.SENSOR_STATUS_ACCURACY_LOW) return "القبلة " + qibla + "° · حرّك الهاتف بشكل ٨";
        if (isAligned) return "أنت تواجه القبلة ✓ · " + qibla + "°";
        return "القبلة " + qibla + "° · اتجاهك " + deg + "°";
    }

    private void buzz() {
        long now = System.currentTimeMillis();
        if (now - lastBuzz < 1500 || vibrator == null) return;
        lastBuzz = now;
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createOneShot(35,
                        VibrationEffect.DEFAULT_AMPLITUDE));
            } else {
                vibrator.vibrate(35);
            }
        } catch (Exception ignored) {
        }
    }

    /** أقصر فرق زاوي بين اتجاهين، من -180 إلى 180. */
    private static float delta(float a, float b) {
        return ((a - b + 540f) % 360f) - 180f;
    }

    @Override protected void onDraw(Canvas c) {
        super.onDraw(c);
        float d = density;
        float cx = getWidth() / 2f, cy = getHeight() / 2f;
        float R = Math.min(cx, cy) - 6.5f * d;
        boolean arabic = !"en".equals(language) && !"fr".equals(language);

        float toQibla = haveHeading ? delta((float) qiblaBearing, heading) : (float) qiblaBearing;
        float dialShift = haveHeading ? -heading : 0f;

        int faceIn = dark ? 0xFF0E1815 : 0xFFF6EEDA;
        int faceOut = dark ? 0xFF17241F : 0xFFE7DCC0;
        int ink = dark ? 0xFFE8F1EC : 0xFF2B322B;
        int faint = dark ? 0xFF74887F : 0xFF8A9386;
        int accent = aligned ? 0xFF27A96B : magInterference ? 0xFFD97706 : GOLD;

        if (rugMode) {
            drawRugCompass(c, cx, cy, R, d, toQibla, dialShift, accent, faint, arabic);
            return;
        }

        // ظل ناعم ثم الإطار النحاسي
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0x33000000);
        c.drawCircle(cx, cy + 2 * d, R + 2 * d, paint);

        paint.setShader(new LinearGradient(cx - R, cy - R, cx + R, cy + R,
                new int[]{GOLD_LIGHT, GOLD, BRASS, GOLD, GOLD_LIGHT},
                new float[]{0f, 0.25f, 0.5f, 0.75f, 1f}, Shader.TileMode.CLAMP));
        c.drawCircle(cx, cy, R, paint);
        paint.setShader(null);

        // وجه القرص
        paint.setShader(new RadialGradient(cx, cy - R * 0.25f, R * 1.15f,
                faceIn, faceOut, Shader.TileMode.CLAMP));
        c.drawCircle(cx, cy, R - 6.5f * d, paint);
        paint.setShader(null);

        // حلقة داخلية رقيقة
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1f * d);
        paint.setColor(0x66B8912F);
        c.drawCircle(cx, cy, R - 6.5f * d, paint);

        // التدريجات: كل ٢°، أطول كل ١٠°، وأطولها كل ٣٠° (تدور مع القرص نحو الشمال الحقيقي)
        paint.setStrokeWidth(1.05f * d);
        for (int deg = 0; deg < 360; deg += 2) {
            boolean major = deg % 30 == 0;
            boolean mid = deg % 10 == 0;
            float len = major ? 8.5f * d : mid ? 5.5f * d : 3f * d;
            paint.setColor(major ? ink : faint);
            paint.setAlpha(major ? 210 : 150);
            float outer = R - 8.5f * d;
            double rad = Math.toRadians(deg + dialShift - 90);
            float cos = (float) Math.cos(rad), sin = (float) Math.sin(rad);
            c.drawLine(cx + cos * outer, cy + sin * outer,
                    cx + cos * (outer - len), cy + sin * (outer - len), paint);
        }
        paint.setAlpha(255);

        // أرقام الدرجات كل ٣٠° (تبقى قائمة في موضعها الدوّار)
        paint.setStyle(Paint.Style.FILL);
        paint.setTypeface(face);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTextSize(8.5f * d);
        for (int deg = 0; deg < 360; deg += 30) {
            double rad = Math.toRadians(deg + dialShift - 90);
            float x = (float) (cx + Math.cos(rad) * (R - 23 * d));
            float y = (float) (cy + Math.sin(rad) * (R - 23 * d)) + 3 * d;
            paint.setColor(deg % 90 == 0 ? ink : faint);
            c.drawText(String.valueOf(deg), x, y, paint);
        }

        // الجهات الأربع بخط الرقعة (تدور مع القرص نحو الشمال الحقيقي)
        String[] cardinals = arabic
                ? new String[]{"ش", "ق", "ج", "غ"}
                : new String[]{"N", "E", "S", "W"};
        paint.setColor(ink);
        paint.setTextSize(15.5f * d);
        for (int i = 0; i < 4; i++) {
            double rad = Math.toRadians(i * 90 + dialShift - 90);
            float x = (float) (cx + Math.cos(rad) * (R - 43 * d));
            float y = (float) (cy + Math.sin(rad) * (R - 43 * d)) + 5 * d;
            c.drawText(cardinals[i], x, y, paint);
        }

        // مؤشّر ثابت أعلى القرص (القراءة عند هذا الخط)
        paint.setColor(accent);
        Path marker = new Path();
        marker.moveTo(cx, cy - R + 1.5f * d);
        marker.lineTo(cx - 5 * d, cy - R - 5 * d);
        marker.lineTo(cx + 5 * d, cy - R - 5 * d);
        marker.close();
        c.drawPath(marker, paint);

        // العقرب: ذهبي إلى القبلة، وذيل داكن قصير
        c.save();
        c.rotate(toQibla, cx, cy);

        paint.setColor(0x40000000);
        Path sh = new Path();
        sh.moveTo(cx + 1.5f * d, cy - (R - 15 * d) + 2.5f * d);
        sh.lineTo(cx - 5.5f * d + 1.5f * d, cy + 3 * d + 2.5f * d);
        sh.lineTo(cx + 5.5f * d + 1.5f * d, cy + 3 * d + 2.5f * d);
        sh.close();
        c.drawPath(sh, paint);

        Path north = new Path();
        north.moveTo(cx, cy - (R - 15 * d));
        north.lineTo(cx - 5.5f * d, cy + 2.5f * d);
        north.lineTo(cx, cy - 1 * d);
        north.lineTo(cx + 5.5f * d, cy + 2.5f * d);
        north.close();
        paint.setShader(new LinearGradient(cx, cy - R, cx, cy,
                new int[]{GOLD_LIGHT, GOLD, BRASS}, null, Shader.TileMode.CLAMP));
        c.drawPath(north, paint);
        paint.setShader(null);

        Path south = new Path();
        south.moveTo(cx, cy + (R - 40 * d));
        south.lineTo(cx - 4f * d, cy);
        south.lineTo(cx + 4f * d, cy);
        south.close();
        paint.setColor(0xFF6B4E12);
        c.drawPath(south, paint);

        // رمز الكعبة عند رأس العقرب
        float ky = cy - (R - 17 * d);
        RectF kaaba = new RectF(cx - 4.6f * d, ky - 3.6f * d, cx + 4.6f * d, ky + 3.6f * d);
        paint.setColor(0xFF14100A);
        c.drawRect(kaaba, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1.15f * d);
        paint.setColor(GOLD_LIGHT);
        c.drawRect(kaaba, paint);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(GOLD_LIGHT);
        c.drawRect(cx - 1.1f * d, ky + 0.4f * d, cx + 1.1f * d, ky + 3.6f * d, paint);

        c.restore();

        // محور الوسط
        paint.setColor(BRASS_DARK);
        c.drawCircle(cx, cy, 6.2f * d, paint);
        paint.setColor(GOLD_LIGHT);
        c.drawCircle(cx, cy - 0.6f * d, 3.6f * d, paint);
        paint.setColor(0xFF3A2C0A);
        c.drawCircle(cx, cy, 1.5f * d, paint);

        // حالة المحاذاة أو التنبيهات
        if (!haveHeading) {
            paint.setColor(ink);
            paint.setTypeface(face);
            paint.setTextSize(11 * d);
            String msg = "fr".equals(language) ? "Boussole indisponible"
                    : "en".equals(language) ? "Compass unavailable"
                    : "البوصلة غير متاحة";
            c.drawText(msg, cx, cy + R * 0.55f, paint);
        } else if (magInterference) {
            paint.setColor(0xFFD97706);
            paint.setTypeface(face);
            paint.setTextSize(9.5f * d);
            String msg = "fr".equals(language) ? "Interférence — éloignez le métal"
                    : "en".equals(language) ? "Interference — move away from metal"
                    : "تداخل مغناطيسي — ابتعد عن المعادن";
            c.drawText(msg, cx, cy + R * 0.52f, paint);
        } else if (aligned) {
            paint.setColor(0xFF27A96B);
            paint.setTypeface(face);
            paint.setTextSize(13 * d);
            String msg = "fr".equals(language) ? "Face à la Qibla"
                    : "en".equals(language) ? "Facing the Qibla"
                    : "أنت تواجه القبلة";
            c.drawText(msg, cx, cy + R * 0.52f, paint);
        } else if (isWeakAccuracy()) {
            paint.setColor(faint);
            paint.setTypeface(face);
            paint.setTextSize(9.5f * d);
            String msg = "fr".equals(language) ? "Bougez en 8 pour calibrer"
                    : "en".equals(language) ? "Move in a figure 8 to calibrate"
                    : "حرّك الهاتف على شكل ٨ للمعايرة";
            c.drawText(msg, cx, cy + R * 0.52f, paint);
        }
    }

    /** رسم السجادة بوصلةً حيةً: يدور محرابها بدقة نحو القبلة داخل حلقة لطيفة. */
    private void drawRugCompass(Canvas c, float cx, float cy, float R, float d,
                                float toQibla, float dialShift, int accent,
                                int faint, boolean arabic) {
        // حلقة البوصلة الرقيقة
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(aligned ? 2.2f * d : 1.4f * d);
        paint.setColor(aligned ? 0xFF27A96B : magInterference ? 0xFFD97706
                : (dark ? 0x66D9B44A : 0x88B8912F));
        c.drawCircle(cx, cy, R, paint);

        // تدريجات كل ٣٠° وعلامة الشمال الحقيقي تدور مع اتجاه الهاتف
        for (int deg = 0; deg < 360; deg += 30) {
            boolean north = deg == 0;
            double rad = Math.toRadians(deg + dialShift - 90);
            float cos = (float) Math.cos(rad), sin = (float) Math.sin(rad);
            float len = north ? 6.5f * d : 3.5f * d;
            paint.setStrokeWidth(north ? 1.8f * d : 1f * d);
            paint.setColor(north ? (dark ? 0xFF2DD4BF : 0xFF0F766E) : faint);
            paint.setAlpha(north ? 235 : 140);
            c.drawLine(cx + cos * R, cy + sin * R,
                    cx + cos * (R - len), cy + sin * (R - len), paint);
            if (north) {
                paint.setStyle(Paint.Style.FILL);
                paint.setTypeface(face);
                paint.setTextAlign(Paint.Align.CENTER);
                paint.setTextSize(8.5f * d);
                float nx = cx + cos * (R - 12.5f * d);
                float ny = cy + sin * (R - 12.5f * d) + 3 * d;
                c.drawText(arabic ? "ش" : "N", nx, ny, paint);
                paint.setStyle(Paint.Style.STROKE);
            }
        }
        paint.setAlpha(255);

        // مؤشّر القراءة الثابت أعلى الحلقة
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(accent);
        Path marker = new Path();
        marker.moveTo(cx, cy - R + 1.5f * d);
        marker.lineTo(cx - 4.5f * d, cy - R - 4.5f * d);
        marker.lineTo(cx + 4.5f * d, cy - R - 4.5f * d);
        marker.close();
        c.drawPath(marker, paint);

        // السجادة نفسها تدور حول مركزها الحقيقي ليشير المحراب إلى القبلة بدقة
        if (rugBitmap != null && !rugBitmap.isRecycled()) {
            float bw = rugBitmap.getWidth(), bh = rugBitmap.getHeight();
            float scale = (0.86f * R) / (RUG_RADIUS_RATIO * bh);
            c.save();
            c.translate(cx, cy);
            c.rotate(toQibla - RUG_TILT_DEG);
            c.scale(scale, scale);
            c.drawBitmap(rugBitmap, -bw * RUG_PIVOT_X, -bh * RUG_PIVOT_Y, bmpPaint);
            c.restore();
        }
    }
}
