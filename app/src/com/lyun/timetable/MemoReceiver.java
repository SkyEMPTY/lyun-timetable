package com.lyun.timetable;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class MemoReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null) return;
        MemoNotifier.show(context, new Intent(intent));
        MemoScheduler.scheduleAll(context);
    }
}
