package com.example.nostalgia;

import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

public class ReminderActivity extends BaseActivity {

    private LinearLayout reminderListContainer;
    private TextView txtNoReminders;

    private DatabaseReference remindersRef;
    private FirebaseAuth auth;

    private final Calendar selectedDate = Calendar.getInstance();
    private int selectedHour = 9;
    private int selectedMinute = 0;
    private String selectedRepeat = "Once";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_reminder);

        reminderListContainer = findViewById(R.id.reminderListContainer);
        txtNoReminders = findViewById(R.id.txtNoReminders);

        auth = FirebaseAuth.getInstance();

        if (auth.getCurrentUser() == null) {
            Toast.makeText(this, "Please log in first.", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        String userId = auth.getCurrentUser().getUid();

        remindersRef = FirebaseDatabase.getInstance()
                .getReference("nostalgia")
                .child("users")
                .child(userId)
                .child("reminders");

        findViewById(R.id.btnReminderBack).setOnClickListener(v -> finish());

        findViewById(R.id.btnAddReminder).setOnClickListener(v ->
                showReminderDialog(null, null));

        setupBottomNavigation();
        loadReminders();
    }

    private void setupBottomNavigation() {

        findViewById(R.id.navHome).setOnClickListener(v ->
                finish());

        findViewById(R.id.navCalendar).setOnClickListener(v ->
                Toast.makeText(this, "Calendar", Toast.LENGTH_SHORT).show());

        findViewById(R.id.navCreate).setOnClickListener(v ->
                startActivity(new android.content.Intent(
                        this, CreateMemoryActivity.class)));

        findViewById(R.id.navLocation).setOnClickListener(v ->
                startActivity(new android.content.Intent(
                        this, MemoryTrailsActivity.class)));

        findViewById(R.id.navProfile).setOnClickListener(v ->
                Toast.makeText(this, "Profile page coming soon", Toast.LENGTH_SHORT).show());
    }

    private void loadReminders() {

        remindersRef.addValueEventListener(new ValueEventListener() {

            @Override
            public void onDataChange(DataSnapshot snapshot) {

                reminderListContainer.removeAllViews();

                if (!snapshot.exists()) {
                    txtNoReminders.setVisibility(View.VISIBLE);
                    return;
                }

                txtNoReminders.setVisibility(View.GONE);

                for (DataSnapshot item : snapshot.getChildren()) {

                    Reminder reminder = item.getValue(Reminder.class);

                    if (reminder != null) {
                        reminder.setId(item.getKey());
                        addReminderCard(reminder);
                    }
                }
            }

            @Override
            public void onCancelled(DatabaseError error) {
                Toast.makeText(ReminderActivity.this,
                        "Unable to load reminders.",
                        Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void addReminderCard(Reminder reminder) {

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(18, 16, 18, 16);

        android.graphics.drawable.GradientDrawable background =
                new android.graphics.drawable.GradientDrawable();
        background.setColor(android.graphics.Color.parseColor("#FBF7F0"));
        background.setCornerRadius(24);
        background.setStroke(1,
                android.graphics.Color.parseColor("#E4D9C9"));
        card.setBackground(background);

        LinearLayout.LayoutParams cardParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT);
        cardParams.setMargins(0, 0, 0, 14);
        card.setLayoutParams(cardParams);

        LinearLayout headingRow = new LinearLayout(this);
        headingRow.setOrientation(LinearLayout.HORIZONTAL);
        headingRow.setGravity(Gravity.CENTER_VERTICAL);

        TextView title = new TextView(this);
        title.setText(reminder.getTitle());
        title.setTextColor(android.graphics.Color.parseColor("#2B211D"));
        title.setTextSize(18);
        title.setTypeface(android.graphics.Typeface.create(
                "serif", android.graphics.Typeface.BOLD));
        title.setLayoutParams(new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));

        Switch enabledSwitch = new Switch(this);
        enabledSwitch.setChecked(reminder.isEnabled());

        headingRow.addView(title);
        headingRow.addView(enabledSwitch);
        card.addView(headingRow);

        TextView message = new TextView(this);
        message.setText(reminder.getMessage());
        message.setTextColor(android.graphics.Color.parseColor("#88796E"));
        message.setTextSize(14);
        message.setPadding(0, 8, 0, 8);
        card.addView(message);

        TextView details = new TextView(this);

        String dateText = reminder.getDate() == null
                ? "Recurring"
                : reminder.getDate();

        details.setText(reminder.getTime() + "  •  "
                + reminder.getRepeatType() + "  •  " + dateText);
        details.setTextColor(android.graphics.Color.parseColor("#B4553A"));
        details.setTextSize(13);
        card.addView(details);

        LinearLayout actionRow = new LinearLayout(this);
        actionRow.setOrientation(LinearLayout.HORIZONTAL);
        actionRow.setGravity(Gravity.END);
        actionRow.setPadding(0, 12, 0, 0);

        Button editButton = new Button(this);
        editButton.setText("Edit");
        editButton.setAllCaps(false);

        Button deleteButton = new Button(this);
        deleteButton.setText("Delete");
        deleteButton.setAllCaps(false);
        actionRow.addView(editButton);
        actionRow.addView(deleteButton);
        card.addView(actionRow);

        enabledSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {

            reminder.setEnabled(isChecked);

            remindersRef.child(reminder.getId())
                    .child("enabled")
                    .setValue(isChecked);

            if (isChecked) {
                boolean scheduled =
                        ReminderScheduler.scheduleReminder(this, reminder);

                if (!scheduled) {
                    Toast.makeText(this,
                            "Please check your date and alarm permission.",
                            Toast.LENGTH_LONG).show();
                }
            } else {
                ReminderScheduler.cancelReminder(this, reminder.getId());
            }
        });

        editButton.setOnClickListener(v ->
                showReminderDialog(reminder, reminder.getId()));

        deleteButton.setOnClickListener(v ->
                new AlertDialog.Builder(this)
                        .setTitle("Delete Reminder")
                        .setMessage("Are you sure you want to delete this reminder?")
                        .setNegativeButton("Cancel", null)
                        .setPositiveButton("Delete", (dialog, which) -> {
                            ReminderScheduler.cancelReminder(this, reminder.getId());
                            remindersRef.child(reminder.getId()).removeValue();
                            Toast.makeText(this,
                                    "Reminder deleted.",
                                    Toast.LENGTH_SHORT).show();
                        })
                        .show());

        reminderListContainer.addView(card);
    }

    private void showReminderDialog(Reminder existing, String reminderId) {

        selectedDate.setTime(new Date());
        selectedHour = 9;
        selectedMinute = 0;
        selectedRepeat = "Once";

        if (existing != null) {
            selectedRepeat = existing.getRepeatType();

            try {
                String[] dateParts = existing.getDate().split("-");
                selectedDate.set(
                        Integer.parseInt(dateParts[0]),
                        Integer.parseInt(dateParts[1]) - 1,
                        Integer.parseInt(dateParts[2]));

                String[] timeParts = existing.getTime().split(":");
                selectedHour = Integer.parseInt(timeParts[0]);
                selectedMinute = Integer.parseInt(timeParts[1]);
            } catch (Exception ignored) {
                // Use the default date and time if stored values are invalid.
            }
        }

        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(24, 12, 24, 4);

        EditText titleInput = new EditText(this);
        titleInput.setHint("Reminder title");
        form.addView(titleInput);

        EditText messageInput = new EditText(this);
        messageInput.setHint("Message");
        form.addView(messageInput);

        Button dateButton = new Button(this);
        dateButton.setText("Choose date");
        form.addView(dateButton);

        Button timeButton = new Button(this);
        timeButton.setText("Choose time");
        form.addView(timeButton);

        Button repeatButton = new Button(this);
        repeatButton.setText("Repeat: " + selectedRepeat);
        form.addView(repeatButton);

        if (existing != null) {
            titleInput.setText(existing.getTitle());
            messageInput.setText(existing.getMessage());
        }

        updateDateButton(dateButton);
        updateTimeButton(timeButton);

        dateButton.setOnClickListener(v -> {

            DatePickerDialog picker = new DatePickerDialog(
                    this,
                    (view, year, month, day) -> {
                        selectedDate.set(year, month, day);
                        updateDateButton(dateButton);
                    },
                    selectedDate.get(Calendar.YEAR),
                    selectedDate.get(Calendar.MONTH),
                    selectedDate.get(Calendar.DAY_OF_MONTH)
            );

            picker.show();
        });

        timeButton.setOnClickListener(v -> {

            TimePickerDialog picker = new TimePickerDialog(
                    this,
                    (view, hour, minute) -> {
                        selectedHour = hour;
                        selectedMinute = minute;
                        updateTimeButton(timeButton);
                    },
                    selectedHour,
                    selectedMinute,
                    false
            );

            picker.show();
        });

        String[] repeatOptions = {
                "Once", "Daily", "Weekdays", "Weekly"
        };

        repeatButton.setOnClickListener(v ->
                new AlertDialog.Builder(this)
                        .setTitle("Repeat reminder")
                        .setItems(repeatOptions, (dialog, which) -> {
                            selectedRepeat = repeatOptions[which];
                            repeatButton.setText("Repeat: " + selectedRepeat);
                        })
                        .show());

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(existing == null
                        ? "Create Reminder" : "Edit Reminder")
                .setView(form)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Save", null)
                .create();

        dialog.setOnShowListener(d -> {

            dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                    .setOnClickListener(v -> {

                        String title = titleInput.getText().toString().trim();
                        String message = messageInput.getText().toString().trim();

                        if (title.isEmpty() || message.isEmpty()) {
                            Toast.makeText(this,
                                    "Please enter a title and message.",
                                    Toast.LENGTH_SHORT).show();
                            return;
                        }

                        String date = new SimpleDateFormat(
                                "yyyy-MM-dd", Locale.getDefault())
                                .format(selectedDate.getTime());

                        String time = String.format(Locale.getDefault(),
                                "%02d:%02d", selectedHour, selectedMinute);

                        String id = reminderId == null
                                ? remindersRef.push().getKey()
                                : reminderId;

                        if (id == null) return;

                        Reminder reminder = new Reminder(
                                id,
                                title,
                                message,
                                time,
                                date,
                                selectedRepeat,
                                "",
                                true
                        );

                        remindersRef.child(id).setValue(reminder)
                                .addOnSuccessListener(unused -> {

                                    ReminderScheduler.cancelReminder(this, id);

                                    boolean scheduled =
                                            ReminderScheduler.scheduleReminder(
                                                    this, reminder);

                                    Toast.makeText(this,
                                            scheduled
                                                    ? "Reminder saved."
                                                    : "Reminder saved. Check alarm permission and date to schedule it.",
                                            Toast.LENGTH_LONG).show();

                                    dialog.dismiss();
                                })
                                .addOnFailureListener(e ->
                                        Toast.makeText(this,
                                                "Unable to save reminder: "
                                                        + e.getMessage(),
                                                Toast.LENGTH_LONG).show());
                    });
        });

        dialog.show();
    }

    private void updateDateButton(Button button) {
        String date = new SimpleDateFormat(
                "dd MMM yyyy", Locale.getDefault())
                .format(selectedDate.getTime());

        button.setText("Date: " + date);
    }

    private void updateTimeButton(Button button) {
        Calendar time = Calendar.getInstance();
        time.set(Calendar.HOUR_OF_DAY, selectedHour);
        time.set(Calendar.MINUTE, selectedMinute);

        String formattedTime = new SimpleDateFormat(
                "hh:mm a", Locale.getDefault())
                .format(time.getTime());

        button.setText("Time: " + formattedTime);
    }
}
