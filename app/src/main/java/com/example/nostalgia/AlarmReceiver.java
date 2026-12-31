package com.example.nostalgia;

// ---- Imports: Android framework classes ----
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

// ---- Imports: AndroidX compatibility classes (work on older Android versions) ----
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;

/**
 * Receives the alarm broadcast that AlarmManager fires at a reminder's scheduled time.
 * It shows a notification and, for repeating reminders, schedules the next occurrence.
 */
public class AlarmReceiver extends BroadcastReceiver {

    // Unique ID of the notification channel (Android 8.0+ requires channels).
    private static final String CHANNEL_ID = "nostalgia_memory_reminders";

    @Override
    public void onReceive(Context context, Intent intent) {

        // Ignore broadcasts that carry no Intent.
        if (intent == null) {
            return;
        }

        // ---- 1. Read the reminder details attached to the Intent when the alarm was set ----
        String reminderId   = intent.getStringExtra("reminderId");
        String title        = intent.getStringExtra("title");
        String message      = intent.getStringExtra("message");
        String time         = intent.getStringExtra("time");
        String date         = intent.getStringExtra("date");
        String repeatType   = intent.getStringExtra("repeatType");
        String selectedDays = intent.getStringExtra("selectedDays");

        // ---- 2. Fall back to default text if the title or message is missing or blank ----
        if (title == null || title.trim().isEmpty()) {
            title = "Capture a Memory";
        }

        if (message == null || message.trim().isEmpty()) {
            message = "Take a moment to save a memory in NOSTALGIA.";
        }

        // ---- 3. Build the notification ----

        // Make sure the channel exists before posting to it (safe to call repeatedly).
        createNotificationChannel(context);

        // Intent that opens the app when the user taps the notification.
        Intent openAppIntent = new Intent(context, HomeActivity.class);

        // CLEAR_TOP + SINGLE_TOP: reuse an already-open HomeActivity instead of stacking copies.
        openAppIntent.setFlags(
                Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP
        );

        // Wrap the Intent in a PendingIntent so the system can launch it on the user's behalf.
        // FLAG_IMMUTABLE is required when targeting Android 12+ (security).
        PendingIntent contentIntent = PendingIntent.getActivity(
                context,
                1001,                       // request code (identifies this PendingIntent)
                openAppIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification)           // small icon in the status bar
                .setContentTitle(title)                             // bold first line
                .setContentText(message)                            // one-line body text
                .setStyle(new NotificationCompat.BigTextStyle()
                        .bigText(message))                          // expands to show the full message
                .setPriority(NotificationCompat.PRIORITY_HIGH)      // high priority (pre-Android 8 behavior)
                .setCategory(NotificationCompat.CATEGORY_REMINDER)  // tells the system this is a reminder
                .setAutoCancel(true)                                // removes the notification when tapped
                .setContentIntent(contentIntent);                   // action performed on tap

        NotificationManagerCompat notificationManager = NotificationManagerCompat.from(context);

        // ---- 4. Post the notification, checking permission on Android 13+ ----
        try {
            // Android 13 (API 33) added a runtime POST_NOTIFICATIONS permission.
            // Below API 33 the permission is granted at install time, so posting is allowed.
            if (Build.VERSION.SDK_INT < 33 || context.checkSelfPermission(
                    android.Manifest.permission.POST_NOTIFICATIONS
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED) {

                // Use the reminder ID as the notification ID, so re-posting the same reminder
                // replaces its notification instead of creating a duplicate.
                // If there is no ID, fall back to the current time (in milliseconds, truncated to int).
                notificationManager.notify(
                        reminderId != null
                                ? reminderId.hashCode()
                                : (int) System.currentTimeMillis(),
                        builder.build()
                );
            }
        } catch (SecurityException e) {
            // Thrown if the permission is missing or revoked; log it and carry on.
            e.printStackTrace();
        }

        // 5. Schedule the next alarm for repeating reminders
        // "Once" reminders are finished after this alarm, so nothing more is scheduled for them.
        if (reminderId != null
                && time != null
                && repeatType != null
                && !repeatType.equalsIgnoreCase("Once")) {

            // Create a Reminder object describing the next occurrence.
            // The final `true` is passed through as-is; its meaning is defined in the Reminder class,
            // which is not part of this file.
            Reminder nextReminder = new Reminder(
                    reminderId,
                    title,
                    message,
                    time,
                    date,
                    repeatType,
                    selectedDays != null ? selectedDays : "",   // use "" instead of null
                    true
            );

            // The scheduler works out the next trigger time and sets the alarm.
            ReminderScheduler.scheduleReminder(
                    context,
                    nextReminder
            );
        }
    }

    /**
     * Creates the notification channel. Channels are required on Android 8.0 (API 26) and above.
     * A channel groups notifications and lets the user control them in system Settings.
     * Creating a channel that already exists just updates it, so calling this repeatedly is safe.
     */
    private void createNotificationChannel(Context context) {

        // Channels do not exist before Android 8.0, so skip this on older versions.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {

            // Name and description shown to the user in Settings > Notifications.
            CharSequence channelName = "Memory Reminders";
            String channelDescription = "Notifications for your NOSTALGIA memories and reminders.";

            // HIGH importance: plays a sound and appears as a heads-up banner.
            int importance = NotificationManager.IMPORTANCE_HIGH;

            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID,
                    channelName,
                    importance
            );

            channel.setDescription(channelDescription);
            channel.enableVibration(true);      // vibrate when a notification arrives

            // Look up the system NotificationManager and register the channel.
            NotificationManager manager = context.getSystemService(NotificationManager.class);

            if (manager != null) {
                manager.createNotificationChannel(channel);
            }
        }
    }
}