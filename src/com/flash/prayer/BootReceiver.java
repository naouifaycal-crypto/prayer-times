package com.flash.prayer;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/**
 * يعيد جدولة تنبيه الصلاة بعد إعادة تشغيل الهاتف أو تغيير الوقت/المنطقة،
 * لأن المنبهات المؤقتة تُفقد عند الإطفاء.
 */
public class BootReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        String action = intent.getAction();
        if (action == null) return;
        if (action.equals(Intent.ACTION_BOOT_COMPLETED)
                || action.equals(Intent.ACTION_MY_PACKAGE_REPLACED)
                || action.equals(Intent.ACTION_TIME_CHANGED)
                || action.equals(Intent.ACTION_TIMEZONE_CHANGED)) {
            Notifications.ensureChannel(context);
            // إن كنا في وضع الصامت المؤقت: نُعيد الصوت عند انتهاء المدة أو نعيد جدولة الإرجاع.
            SilentMode.onBoot(context);
            Notifications.scheduleNext(context);
            Notifications.showOngoing(context);
        }
    }
}
