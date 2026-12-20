package com.flash.prayer;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** يُستقبل عند دخول وقت الصلاة أو قبلها بدقائق: يعرض الإشعار، يشغّل الرنة، ثم يجدول التالية. */
public class PrayerReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        // منبه الإرجاع بعد انتهاء مدة الصامت: يعيد صوت الهاتف ولا شيء غيره.
        if (SilentMode.ACTION_RESTORE.equals(intent.getAction())) {
            SilentMode.restore(context);
            return;
        }

        String name = intent.getStringExtra(Notifications.EXTRA_NAME);
        if (name == null || name.isEmpty()) name = "الصلاة";

        if (intent.getBooleanExtra(Notifications.EXTRA_PRE, false)) {
            // تنبيه ما قبل الأذان: لا رنة أذان ولا إعادة جدولة،
            // فمنبه الأذان نفسه ما زال مضبوطًا في AlarmManager.
            Notifications.showPre(context, name, intent.getIntExtra(Notifications.EXTRA_PRE_MIN, 10));
            Notifications.markPreShown(context, name,
                    intent.getLongExtra(Notifications.EXTRA_PRE_AT, 0L));
            Notifications.showOngoing(context);
            return;
        }

        Notifications.show(context, name);
        // «الصامت بعد الأذان»: يحوّل الهاتف للصامت لمدة يحدّدها المستخدم (يُجدول الإرجاع تلقائيًا).
        SilentMode.onAdhan(context);
        if (Notifications.soundEnabled(context) && Notifications.alarmSilent(context)) {
            // الرنة المختارة (تكبيرتان أو أذان كامل) على مسار المنبّه.
            ToneService.startSaved(context);
        }
        Notifications.scheduleNext(context);
        Notifications.showOngoing(context);
    }
}
