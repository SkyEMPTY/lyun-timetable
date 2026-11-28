package com.lyun.timetable;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class ReminderReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null) return;
        ReminderNotifier.show(context, new Intent(intent));
        // Roll the 28-day horizon forward after each delivered reminder.
        ReminderScheduler.scheduleAll(context);
    }
}
