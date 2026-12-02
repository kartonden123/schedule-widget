package com.vibe.schedule;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.widget.RemoteViews;

import org.json.JSONArray;

import java.util.Calendar;

public class ScheduleWidgetProvider extends AppWidgetProvider {

    public static final String ACTION_AUTO_UPDATE = "com.vibe.schedule.AUTO_UPDATE";
    private static final long UPDATE_INTERVAL_MS = 1000L;

    private static final int[][] TIMES = {
            {13 * 3600 + 5 * 60, 13 * 3600 + 45 * 60},
            {13 * 3600 + 55 * 60, 14 * 3600 + 35 * 60},
            {14 * 3600 + 45 * 60, 15 * 3600 + 25 * 60},
            {15 * 3600 + 35 * 60, 16 * 3600 + 15 * 60},
            {16 * 3600 + 25 * 60, 17 * 3600 + 5 * 60},
            {17 * 3600 + 10 * 60, 17 * 3600 + 50 * 60},
            {17 * 3600 + 55 * 60, 18 * 3600 + 35 * 60},
    };

    static void requestUpdate(Context context) {
        AppWidgetManager manager = AppWidgetManager.getInstance(context);
        int[] ids = manager.getAppWidgetIds(new ComponentName(context, ScheduleWidgetProvider.class));
        new ScheduleWidgetProvider().onUpdate(context, manager, ids);
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        if (ACTION_AUTO_UPDATE.equals(intent.getAction())) {
            requestUpdate(context);
            scheduleNext(context);
        }
    }

    @Override
    public void onUpdate(Context context, AppWidgetManager manager, int[] appWidgetIds) {
        for (int id : appWidgetIds) {
            manager.updateAppWidget(id, buildViews(context));
        }
        scheduleNext(context);
    }

    @Override
    public void onEnabled(Context context) {
        scheduleNext(context);
    }

    @Override
    public void onDisabled(Context context) {
        AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (am != null) am.cancel(updatePendingIntent(context));
    }

    private static PendingIntent updatePendingIntent(Context context) {
        Intent intent = new Intent(context, ScheduleWidgetProvider.class).setAction(ACTION_AUTO_UPDATE);
        return PendingIntent.getBroadcast(context, 0, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static void scheduleNext(Context context) {
        AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        am.setExactAndAllowWhileIdle(AlarmManager.RTC,
                System.currentTimeMillis() + UPDATE_INTERVAL_MS, updatePendingIntent(context));
    }

    private RemoteViews buildViews(Context context) {
        RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.widget_schedule);

        String[] subjects = loadSubjects(context);
        Calendar cal = Calendar.getInstance();
        int nowSec = cal.get(Calendar.HOUR_OF_DAY) * 3600
                + cal.get(Calendar.MINUTE) * 60
                + cal.get(Calendar.SECOND);

        int nowIdx = -1, nextIdx = -1;
        for (int i = 0; i < TIMES.length; i++) {
            if (nowSec >= TIMES[i][0] && nowSec < TIMES[i][1]) nowIdx = i;
            else if (nowSec < TIMES[i][0] && nextIdx == -1) nextIdx = i;
        }

        int[] rowIds = {R.id.row1, R.id.row2, R.id.row3, R.id.row4, R.id.row5, R.id.row6, R.id.row7};
        int[] subjIds = {R.id.subj1, R.id.subj2, R.id.subj3, R.id.subj4, R.id.subj5, R.id.subj6, R.id.subj7};
        int[] badgeIds = {R.id.badge1, R.id.badge2, R.id.badge3, R.id.badge4, R.id.badge5, R.id.badge6, R.id.badge7};
        int[] timeIds = {R.id.time1, R.id.time2, R.id.time3, R.id.time4, R.id.time5, R.id.time6, R.id.time7};

        for (int i = 0; i < TIMES.length; i++) {
            views.setTextViewText(subjIds[i], subjects[i]);
            views.setTextColor(subjIds[i], Color.WHITE);
            views.setTextColor(timeIds[i], 0x8CFFFFFF);
            views.setInt(rowIds[i], "setBackgroundResource", R.drawable.widget_row);

            if (i == nowIdx) {
                views.setInt(rowIds[i], "setBackgroundResource", R.drawable.widget_row_now);
                views.setTextViewText(badgeIds[i], fmt(TIMES[i][1] - nowSec));
            } else if (i == nextIdx) {
                views.setInt(rowIds[i], "setBackgroundResource", R.drawable.widget_row_next);
                views.setTextViewText(badgeIds[i], "через " + fmt(TIMES[i][0] - nowSec));
            } else if (nowSec >= TIMES[i][1]) {
                views.setTextViewText(badgeIds[i], "✓");
                views.setTextColor(subjIds[i], 0x66FFFFFF);
                views.setTextColor(timeIds[i], 0x44FFFFFF);
            } else {
                views.setTextViewText(badgeIds[i], "");
            }
        }

        if (nowIdx != -1) {
            views.setTextViewText(R.id.status, "Сейчас: " + subjects[nowIdx] + " · " + fmt(TIMES[nowIdx][1] - nowSec));
        } else if (nextIdx != -1) {
            views.setTextViewText(R.id.status, "Перерыв · далее в " + fmtClock(TIMES[nextIdx][0]));
        } else {
            views.setTextViewText(R.id.status, "Уроки закончились");
        }

        Intent open = context.getPackageManager().getLaunchIntentForPackage(context.getPackageName());
        if (open != null) {
            PendingIntent pi = PendingIntent.getActivity(context, 0, open,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            views.setOnClickPendingIntent(R.id.widget_root, pi);
        }
        return views;
    }

    private static String[] loadSubjects(Context context) {
        String[] fallback = {"Урок 1", "Урок 2", "Урок 3", "Урок 4", "Урок 5", "Урок 6", "Урок 7"};
        SharedPreferences prefs = context.getSharedPreferences("schedule", Context.MODE_PRIVATE);
        try {
            JSONArray arr = new JSONArray(prefs.getString("subjects", null));
            String[] out = new String[TIMES.length];
            for (int i = 0; i < TIMES.length; i++) out[i] = arr.optString(i, fallback[i]);
            return out;
        } catch (Exception e) {
            return fallback;
        }
    }

    private static String fmt(int seconds) {
        int m = seconds / 60;
        int s = seconds % 60;
        return m + ":" + String.format("%02d", s);
    }

    private static String fmtClock(int seconds) {
        return String.format("%02d:%02d", seconds / 3600, (seconds % 3600) / 60);
    }
}
