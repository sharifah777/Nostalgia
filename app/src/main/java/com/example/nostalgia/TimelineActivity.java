package com.example.nostalgia;

import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import android.app.Dialog;
import android.app.DatePickerDialog;
import android.view.Window;
import android.view.WindowManager;
import android.widget.ScrollView;
import android.widget.HorizontalScrollView;
import android.widget.CheckBox;
import android.widget.Button;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import com.google.android.material.bottomsheet.BottomSheetBehavior;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.res.ResourcesCompat;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Calendar;
import java.util.LinkedHashSet;
import java.util.Set;

public class TimelineActivity extends BaseActivity {

    // ==========================================
    // COLOUR PALETTE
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

    private ImageButton btnBack;

    private LinearLayout btnFilter;

    private ImageButton navHome;
    private ImageButton navCalendar;
    private ImageButton navAdd;
    private ImageButton navAtlas;
    private ImageButton navProfile;

    private EditText etSearchMemory;

    private TextView tvActiveFilter;
    private TextView tvMemoryCount;
    private TextView tvTotalMemories;
    private TextView tvPlaceCount;
    private TextView tvMoodCount;

    // Empty state is a LinearLayout in the XML
    private LinearLayout tvEmptyMemories;

    // The message is the second TextView inside that layout
    private TextView tvEmptyMessage;

    private LinearLayout timelineContainer;

    // ==========================================
    // FIREBASE
    // ==========================================

    private FirebaseAuth mAuth;
    private DatabaseReference memoriesRef;

    // ==========================================
    // MEMORY DATA
    // ==========================================

    private final List<Memory> allMemories = new ArrayList<>();

    private String selectedMood = "All moods";
    private String selectedPlace = "All places";
    private String selectedDateRange = "Any time";
    private String sortOrder = "Newest first";
    private boolean photosOnly = false;
    private boolean voiceOnly = false;
    private String customStartDate = "";
    private String customEndDate = "";

    // ==========================================
    // FONTS
    // ==========================================

    private Typeface headingFont;
    private Typeface bodyFont;

    // ==========================================
    // MEMORY MODEL
    // ==========================================

    private static class Memory {
        String id, title, date, mood, location, photoPath, audioPath;
        boolean hasPhoto, hasVoiceNote;

        Memory(String id, String title, String date, String mood,
               String location, String photoPath, String audioPath,
               boolean hasPhoto, boolean hasVoiceNote) {
            this.id = id;
            this.title = title;
            this.date = date;
            this.mood = mood;
            this.location = location;
            this.photoPath = photoPath;
            this.audioPath = audioPath;
            this.hasPhoto = hasPhoto;
            this.hasVoiceNote = hasVoiceNote;
        }
    }

    // ==========================================
    // ON CREATE
    // ==========================================

    @Override
    protected void onCreate(Bundle savedInstanceState) {

        super.onCreate(savedInstanceState);

        setContentView(R.layout.activity_timeline);

        // Load custom fonts
        headingFont = ResourcesCompat.getFont(
                this,
                R.font.playfair_display
        );

        bodyFont = ResourcesCompat.getFont(
                this,
                R.font.lato
        );

        // Connect XML components
        connectViews();

        // Setup Firebase
        setupFirebase();

        // Setup filter popup
        setupFilter();

        // Setup search
        setupSearch();

        // Setup navigation
        setupNavigation();
    }

    // ==========================================
    // CONNECT XML COMPONENTS
    // ==========================================

