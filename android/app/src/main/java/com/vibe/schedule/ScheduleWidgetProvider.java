package com.vibe.schedule;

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

    private static final int[][] TIMES = {
            {13 * 60 + 5, 13 * 60 + 45},
            {13 * 60 + 55, 14 * 60 + 35},
            {14 * 60 + 45, 15 * 60 + 25},
            {15 * 60 + 35, 16 * 60 + 15},
            {16 * 60 + 25, 17 * 60 + 5},
            {17 * 60 + 10, 17 * 60 + 50},
            {17 * 60 + 55, 18 * 60 + 35},
    };

    static void requestUpdate(Context context) {
        AppWidgetManager manager = AppWidgetManager.getInstance(context);
        int[] ids = manager.getAppWidgetIds(new ComponentName(context, ScheduleWidgetProvider.class));
        new ScheduleWidgetProvider().onUpdate(context, manager, ids);
    }

    @Override
    public void onUpdate(Context context, AppWidgetManager manager, int[] appWidgetIds) {
        for (int id : appWidgetIds) {
            manager.updateAppWidget(id, buildViews(context));
        }
    }

    @Override
    public void onEnabled(Context context) {
        requestUpdate(context);
    }

    private RemoteViews buildViews(Context context) {
        RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.widget_schedule);

        String[] subjects = loadSubjects(context);
        Calendar cal = Calendar.getInstance();
        int nowMin = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE);

        int nowIdx = -1, nextIdx = -1;
        for (int i = 0; i < TIMES.length; i++) {
            if (nowMin >= TIMES[i][0] && nowMin < TIMES[i][1]) nowIdx = i;
            else if (nowMin < TIMES[i][0] && nextIdx == -1) nextIdx = i;
        }

        int[] rowIds = {R.id.row1, R.id.row2, R.id.row3, R.id.row4, R.id.row5, R.id.row6, R.id.row7};
        int[] subjIds = {R.id.subj1, R.id.subj2, R.id.subj3, R.id.subj4, R.id.subj5, R.id.subj6, R.id.subj7};
        int[] badgeIds = {R.id.badge1, R.id.badge2, R.id.badge3, R.id.badge4, R.id.badge5, R.id.badge6, R.id.badge7};
        int[] timeIds = {R.id.time1, R.id.time2, R.id.time3, R.id.time4, R.id.time5, R.id.time6, R.id.time7};

        for (int i = 0; i < TIMES.length; i++) {
            views.setTextViewText(subjIds[i], subjects[i]);
            views.setTextColor(subjIds[i], Color.WHITE);
            views.setTextColor(timeIds[i], 0xAAFFFFFF);
            views.setInt(rowIds[i], "setBackgroundResource", R.drawable.widget_row);

            if (i == nowIdx) {
                views.setInt(rowIds[i], "setBackgroundResource", R.drawable.widget_row_now);
                views.setTextViewText(badgeIds[i], "⏳ " + Math.max(0, TIMES[i][1] - nowMin) + " мин");
            } else if (i == nextIdx) {
                views.setInt(rowIds[i], "setBackgroundResource", R.drawable.widget_row_next);
                views.setTextViewText(badgeIds[i], "через " + (TIMES[i][0] - nowMin) + " мин");
            } else if (nowMin >= TIMES[i][1]) {
                views.setTextViewText(badgeIds[i], "✔");
                views.setTextColor(subjIds[i], 0x66FFFFFF);
                views.setTextColor(timeIds[i], 0x44FFFFFF);
            } else {
                views.setTextViewText(badgeIds[i], "");
            }
        }

        if (nowIdx != -1) {
            views.setTextViewText(R.id.status, "Сейчас: " + subjects[nowIdx]);
        } else if (nextIdx != -1) {
            views.setTextViewText(R.id.status, "Перерыв · далее в " + fmt(TIMES[nextIdx][0]));
        } else {
            views.setTextViewText(R.id.status, "Уроки закончились 🎉");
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

    private static String fmt(int minutes) {
        return String.format("%02d:%02d", minutes / 60, minutes % 60);
    }
}
