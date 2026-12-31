package com.example.nostalgia;

import android.Manifest;
import android.app.DatePickerDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.media.MediaRecorder;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;
import android.media.MediaPlayer;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;

import java.text.SimpleDateFormat;
import java.text.ParseException;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.TimeUnit;

public class CreateMemoryActivity extends BaseActivity {

    private EditText etMemoryTitle;
    private EditText etMemoryDate;
    private EditText etDescription;
    private EditText etLocation;
    private ImageButton btnOpenDatePicker;
    private RadioGroup rgMood;
    private Button btnSaveMemory;
    private Button btnTakePhoto;
    private Button btnChooseGallery;
    private ImageButton btnBack;

    // Photo preview components
    private GridLayout photoGrid;
    private TextView tvPhotoCount;

    // Audio recording components
    private TextView tvAudioStatus;
    private TextView tvAudioDuration;

    private ImageButton btnRecordAudio;
    private AudioWaveformView audioWaveform;
    private ImageButton btnCancelAudio;
    private ImageButton btnPreviewAudio;
    // Firebase variable
    private FirebaseAuth mAuth;
    private DatabaseReference memoriesRef;

    private ActivityResultLauncher<Intent> locationPickerLauncher;
    private ActivityResultLauncher<Uri> takePictureLauncher;
    private ActivityResultLauncher<String> galleryPickerLauncher;
    private ActivityResultLauncher<String> audioPermissionLauncher;

    // Location Variables
    private double selectedLatitude = 0;
    private double selectedLongitude = 0;

    private String selectedLocationName = "";
    private String selectedLocationAddress = "";

    // Date and photo variable
    private String selectedDate = "";
    // Edit memory mode
    private String editMemoryId = null;
    private long existingCreatedAt = 0;
    private boolean isEditMode = false;

    private final ArrayList<Uri> selectedPhotoUris = new ArrayList<>();
    private Uri photoUri;

    //Audio recording variables
    private MediaRecorder mediaRecorder;
    private File audioFile;
    private String savedAudioPath = "";
    // Audio playback variables
    private MediaPlayer audioPlayer;
    private boolean isAudioPlaying = false;
    private boolean isRecording = false;
    private boolean isPaused = false;

    private long recordingStartedAt = 0;
    private long accumulatedRecordingTime = 0;

    private final Handler audioTimerHandler = new Handler(Looper.getMainLooper());
    private final Runnable audioTimerRunnable = new Runnable() {

        @Override
        public void run() {

            if (isRecording && !isPaused) {

                long elapsed = accumulatedRecordingTime + (System.currentTimeMillis() - recordingStartedAt);

                long seconds = TimeUnit.MILLISECONDS.toSeconds(elapsed);

                if (seconds >= 300) {
                    finishAudioRecording();
                    Toast.makeText(CreateMemoryActivity.this,"Voice note reached the 5-minute limit and was saved.",Toast.LENGTH_LONG).show();
                    return;
                }

                tvAudioDuration.setText(
                        String.format(
                                Locale.getDefault(),"%02d:%02d",seconds / 60,seconds % 60)
                );
                audioTimerHandler.postDelayed(this, 500);
            }
        }
    };

    // onCreate
    @Override
    protected void onCreate(Bundle savedInstanceState) {

        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_create_memory);
        setupBottomNavigation();

        // Initialise firebase authentication
        mAuth = FirebaseAuth.getInstance();

        // Register audio permission
        audioPermissionLauncher = registerForActivityResult(
                new ActivityResultContracts.RequestPermission(),

                granted -> {

                    if (granted) {
                        startAudioRecording();
                    } else {
                        Toast.makeText(
                                this,"Microphone permission is required.",Toast.LENGTH_LONG
                        ).show();
                    }
                }
        );