    private void connectViews() {

        btnBack = findViewById(R.id.btnBack);

        btnFilter = findViewById(R.id.btnFilter);

        etSearchMemory = findViewById(R.id.etSearchMemory);

        tvActiveFilter = findViewById(R.id.tvActiveFilter);

        timelineContainer = findViewById(R.id.timelineContainer);

        tvMemoryCount = findViewById(R.id.tvMemoryCount);
        tvTotalMemories = findViewById(R.id.tvTotalMemories);
        tvPlaceCount = findViewById(R.id.tvPlaceCount);
        tvMoodCount = findViewById(R.id.tvMoodCount);

        tvEmptyMemories = findViewById(R.id.tvEmptyMemories);

        // Get the second TextView inside the empty-state LinearLayout
        tvEmptyMessage = (TextView) tvEmptyMemories.getChildAt(1);

        navHome = findViewById(R.id.navHome);

        navCalendar = findViewById(R.id.navCalendar);

        navAdd = findViewById(R.id.navCreate);

        navAtlas = findViewById(R.id.navLocation);

        navProfile = findViewById(R.id.navProfile);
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

            finish();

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

        memoriesRef.addValueEventListener(

                new ValueEventListener() {

                    @Override
                    public void onDataChange(DataSnapshot snapshot) {

                        allMemories.clear();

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

                            String photoPath = memorySnapshot.child("photoUrl").getValue(String.class);
                            String audioPath = memorySnapshot.child("audioUrl").getValue(String.class);
                            boolean hasPhoto = false;

                            // Check the primary photo and then the multiple-photo collection.
                            if (photoPath != null && !photoPath.trim().isEmpty()) {
                                hasPhoto = new File(photoPath).exists();
                            }
                            if (!hasPhoto) {
                                for (DataSnapshot photo : memorySnapshot.child("photos").getChildren()) {
                                    String candidate = photo.getValue(String.class);
                                    if (candidate != null && !candidate.trim().isEmpty()
                                            && new File(candidate).exists()) {
                                        photoPath = candidate;
                                        hasPhoto = true;
                                        break;
                                    }
                                }
                            }
                            boolean hasVoiceNote = audioPath != null
                                    && !audioPath.trim().isEmpty()
                                    && new File(audioPath).exists();

                            Memory memory = new Memory(
                                    id,
                                    title != null ? title : "Untitled Memory",
                                    date != null ? date : "",
                                    mood != null ? mood : "",
                                    location != null ? location : "",
                                    photoPath != null ? photoPath : "",
                                    audioPath != null ? audioPath : "",
                                    hasPhoto,
                                    hasVoiceNote
                            );

                            allMemories.add(memory);
                        }

                        // Sort newest memories first
                        Collections.sort(
                                allMemories,
                                (memory1, memory2) ->
                                        memory2.date.compareTo(memory1.date)
                        );

                        // Display the loaded memories
                        displayMemories();
                    }

                    @Override
                    public void onCancelled(DatabaseError error) {

                        Toast.makeText(
                                TimelineActivity.this,
                                "Unable to load memories: "
                                        + error.getMessage(),
                                Toast.LENGTH_LONG
                        ).show();
                    }
                }
        );
    }

    // ==========================================
    // FULL FILTER BOTTOM SHEET
    // ==========================================

    private void setupFilter() {
        btnFilter.setOnClickListener(v -> showFilterSheet());
    }

    private void showFilterSheet() {
        final Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setContentView(R.layout.bottom_sheet_filter);
        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawableResource(android.R.color.transparent);
            window.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.WRAP_CONTENT);
            window.setGravity(Gravity.BOTTOM);
            window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            WindowManager.LayoutParams lp = window.getAttributes();
            lp.dimAmount = 0.35f;
            window.setAttributes(lp);
        }
        dialog.setCancelable(true);

        LinearLayout options = dialog.findViewById(R.id.filterOptionsContainer);
        TextView reset = dialog.findViewById(R.id.btnResetFilters);
        TextView apply = dialog.findViewById(R.id.btnApplyFilters);

        final String[] moodChoice = {selectedMood};
        final String[] placeChoice = {selectedPlace};
        final String[] dateChoice = {selectedDateRange};
        final String[] sortChoice = {sortOrder};
        final boolean[] photoChoice = {photosOnly};
        final boolean[] voiceChoice = {voiceOnly};
        final String[] startChoice = {customStartDate};
        final String[] endChoice = {customEndDate};

        addFilterSection(options, "Sort by");
        LinearLayout sortRow = addChipRow(options);
        addChoiceChip(sortRow, "Newest first", sortChoice, () -> sortChoice[0], value -> sortChoice[0] = value);
        addChoiceChip(sortRow, "Oldest first", sortChoice, () -> sortChoice[0], value -> sortChoice[0] = value);

        addFilterSection(options, "Mood");
        LinearLayout moodRow = addChipRow(options);
        String[] moods = {"All moods", "Calm", "Happy", "Sad", "Loved", "Adventurous", "Excited", "Grateful", "Nostalgic"};
        for (String mood : moods) addChoiceChip(moodRow, mood, moodChoice, () -> moodChoice[0], value -> moodChoice[0] = value);

        addFilterSection(options, "Place");
        LinearLayout placeRow = addChipRow(options);
        addChoiceChip(placeRow, "All places", placeChoice, () -> placeChoice[0], value -> placeChoice[0] = value);
        Set<String> places = new LinkedHashSet<>();
        for (Memory memory : allMemories) if (memory.location != null && !memory.location.trim().isEmpty()) places.add(memory.location.trim());
        for (String place : places) addChoiceChip(placeRow, place, placeChoice, () -> placeChoice[0], value -> placeChoice[0] = value);

        addFilterSection(options, "Date");
        LinearLayout dateRow = addChipRow(options);
        for (String range : new String[]{"Any time", "This year", "Last year", "Custom range"}) {
            TextView chip = createChip(range, range.equals(dateChoice[0]));
            chip.setOnClickListener(v -> {
                dateChoice[0] = range;
                for (int i = 0; i < dateRow.getChildCount(); i++) {
                    View child = dateRow.getChildAt(i);
                    if (child instanceof TextView) {
                        TextView text = (TextView) child;
                        styleChip(text, text.getText().toString().equals(range));
                    }
                }
                if ("Custom range".equals(range)) showCustomDatePickers(startChoice, endChoice);
            });
            dateRow.addView(chip);
        }

        addFilterSection(options, "Only show memories with");
        CheckBox photoCheck = createCheckBox("Photos", photoChoice[0]);
        photoCheck.setOnCheckedChangeListener((button, checked) -> photoChoice[0] = checked);
        options.addView(photoCheck);
        CheckBox voiceCheck = createCheckBox("Voice note", voiceChoice[0]);
        voiceCheck.setOnCheckedChangeListener((button, checked) -> voiceChoice[0] = checked);
        options.addView(voiceCheck);

        reset.setOnClickListener(v -> {
            selectedMood = "All moods"; selectedPlace = "All places"; selectedDateRange = "Any time";
            sortOrder = "Newest first"; photosOnly = false; voiceOnly = false;
            customStartDate = ""; customEndDate = "";
            dialog.dismiss(); updateActiveFilterLabel(); displayMemories();
        });
        apply.setOnClickListener(v -> {
            selectedMood = moodChoice[0]; selectedPlace = placeChoice[0];
            selectedDateRange = dateChoice[0]; sortOrder = sortChoice[0];
            photosOnly = photoChoice[0]; voiceOnly = voiceChoice[0];
            customStartDate = startChoice[0]; customEndDate = endChoice[0];
            dialog.dismiss(); updateActiveFilterLabel(); displayMemories();
        });
        dialog.show();
        FrameLayout bottomSheet = dialog.findViewById(
                com.google.android.material.R.id.design_bottom_sheet
        );

        if (bottomSheet != null) {
            bottomSheet.getLayoutParams().height =
                    ViewGroup.LayoutParams.MATCH_PARENT;

            bottomSheet.requestLayout();

            BottomSheetBehavior<View> behavior =
                    BottomSheetBehavior.from(bottomSheet);

            behavior.setState(BottomSheetBehavior.STATE_EXPANDED);
            behavior.setSkipCollapsed(true);
        }
        if (window != null) {
            window.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.WRAP_CONTENT);
            window.setGravity(Gravity.BOTTOM);
        }
    }

    private void addFilterSection(LinearLayout parent, String title) {
        TextView label = new TextView(this); label.setText(title); label.setTextColor(MUTED);
        label.setTextSize(12); label.setTypeface(bodyFont, Typeface.BOLD);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2); lp.topMargin = dp(13); lp.bottomMargin = dp(6);
        parent.addView(label, lp);
    }

    private LinearLayout addChipRow(LinearLayout parent) {
        HorizontalScrollView horizontal = new HorizontalScrollView(this);
        horizontal.setHorizontalScrollBarEnabled(false);
        horizontal.setFillViewport(false);
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        horizontal.addView(row, new HorizontalScrollView.LayoutParams(-1, -2));
        parent.addView(horizontal, new LinearLayout.LayoutParams(-1, -2));
        return row;
    }

    private interface StringGetter { String get(); }
    private interface StringSetter { void set(String value); }

    private void addChoiceChip(LinearLayout row, String value, String[] state, StringGetter getter, StringSetter setter) {
        TextView chip = createChip(value, value.equals(getter.get()));
        chip.setOnClickListener(v -> { setter.set(value); for (int i = 0; i < row.getChildCount(); i++) { View child = row.getChildAt(i); if (child instanceof TextView) { TextView t = (TextView) child; styleChip(t, t.getText().toString().equals(value)); } } });
        row.addView(chip);
    }

    private TextView createChip(String label, boolean selected) {
        TextView chip = new TextView(this); chip.setText(label); chip.setTextSize(11); chip.setGravity(Gravity.CENTER); chip.setTypeface(bodyFont); chip.setPadding(dp(12), dp(8), dp(12), dp(8));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2); lp.rightMargin = dp(6); lp.bottomMargin = dp(6); chip.setLayoutParams(lp); styleChip(chip, selected); return chip;
    }

    private void styleChip(TextView chip, boolean selected) {
        GradientDrawable bg = new GradientDrawable(); bg.setCornerRadius(dp(22)); bg.setColor(selected ? TERRACOTTA : CARD); bg.setStroke(dp(1), selected ? TERRACOTTA : BORDER); chip.setBackground(bg); chip.setTextColor(selected ? Color.WHITE : MUTED);
    }

    private void refreshChipRow(LinearLayout row, String[] values, String selected) {
        row.removeAllViews(); for (String value : values) { TextView chip = createChip(value, value.equals(selected)); chip.setOnClickListener(v -> { /* selection handled by parent state */ }); row.addView(chip); }
    }

    private CheckBox createCheckBox(String label, boolean checked) {
        CheckBox box = new CheckBox(this); box.setText(label); box.setTextColor(INK); box.setTextSize(13); box.setTypeface(bodyFont); box.setButtonTintList(android.content.res.ColorStateList.valueOf(TERRACOTTA)); box.setChecked(checked); return box;
    }

    private void showCustomDatePickers(String[] start, String[] end) {
        Calendar cal = Calendar.getInstance();
        DatePickerDialog first = new DatePickerDialog(this, (view, year, month, day) -> {
            start[0] = String.format(Locale.US, "%04d-%02d-%02d", year, month + 1, day);
            Calendar next = Calendar.getInstance();
            DatePickerDialog second = new DatePickerDialog(this, (v, y, m, d) -> end[0] = String.format(Locale.US, "%04d-%02d-%02d", y, m + 1, d), next.get(Calendar.YEAR), next.get(Calendar.MONTH), next.get(Calendar.DAY_OF_MONTH));
            second.setTitle("Select end date"); second.show();
        }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH));
        first.setTitle("Select start date"); first.show();
    }

    private void updateActiveFilterLabel() {
        List<String> active = new ArrayList<>();
        if (!"All moods".equals(selectedMood)) active.add(selectedMood);
        if (!"All places".equals(selectedPlace)) active.add(selectedPlace);
        if (!"Any time".equals(selectedDateRange)) active.add(selectedDateRange);
        if (photosOnly) active.add("Photos"); if (voiceOnly) active.add("Voice notes");
        tvActiveFilter.setText(active.isEmpty() ? "Showing all memories" : "Filters: " + android.text.TextUtils.join(" · ", active));
    }

    // ==========================================
    // SEARCH MEMORIES
    // ==========================================

    private void setupSearch() {

        etSearchMemory.addTextChangedListener(

                new TextWatcher() {

                    @Override
                    public void beforeTextChanged(
                            CharSequence s,
                            int start,
                            int count,
                            int after
                    ) {
                    }

                    @Override
                    public void onTextChanged(
                            CharSequence s,
                            int start,
                            int before,
                            int count
                    ) {

                        displayMemories();
                    }

                    @Override
                    public void afterTextChanged(Editable s) {
                    }
                }
        );
    }

    // ==========================================
    // DISPLAY MEMORIES
    // ==========================================

    private void displayMemories() {
        timelineContainer.removeAllViews();
        String searchText = etSearchMemory.getText().toString().trim().toLowerCase(Locale.getDefault());
        List<Memory> filteredMemories = new ArrayList<>();
        Calendar today = Calendar.getInstance();
        int currentYear = today.get(Calendar.YEAR);

        for (Memory memory : allMemories) {
            boolean matchesSearch = memory.title.toLowerCase(Locale.getDefault()).contains(searchText)
                    || memory.location.toLowerCase(Locale.getDefault()).contains(searchText);
            boolean matchesMood = "All moods".equals(selectedMood) || memory.mood.equalsIgnoreCase(selectedMood);
            boolean matchesPlace = "All places".equals(selectedPlace) || memory.location.equalsIgnoreCase(selectedPlace);
            boolean matchesPhoto = !photosOnly || memory.hasPhoto;
            boolean matchesVoice = !voiceOnly || memory.hasVoiceNote;
            boolean matchesDate = true;
            if (!memory.date.isEmpty()) {
                try {
                    int year = Integer.parseInt(memory.date.substring(0, 4));
                    if ("This year".equals(selectedDateRange)) matchesDate = year == currentYear;
                    else if ("Last year".equals(selectedDateRange)) matchesDate = year == currentYear - 1;
                    else if ("Custom range".equals(selectedDateRange)) matchesDate = !customStartDate.isEmpty() && !customEndDate.isEmpty() && memory.date.compareTo(customStartDate) >= 0 && memory.date.compareTo(customEndDate) <= 0;
                } catch (Exception ignored) { matchesDate = false; }
            } else if (!"Any time".equals(selectedDateRange)) matchesDate = false;
            if (matchesSearch && matchesMood && matchesPlace && matchesPhoto && matchesVoice && matchesDate) filteredMemories.add(memory);
        }

        Collections.sort(filteredMemories, (a, b) -> "Oldest first".equals(sortOrder) ? a.date.compareTo(b.date) : b.date.compareTo(a.date));
        tvMemoryCount.setText("YOUR COLLECTION  •  " + filteredMemories.size() + " MEMORIES");
        Set<String> places = new LinkedHashSet<>(), moods = new LinkedHashSet<>();
        for (Memory memory : allMemories) { if (!memory.location.isEmpty()) places.add(memory.location); if (!memory.mood.isEmpty()) moods.add(memory.mood); }
        tvTotalMemories.setText(String.valueOf(allMemories.size()));
        tvPlaceCount.setText(String.valueOf(places.size()));
        tvMoodCount.setText(String.valueOf(moods.size()));

        if (filteredMemories.isEmpty()) {
            tvEmptyMemories.setVisibility(View.VISIBLE);
            tvEmptyMessage.setText(allMemories.isEmpty() ? "Your memory collection is waiting.\nCreate your first memory!" : "No memories match these filters.\nTry changing or resetting your filters.");
            return;
        }
        tvEmptyMemories.setVisibility(View.GONE);
        String previousMonth = "";
        for (Memory memory : filteredMemories) {
            String currentMonth = getMonthYear(memory.date);
            if (!currentMonth.equals(previousMonth)) { addMonthHeading(currentMonth); previousMonth = currentMonth; }
            addMemoryCard(memory);
        }
    }

    // ==========================================
    // FORMAT MONTH AND YEAR
    // ==========================================

    private String getMonthYear(String date) {

        try {

            SimpleDateFormat inputFormat =
                    new SimpleDateFormat(
                            "yyyy-MM-dd",
                            Locale.getDefault()
                    );

            Date parsedDate = inputFormat.parse(date);

            SimpleDateFormat outputFormat =
                    new SimpleDateFormat(
                            "MMMM yyyy",
                            Locale.getDefault()
                    );

            return outputFormat.format(parsedDate);

        } catch (Exception e) {

            return "Other Memories";
        }
    }

    // ==========================================
    // FORMAT DISPLAY DATE
    // ==========================================

    private String formatDate(String date) {

        try {

            SimpleDateFormat inputFormat =
                    new SimpleDateFormat(
                            "yyyy-MM-dd",
                            Locale.getDefault()
                    );

            Date parsedDate = inputFormat.parse(date);

            SimpleDateFormat outputFormat =
                    new SimpleDateFormat(
                            "dd MMM yyyy",
                            Locale.getDefault()
                    );

            return outputFormat.format(parsedDate);

        } catch (Exception e) {

            return date;
        }
    }

    // ==========================================
    // MONTH HEADING
    // ==========================================

    private void addMonthHeading(String month) {

        TextView heading = new TextView(this);

        heading.setText(month);

        heading.setTextColor(INK);

        heading.setTextSize(20);

        heading.setTypeface(headingFont);

        LinearLayout.LayoutParams params =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );

        params.topMargin = dp(22);

        params.bottomMargin = dp(12);

        heading.setLayoutParams(params);

        timelineContainer.addView(heading);
    }

    // ==========================================
    // MEMORY CARD
    // ==========================================

    private void addMemoryCard(Memory memory) {

        // Main card
        LinearLayout card = new LinearLayout(this);

        card.setOrientation(LinearLayout.HORIZONTAL);

        card.setGravity(Gravity.CENTER_VERTICAL);

        card.setPadding(
                dp(12),
                dp(12),
                dp(12),
                dp(12)
        );

        card.setBackground(ResourcesCompat.getDrawable(
                getResources(), R.drawable.bg_memory_glass, getTheme()));
        card.setElevation(dp(4));

        LinearLayout.LayoutParams cardParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );

        cardParams.bottomMargin = dp(12);

        card.setLayoutParams(cardParams);

        // --------------------------------------
        // MEMORY PHOTO
        // --------------------------------------

        ImageView photo = new ImageView(this);

        LinearLayout.LayoutParams photoParams =
                new LinearLayout.LayoutParams(
                        dp(84),
                        dp(84)
                );

        photo.setLayoutParams(photoParams);

        photo.setScaleType(
                ImageView.ScaleType.CENTER_CROP
        );

        GradientDrawable photoBackground = new GradientDrawable();

        photoBackground.setColor(
                Color.parseColor("#E8DED0")
        );

        photoBackground.setCornerRadius(dp(12));

        photo.setBackground(photoBackground);

        photo.setClipToOutline(true);

        loadPhoto(photo, memory.photoPath);

        card.addView(photo);

        // --------------------------------------
        // MEMORY INFORMATION
        // --------------------------------------

        LinearLayout details = new LinearLayout(this);

        details.setOrientation(LinearLayout.VERTICAL);

        details.setPadding(
                dp(14),
                0,
                dp(6),
                0
        );

        LinearLayout.LayoutParams detailsParams =
                new LinearLayout.LayoutParams(
                        0,
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        1
                );

        details.setLayoutParams(detailsParams);

        // Memory title
        TextView title = new TextView(this);

        title.setText(memory.title);

        title.setTextColor(INK);

        title.setTextSize(16);

        title.setTypeface(headingFont);

        title.setMaxLines(2);

        details.addView(title);

        // Memory date
        TextView date = new TextView(this);

        date.setText(formatDate(memory.date));

        date.setTextColor(MUTED);

        date.setTextSize(12);

        date.setTypeface(bodyFont);

        LinearLayout.LayoutParams dateParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );

        dateParams.topMargin = dp(6);

        date.setLayoutParams(dateParams);

        details.addView(date);

        // Memory mood
        if (!memory.mood.isEmpty()) {

            TextView mood = new TextView(this);

            mood.setText("●  " + memory.mood);

            mood.setTextColor(SAGE);

            mood.setTextSize(12);

            mood.setTypeface(bodyFont);

            LinearLayout.LayoutParams moodParams =
                    new LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT
                    );

            moodParams.topMargin = dp(5);

            mood.setLayoutParams(moodParams);

            details.addView(mood);
        }

        // Memory location
        if (!memory.location.isEmpty()) {

            TextView location = new TextView(this);

            location.setText("⌖  " + memory.location);

            location.setTextColor(MUTED);

            location.setTextSize(11);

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

            locationParams.topMargin = dp(5);

            location.setLayoutParams(locationParams);

            details.addView(location);
        }

        card.addView(details);

        // --------------------------------------
        // OPEN MEMORY DETAILS
        // --------------------------------------

        card.setOnClickListener(v -> {

            Intent intent = new Intent(
                    TimelineActivity.this,
                    MemoryDetailsActivity.class
            );

            intent.putExtra("memoryId", memory.id);

            startActivity(intent);
        });

        timelineContainer.addView(card);
    }

    // ==========================================
    // LOAD MEMORY PHOTO
    // ==========================================

    private void loadPhoto(
            ImageView imageView,
            String photoPath
    ) {

        if (photoPath != null && !photoPath.isEmpty()) {

            File photoFile = new File(photoPath);

            if (photoFile.exists()) {

                imageView.setImageURI(
                        Uri.fromFile(photoFile)
                );

                return;
            }
        }

        // Placeholder if photo is unavailable
        imageView.setImageResource(
                android.R.drawable.ic_menu_gallery
        );

        imageView.setScaleType(
                ImageView.ScaleType.CENTER
        );
    }

    // ==========================================
    // BOTTOM NAVIGATION
    // ==========================================


    private void setupNavigation() {

        // Back button
        btnBack.setOnClickListener(v -> finish());

        // Home
        navHome.setOnClickListener(v -> {
            startActivity(new Intent(
                    TimelineActivity.this,
                    HomeActivity.class
            ));
        });

        // Calendar
        navCalendar.setOnClickListener(v -> {
            startActivity(new Intent(
                    TimelineActivity.this,
                    CalendarActivity.class
            ));
        });

        // Create Memory
        navAdd.setOnClickListener(v -> {
            startActivity(new Intent(
                    TimelineActivity.this,
                    CreateMemoryActivity.class
            ));
        });

        // Memory Trails
        navAtlas.setOnClickListener(v -> {
            startActivity(new Intent(
                    TimelineActivity.this,
                    MemoryTrailsActivity.class
            ));
        });

        // Profile
        navProfile.setOnClickListener(v -> {
            startActivity(new Intent(
                    TimelineActivity.this,
                    ProfileActivity.class
            ));
        });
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
}
