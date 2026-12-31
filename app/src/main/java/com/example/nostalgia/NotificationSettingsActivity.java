package com.example.nostalgia;

import android.Manifest;
import android.app.AlarmManager;
import android.app.TimePickerDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.widget.CheckBox;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

public class NotificationSettingsActivity extends BaseActivity {

    private static final int NOTIFICATION_PERMISSION_REQUEST = 2001;

    private static final String REMINDER_ID =
            "nostalgia_daily_memory_reminder";

    private static final String REMINDER_TITLE =
            "A little moment worth remembering ♡";

    private static final String REMINDER_MESSAGE =
            "Don't forget to capture today's memories! Open NOSTALGIA and save a moment from your day.";

    private DatabaseReference settingsRef;

    private Switch switchAllNotifications;
    private Switch switchDailyReminder;

    private TextView txtReminderTime;

    private CheckBox[] dayChecks;

    private final String[] dayNames = {
            "Sunday", "Monday", "Tuesday", "Wednesday",
            "Thursday", "Friday", "Saturday"
    };

    private final String[] shortDayNames = {
            "Sun", "Mon", "Tue", "Wed",
            "Thu", "Fri", "Sat"
    };

    private boolean loadingSettings = true;

    private int reminderHour = 21;
    private int reminderMinute = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_notification_settings);

        if (FirebaseAuth.getInstance().getCurrentUser() == null) {
            Toast.makeText(this,
                    "Please log in first.",
                    Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        String userId = FirebaseAuth.getInstance()
                .getCurrentUser().getUid();

        settingsRef = FirebaseDatabase.getInstance()
                .getReference("nostalgia")
                .child("users")
                .child(userId)
                .child("notificationSettings");

        connectViews();
        setupClickListeners();
        setupBottomNavigation();
        loadSettings();
    }

    private void connectViews() {

        switchAllNotifications =
                findViewById(R.id.switchAllNotifications);

        switchDailyReminder =
                findViewById(R.id.switchDailyReminder);

        txtReminderTime =
                findViewById(R.id.txtReminderTime);

        dayChecks = new CheckBox[]{
                findViewById(R.id.daySun),
                findViewById(R.id.dayMon),
                findViewById(R.id.dayTue),
                findViewById(R.id.dayWed),
                findViewById(R.id.dayThu),
                findViewById(R.id.dayFri),
                findViewById(R.id.daySat)
        };
    }

    private void loadSettings() {

        settingsRef.get().addOnSuccessListener(snapshot -> {

            loadingSettings = true;

            switchAllNotifications.setChecked(
                    getBoolean(snapshot, "allNotifications", true));

            // One visible switch controls the reminder.
            // Keep the legacy field enabled for compatibility with existing scheduling code.
            switchDailyReminder.setChecked(true);

            reminderHour = getInt(snapshot, "reminderHour", 21);
            reminderMinute = getInt(snapshot, "reminderMinute", 0);

            DataSnapshot daysSnapshot = snapshot.child("repeatDays");

            for (int i = 0; i < dayChecks.length; i++) {

                Boolean savedDay = daysSnapshot
                        .child(dayNames[i])
                        .getValue(Boolean.class);

                dayChecks[i].setChecked(
                        savedDay == null || savedDay
                );
            }

            updateTimeLabel();
            updateDayAppearance();
            updateControlsEnabled();

            loadingSettings = false;

            syncDailyReminder(false);

        }).addOnFailureListener(e -> {

            loadingSettings = false;

            Toast.makeText(this,
                    "Unable to load notification settings.",
                    Toast.LENGTH_SHORT).show();
        });
    }

    private boolean getBoolean(
            DataSnapshot snapshot,
            String key,
            boolean defaultValue) {

        Boolean value = snapshot.child(key).getValue(Boolean.class);

        return value == null ? defaultValue : value;
    }

    private int getInt(
            DataSnapshot snapshot,
            String key,
            int defaultValue) {

        Integer value = snapshot.child(key).getValue(Integer.class);

        return value == null ? defaultValue : value;
    }

    private void setupClickListeners() {

        findViewById(R.id.btnBack)
                .setOnClickListener(v -> finish());

        switchAllNotifications.setOnCheckedChangeListener(
                (buttonView, checked) -> {

                    if (loadingSettings) return;

                    saveValue("allNotifications", checked);

                    updateControlsEnabled();
                    syncDailyReminder(true);
                });

        findViewById(R.id.rowReminderTime)
                .setOnClickListener(v -> showReminderTimePicker());

        for (int i = 0; i < dayChecks.length; i++) {

            final int index = i;

            dayChecks[i].setOnCheckedChangeListener(
                    (buttonView, checked) -> {

                        if (loadingSettings) return;

                        settingsRef.child("repeatDays")
                                .child(dayNames[index])
                                .setValue(checked);

                        updateDayAppearance();
                        syncDailyReminder(true);
                    });
        }
    }

    private void showReminderTimePicker() {

        if (!switchAllNotifications.isChecked()) {
            return;
        }

        TimePickerDialog picker = new TimePickerDialog(
                this,
                (view, selectedHour, selectedMinute) -> {

                    reminderHour = selectedHour;
                    reminderMinute = selectedMinute;

                    saveValue("reminderHour", reminderHour);
                    saveValue("reminderMinute", reminderMinute);

                    updateTimeLabel();
                    syncDailyReminder(true);
                },
                reminderHour,
                reminderMinute,
                false
        );

        picker.show();
    }

    private void updateTimeLabel() {

        String period = reminderHour >= 12 ? "PM" : "AM";

        int displayHour = reminderHour % 12;

        if (displayHour == 0) {
            displayHour = 12;
        }

        txtReminderTime.setText(
                String.format(
                        Locale.getDefault(),
                        "%d:%02d %s",
                        displayHour,
                        reminderMinute,
                        period
                )
        );
    }

    private void updateDayAppearance() {

        for (CheckBox day : dayChecks) {

            if (day.isChecked()) {
                day.setTextColor(0xFFFFFFFF);
            } else {
                day.setTextColor(0xFF66584D);
            }
        }
    }

    private void updateControlsEnabled() {

        boolean masterEnabled = switchAllNotifications.isChecked();

        boolean reminderEnabled = masterEnabled;

        txtReminderTime.setEnabled(reminderEnabled);
        findViewById(R.id.rowReminderTime)
                .setEnabled(reminderEnabled);

        for (CheckBox day : dayChecks) {
            day.setEnabled(reminderEnabled);
        }
    }

    private void syncDailyReminder(boolean requestPermission) {

        if (loadingSettings) return;

        boolean reminderEnabled = switchAllNotifications.isChecked();

        if (!reminderEnabled) {
            ReminderScheduler.cancelReminder(this, REMINDER_ID);
            return;
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {

            boolean hasPermission = ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED;

            if (!hasPermission) {

                if (requestPermission) {
                    requestPermissions(
                            new String[]{
                                    Manifest.permission.POST_NOTIFICATIONS
                            },
                            NOTIFICATION_PERMISSION_REQUEST
                    );
                }

                return;
            }
        }

        ArrayList<String> selectedDays = new ArrayList<>();

        for (int i = 0; i < dayChecks.length; i++) {

            if (dayChecks[i].isChecked()) {
                selectedDays.add(shortDayNames[i]);
            }
        }

        if (selectedDays.isEmpty()) {

            ReminderScheduler.cancelReminder(this, REMINDER_ID);

            Toast.makeText(this,
                    "Please select at least one day.",
                    Toast.LENGTH_SHORT).show();

            return;
        }

        StringBuilder daysText = new StringBuilder();

        for (String day : selectedDays) {

            if (daysText.length() > 0) {
                daysText.append(",");
            }

            daysText.append(day);
        }

        String time = String.format(
                Locale.US,
                "%02d:%02d",
                reminderHour,
                reminderMinute
        );

        String today = new SimpleDateFormat(
                "yyyy-MM-dd",
                Locale.ENGLISH
        ).format(new Date());

        Reminder reminder = new Reminder(
                REMINDER_ID,
                REMINDER_TITLE,
                REMINDER_MESSAGE,
                time,
                today,
                "Selected days",
                daysText.toString(),
                true
        );

        boolean scheduled =
                ReminderScheduler.scheduleReminder(this, reminder);

        if (!scheduled) {

            Toast.makeText(this,
                    "Please allow exact alarms to schedule your reminder.",
                    Toast.LENGTH_LONG).show();
        }
    }

    @Override
    public void onRequestPermissionsResult(
            int requestCode,
            String[] permissions,
            int[] grantResults) {

        super.onRequestPermissionsResult(
                requestCode,
                permissions,
                grantResults
        );

        if (requestCode == NOTIFICATION_PERMISSION_REQUEST) {

            if (grantResults.length > 0
                    && grantResults[0] == PackageManager.PERMISSION_GRANTED) {

                syncDailyReminder(false);

            } else {

                Toast.makeText(this,
                        "Notification permission is needed for memory reminders.",
                        Toast.LENGTH_LONG).show();
            }
        }
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (settingsRef == null || loadingSettings) return;

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {

            AlarmManager alarmManager =
                    (AlarmManager) getSystemService(ALARM_SERVICE);

            if (alarmManager != null
                    && alarmManager.canScheduleExactAlarms()) {

                syncDailyReminder(false);
            }

        } else {

            syncDailyReminder(false);
        }
    }

    private void saveValue(String key, Object value) {

        if (settingsRef == null) return;

        settingsRef.child(key)
                .setValue(value)
                .addOnFailureListener(e ->
                        Toast.makeText(this,
                                "Unable to save setting.",
                                Toast.LENGTH_SHORT).show());
    }

    private void setupBottomNavigation() {

        findViewById(R.id.navHome)
                .setOnClickListener(v -> finish());

        findViewById(R.id.navCalendar)
                .setOnClickListener(v ->
                        startActivity(new Intent(
                                this,
                                CalendarActivity.class
                        )));

        findViewById(R.id.navCreate)
                .setOnClickListener(v ->
                        startActivity(new Intent(
                                this,
                                CreateMemoryActivity.class
                        )));

        findViewById(R.id.navLocation)
                .setOnClickListener(v ->
                        startActivity(new Intent(
                                this,
                                MemoryTrailsActivity.class
                        )));

        findViewById(R.id.navProfile)
                .setOnClickListener(v ->
                        startActivity(new Intent(
                                this,
                                ProfileActivity.class
                        )));
    }
}