        // Location picker
        locationPickerLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> {
                    if (result.getResultCode() == RESULT_OK&& result.getData() != null) {
                        Intent data = result.getData();
                        selectedLocationName = data.getStringExtra("locationName");
                        selectedLocationAddress = data.getStringExtra("locationAddress");
                        selectedLatitude = data.getDoubleExtra("latitude", 0);
                        selectedLongitude =data.getDoubleExtra("longitude", 0);

                        if (selectedLocationName != null) {
                            etLocation.setText(
                                    selectedLocationName);
                        }
                    }
                }
        );

        // register Camera
        takePictureLauncher = registerForActivityResult(
                new ActivityResultContracts.TakePicture(),
                success -> {
                    if (success && photoUri != null) {
                        if (selectedPhotoUris.size() >= 10) {
                            Toast.makeText(this, "You can add up to 10 photos.", Toast.LENGTH_SHORT).show();
                            photoUri = null;
                            return;
                        }
                        selectedPhotoUris.add(photoUri);
                        displaySelectedPhotos();
                        Toast.makeText(
                                CreateMemoryActivity.this,"Photo captured successfully!",Toast.LENGTH_SHORT
                        ).show();
                    } else {
                        if (photoUri != null) {
                            File cancelledFile =new File(photoUri.getPath());
                            if (cancelledFile.exists()) {
                                cancelledFile.delete();
                            }
                        }
                        Toast.makeText(
                                CreateMemoryActivity.this,"Photo capture cancelled.",Toast.LENGTH_SHORT
                        ).show();
                    }
                    photoUri = null;
                }
        );
        // Register multiple picker
        galleryPickerLauncher = registerForActivityResult(
                new ActivityResultContracts.GetMultipleContents(),
                uris -> {
                    if (uris != null && !uris.isEmpty()) {
                        for (Uri uri : uris) {
                            if (selectedPhotoUris.size() >= 10) {
                                Toast.makeText(this, "You can add up to 10 photos.", Toast.LENGTH_SHORT).show();
                                break;
                            }
                            if (!selectedPhotoUris.contains(uri)) selectedPhotoUris.add(uri);
                        }
                        displaySelectedPhotos();
                        Toast.makeText(
                                CreateMemoryActivity.this,uris.size() + " photo(s) selected!",Toast.LENGTH_SHORT
                        ).show();
                    } else {
                        Toast.makeText(
                                CreateMemoryActivity.this,"No photos selected.",Toast.LENGTH_SHORT
                        ).show();
                    }
                }
        );
        // check login user
        FirebaseUser user = mAuth.getCurrentUser();

        if (user == null) {
            goToLogin();
            return;
        }

        // Firebase database path
        memoriesRef = FirebaseDatabase.getInstance().getReference("nostalgia").child("users").child(user.getUid()).child("memories");

        etMemoryTitle = findViewById(R.id.etMemoryTitle);
        etMemoryDate = findViewById(R.id.etMemoryDate);
        btnOpenDatePicker = findViewById(R.id.btnOpenDatePicker);
        etDescription = findViewById(R.id.etDescription);
        etLocation = findViewById(R.id.etLocation);

        rgMood = findViewById(R.id.rgMood);

        btnSaveMemory = findViewById(R.id.btnSaveMemory);
        // Keep Save memory / Update in the same terracotta colour as the microphone.
        btnSaveMemory.setBackgroundTintList(
                android.content.res.ColorStateList.valueOf(
                        android.graphics.Color.parseColor("#A85D43")));
        btnSaveMemory.setTextColor(android.graphics.Color.WHITE);
        btnSaveMemory.setStateListAnimator(null);
        btnBack = findViewById(R.id.btnBack);

        btnTakePhoto = findViewById(R.id.btnTakePhoto);
        btnChooseGallery = findViewById(R.id.btnChooseGallery);

        photoGrid = findViewById(R.id.photoGrid);
        tvPhotoCount = findViewById(R.id.tvPhotoCount);

        tvAudioStatus = findViewById(R.id.tvAudioStatus); // Kept hidden for accessibility/state compatibility.
        tvAudioDuration = findViewById(R.id.tvAudioDuration);
        audioWaveform = findViewById(R.id.audioWaveform);

        btnRecordAudio = findViewById(R.id.btnRecordAudio);
        btnPreviewAudio = findViewById(R.id.btnPreviewAudio);
        btnCancelAudio = findViewById(R.id.btnCancelAudio);
        btnCancelAudio.setImageResource(R.drawable.ic_trash_outline);
        btnRecordAudio.setImageResource(R.drawable.ic_microphone_outline);
        btnPreviewAudio.setImageResource(R.drawable.ic_play_outline);
        btnPreviewAudio.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        btnRecordAudio.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        btnCancelAudio.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        // Check whether this page was opened to edit an existing memory
        editMemoryId = getIntent().getStringExtra("memoryId");
        isEditMode = editMemoryId != null && !editMemoryId.trim().isEmpty();
        btnSaveMemory.setText(isEditMode ? "Update" : "Save memory");
        if (isEditMode) {
            loadExistingMemory();
        }
        // Date picker
        // Users can type the date manually. The calendar icon opens the picker.
        etMemoryDate.setFocusable(true);
        etMemoryDate.setFocusableInTouchMode(true);
        etMemoryDate.setClickable(true);
        btnOpenDatePicker.setOnClickListener(v -> openDatePicker());

        // Location picker
        etLocation.setFocusable(false);
        etLocation.setClickable(true);
        etLocation.setOnClickListener(v -> {

            Intent intent = new Intent(CreateMemoryActivity.this,LocationPickerActivity.class);
            locationPickerLauncher.launch(intent);
        });

        // camera button
        btnTakePhoto.setOnClickListener(v -> openCamera());
        // Gallery button
        btnChooseGallery.setOnClickListener(
                v -> galleryPickerLauncher.launch("image/*")
        );
        // back button
        btnBack.setOnClickListener(v -> finish());
        // Save memory button
        btnSaveMemory.setOnClickListener(v -> saveMemory());
        // Microphone starts recording; tapping it again finishes and saves the voice note.
        btnRecordAudio.setOnClickListener(v -> {
            if (isRecording) {
                finishAudioRecording();
            } else {
                requestAudioPermissionAndStart();
            }
        });
        // One button toggles playback and pause.
        btnPreviewAudio.setOnClickListener(v -> playOrPauseRecordedAudio());
        btnCancelAudio.setOnClickListener(v -> cancelAudioNote());
        btnPreviewAudio.setEnabled(false);

        // Display initial photo count
        displaySelectedPhotos();
    }
    // Load existing memory
    private void loadExistingMemory() {

        btnSaveMemory.setEnabled(false);
        btnSaveMemory.setText(isEditMode ? "Update" : "Save memory");

        memoriesRef.child(editMemoryId)
                .get()
                .addOnSuccessListener(snapshot -> {

                    if (!snapshot.exists()) {

                        Toast.makeText(
                                this,"Memory could not be found.",Toast.LENGTH_LONG).show();
                        finish();
                        return;
                    }

                    // Restore text information
                    String title = snapshot.child("title").getValue(String.class);
                    String date = snapshot.child("date").getValue(String.class);
                    String mood = snapshot.child("mood").getValue(String.class);
                    String description = snapshot.child("description").getValue(String.class);
                    String location = snapshot.child("locationName").getValue(String.class);
                    String address = snapshot.child("locationAddress").getValue(String.class);

                    etMemoryTitle.setText(title == null ? "" : title);
                    // Keep the Firebase date in yyyy-MM-dd format.
                    selectedDate = date == null ? "" : date.trim();
                    // Show a more readable date in the form.
                    if (!selectedDate.isEmpty()) {
                        try {
                            SimpleDateFormat databaseFormat =new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault());
                            SimpleDateFormat displayFormat =new SimpleDateFormat("dd MMM yyyy", Locale.getDefault());
                            etMemoryDate.setText(displayFormat.format(databaseFormat.parse(selectedDate)));
                        } catch (Exception e) {
                            // If an older record has another date format, show its saved value.
                            etMemoryDate.setText(selectedDate);
                        }
                    } else {
                        etMemoryDate.setText("");
                    }

                    etDescription.setText(
                            description == null ? "" : description
                    );

                    selectedLocationName =location == null ? "" : location;
                    selectedLocationAddress =address == null ? "" : address;
                    etLocation.setText(selectedLocationName);

                    // Restore location coordinates
                    Double latitude = snapshot.child("latitude").getValue(Double.class);
                    Double longitude = snapshot.child("longitude").getValue(Double.class);
                    selectedLatitude = latitude == null ? 0 : latitude;
                    selectedLongitude = longitude == null ? 0 : longitude;

                    // Restore mood selection
                    if ("Happy".equalsIgnoreCase(mood)) {
                        rgMood.check(R.id.moodHappy);
                    } else if ("Calm".equalsIgnoreCase(mood)) {
                        rgMood.check(R.id.moodCalm);
                    } else if ("Excited".equalsIgnoreCase(mood)) {
                        rgMood.check(R.id.moodExcited);
                    } else if ("Loved".equalsIgnoreCase(mood)) {
                        rgMood.check(R.id.moodLoved);
                    } else if ("Grateful".equalsIgnoreCase(mood)) {
                        rgMood.check(R.id.moodGrateful);
                    } else if ("Nostalgic".equalsIgnoreCase(mood)) {
                        rgMood.check(R.id.moodNostalgic);
                    } else if ("Sad".equalsIgnoreCase(mood)) {
                        rgMood.check(R.id.moodSad);
                    } else if ("Adventurous".equalsIgnoreCase(mood)) {
                        rgMood.check(R.id.moodAdventurous);
                    }
                    // Restore existing photos
                    selectedPhotoUris.clear();
                    DataSnapshot photosSnapshot = snapshot.child("photos");
                    for (DataSnapshot photo : photosSnapshot.getChildren()) {
                        String path = photo.getValue(String.class);
                        if (path != null && !path.trim().isEmpty()) {
                            File photoFile = new File(path);
                            if (photoFile.exists()) {
                                selectedPhotoUris.add(Uri.fromFile(photoFile));
                            }
                        }
                    }

                    // Support older records using photoUrl
                    if (selectedPhotoUris.isEmpty()) {
                        String oldPhoto = snapshot.child("photoUrl")
                                .getValue(String.class);
                        if (oldPhoto != null && !oldPhoto.trim().isEmpty()) {
                            File photoFile = new File(oldPhoto);
                            if (photoFile.exists()) {
                                selectedPhotoUris.add(Uri.fromFile(photoFile));
                            }
                        }
                    }
                    displaySelectedPhotos();
                    // Restore audio recording
                    String existingAudio = snapshot.child("audioUrl").getValue(String.class);
                    savedAudioPath =existingAudio == null ? "" : existingAudio;
                    if (!savedAudioPath.isEmpty()) {
                        File existingAudioFile = new File(savedAudioPath);
                        if (existingAudioFile.exists()) {
                            tvAudioStatus.setText("");
                            btnPreviewAudio.setEnabled(true);
                            btnRecordAudio.setBackgroundTintList(android.content.res.ColorStateList.valueOf(android.graphics.Color.parseColor("#7E8C69")));
                        } else {
                            savedAudioPath = "";
                            tvAudioStatus.setText("");
                        }
                    } else {
                        tvAudioStatus.setText("");
                    }
                    // Preserve original creation timestamp
                    Long createdAt = snapshot.child("createdAt").getValue(Long.class);
                    existingCreatedAt = createdAt == null ? System.currentTimeMillis(): createdAt;
                    btnSaveMemory.setText(isEditMode ? "Update" : "Save memory");
                    btnSaveMemory.setEnabled(true);

                    Toast.makeText(this,"Memory loaded. You can now edit it.",Toast.LENGTH_SHORT).show();}).addOnFailureListener(error -> {
                    Toast.makeText(this, "Unable to load memory: " + error.getMessage(), Toast.LENGTH_LONG).show();
                    finish();
                });
    }
    // Open phone camera
    private void openCamera() {
        try {
            File photoFile = File.createTempFile("NOSTALGIA_", ".jpg", getCacheDir());
            photoUri = FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", photoFile);
            takePictureLauncher.launch(photoUri);
        } catch (IOException e) {

            Toast.makeText(this, "Unable to open camera: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }
    // Open date picker
    private void openDatePicker() {
        Calendar calendar = Calendar.getInstance();
        if (selectedDate != null && !selectedDate.trim().isEmpty()) {
            try {
                SimpleDateFormat dbFormat = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
                dbFormat.setLenient(false);
                java.util.Date existing = dbFormat.parse(selectedDate.trim());
                if (existing != null) calendar.setTime(existing);
            } catch (ParseException ignored) {
                Log.w("MEMORY_DATE", "Unable to parse existing date: " + selectedDate);
            }
        }

        DatePickerDialog picker = new DatePickerDialog(this, (view, year, month, day) -> {
            Calendar chosen = Calendar.getInstance();
            chosen.set(year, month, day, 0, 0, 0);
            chosen.set(Calendar.MILLISECOND, 0);

            selectedDate = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(chosen.getTime());
            etMemoryDate.setText(new SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH).format(chosen.getTime()));
            etMemoryDate.setError(null);
        },
                calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH), calendar.get(Calendar.DAY_OF_MONTH));
        picker.getDatePicker().setMaxDate(System.currentTimeMillis());
        picker.show();
    }
    // Display selected photo
    private void displaySelectedPhotos() {
        photoGrid.removeAllViews();
        tvPhotoCount.setText(selectedPhotoUris.size() + " of 10 selected");
        TextView emptyHint = findViewById(R.id.tvPhotoEmpty);
        if (emptyHint != null) {
            emptyHint.setVisibility(selectedPhotoUris.isEmpty() ? View.VISIBLE : View.GONE);
        }
        photoGrid.setColumnCount(2);

        for (int i = 0; i < selectedPhotoUris.size(); i++) {
            final int position = i;
            Uri imageUri = selectedPhotoUris.get(i);
            // Create photo container
            FrameLayout photoContainer = new FrameLayout(this);
            GridLayout.LayoutParams gridParams = new GridLayout.LayoutParams();
            gridParams.width = 0;
            gridParams.height = (int) (180 * getResources().getDisplayMetrics().density);
            gridParams.columnSpec = GridLayout.spec(i % 2, 1f);
            gridParams.setMargins(5, 5, 5, 5);
            photoContainer.setLayoutParams(gridParams);

            // Create image preview
            ImageView imageView = new ImageView(this);

            FrameLayout.LayoutParams imageParams = new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
            );

            imageView.setLayoutParams(imageParams);
            imageView.setImageURI(imageUri);
            imageView.setScaleType(ImageView.ScaleType.CENTER_CROP);
            imageView.setBackgroundResource(R.drawable.bg_memory_photo);

            imageView.setClipToOutline(true);
            imageView.setContentDescription("Selected memory photo " + (i + 1));
            photoContainer.addView(imageView);

            // remove photo button
            TextView removeButton = new TextView(this);

            removeButton.setText("×");
            removeButton.setTextSize(22);
            removeButton.setTypeface(null, android.graphics.Typeface.BOLD);
            removeButton.setTextColor(android.graphics.Color.WHITE);
            removeButton.setGravity(Gravity.CENTER);

            removeButton.setBackgroundResource(R.drawable.bg_photo_remove);

            FrameLayout.LayoutParams removeParams =
                    new FrameLayout.LayoutParams(
                            (int) (38 * getResources().getDisplayMetrics().density),
                            (int) (38 * getResources().getDisplayMetrics().density),
                            Gravity.TOP | Gravity.END
                    );

            removeParams.setMargins(0, 5, 5, 0);

            removeButton.setLayoutParams(removeParams);
            removeButton.setElevation(8);

            removeButton.setContentDescription("Remove selected photo");

            removeButton.setOnClickListener(v -> {

                selectedPhotoUris.remove(position);

                displaySelectedPhotos();

                Toast.makeText(
                        CreateMemoryActivity.this,
                        "Photo removed.",
                        Toast.LENGTH_SHORT
                ).show();
            });

            photoContainer.addView(removeButton);
            photoGrid.addView(photoContainer);
        }
    }
    // saved photo permanently
    private String savePhotoLocally(Uri imageUri)
            throws IOException {

        if (imageUri == null) {
            return "";
        }

        File photoDirectory = new File(
                getFilesDir(),
                "memory_photos"
        );

        if (!photoDirectory.exists()) {

            boolean created = photoDirectory.mkdirs();

            if (!created) {
                throw new IOException(
                        "Unable to create photo folder."
                );
            }
        }

        // Generate unique photo filename
        String fileName = "MEMORY_" + System.currentTimeMillis() + "_" + System.nanoTime() + ".jpg";
        File destinationFile = new File(photoDirectory, fileName);

        // Copy selected photo into internal storage
        try (
                InputStream inputStream = getContentResolver().openInputStream(imageUri);
                FileOutputStream outputStream = new FileOutputStream(destinationFile)
        ) {

            if (inputStream == null) {
                throw new IOException("Unable to read selected photo."
                );
            }

            byte[] buffer = new byte[8192];
            int length;
            while ((length = inputStream.read(buffer)) != -1) {
                outputStream.write(buffer, 0, length);
            }
            outputStream.flush();
        }

        return destinationFile.getAbsolutePath();
    }

    private String convertDateInputToDatabase(String enteredDate) {

        if (enteredDate == null || enteredDate.trim().isEmpty()) {
            return null;
        }

        String[] formats = {"dd MMM yyyy","d MMM yyyy", "yyyy-MM-dd", "dd/MM/yyyy", "d/M/yyyy", "dd-MM-yyyy"};
        for (String format : formats) {

            try {
                SimpleDateFormat inputFormat = new SimpleDateFormat(format, Locale.ENGLISH);
                inputFormat.setLenient(false);
                java.text.ParsePosition position = new java.text.ParsePosition(0);
                java.util.Date date = inputFormat.parse(enteredDate.trim(), position);

                if (date != null && position.getIndex() == enteredDate.trim().length()) {
                    SimpleDateFormat databaseFormat = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
                    return databaseFormat.format(date);
                }
            } catch (Exception e) {
                Log.e("MEMORY_DATE", "Date conversion failed", e);
            }
        }
        return null;
    }
    // Save memory to firebase

    private void saveMemory() {

        // Prevent saving while audio is recording or paused
        if (isRecording || isPaused) {

            Toast.makeText(
                    this, "Please finish the audio recording before saving.", Toast.LENGTH_SHORT).show();
            return;
        }
        // Save memory details
        String title = etMemoryTitle.getText().toString().trim();
        String description = etDescription.getText().toString().trim();

        // Validate title
        if (title.isEmpty()) {

            etMemoryTitle.setError(
                    "Please enter a memory title"
            );
            etMemoryTitle.requestFocus();

            return;
        }
        // Validate date
        String enteredDate = etMemoryDate.getText().toString().trim();
        String normalizedDate = convertDateInputToDatabase(enteredDate);

        if (normalizedDate == null) {
            etMemoryDate.setError("Enter a valid date, e.g. 26 Dec 2026");
            etMemoryDate.requestFocus();
            Toast.makeText(this, "Please enter a valid memory date.", Toast.LENGTH_SHORT).show();
            return;
        }

        selectedDate = normalizedDate;
        etMemoryDate.setError(null);
        // validate mood
        int selectedMoodId = rgMood.getCheckedRadioButtonId();
        if (selectedMoodId == -1) {
            Toast.makeText(
                    this, "Please select your mood.", Toast.LENGTH_SHORT).show();
            return;
        }
        // get selected mood
        String mood;

        if (selectedMoodId == R.id.moodHappy) {
            mood = "Happy";
        } else if (selectedMoodId == R.id.moodCalm) {
            mood = "Calm";
        } else if (selectedMoodId == R.id.moodExcited) {
            mood = "Excited";
        } else if (selectedMoodId == R.id.moodLoved) {
            mood = "Loved";
        } else if (selectedMoodId == R.id.moodGrateful) {
            mood = "Grateful";
        } else if (selectedMoodId == R.id.moodNostalgic) {
            mood = "Nostalgic";
        } else if (selectedMoodId == R.id.moodSad) {
            mood = "Sad";
        } else {
            mood = "Adventurous";
        }
        // check firebase user
        FirebaseUser user = mAuth.getCurrentUser();
        if (user == null) {
            goToLogin();
            return;
        }
        // generate memory id
        String memoryId;

        if (isEditMode) {
            // Keep the original Firebase ID
            memoryId = editMemoryId;
        } else {
            // Generate a new ID only for a new memory
            memoryId = memoriesRef.push().getKey();
        }
        if (memoryId == null) {
            Toast.makeText(this, "Unable to create memory ID.", Toast.LENGTH_SHORT).show();
            return;
        }
        // disable save button
        btnSaveMemory.setEnabled(false);
        btnSaveMemory.setText("Saving...");
        // saved all photos locally
        Map<String, String> savedPhotos = new HashMap<>();

        try {
            for (int i = 0; i < selectedPhotoUris.size(); i++) {
                Uri imageUri = selectedPhotoUris.get(i);
                String photoPath;
                // Reuse existing local photo files instead of copying them again
                if ("file".equalsIgnoreCase(imageUri.getScheme())) {
                    photoPath = imageUri.getPath();
                } else {
                    photoPath = savePhotoLocally(imageUri);
                }

                if (photoPath != null && !photoPath.isEmpty()) {
                    String photoId = "photo" + (i + 1);
                    savedPhotos.put(photoId, photoPath);
                }
            }

        } catch (IOException e) {
            btnSaveMemory.setEnabled(true);
            btnSaveMemory.setText(
                    isEditMode ? "Update" : "Save memory"
            );

            Toast.makeText(
                    this, "Failed to save photos: " + e.getMessage(), Toast.LENGTH_LONG).show();
            return;
        }
        // prepare memory data
        Map<String, Object> memory = new HashMap<>();

        memory.put("memoryId", memoryId);
        memory.put("title", title);
        memory.put("date", selectedDate);
        memory.put("mood", mood);
        memory.put("description", description);

        //location information
        memory.put("location", selectedLocationName);
        memory.put("locationName", selectedLocationName);
        memory.put("locationAddress", selectedLocationAddress);
        memory.put("latitude", selectedLatitude);
        memory.put("longitude", selectedLongitude);
        //multiple photo information
        memory.put("photos", savedPhotos);
        String firstPhotoPath = "";
        if (!savedPhotos.isEmpty()) {
            firstPhotoPath = savedPhotos.get("photo1");
        }
        memory.put("photoUrl", firstPhotoPath);
        // audio information
        memory.put("audioUrl", savedAudioPath);
        //creation timestamp
        memory.put(
                "createdAt", isEditMode ? existingCreatedAt : System.currentTimeMillis()
        );

        // save memory firebase
        // Log the exact record ID and date being written. In edit mode,
        // memoryId must remain the original editMemoryId.
        Log.d("MEMORY_UPDATE", "isEditMode=" + isEditMode + ", editMemoryId=" + editMemoryId + ", memoryId=" + memoryId + ", date=" + selectedDate);

        // updateChildren changes the supplied fields on this existing record
        // without replacing unrelated fields that may already be in Firebase.
        memoriesRef.child(memoryId).updateChildren(memory).addOnSuccessListener(unused -> {

                    // Read the date back from Firebase to verify the update.
                    memoriesRef.child(memoryId).child("date").get().addOnSuccessListener(dateSnapshot -> {
                                String savedDate = dateSnapshot.getValue(String.class);
                                Log.d("MEMORY_UPDATE", "Firebase saved date=" + savedDate);
                                if (savedDate != null && savedDate.equals(selectedDate)) {
                                    Toast.makeText(
                                            CreateMemoryActivity.this, isEditMode
                                                    ? "Your memory has been updated!"
                                                    : "Your memory has been saved!",
                                            Toast.LENGTH_SHORT
                                    ).show();
                                    finish();
                                } else {
                                    btnSaveMemory.setEnabled(true);
                                    btnSaveMemory.setText(isEditMode ? "Update" : "Save memory");
                                    Toast.makeText(
                                            CreateMemoryActivity.this,
                                            "The memory was written, but the saved date did not match. Please try again.",
                                            Toast.LENGTH_LONG
                                    ).show();
                                }
                            })
                            .addOnFailureListener(readError -> {
                                Log.e("MEMORY_UPDATE", "Could not verify saved date", readError);
                                Toast.makeText(
                                        CreateMemoryActivity.this,
                                        isEditMode ? "Memory updated!" : "Memory saved!",
                                        Toast.LENGTH_SHORT
                                ).show();
                                finish();
                            });
                })
                .addOnFailureListener(error -> {

                    Log.e("MEMORY_UPDATE", "Firebase update failed", error);
                    btnSaveMemory.setEnabled(true);
                    btnSaveMemory.setText(isEditMode ? "Update" : "Save memory");

                    Toast.makeText(
                            CreateMemoryActivity.this,
                            "Unable to save memory: " + error.getMessage(),
                            Toast.LENGTH_LONG
                    ).show();
                });
    }
    // Request microphone permission.
    private void requestAudioPermissionAndStart() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
                == PackageManager.PERMISSION_GRANTED) {
            startAudioRecording();
        } else {
            audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO);
        }
    }

    // Start a new voice note.
    private void startAudioRecording() {
        releaseAudioPlayer();
        btnPreviewAudio.setEnabled(false);
        btnPreviewAudio.setImageResource(R.drawable.ic_play_outline);
        audioWaveform.setProgress(0f);
        audioWaveform.setPlaying(false);

        try {
            File audioDirectory = new File(getFilesDir(), "memory_audio");
            if (!audioDirectory.exists() && !audioDirectory.mkdirs()) {
                throw new IOException("Unable to create audio folder.");
            }

            audioFile = new File(audioDirectory, "AUDIO_" + System.currentTimeMillis() + ".m4a");
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                mediaRecorder = new MediaRecorder(this);
            } else {
                mediaRecorder = new MediaRecorder();
            }

            mediaRecorder.setAudioSource(MediaRecorder.AudioSource.MIC);
            mediaRecorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
            mediaRecorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);
            mediaRecorder.setAudioEncodingBitRate(128000);
            mediaRecorder.setAudioSamplingRate(44100);
            mediaRecorder.setOutputFile(audioFile.getAbsolutePath());
            mediaRecorder.prepare();
            mediaRecorder.start();

            savedAudioPath = "";
            accumulatedRecordingTime = 0;
            recordingStartedAt = System.currentTimeMillis();
            isRecording = true;
            isPaused = false;
            tvAudioDuration.setText("00:00");
            tvAudioStatus.setText("");
            btnRecordAudio.setImageResource(R.drawable.ic_microphone_outline);
            btnRecordAudio.setContentDescription("Stop and save recording");
            btnRecordAudio.setBackgroundTintList(android.content.res.ColorStateList.valueOf(
                    android.graphics.Color.parseColor("#A85D43")));
            audioTimerHandler.removeCallbacks(audioTimerRunnable);
            audioTimerHandler.post(audioTimerRunnable);
        } catch (Exception e) {
            releaseAudioRecorder();
            if (audioFile != null && audioFile.exists()) audioFile.delete();
            isRecording = false;
            btnRecordAudio.setBackgroundTintList(android.content.res.ColorStateList.valueOf(
                    android.graphics.Color.parseColor("#A85D43")));
            btnRecordAudio.setContentDescription("Record voice note");
            Toast.makeText(this, "Unable to start recording: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    // Stop and save the current recording when the microphone is tapped again.
    private void finishAudioRecording() {
        if (mediaRecorder == null || !isRecording) return;
        try {
            mediaRecorder.stop();
            if (audioFile != null && audioFile.exists() && audioFile.length() > 0) {
                savedAudioPath = audioFile.getAbsolutePath();
                btnPreviewAudio.setEnabled(true);
                btnPreviewAudio.setImageResource(R.drawable.ic_play_outline);
                btnPreviewAudio.setContentDescription("Play voice note");
                // Sage green indicates that the voice note has been recorded and is ready to play.
                btnRecordAudio.setBackgroundTintList(android.content.res.ColorStateList.valueOf(
                        android.graphics.Color.parseColor("#7E8C69")));
                audioWaveform.setProgress(0f);
                Toast.makeText(this, "Voice note saved. Tap play to listen.", Toast.LENGTH_SHORT).show();
            } else {
                savedAudioPath = "";
                btnPreviewAudio.setEnabled(false);
                Toast.makeText(this, "No voice recording was saved.", Toast.LENGTH_SHORT).show();
            }
        } catch (RuntimeException e) {
            savedAudioPath = "";
            if (audioFile != null && audioFile.exists()) audioFile.delete();
            btnPreviewAudio.setEnabled(false);
            Toast.makeText(this, "The recording was too short. Please record again.", Toast.LENGTH_LONG).show();
        } finally {
            audioTimerHandler.removeCallbacks(audioTimerRunnable);
            releaseAudioRecorder();
            isRecording = false;
            isPaused = false;
            btnRecordAudio.setEnabled(true);
            btnRecordAudio.setContentDescription("Record again");
        }
    }

    // The same green button starts, pauses and resumes playback.
    private void playOrPauseRecordedAudio() {
        if (isRecording) {
            Toast.makeText(this, "Tap the microphone to finish recording first.", Toast.LENGTH_SHORT).show();
            return;
        }
        if (savedAudioPath == null || savedAudioPath.isEmpty()) return;
        try {
            if (audioPlayer != null && audioPlayer.isPlaying()) {
                audioPlayer.pause();
                isAudioPlaying = false;
                btnPreviewAudio.setImageResource(R.drawable.ic_play_outline);
                btnPreviewAudio.setContentDescription("Resume playback");
                audioWaveform.setPlaying(false);
                return;
            }

            if (audioPlayer == null) {
                File audioFileToPlay = new File(savedAudioPath);
                if (!audioFileToPlay.exists() || audioFileToPlay.length() == 0) {
                    throw new IOException("Audio file not found.");
                }
                audioPlayer = new MediaPlayer();
                audioPlayer.setDataSource(savedAudioPath);
                audioPlayer.setOnPreparedListener(player -> {
                    player.start();
                    isAudioPlaying = true;
                    btnPreviewAudio.setEnabled(true);
                    btnPreviewAudio.setImageResource(R.drawable.ic_pause_outline);
                    btnPreviewAudio.setContentDescription("Pause playback");
                    audioWaveform.setPlaying(true);
                    updateWaveformProgress();
                });
                audioPlayer.setOnCompletionListener(player -> {
                    isAudioPlaying = false;
                    btnPreviewAudio.setImageResource(R.drawable.ic_play_outline);
                    btnPreviewAudio.setContentDescription("Play voice note");
                    audioWaveform.setPlaying(false);
                    audioWaveform.setProgress(0f);
                    tvAudioDuration.setText(formatAudioTime(player.getDuration()));
                    releaseAudioPlayer();
                });
                audioPlayer.setOnErrorListener((player, what, extra) -> {
                    releaseAudioPlayer();
                    btnPreviewAudio.setEnabled(true);
                    btnPreviewAudio.setImageResource(R.drawable.ic_play_outline);
                    audioWaveform.setPlaying(false);
                    Toast.makeText(this, "Audio playback failed.", Toast.LENGTH_LONG).show();
                    return true;
                });
                btnPreviewAudio.setEnabled(false);
                audioPlayer.prepareAsync();
            } else {
                audioPlayer.start();
                isAudioPlaying = true;
                btnPreviewAudio.setImageResource(R.drawable.ic_pause_outline);
                btnPreviewAudio.setContentDescription("Pause playback");
                audioWaveform.setPlaying(true);
                updateWaveformProgress();
            }
        } catch (Exception e) {
            releaseAudioPlayer();
            btnPreviewAudio.setEnabled(true);
            btnPreviewAudio.setImageResource(R.drawable.ic_play_outline);
            audioWaveform.setPlaying(false);
            Toast.makeText(this, "Playback error: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private final Runnable waveformProgressRunnable = new Runnable() {
        @Override public void run() {
            if (audioPlayer != null && isAudioPlaying) {
                int duration = audioPlayer.getDuration();
                if (duration > 0) {
                    audioWaveform.setProgress((float) audioPlayer.getCurrentPosition() / duration);
                }
                audioTimerHandler.postDelayed(this, 100);
            }
        }
    };

    private void updateWaveformProgress() {
        audioTimerHandler.removeCallbacks(waveformProgressRunnable);
        audioTimerHandler.post(waveformProgressRunnable);
    }

    private String formatAudioTime(int milliseconds) {
        long seconds = TimeUnit.MILLISECONDS.toSeconds(Math.max(0, milliseconds));
        return String.format(Locale.getDefault(), "%02d:%02d", seconds / 60, seconds % 60);
    }

    private void releaseAudioPlayer() {
        audioTimerHandler.removeCallbacks(waveformProgressRunnable);
        if (audioPlayer != null) {
            try { audioPlayer.release(); } catch (Exception ignored) { }
            audioPlayer = null;
        }
        isAudioPlaying = false;
        if (audioWaveform != null) audioWaveform.setPlaying(false);
    }

    private void releaseAudioRecorder() {
        if (mediaRecorder != null) {
            try { mediaRecorder.reset(); } catch (Exception ignored) { }
            try { mediaRecorder.release(); } catch (Exception ignored) { }
            mediaRecorder = null;
        }
    }

    // Trash button deletes the current voice note and resets the player.
    private void cancelAudioNote() {
        audioTimerHandler.removeCallbacks(audioTimerRunnable);
        if (mediaRecorder != null) {
            try { if (isRecording) mediaRecorder.stop(); } catch (RuntimeException ignored) { }
            releaseAudioRecorder();
        }
        releaseAudioPlayer();
        if (audioFile != null && audioFile.exists()) audioFile.delete();
        if (savedAudioPath != null && !savedAudioPath.isEmpty()) {
            File oldAudio = new File(savedAudioPath);
            if (oldAudio.exists()) oldAudio.delete();
        }
        savedAudioPath = "";
        audioFile = null;
        isRecording = false;
        isPaused = false;
        accumulatedRecordingTime = 0;
        tvAudioDuration.setText("00:00");
        tvAudioStatus.setText("");
        btnRecordAudio.setEnabled(true);
        btnRecordAudio.setImageResource(R.drawable.ic_microphone_outline);
        btnRecordAudio.setBackgroundTintList(android.content.res.ColorStateList.valueOf(
                android.graphics.Color.parseColor("#A85D43")));
        btnRecordAudio.setContentDescription("Record voice note");
        btnPreviewAudio.setImageResource(R.drawable.ic_play_outline);
        btnPreviewAudio.setContentDescription("Play voice note");
        btnPreviewAudio.setEnabled(false);
        audioWaveform.setProgress(0f);
        audioWaveform.setPlaying(false);
        Toast.makeText(this, "Voice note deleted.", Toast.LENGTH_SHORT).show();
    }

    // return login page
    private void goToLogin() {

        Intent intent = new Intent(
                CreateMemoryActivity.this,
                LoginActivity.class
        );
        // Clear previous activities
        intent.setFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK |
                        Intent.FLAG_ACTIVITY_CLEAR_TASK
        );
        startActivity(intent);
        finish();
    }

    @Override
    protected void onDestroy() {

        // Stop audio timer
        audioTimerHandler.removeCallbacks(
                audioTimerRunnable
        );

        // Release recorder if activity closes
        if (mediaRecorder != null) {

            try {

                mediaRecorder.stop();

            } catch (RuntimeException ignored) {
                // Recording may already have stopped.
            }
            releaseAudioRecorder();
        }
        releaseAudioPlayer();
        super.onDestroy();
    }

    private void setupBottomNavigation() {

        ImageButton navHome = findViewById(R.id.navHome);
        ImageButton navCalendar = findViewById(R.id.navCalendar);
        ImageButton navCreate = findViewById(R.id.navCreate);
        ImageButton navLocation = findViewById(R.id.navLocation);
        ImageButton navProfile = findViewById(R.id.navProfile);

        navHome.setOnClickListener(v ->
                startActivity(new Intent(this, HomeActivity.class)));

        navCalendar.setOnClickListener(v ->
                startActivity(new Intent(this, CalendarActivity.class)));

        navCreate.setOnClickListener(v -> {
            Toast.makeText(
                    this,
                    "You are already on the Create Memory page.",
                    Toast.LENGTH_SHORT
            ).show();
        });
        navLocation.setOnClickListener(v ->
                startActivity(new Intent(this, MemoryTrailsActivity.class)));

        navProfile.setOnClickListener(v ->
                startActivity(new Intent(this, ProfileActivity.class)));
    }

}
