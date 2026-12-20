package com.flash.prayer;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.res.AssetFileDescriptor;
import android.media.AudioManager;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;

/**
 * يشغّل الرنة المختارة على مسار المنبّه (USAGE_ALARM)، ولذلك تُسمع حتى لو كان
 * الهاتف في الوضع الصامت أو الاهتزاز، أو في «عدم الإزعاج» — لأن مسار المنبّه
 * له مستوى صوت مستقل.
 *
 * <p>ثلاث رنات مستقلة:
 * <ul>
 *   <li>{@link #RING} — «الرنة» القصيرة (نحو ثانيتين).</li>
 *   <li>{@link #TAKBIR} — «التكبيرتان» (نحو 13 ثانية).</li>
 *   <li>{@link #ADHAN} — «الأذان الكامل» (نحو دقيقتين).</li>
 * </ul>
 * الاختيار محفوظ في {@code tone_choice}، ويمكن تجربة أيٍّ منها مباشرة عبر
 * {@link #EXTRA_TONE} دون تغيير المحفوظ.
 */
public class ToneService extends Service {

    public static final String CHANNEL = "prayer_tone_service_v1";
    /** رنة التنبيه القصيرة. */
    public static final String RING = "ringtone";
    /** التكبيرتان. */
    public static final String TAKBIR = "takbir";
    /** الأذان الكامل. */
    public static final String ADHAN = "adhan";
    /** إن حُدِّد: تُشغَّل هذه الرنة لهذه المرة وحدها (تجربة). */
    public static final String EXTRA_TONE = "tone";

    private static final int NOTIF_ID = 91;

    private MediaPlayer player;
    private String tone = TAKBIR;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable stop = new Runnable() {
        @Override
        public void run() {
            stopSelf();
        }
    };

    /** يشغّل الرنة المطلوبة. */
    public static void start(Context c, String toneChoice) {
        try {
            Intent s = new Intent(c, ToneService.class);
            s.putExtra(EXTRA_TONE, toneChoice);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                c.startForegroundService(s);
            } else {
                c.startService(s);
            }
        } catch (Exception ignored) {
        }
    }

    /** يشغّل الرنة المحفوظة في الإعدادات. */
    public static void startSaved(Context c) {
        start(c, Notifications.toneChoice(c));
    }

    private static android.content.SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("prayer", Context.MODE_PRIVATE);
    }

    private static int resFor(String tone) {
        if (RING.equals(tone)) return R.raw.prayer_ringtone;
        if (ADHAN.equals(tone)) return R.raw.prayer_adhan;
        return R.raw.prayer_tone;
    }

    /** سقف أمان لكل رنة: التوقف الحقيقي عند انتهاء المقطع. */
    private static long maxFor(String tone) {
        if (RING.equals(tone)) return 15000L;
        if (ADHAN.equals(tone)) return 240000L;
        return 60000L;
    }

    private static String nameFor(String tone) {
        if (RING.equals(tone)) return "الرنة";
        if (ADHAN.equals(tone)) return "الأذان الكامل";
        return "التكبيرتان";
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        tone = intent != null && intent.hasExtra(EXTRA_TONE)
                ? intent.getStringExtra(EXTRA_TONE)
                : prefs(this).getString("tone_choice", TAKBIR);
        if (tone == null) tone = TAKBIR;
        try {
            startForeground(NOTIF_ID, serviceNotification());
        } catch (Exception ignored) {
            // إن رفض النظام الخدمة الأمامية نكمل بالمشغّل وحده.
        }
        play();
        return START_NOT_STICKY;
    }

    private Notification serviceNotification() {
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && nm != null) {
            NotificationChannel ch = new NotificationChannel(CHANNEL,
                    "الرنة (تشغيل)", NotificationManager.IMPORTANCE_LOW);
            ch.setSound(null, null);
            ch.enableVibration(false);
            ch.setShowBadge(false);
            nm.createNotificationChannel(ch);
        }
        Notification.Builder b = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? new Notification.Builder(this, CHANNEL)
                : new Notification.Builder(this);
        String language = prefs(this).getString("language", "ar");
        return b.setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                .setContentTitle(AppLanguage.translate(language, nameFor(tone)))
                .setContentText(AppLanguage.translate(language, "تُشغّل الآن"))
                .setOngoing(true)
                .build();
    }

    /**
     * مسار المنبّه لا يتأثر بالوضع الصامت، لكنه يتأثر بدرجة صوت المنبّه: إن كانت
     * صفرًا ننتقل إلى مسار الوسائط (وهو أيضًا لا يتأثر بالوضع الصامت).
     */
    private static int streamFor(AudioManager am) {
        if (am == null) return AudioAttributes.USAGE_ALARM;
        int alarm = am.getStreamVolume(AudioManager.STREAM_ALARM);
        int music = am.getStreamVolume(AudioManager.STREAM_MUSIC);
        if (alarm > 0) return AudioAttributes.USAGE_ALARM;
        if (music > 0) return AudioAttributes.USAGE_MEDIA;
        return AudioAttributes.USAGE_ALARM;
    }

    private void play() {
        stopPlayback();
        try {
            AudioManager am = (AudioManager) getSystemService(AUDIO_SERVICE);
            int usage = streamFor(am);
            if (am != null && am.getStreamVolume(
                    usage == AudioAttributes.USAGE_ALARM ? AudioManager.STREAM_ALARM
                            : AudioManager.STREAM_MUSIC) == 0) {
                // كلا المسارين صفر: نرفع درجة الوسائط قليلًا بلا لمس درجة المنبّه
                try {
                    int max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
                    am.setStreamVolume(AudioManager.STREAM_MUSIC, Math.max(1, max / 2), 0);
                    usage = AudioAttributes.USAGE_MEDIA;
                } catch (Exception ignored) {
                }
            }
            player = new MediaPlayer();
            player.setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(usage)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build());
            AssetFileDescriptor afd = getResources().openRawResourceFd(resFor(tone));
            player.setDataSource(afd.getFileDescriptor(), afd.getStartOffset(), afd.getLength());
            afd.close();
            player.setLooping(false);
            player.setOnCompletionListener(new MediaPlayer.OnCompletionListener() {
                @Override
                public void onCompletion(MediaPlayer mp) {
                    stopSelf();
                }
            });
            player.prepare();
            player.setVolume(1f, 1f);
            player.start();
            handler.removeCallbacks(stop);
            handler.postDelayed(stop, maxFor(tone));
        } catch (Exception e) {
            stopSelf();
        }
    }

    private void stopPlayback() {
        handler.removeCallbacks(stop);
        if (player != null) {
            try {
                if (player.isPlaying()) player.stop();
            } catch (Exception ignored) {
            }
            player.release();
            player = null;
        }
    }

    @Override
    public void onDestroy() {
        stopPlayback();
        super.onDestroy();
    }
}
