package com.lyun.timetable;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class PomodoroReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        PomodoroManager.onAlarm(context);
    }
}
