package com.example.nostalgia;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

public class ReminderScheduler {

    public static final String ACTION_REMINDER =
            "com.example.nostalgia.ACTION_MEMORY_REMINDER";

    private static final String PREFS_NAME = "nostalgia_scheduled_reminders";
    private static final String REMINDERS_KEY = "reminders";

    private static final String DATE_FORMAT = "yyyy-MM-dd";
    private static final String TIME_FORMAT = "HH:mm";

    public static boolean scheduleReminder(Context context, Reminder reminder) {

        if (context == null || reminder == null
                || reminder.getId() == null
                || !reminder.isEnabled()) {
            return false;
        }

        AlarmManager alarmManager =
                (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);

        if (alarmManager == null) {
            return false;
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                && !alarmManager.canScheduleExactAlarms()) {

            Intent settingsIntent = new Intent(
                    Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM
            );

            settingsIntent.setData(
                    Uri.parse("package:" + context.getPackageName())
            );

            settingsIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(settingsIntent);

            return false;
        }

        Calendar reminderCalendar = getReminderCalendar(reminder);

        if (reminderCalendar == null) {
            return false;
        }

        Intent intent = new Intent(context, AlarmReceiver.class);
        intent.setAction(ACTION_REMINDER);

        intent.putExtra("reminderId", reminder.getId());
        intent.putExtra("title", reminder.getTitle());
        intent.putExtra("message", reminder.getMessage());
        intent.putExtra("time", reminder.getTime());
        intent.putExtra("date", reminder.getDate());
        intent.putExtra("repeatType", reminder.getRepeatType());
        intent.putExtra("selectedDays", reminder.getSelectedDays());

        PendingIntent pendingIntent = PendingIntent.getBroadcast(
                context,
                reminder.getId().hashCode(),
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT
                        | PendingIntent.FLAG_IMMUTABLE
        );

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    reminderCalendar.getTimeInMillis(),
                    pendingIntent
            );
        } else {
            alarmManager.setExact(
                    AlarmManager.RTC_WAKEUP,
                    reminderCalendar.getTimeInMillis(),
                    pendingIntent
            );
        }

        saveReminderLocally(context, reminder);

        return true;
    }

    private static Calendar getReminderCalendar(Reminder reminder) {

        Calendar now = Calendar.getInstance();
        Calendar target = (Calendar) now.clone();

        String time = reminder.getTime();

        if (time == null || !time.matches("\\d{2}:\\d{2}")) {
            return null;
        }

        try {
            SimpleDateFormat timeFormat =
                    new SimpleDateFormat(TIME_FORMAT, Locale.ENGLISH);
            timeFormat.setLenient(false);

            Date parsedTime = timeFormat.parse(time);

            if (parsedTime == null) {
                return null;
            }

            Calendar parsedCalendar = Calendar.getInstance();
            parsedCalendar.setTime(parsedTime);

            target.set(Calendar.HOUR_OF_DAY,
                    parsedCalendar.get(Calendar.HOUR_OF_DAY));
            target.set(Calendar.MINUTE,
                    parsedCalendar.get(Calendar.MINUTE));
            target.set(Calendar.SECOND, 0);
            target.set(Calendar.MILLISECOND, 0);

            String repeatType = reminder.getRepeatType();

            if (repeatType == null) {
                repeatType = "Once";
            }

            switch (repeatType) {

                case "Once":
                    String date = reminder.getDate();

                    if (date == null || date.trim().isEmpty()) {
                        return null;
                    }

                    SimpleDateFormat dateFormat =
                            new SimpleDateFormat(DATE_FORMAT, Locale.ENGLISH);
                    dateFormat.setLenient(false);

                    Date parsedDate = dateFormat.parse(date);

                    if (parsedDate == null) {
                        return null;
                    }

                    Calendar selectedDate = Calendar.getInstance();
                    selectedDate.setTime(parsedDate);

                    target.set(Calendar.YEAR,
                            selectedDate.get(Calendar.YEAR));
                    target.set(Calendar.MONTH,
                            selectedDate.get(Calendar.MONTH));
                    target.set(Calendar.DAY_OF_MONTH,
                            selectedDate.get(Calendar.DAY_OF_MONTH));

                    if (target.getTimeInMillis() <= now.getTimeInMillis()) {
                        return null;
                    }
                    break;

                case "Daily":
                    if (target.getTimeInMillis() <= now.getTimeInMillis()) {
                        target.add(Calendar.DAY_OF_MONTH, 1);
                    }
                    break;

                case "Weekdays":
                    moveToNextAllowedDay(target, now, false, null);
                    break;

                case "Weekly":
                    String weeklyDate = reminder.getDate();

                    if (weeklyDate != null && !weeklyDate.trim().isEmpty()) {
                        SimpleDateFormat weeklyFormat =
                                new SimpleDateFormat(DATE_FORMAT, Locale.ENGLISH);
                        weeklyFormat.setLenient(false);

                        Date weeklyParsedDate = weeklyFormat.parse(weeklyDate);

                        if (weeklyParsedDate != null) {
                            Calendar anchor = Calendar.getInstance();
                            anchor.setTime(weeklyParsedDate);

                            target.set(Calendar.DAY_OF_WEEK,
                                    anchor.get(Calendar.DAY_OF_WEEK));

                            if (target.getTimeInMillis() <= now.getTimeInMillis()) {
                                target.add(Calendar.DAY_OF_MONTH, 7);
                            }
                        } else if (target.getTimeInMillis()
                                <= now.getTimeInMillis()) {
                            target.add(Calendar.DAY_OF_MONTH, 7);
                        }
                    } else if (target.getTimeInMillis()
                            <= now.getTimeInMillis()) {
                        target.add(Calendar.DAY_OF_MONTH, 7);
                    }
                    break;

                case "Selected days":
                    Set<String> selectedDays =
                            parseSelectedDays(reminder.getSelectedDays());

                    if (selectedDays.isEmpty()) {
                        return null;
                    }

                    moveToNextAllowedDay(
                            target, now, true, selectedDays
                    );
                    break;

                default:
                    return null;
            }

            return target;

        } catch (ParseException | IllegalArgumentException e) {
            e.printStackTrace();
            return null;
        }
    }

    private static void moveToNextAllowedDay(
            Calendar target,
            Calendar now,
            boolean useSelectedDays,
            Set<String> selectedDays) {

        for (int i = 0; i < 8; i++) {

            boolean isFuture =
                    target.getTimeInMillis() > now.getTimeInMillis();

            String dayName = getDayName(target);

            boolean allowed;

            if (useSelectedDays) {
                allowed = selectedDays.contains(dayName);
            } else {
                int day = target.get(Calendar.DAY_OF_WEEK);

                allowed = day != Calendar.SATURDAY
                        && day != Calendar.SUNDAY;
            }

            if (isFuture && allowed) {
                return;
            }

            target.add(Calendar.DAY_OF_MONTH, 1);
        }
    }

    private static Set<String> parseSelectedDays(String selectedDays) {

        Set<String> result = new HashSet<>();

        if (selectedDays == null || selectedDays.trim().isEmpty()) {
            return result;
        }

        String[] days = selectedDays.split(",");

        for (String day : days) {
            String cleaned = day.trim();

            if (!cleaned.isEmpty()) {
                result.add(cleaned);
            }
        }

        return result;
    }

    private static String getDayName(Calendar calendar) {
        return new SimpleDateFormat("EEE", Locale.ENGLISH)
                .format(calendar.getTime());
    }

    // Save reminder information locally for restoration after reboot.
    private static void saveReminderLocally(
            Context context, Reminder reminder) {

        SharedPreferences prefs = context.getSharedPreferences(
                PREFS_NAME, Context.MODE_PRIVATE
        );

        JSONArray reminders = getSavedReminders(context);
        JSONArray updated = new JSONArray();

        try {
            for (int i = 0; i < reminders.length(); i++) {
                JSONObject item = reminders.getJSONObject(i);

                if (!reminder.getId().equals(item.optString("id"))) {
                    updated.put(item);
                }
            }

            JSONObject object = new JSONObject();
            object.put("id", reminder.getId());
            object.put("title", reminder.getTitle());
            object.put("message", reminder.getMessage());
            object.put("time", reminder.getTime());
            object.put("date", reminder.getDate());
            object.put("repeatType", reminder.getRepeatType());
            object.put("selectedDays", reminder.getSelectedDays());
            object.put("enabled", reminder.isEnabled());

            updated.put(object);

            prefs.edit().putString(REMINDERS_KEY, updated.toString()).apply();

        } catch (JSONException e) {
            e.printStackTrace();
        }
    }

    private static JSONArray getSavedReminders(Context context) {

        SharedPreferences prefs = context.getSharedPreferences(
                PREFS_NAME, Context.MODE_PRIVATE
        );

        String saved = prefs.getString(REMINDERS_KEY, "[]");

        try {
            return new JSONArray(saved);
        } catch (JSONException e) {
            e.printStackTrace();
            return new JSONArray();
        }
    }

    // Remove a reminder from local storage.
    private static void removeReminderLocally(
            Context context, String reminderId) {

        JSONArray reminders = getSavedReminders(context);
        JSONArray updated = new JSONArray();

        for (int i = 0; i < reminders.length(); i++) {
            JSONObject item = reminders.optJSONObject(i);

            if (item != null
                    && !reminderId.equals(item.optString("id"))) {
                updated.put(item);
            }
        }

        context.getSharedPreferences(
                PREFS_NAME, Context.MODE_PRIVATE
        ).edit().putString(REMINDERS_KEY, updated.toString()).apply();
    }

    // Restore saved reminders after the phone restarts.
    public static void restoreReminders(Context context) {

        JSONArray reminders = getSavedReminders(context);

        for (int i = 0; i < reminders.length(); i++) {

            JSONObject object = reminders.optJSONObject(i);

            if (object == null) {
                continue;
            }

            Reminder reminder = new Reminder(
                    object.optString("id"),
                    object.optString("title"),
                    object.optString("message"),
                    object.optString("time"),
                    object.optString("date"),
                    object.optString("repeatType"),
                    object.optString("selectedDays"),
                    object.optBoolean("enabled", true)
            );

            if (reminder.isEnabled()) {
                scheduleReminder(context, reminder);
            }
        }
    }

    public static void cancelReminder(
            Context context, String reminderId) {

        if (context == null || reminderId == null) {
            return;
        }

        Intent intent = new Intent(context, AlarmReceiver.class);
        intent.setAction(ACTION_REMINDER);

        PendingIntent pendingIntent = PendingIntent.getBroadcast(
                context,
                reminderId.hashCode(),
                intent,
                PendingIntent.FLAG_NO_CREATE
                        | PendingIntent.FLAG_IMMUTABLE
        );

        if (pendingIntent != null) {

            AlarmManager alarmManager =
                    (AlarmManager) context.getSystemService(
                            Context.ALARM_SERVICE
                    );

            if (alarmManager != null) {
                alarmManager.cancel(pendingIntent);
            }

            pendingIntent.cancel();
        }

        removeReminderLocally(context, reminderId);
    }
}
