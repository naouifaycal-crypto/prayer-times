package com.flash.prayer;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** يستيقظ كل دقيقة لتحديث نصّ الإشعار الدائم (الصلاة القادمة والوقت المتبقي). */
public class OngoingReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        Notifications.showOngoing(context);
        Notifications.scheduleOngoingTick(context);
    }
}
