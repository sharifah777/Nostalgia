package com.example.nostalgia;

import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.GridLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.res.ResourcesCompat;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class CalendarActivity extends BaseActivity {

    // ==========================================
    // COLOURS
    // ==========================================

    private final int PAPER = Color.parseColor("#F4ECDF");
    private final int CARD = Color.parseColor("#FBF7F0");
    private final int TERRACOTTA = Color.parseColor("#B4553A");
    private final int SAGE = Color.parseColor("#7E8C69");
    private final int INK = Color.parseColor("#2B211D");
    private final int MUTED = Color.parseColor("#88796E");
    private final int BORDER = Color.parseColor("#E4D9C9");

    // ==========================================
    // XML COMPONENTS
    // ==========================================

    private TextView tvMonthYear;
    private TextView tvSelectedDate;
    private TextView tvMemoryCount;
    private TextView btnToday;

    private ImageButton btnPreviousMonth;
    private ImageButton btnNextMonth;
    private ImageButton btnBack;

    private GridLayout calendarGrid;
    private LinearLayout weekDaysContainer;
    private LinearLayout memoryListContainer;

    private View emptyState;

    // Bottom navigation
    private ImageButton navHome;
    private ImageButton navCalendar;
    private ImageButton navCreate;
    private ImageButton navLocation;
    private ImageButton navProfile;

    // ==========================================
    // FIREBASE
    // ==========================================

    private FirebaseAuth mAuth;
    private DatabaseReference memoriesRef;
    private ValueEventListener memoriesListener;

    // ==========================================
    // MEMORY DATA
    // ==========================================

    private final List<Memory> allMemories = new ArrayList<>();

    private final Map<String, List<Memory>> memoriesByDate =
            new HashMap<>();

    private static class Memory {

        String id;
        String title;
        String date;
        String mood;
        String location;
        String photoPath;

        Memory(
                String id,
                String title,
                String date,
                String mood,
                String location,
                String photoPath
        ) {
            this.id = id;
            this.title = title;
            this.date = date;
            this.mood = mood;
            this.location = location;
            this.photoPath = photoPath;
        }
    }

    // ==========================================
    // CALENDAR VARIABLES
    // ==========================================

    private Calendar displayedMonth;
    private Calendar selectedDate;

    private Typeface headingFont;
    private Typeface bodyFont;

    private final SimpleDateFormat databaseDateFormat =
            new SimpleDateFormat("yyyy-MM-dd", Locale.ENGLISH);

    private final SimpleDateFormat displayDateFormat =
            new SimpleDateFormat("dd MMMM yyyy", Locale.ENGLISH);

    private final SimpleDateFormat shortDateFormat =
            new SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH);

    // ==========================================
    // ON CREATE
    // ==========================================

    @Override
    protected void onCreate(Bundle savedInstanceState) {

        super.onCreate(savedInstanceState);

        setContentView(R.layout.activity_calendar);

        headingFont = ResourcesCompat.getFont(
                this,
                R.font.playfair_display
        );

        bodyFont = ResourcesCompat.getFont(
                this,
                R.font.lato
        );

        connectViews();

        setupBackButton();

        // Start with today's date
        displayedMonth = Calendar.getInstance();
        selectedDate = Calendar.getInstance();

        setupWeekDays();

        setupMonthNavigation();

        setupBottomNavigation();

        setupFirebase();

        renderCalendar();

        displaySelectedDate();
    }

    // ==========================================
    // CONNECT XML COMPONENTS
    // ==========================================

    private void connectViews() {

        tvMonthYear = findViewById(R.id.tvMonthYear);
        tvSelectedDate = findViewById(R.id.tvSelectedDate);
        tvMemoryCount = findViewById(R.id.tvMemoryCount);

        btnToday = findViewById(R.id.btnToday);

        btnPreviousMonth =
                findViewById(R.id.btnPreviousMonth);

        btnNextMonth =
                findViewById(R.id.btnNextMonth);

        calendarGrid =
                findViewById(R.id.calendarGrid);

        weekDaysContainer =
                findViewById(R.id.weekDaysContainer);

        memoryListContainer =
                findViewById(R.id.memoryListContainer);

        emptyState = findViewById(R.id.emptyState);

        navHome = findViewById(R.id.navHome);
        navCalendar = findViewById(R.id.navCalendar);
        navCreate = findViewById(R.id.navCreate);
        navLocation = findViewById(R.id.navLocation);
        navProfile = findViewById(R.id.navProfile);

        btnBack = findViewById(R.id.btnBack);
    }

    // ==========================================
    // BACK BUTTON
    // ==========================================

    private void setupBackButton() {

        btnBack.setOnClickListener(v -> finish());
    }

    // ==========================================
    // FIREBASE CONNECTION
    // ==========================================

    private void setupFirebase() {

        mAuth = FirebaseAuth.getInstance();

        FirebaseUser user = mAuth.getCurrentUser();

        if (user == null) {

            Toast.makeText(
                    this,
                    "Please log in first.",
                    Toast.LENGTH_SHORT
            ).show();

            goToLogin();

            return;
        }

        memoriesRef = FirebaseDatabase.getInstance()
                .getReference("nostalgia")
                .child("users")
                .child(user.getUid())
                .child("memories");

        loadMemories();
    }

    // ==========================================
    // LOAD MEMORIES FROM FIREBASE
    // ==========================================

    private void loadMemories() {

        memoriesListener = new ValueEventListener() {

            @Override
            public void onDataChange(DataSnapshot snapshot) {

                allMemories.clear();
                memoriesByDate.clear();

                for (DataSnapshot memorySnapshot :
                        snapshot.getChildren()) {

                    String id = memorySnapshot.getKey();

                    String title = memorySnapshot
                            .child("title")
                            .getValue(String.class);

                    String date = memorySnapshot
                            .child("date")
                            .getValue(String.class);

                    String mood = memorySnapshot
                            .child("mood")
                            .getValue(String.class);

                    String location = memorySnapshot
                            .child("locationName")
                            .getValue(String.class);

                    if (location == null || location.isEmpty()) {

                        location = memorySnapshot
                                .child("location")
                                .getValue(String.class);
                    }

                    String photoPath = memorySnapshot
                            .child("photoUrl")
                            .getValue(String.class);

                    // Get first photo if photoUrl is empty
                    if (photoPath == null || photoPath.isEmpty()) {

                        for (DataSnapshot photoSnapshot :
                                memorySnapshot.child("photos").getChildren()) {

                            photoPath = photoSnapshot.getValue(String.class);

                            if (photoPath != null && !photoPath.isEmpty()) {
                                break;
                            }
                        }
                    }

                    if (id == null || date == null || date.isEmpty()) {
                        continue;
                    }

                    Memory memory = new Memory(
                            id,
                            title != null && !title.isEmpty()
                                    ? title : "Untitled Memory",
                            date,
                            mood != null ? mood : "",
                            location != null ? location : "",
                            photoPath != null ? photoPath : ""
                    );

                    allMemories.add(memory);

                    // Group memories by yyyy-MM-dd
                    if (!memoriesByDate.containsKey(date)) {

                        memoriesByDate.put(
                                date,
                                new ArrayList<>()
                        );
                    }

                    memoriesByDate.get(date).add(memory);
                }

                // Sort memories by date
                Collections.sort(
                        allMemories,
                        (first, second) ->
                                second.date.compareTo(first.date)
                );

                renderCalendar();

                displaySelectedDate();
            }

            @Override
            public void onCancelled(
                    com.google.firebase.database.DatabaseError error) {

                Toast.makeText(
                        CalendarActivity.this,
                        "Unable to load memories: " + error.getMessage(),
                        Toast.LENGTH_LONG
                ).show();
            }
        };

        memoriesRef.addValueEventListener(memoriesListener);
    }

    // ==========================================
    // WEEKDAY LABELS
    // ==========================================

    private void setupWeekDays() {

        weekDaysContainer.removeAllViews();

        String[] days = {
                "SUN", "MON", "TUE", "WED",
                "THU", "FRI", "SAT"
        };

        for (String day : days) {

            TextView dayLabel = new TextView(this);

            dayLabel.setText(day);
            dayLabel.setTextSize(9);
            dayLabel.setTextColor(MUTED);
            dayLabel.setGravity(Gravity.CENTER);
            dayLabel.setTypeface(bodyFont, Typeface.BOLD);

            LinearLayout.LayoutParams params =
                    new LinearLayout.LayoutParams(
                            0,
                            dp(35),
                            1
                    );

            weekDaysContainer.addView(dayLabel, params);
        }
    }

    // ==========================================
    // MONTH NAVIGATION
    // ==========================================

    private void setupMonthNavigation() {

        btnPreviousMonth.setOnClickListener(v -> {

            displayedMonth.add(Calendar.MONTH, -1);

            renderCalendar();
        });

        btnNextMonth.setOnClickListener(v -> {

            displayedMonth.add(Calendar.MONTH, 1);

            renderCalendar();
        });

        btnToday.setOnClickListener(v -> {

            displayedMonth = Calendar.getInstance();
            selectedDate = Calendar.getInstance();

            renderCalendar();

            displaySelectedDate();
        });
    }

    // ==========================================
    // DISPLAY CALENDAR
    // ==========================================

    private void renderCalendar() {

        calendarGrid.removeAllViews();

        SimpleDateFormat monthFormat =
                new SimpleDateFormat("MMMM yyyy", Locale.ENGLISH);

        tvMonthYear.setText(
                monthFormat.format(displayedMonth.getTime())
        );

        Calendar firstDay =
                (Calendar) displayedMonth.clone();

        firstDay.set(Calendar.DAY_OF_MONTH, 1);

        int daysInMonth =
                firstDay.getActualMaximum(Calendar.DAY_OF_MONTH);

        int startingDay =
                firstDay.get(Calendar.DAY_OF_WEEK) - 1;

        Calendar today = Calendar.getInstance();

        int totalCells = startingDay + daysInMonth;

        // Keep calendar rows consistent
        int totalRows = (int) Math.ceil(totalCells / 7.0);

        totalCells = totalRows * 7;

        for (int cell = 0; cell < totalCells; cell++) {

            int dayNumber = cell - startingDay + 1;

            LinearLayout dayCell = new LinearLayout(this);

            dayCell.setOrientation(LinearLayout.VERTICAL);
            dayCell.setGravity(Gravity.CENTER);
            dayCell.setPadding(1, dp(3), 1, dp(3));

            GridLayout.LayoutParams params =
                    new GridLayout.LayoutParams(
                            GridLayout.spec(cell / 7, 1),
                            GridLayout.spec(cell % 7, 1, 1f)
                    );

            params.width = 0;
            params.height = dp(48);

            if (dayNumber < 1 || dayNumber > daysInMonth) {

                calendarGrid.addView(dayCell, params);
                continue;
            }

            Calendar cellDate =
                    (Calendar) displayedMonth.clone();

            cellDate.set(Calendar.DAY_OF_MONTH, dayNumber);

            String dateKey =
                    databaseDateFormat.format(cellDate.getTime());

            boolean isSelected =
                    isSameDay(cellDate, selectedDate);

            boolean isToday =
                    isSameDay(cellDate, today);

            boolean hasMemories =
                    memoriesByDate.containsKey(dateKey);

            TextView dayText = new TextView(this);

            dayText.setText(String.valueOf(dayNumber));
            dayText.setGravity(Gravity.CENTER);
            dayText.setTextSize(13);
            dayText.setTypeface(bodyFont, Typeface.BOLD);

            if (isSelected) {

                dayCell.setBackground(
                        roundedBackground(TERRACOTTA, TERRACOTTA, 15)
                );

                dayText.setTextColor(Color.WHITE);

            } else if (isToday) {

                dayCell.setBackground(
                        roundedBackground(
                                Color.parseColor("#E7EBDD"),
                                Color.parseColor("#E7EBDD"),
                                15
                        )
                );

                dayText.setTextColor(SAGE);

            } else {

                dayText.setTextColor(INK);
            }

            dayCell.addView(dayText);

            // Memory indicator
            if (hasMemories) {

                View dot = new View(this);

                GradientDrawable dotBackground =
                        new GradientDrawable();

                dotBackground.setShape(GradientDrawable.OVAL);

                dotBackground.setColor(
                        isSelected ? Color.WHITE : TERRACOTTA
                );

                dot.setBackground(dotBackground);

                LinearLayout.LayoutParams dotParams =
                        new LinearLayout.LayoutParams(
                                dp(5),
                                dp(5)
                        );

                dotParams.topMargin = dp(2);

                dayCell.addView(dot, dotParams);

            } else {

                View spacer = new View(this);

                dayCell.addView(
                        spacer,
                        new LinearLayout.LayoutParams(
                                dp(5),
                                dp(7)
                        )
                );
            }

            dayCell.setClickable(true);

            dayCell.setFocusable(true);

            dayCell.setOnClickListener(v -> {

                selectedDate =
                        (Calendar) cellDate.clone();

                renderCalendar();

                displaySelectedDate();
            });

            calendarGrid.addView(dayCell, params);
        }
    }

    // ==========================================
    // DISPLAY MEMORIES FOR SELECTED DATE
    // ==========================================

    private void displaySelectedDate() {

        String selectedDateKey =
                databaseDateFormat.format(selectedDate.getTime());

        tvSelectedDate.setText(
                displayDateFormat.format(selectedDate.getTime())
        );

        memoryListContainer.removeAllViews();

        List<Memory> selectedMemories =
                memoriesByDate.get(selectedDateKey);

        if (selectedMemories == null ||
                selectedMemories.isEmpty()) {

            tvMemoryCount.setText("0 memories");

            emptyState.setVisibility(View.VISIBLE);

            return;
        }

        emptyState.setVisibility(View.GONE);

        tvMemoryCount.setText(
                selectedMemories.size() +
                        (selectedMemories.size() == 1
                                ? " memory"
                                : " memories")
        );

        for (Memory memory : selectedMemories) {

            addMemoryCard(memory);
        }
    }

    // ==========================================
    // CREATE MEMORY CARD
    // ==========================================

    private void addMemoryCard(Memory memory) {

        LinearLayout card = new LinearLayout(this);

        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(dp(10), dp(10), dp(12), dp(10));

        card.setBackground(
                roundedBackground(CARD, BORDER, 18)
        );

        card.setElevation(dp(2));

        card.setClickable(true);
        card.setFocusable(true);

        LinearLayout.LayoutParams cardParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        dp(100)
                );

        cardParams.bottomMargin = dp(11);

        // MEMORY PHOTO
        ImageView photo = new ImageView(this);

        photo.setLayoutParams(
                new LinearLayout.LayoutParams(
                        dp(78),
                        dp(78)
                )
        );

        photo.setScaleType(ImageView.ScaleType.CENTER_CROP);

        photo.setBackground(
                roundedBackground(
                        Color.parseColor("#E8DED0"),
                        BORDER,
                        12
                )
        );

        photo.setClipToOutline(true);

        photo.setImageResource(R.drawable.nostalgia_logo);

        if (memory.photoPath != null &&
                !memory.photoPath.isEmpty()) {

            File photoFile = new File(memory.photoPath);

            if (photoFile.exists()) {

                photo.setImageURI(
                        Uri.fromFile(photoFile)
                );
            }
        }

        card.addView(photo);

        // MEMORY INFORMATION
        LinearLayout information = new LinearLayout(this);

        information.setOrientation(LinearLayout.VERTICAL);

        information.setGravity(Gravity.CENTER_VERTICAL);

        information.setPadding(dp(12), 0, dp(5), 0);

        LinearLayout.LayoutParams informationParams =
                new LinearLayout.LayoutParams(
                        0,
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        1
                );

        card.addView(information, informationParams);

        TextView title = new TextView(this);

        title.setText(memory.title);

        title.setTextSize(15);

        title.setTextColor(INK);

        title.setTypeface(headingFont, Typeface.BOLD);

        title.setMaxLines(1);

        title.setEllipsize(
                android.text.TextUtils.TruncateAt.END
        );

        information.addView(title);

        TextView date = new TextView(this);

        date.setText(formatMemoryDate(memory.date));

        date.setTextSize(10);

        date.setTextColor(MUTED);

        date.setTypeface(bodyFont);

        LinearLayout.LayoutParams dateParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );

        dateParams.topMargin = dp(5);

        information.addView(date, dateParams);

        if (memory.location != null &&
                !memory.location.isEmpty()) {

            TextView location = new TextView(this);

            location.setText("⌖  " + memory.location);

            location.setTextSize(10);

            location.setTextColor(SAGE);

            location.setTypeface(bodyFont);

            location.setMaxLines(1);

            location.setEllipsize(
                    android.text.TextUtils.TruncateAt.END
            );

            LinearLayout.LayoutParams locationParams =
                    new LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT
                    );

            locationParams.topMargin = dp(4);

            information.addView(location, locationParams);
        }

        // ARROW
        TextView arrow = new TextView(this);

        arrow.setText("›");

        arrow.setTextSize(27);

        arrow.setTextColor(TERRACOTTA);

        arrow.setGravity(Gravity.CENTER);

        card.addView(
                arrow,
                new LinearLayout.LayoutParams(
                        dp(22),
                        LinearLayout.LayoutParams.MATCH_PARENT
                )
        );

        // OPEN MEMORY DETAILS
        card.setOnClickListener(v -> {

            Intent intent = new Intent(
                    CalendarActivity.this,
                    MemoryDetailsActivity.class
            );

            intent.putExtra("memoryId", memory.id);

            startActivity(intent);
        });

        memoryListContainer.addView(card, cardParams);
    }

    // ==========================================
    // BOTTOM NAVIGATION
    // ==========================================

    private void setupBottomNavigation() {

        navHome.setOnClickListener(v -> {

            Intent intent = new Intent(
                    CalendarActivity.this,
                    HomeActivity.class
            );

            intent.addFlags(
                    Intent.FLAG_ACTIVITY_CLEAR_TOP |
                            Intent.FLAG_ACTIVITY_SINGLE_TOP
            );

            startActivity(intent);
        });

        // Calendar is the current page
        navCalendar.setOnClickListener(v -> {

            Toast.makeText(
                    this,
                    "You are already on Calendar.",
                    Toast.LENGTH_SHORT
            ).show();
        });

        navCreate.setOnClickListener(v -> {

            Intent intent = new Intent(
                    CalendarActivity.this,
                    CreateMemoryActivity.class
            );

            startActivity(intent);
        });

        navLocation.setOnClickListener(v -> {

            Intent intent = new Intent(
                    CalendarActivity.this,
                    MemoryTrailsActivity.class
            );

            startActivity(intent);
        });

        navProfile.setOnClickListener(v -> {

            Toast.makeText(
                    this,
                    "Profile will be available soon.",
                    Toast.LENGTH_SHORT
            ).show();
        });
    }

    // ==========================================
    // DATE HELPERS
    // ==========================================

    private boolean isSameDay(Calendar first, Calendar second) {

        return first.get(Calendar.YEAR) ==
                second.get(Calendar.YEAR) &&
                first.get(Calendar.DAY_OF_YEAR) ==
                        second.get(Calendar.DAY_OF_YEAR);
    }

    private String formatMemoryDate(String date) {

        try {

            Date parsedDate =
                    databaseDateFormat.parse(date);

            if (parsedDate != null) {

                return shortDateFormat.format(parsedDate);
            }

        } catch (Exception ignored) {
        }

        return date;
    }

    // ==========================================
    // DRAWABLE HELPER
    // ==========================================

    private GradientDrawable roundedBackground(
            int fillColor,
            int strokeColor,
            int radius
    ) {

        GradientDrawable drawable =
                new GradientDrawable();

        drawable.setColor(fillColor);

        drawable.setCornerRadius(dp(radius));

        if (strokeColor != fillColor) {

            drawable.setStroke(
                    dp(1),
                    strokeColor
            );
        }

        return drawable;
    }

    // ==========================================
    // LOGIN
    // ==========================================

    private void goToLogin() {

        Intent intent = new Intent(
                CalendarActivity.this,
                LoginActivity.class
        );

        intent.setFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK |
                        Intent.FLAG_ACTIVITY_CLEAR_TASK
        );

        startActivity(intent);

        finish();
    }

    // ==========================================
    // DP CONVERSION
    // ==========================================

    private int dp(int value) {

        return (int) (
                value * getResources()
                        .getDisplayMetrics()
                        .density
        );
    }

    // ==========================================
    // REMOVE FIREBASE LISTENER
    // ==========================================

    @Override
    protected void onDestroy() {

        if (memoriesRef != null &&
                memoriesListener != null) {

            memoriesRef.removeEventListener(memoriesListener);
        }

        super.onDestroy();
    }
}
