package com.lyun.timetable;

/** Offline life-restart simulator, based on SkyZengLu/liferestart-skyzl (MIT). */
public class LifeRestartActivity extends GameWebActivity {
    @Override
    protected String gameId() {
        return "liferestart";
    }

    @Override
    protected String gameTitle() {
        return "人生重开";
    }
}
