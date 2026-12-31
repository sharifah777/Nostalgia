package com.example.nostalgia;

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;

import java.io.File;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class HomeActivity extends BaseActivity {

    private static final String TAG = "ON_THIS_DAY";

    // ==========================================
    // FIREBASE
    // ==========================================

    private FirebaseAuth mAuth;
    private FirebaseUser currentUser;
    private DatabaseReference memoriesRef;

    private final List<DataSnapshot> memoryList =
            new ArrayList<>();

    // ==========================================
    // GREETING
    // ==========================================

    private TextView tvGreeting;
    private TextView tvWelcome;

    // ==========================================
    // ON THIS DAY
    // ==========================================

    private FrameLayout cardOnThisDay;

    private TextView tvOnThisDayHeading;
    private TextView tvOnThisDayLabel;
    private TextView tvOnThisDay;
    private TextView tvMemoryDate;

    private ImageView imgOnThisDay;

    private View onThisDayOverlay;

    private LinearLayout onThisDayMemoryContent;
    private LinearLayout onThisDayEmptyState;

    private String onThisDayMemoryId = null;

    // ==========================================
    // RECENT MEMORIES
    // ==========================================

    private TextView tvViewAll;

    private TextView tvMemoryDate1;
    private TextView tvMemoryDate2;

    private TextView tvMemory1;
    private TextView tvMemory2;

    private TextView tvMemoryLocation1;
    private TextView tvMemoryLocation2;

    private ImageView imgMemory1;
    private ImageView imgMemory2;

    private LinearLayout memoryCard1;
    private LinearLayout memoryCard2;

    // ==========================================
    // HEADER BUTTONS
    // ==========================================

    private ImageButton btnNotification;

    // ==========================================
    // BOTTOM NAVIGATION
    // ==========================================

    private ImageButton navHome;
    private ImageButton navCalendar;
    private ImageButton navCreate;
    private ImageButton navLocation;
    private ImageButton navProfile;

    // ==========================================
    // ON CREATE
    // ==========================================

    @Override
    protected void onCreate(Bundle savedInstanceState) {

        super.onCreate(savedInstanceState);

        setContentView(R.layout.activity_home);

        mAuth = FirebaseAuth.getInstance();

        currentUser = mAuth.getCurrentUser();

        if (currentUser == null) {

            goToLogin();
            return;
        }

        connectViews();

        setupFirebase();

        displayUserName();

        setupClickListeners();

        showEmptyOnThisDay();

        loadMemories();
    }

    // ==========================================
    // 1. CONNECT XML VIEWS
    // ==========================================

    private void connectViews() {

        tvGreeting = findViewById(R.id.tvGreeting);
        tvWelcome = findViewById(R.id.tvWelcome);

        // On This Day
        cardOnThisDay = findViewById(R.id.cardOnThisDay);

        tvOnThisDayHeading =
                findViewById(R.id.tvOnThisDayHeading);

        imgOnThisDay =
                findViewById(R.id.imgOnThisDay);

        onThisDayOverlay =
                findViewById(R.id.onThisDayOverlay);

        onThisDayMemoryContent =
                findViewById(R.id.onThisDayMemoryContent);

        onThisDayEmptyState =
                findViewById(R.id.onThisDayEmptyState);

        tvOnThisDayLabel =
                findViewById(R.id.tvOnThisDayLabel);

        tvOnThisDay =
                findViewById(R.id.tvOnThisDay);

        tvMemoryDate =
                findViewById(R.id.tvMemoryDate);

        // Recent Memories
        tvViewAll = findViewById(R.id.tvViewAll);

        tvMemoryDate1 =
                findViewById(R.id.tvMemoryDate1);

        tvMemoryDate2 =
                findViewById(R.id.tvMemoryDate2);

        tvMemory1 = findViewById(R.id.tvMemory1);
        tvMemory2 = findViewById(R.id.tvMemory2);

        tvMemoryLocation1 =
                findViewById(R.id.tvMemoryLocation1);

        tvMemoryLocation2 =
                findViewById(R.id.tvMemoryLocation2);

        imgMemory1 = findViewById(R.id.imgMemory1);
        imgMemory2 = findViewById(R.id.imgMemory2);

        memoryCard1 = findViewById(R.id.memoryCard1);
        memoryCard2 = findViewById(R.id.memoryCard2);

        // Header
        btnNotification =
                findViewById(R.id.btnNotification);

        // Bottom navigation
        navHome = findViewById(R.id.navHome);
        navCalendar = findViewById(R.id.navCalendar);
        navCreate = findViewById(R.id.navCreate);
        navLocation = findViewById(R.id.navLocation);
        navProfile = findViewById(R.id.navProfile);
    }

    // ==========================================
    // 2. FIREBASE DATABASE
    // ==========================================

    private void setupFirebase() {

        memoriesRef = FirebaseDatabase.getInstance()
                .getReference("nostalgia")
                .child("users")
                .child(currentUser.getUid())
                .child("memories");
    }

    // ==========================================
    // 3. DISPLAY USER INFORMATION
    // ==========================================

    private void displayUserName() {

        String name = currentUser.getDisplayName();

        if (name == null || name.trim().isEmpty()) {

            String email = currentUser.getEmail();

            if (email != null && email.contains("@")) {

                name = email.substring(
                        0,
                        email.indexOf("@")
                );

            } else {

                name = "Memory Keeper";
            }
        }

        tvGreeting.setText(getGreeting());

        tvWelcome.setText(name + "!");
    }

    private String getGreeting() {

        int hour = Calendar.getInstance()
                .get(Calendar.HOUR_OF_DAY);

        if (hour >= 5 && hour < 12) {

            return "Good Morning,";

        } else if (hour >= 12 && hour < 17) {

            return "Good Afternoon,";

        } else {

            return "Good Evening,";
        }
    }

    // ==========================================
    // 4. LOAD MEMORIES FROM FIREBASE
    // ==========================================

    private void loadMemories() {

        if (memoriesRef == null) {
            return;
        }

        memoriesRef.get()

                .addOnSuccessListener(snapshot -> {

                    memoryList.clear();

                    for (DataSnapshot memory :
                            snapshot.getChildren()) {

                        memoryList.add(memory);
                    }

                    // Newest created memories first
                    Collections.sort(
                            memoryList,
                            (first, second) -> {

                                Long firstTime =
                                        first.child("createdAt")
                                                .getValue(Long.class);

                                Long secondTime =
                                        second.child("createdAt")
                                                .getValue(Long.class);

                                long time1 =
                                        firstTime == null
                                                ? 0 : firstTime;

                                long time2 =
                                        secondTime == null
                                                ? 0 : secondTime;

                                return Long.compare(time2, time1);
                            }
                    );

                    displayRecentMemories();

                    displayOnThisDay();

                    displayMemoryStatistics();

                })

                .addOnFailureListener(error -> {

                    Log.e(
                            TAG,
                            "Unable to load memories",
                            error
                    );

                    Toast.makeText(
                            HomeActivity.this,
                            "Unable to load memories.",
                            Toast.LENGTH_SHORT
                    ).show();
                });
    }

    // ==========================================
    // 5. DISPLAY RECENT MEMORIES
    // ==========================================

    private void displayRecentMemories() {

        if (!memoryList.isEmpty()) {

            memoryCard1.setVisibility(View.VISIBLE);
            tvMemoryDate1.setVisibility(View.VISIBLE);

            displayMemory(
                    memoryList.get(0),
                    tvMemory1,
                    tvMemoryLocation1,
                    tvMemoryDate1,
                    imgMemory1
            );

        } else {

            memoryCard1.setVisibility(View.GONE);
            tvMemoryDate1.setVisibility(View.GONE);
        }

        if (memoryList.size() > 1) {

            memoryCard2.setVisibility(View.VISIBLE);
            tvMemoryDate2.setVisibility(View.VISIBLE);

            displayMemory(
                    memoryList.get(1),
                    tvMemory2,
                    tvMemoryLocation2,
                    tvMemoryDate2,
                    imgMemory2
            );

        } else {

            memoryCard2.setVisibility(View.GONE);
            tvMemoryDate2.setVisibility(View.GONE);
        }
    }

    // ==========================================
    // DISPLAY INDIVIDUAL MEMORY
    // ==========================================

    private void displayMemory(
            DataSnapshot memory,
            TextView titleView,
            TextView locationView,
            TextView dateView,
            ImageView imageView) {

        String title =
                memory.child("title").getValue(String.class);

        String location =
                memory.child("locationName").getValue(String.class);

        if (location == null || location.trim().isEmpty()) {

            location =
                    memory.child("location").getValue(String.class);
        }

        String date =
                memory.child("date").getValue(String.class);

        titleView.setText(
                title == null || title.trim().isEmpty()
                        ? "Untitled Memory"
                        : title
        );

        locationView.setText(
                location == null || location.trim().isEmpty()
                        ? "Location not added"
                        : "●  " + location
        );

        dateView.setText(formatDate(date));

        String photoPath =
                memory.child("photoUrl").getValue(String.class);

        loadMemoryImage(photoPath, imageView);
    }

    // ==========================================
    // 6. LOAD PHOTO FROM LOCAL STORAGE
    // ==========================================

    private Bitmap loadMemoryBitmap(String photoPath) {

        if (photoPath == null || photoPath.trim().isEmpty()) {
            return null;
        }

        try {

            File photoFile = new File(photoPath);

            if (!photoFile.exists()) {

                Log.e(
                        TAG,
                        "Photo file does not exist: " + photoPath
                );

                return null;
            }

            return BitmapFactory.decodeFile(
                    photoFile.getAbsolutePath()
            );

        } catch (Exception e) {

            Log.e(TAG, "Unable to load memory photo", e);

            return null;
        }
    }

    private void loadMemoryImage(
            String photoPath,
            ImageView imageView) {

        Bitmap bitmap = loadMemoryBitmap(photoPath);

        if (bitmap != null) {

            imageView.setImageBitmap(bitmap);

        } else {

            imageView.setImageResource(
                    R.drawable.nostalgia_logo
            );
        }
    }

    // ==========================================
    // 7. ON THIS DAY FEATURE
    // ==========================================

    private void displayOnThisDay() {

        Calendar today = Calendar.getInstance();

        int currentYear =
                today.get(Calendar.YEAR);

        int currentMonth =
                today.get(Calendar.MONTH) + 1;

        int currentDay =
                today.get(Calendar.DAY_OF_MONTH);

        DataSnapshot selectedMemory = null;

        int newestPreviousYear = -1;

        for (DataSnapshot memory : memoryList) {

            String date =
                    memory.child("date").getValue(String.class);

            if (date == null || date.trim().isEmpty()) {
                continue;
            }

            try {

                SimpleDateFormat dateFormat =
                        new SimpleDateFormat(
                                "yyyy-MM-dd",
                                Locale.US
                        );

                dateFormat.setLenient(false);

                Date parsedDate =
                        dateFormat.parse(date.trim());

                if (parsedDate == null) {
                    continue;
                }

                Calendar memoryCalendar =
                        Calendar.getInstance();

                memoryCalendar.setTime(parsedDate);

                int memoryYear =
                        memoryCalendar.get(Calendar.YEAR);

                int memoryMonth =
                        memoryCalendar.get(Calendar.MONTH) + 1;

                int memoryDay =
                        memoryCalendar.get(Calendar.DAY_OF_MONTH);

                boolean sameMonthAndDay =
                        memoryMonth == currentMonth
                                && memoryDay == currentDay;

                boolean previousYear =
                        memoryYear < currentYear;

                if (sameMonthAndDay && previousYear) {

                    if (memoryYear > newestPreviousYear) {

                        selectedMemory = memory;

                        newestPreviousYear = memoryYear;
                    }
                }

            } catch (ParseException e) {

                Log.e(
                        TAG,
                        "Invalid memory date: " + date,
                        e
                );
            }
        }

        if (selectedMemory != null) {

            displayAnniversaryMemory(selectedMemory);

        } else {

            showEmptyOnThisDay();
        }
    }

    // ==========================================
    // 8. DISPLAY ANNIVERSARY MEMORY
    // ==========================================

    private void displayAnniversaryMemory(
            DataSnapshot selectedMemory) {

        onThisDayMemoryId = selectedMemory.getKey();

        // Show the fancy heading
        tvOnThisDayHeading.setText(
                "A Memory from This Day"
        );

        tvOnThisDayHeading.setVisibility(View.VISIBLE);

        // Hide postcard and show actual memory
        onThisDayEmptyState.setVisibility(View.GONE);

        onThisDayMemoryContent.setVisibility(View.VISIBLE);

        String title =
                selectedMemory.child("title")
                        .getValue(String.class);

        String date =
                selectedMemory.child("date")
                        .getValue(String.class);

        String location =
                selectedMemory.child("locationName")
                        .getValue(String.class);

        if (location == null || location.trim().isEmpty()) {

            location =
                    selectedMemory.child("location")
                            .getValue(String.class);
        }

        tvOnThisDayLabel.setText(
                "✦ A MEMORY FROM THE PAST"
        );

        tvOnThisDay.setText(
                title == null || title.trim().isEmpty()
                        ? "A special memory"
                        : title
        );

        String details = formatDate(date);

        if (location != null && !location.trim().isEmpty()) {

            details += "  •  " + location;
        }

        tvMemoryDate.setText(details);

        String photoPath =
                selectedMemory.child("photoUrl")
                        .getValue(String.class);

        Bitmap bitmap = loadMemoryBitmap(photoPath);

        if (bitmap != null) {

            imgOnThisDay.setImageBitmap(bitmap);

            imgOnThisDay.setScaleType(
                    ImageView.ScaleType.CENTER_CROP
            );

            imgOnThisDay.setAlpha(0.78f);

            imgOnThisDay.setVisibility(View.VISIBLE);

            onThisDayOverlay.setVisibility(View.VISIBLE);

            tvOnThisDayLabel.setTextColor(
                    Color.parseColor("#FFF8ED")
            );

            tvOnThisDay.setTextColor(
                    Color.WHITE
            );

            tvMemoryDate.setTextColor(
                    Color.parseColor("#FFF8ED")
            );

            tvOnThisDay.setShadowLayer(
                    3f,
                    1f,
                    2f,
                    Color.parseColor("#663D3028")
            );

            tvMemoryDate.setShadowLayer(
                    2f,
                    1f,
                    1f,
                    Color.parseColor("#663D3028")
            );

        } else {

            showOnThisDayWithoutPhoto();
        }

        cardOnThisDay.setVisibility(View.VISIBLE);

        Log.d(
                TAG,
                "On This Day memory found: "
                        + onThisDayMemoryId
        );
    }

    // ==========================================
    // 9. EMPTY POSTCARD
    // ==========================================

    private void showEmptyOnThisDay() {

        onThisDayMemoryId = null;

        // Hide heading when no matching memory exists
        tvOnThisDayHeading.setVisibility(View.GONE);

        // Hide photo and overlay
        imgOnThisDay.setImageDrawable(null);

        imgOnThisDay.setVisibility(View.GONE);

        onThisDayOverlay.setVisibility(View.GONE);

        // Hide actual memory details
        onThisDayMemoryContent.setVisibility(View.GONE);

        // Show postcard
        onThisDayEmptyState.setVisibility(View.VISIBLE);

        cardOnThisDay.setBackgroundResource(
                R.drawable.bg_postcard_paper
        );

        cardOnThisDay.setVisibility(View.VISIBLE);
    }

    // ==========================================
    // 10. MEMORY WITHOUT PHOTO
    // ==========================================

    private void showOnThisDayWithoutPhoto() {

        imgOnThisDay.setImageDrawable(null);

        imgOnThisDay.setVisibility(View.GONE);

        onThisDayOverlay.setVisibility(View.GONE);

        onThisDayMemoryContent.setVisibility(View.VISIBLE);

        onThisDayEmptyState.setVisibility(View.GONE);

        cardOnThisDay.setBackgroundResource(
                R.drawable.bg_postcard_paper
        );

        tvOnThisDayLabel.setTextColor(
                Color.parseColor("#88715F")
        );

        tvOnThisDay.setTextColor(
                Color.parseColor("#66584D")
        );

        tvMemoryDate.setTextColor(
                Color.parseColor("#88796E")
        );

        tvOnThisDay.setShadowLayer(
                0f,
                0f,
                0f,
                Color.TRANSPARENT
        );

        tvMemoryDate.setShadowLayer(
                0f,
                0f,
                0f,
                Color.TRANSPARENT
        );
    }

    // ==========================================
    // 11. OPEN MEMORY DETAILS
    // ==========================================

    private void openMemoryDetails(DataSnapshot memory) {

        if (memory == null || memory.getKey() == null) {

            Toast.makeText(
                    HomeActivity.this,
                    "Memory not found.",
                    Toast.LENGTH_SHORT
            ).show();

            return;
        }

        Intent intent = new Intent(
                HomeActivity.this,
                MemoryDetailsActivity.class
        );

        intent.putExtra(
                "memoryId",
                memory.getKey()
        );

        startActivity(intent);
    }

    // ==========================================
    // 12. MEMORY STATISTICS
    // ==========================================

    private void displayMemoryStatistics() {

        int totalPhotos = 0;

        int totalVoiceNotes = 0;

        for (DataSnapshot memory : memoryList) {

            DataSnapshot photos = memory.child("photos");

            if (photos.exists()) {

                totalPhotos +=
                        (int) photos.getChildrenCount();

            } else {

                String photoUrl =
                        memory.child("photoUrl")
                                .getValue(String.class);

                if (photoUrl != null && !photoUrl.isEmpty()) {
                    totalPhotos++;
                }
            }

            String audioUrl =
                    memory.child("audioUrl")
                            .getValue(String.class);

            if (audioUrl != null && !audioUrl.isEmpty()) {
                totalVoiceNotes++;
            }
        }

        // Statistics are displayed on ProfileActivity.
    }

    // ==========================================
    // 13. FORMAT MEMORY DATE
    // ==========================================

    private String formatDate(String date) {

        if (date == null || date.trim().isEmpty()) {

            return "Date not available";
        }

        try {

            SimpleDateFormat inputFormat =
                    new SimpleDateFormat(
                            "yyyy-MM-dd",
                            Locale.US
                    );

            inputFormat.setLenient(false);

            SimpleDateFormat outputFormat =
                    new SimpleDateFormat(
                            "dd MMM yyyy",
                            Locale.US
                    );

            Date parsedDate =
                    inputFormat.parse(date.trim());

            if (parsedDate != null) {

                return outputFormat.format(parsedDate);
            }

        } catch (ParseException e) {

            Log.e(
                    TAG,
                    "Unable to format date: " + date,
                    e
            );
        }

        return date;
    }

    // ==========================================
    // 14. BUTTON CLICK LISTENERS
    // ==========================================

    private void setupClickListeners() {

        // On This Day card
        cardOnThisDay.setOnClickListener(v -> {

            if (onThisDayMemoryId != null) {

                DataSnapshot selectedMemory = null;

                for (DataSnapshot memory : memoryList) {

                    if (onThisDayMemoryId.equals(
                            memory.getKey())) {

                        selectedMemory = memory;
                        break;
                    }
                }

                openMemoryDetails(selectedMemory);

            } else {

                // Open Create Memory from postcard
                Intent intent = new Intent(
                        HomeActivity.this,
                        CreateMemoryActivity.class
                );

                startActivity(intent);
            }
        });

        // See all memories
        tvViewAll.setOnClickListener(v -> {

            startActivity(
                    new Intent(
                            HomeActivity.this,
                            TimelineActivity.class
                    )
            );
        });

        // First recent memory
        memoryCard1.setOnClickListener(v -> {

            if (!memoryList.isEmpty()) {

                openMemoryDetails(memoryList.get(0));
            }
        });

        // Second recent memory
        memoryCard2.setOnClickListener(v -> {

            if (memoryList.size() > 1) {

                openMemoryDetails(memoryList.get(1));
            }
        });

// Open Notification Settings from the notification icon
        btnNotification.setOnClickListener(v -> {

            Intent intent = new Intent(
                    HomeActivity.this,
                    NotificationSettingsActivity.class
            );

            startActivity(intent);
        });

        // Home
        navHome.setOnClickListener(v ->
                showMessage("You are already on Home.")
        );

        // Calendar
        navCalendar.setOnClickListener(v -> {

            startActivity(
                    new Intent(
                            HomeActivity.this,
                            CalendarActivity.class
                    )
            );
        });

        // Create memory
        navCreate.setOnClickListener(v -> {

            startActivity(
                    new Intent(
                            HomeActivity.this,
                            CreateMemoryActivity.class
                    )
            );
        });

        // Memory trails
        navLocation.setOnClickListener(v -> {

            startActivity(
                    new Intent(
                            HomeActivity.this,
                            MemoryTrailsActivity.class
                    )
            );
        });

        // Profile
        navProfile.setOnClickListener(v -> {

            startActivity(
                    new Intent(
                            HomeActivity.this,
                            ProfileActivity.class
                    )
            );
        });
    }

    // ==========================================
    // 15. REFRESH WHEN RETURNING TO HOME
    // ==========================================

    @Override
    protected void onResume() {

        super.onResume();

        if (currentUser != null && memoriesRef != null) {

            loadMemories();
        }
    }

    // ==========================================
    // 16. LOGIN REDIRECTION
    // ==========================================

    private void goToLogin() {

        Intent intent = new Intent(
                HomeActivity.this,
                LoginActivity.class
        );

        intent.setFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK
                        | Intent.FLAG_ACTIVITY_CLEAR_TASK
        );

        startActivity(intent);

        finish();
    }

    // ==========================================
    // 17. SHOW MESSAGE
    // ==========================================

    private void showMessage(String message) {

        Toast.makeText(
                HomeActivity.this,
                message,
                Toast.LENGTH_SHORT
        ).show();
    }
}
