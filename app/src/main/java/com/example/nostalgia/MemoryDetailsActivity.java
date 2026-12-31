package com.example.nostalgia;

import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.Button;
import android.widget.HorizontalScrollView;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Locale;

public class MemoryDetailsActivity extends BaseActivity {

    // ==========================================
    // 1. XML COMPONENTS
    // ==========================================

    private ImageButton btnBack;

    private LinearLayout photoGallery;
    private HorizontalScrollView photoScroll;
    private TextView tvPhotoCounter;

    private TextView tvDetailTitle;
    private TextView tvDetailDate;
    private TextView tvDetailMood;
    private TextView tvDetailDescription;
    private TextView tvDetailLocation;

    private ImageButton btnEditMemory;
    private View btnDeleteMemory;
    // Audio components
    private View audioPlayerCard;
    private ImageButton btnPlayAudio;
    private SeekBar seekBarAudio;
    private TextView tvAudioDuration;


    // ==========================================
    // 2. FIREBASE VARIABLES
    // ==========================================

    private FirebaseAuth mAuth;
    private DatabaseReference memoriesRef;

    private String memoryId;
    private String audioPath = "";


    // ==========================================
    // 3. AUDIO VARIABLES
    // ==========================================

    private MediaPlayer mediaPlayer;
    private boolean isAudioPrepared = false;

    private final Handler audioHandler =
            new Handler(Looper.getMainLooper());

    private Runnable audioProgressRunnable;


    // ==========================================
    // 4. PHOTO VARIABLES
    // ==========================================

    private final ArrayList<String> photoPaths =
            new ArrayList<>();

    private int currentPhotoIndex = 0;


    // ==========================================
    // 5. ON CREATE
    // ==========================================

    @Override
    protected void onCreate(Bundle savedInstanceState) {

        super.onCreate(savedInstanceState);

        setContentView(R.layout.activity_memory_details);

        mAuth = FirebaseAuth.getInstance();

        connectViews();

        // Back button
        btnBack.setOnClickListener(v -> finish());


        // Edit button
        btnEditMemory.setOnClickListener(v -> {

            Intent intent = new Intent(
                    MemoryDetailsActivity.this,
                    CreateMemoryActivity.class
            );

            intent.putExtra("memoryId", memoryId);

            startActivity(intent);
        });


        // Delete button
        btnDeleteMemory.setOnClickListener(v -> confirmDelete());


        // Audio play button
        btnPlayAudio.setOnClickListener(v -> playOrPauseAudio());


        // Audio seek bar
        seekBarAudio.setOnSeekBarChangeListener(
                new SeekBar.OnSeekBarChangeListener() {

                    @Override
                    public void onProgressChanged(
                            SeekBar seekBar,
                            int progress,
                            boolean fromUser) {

                        if (fromUser
                                && mediaPlayer != null
                                && isAudioPrepared) {

                            mediaPlayer.seekTo(progress);

                            updateAudioDuration();
                        }
                    }

                    @Override
                    public void onStartTrackingTouch(SeekBar seekBar) {
                    }

                    @Override
                    public void onStopTrackingTouch(SeekBar seekBar) {
                    }
                }
        );


        // ==========================================
        // CHECK LOGGED-IN USER
        // ==========================================

        FirebaseUser user = mAuth.getCurrentUser();

        if (user == null) {

            showMessage("Please log in first.");

            finish();

            return;
        }


        // ==========================================
        // GET MEMORY ID
        // ==========================================

        memoryId = getIntent().getStringExtra("memoryId");

        if (memoryId == null || memoryId.trim().isEmpty()) {

            showMessage("Memory not found.");

            finish();

            return;
        }


        // ==========================================
        // FIREBASE DATABASE PATH
        // ==========================================

        memoriesRef = FirebaseDatabase.getInstance()
                .getReference("nostalgia")
                .child("users")
                .child(user.getUid())
                .child("memories");

    }


    // ==========================================
    // 6. CONNECT XML COMPONENTS
    // ==========================================

    private void connectViews() {

        btnBack = findViewById(R.id.btnBack);

        photoGallery = findViewById(R.id.photoGallery);
        photoScroll = findViewById(R.id.photoScroll);
        tvPhotoCounter = findViewById(R.id.tvPhotoCounter);

        tvDetailTitle = findViewById(R.id.tvDetailTitle);
        tvDetailDate = findViewById(R.id.tvDetailDate);
        tvDetailMood = findViewById(R.id.tvDetailMood);
        tvDetailDescription = findViewById(R.id.tvDetailDescription);
        tvDetailLocation = findViewById(R.id.tvDetailLocation);

        btnEditMemory = findViewById(R.id.btnEditMemory);
        btnDeleteMemory = findViewById(R.id.btnDeleteMemory);

        audioPlayerCard = findViewById(R.id.audioPlayerCard);

        btnPlayAudio = findViewById(R.id.btnPlayAudio);
        seekBarAudio = findViewById(R.id.seekBarAudio);
        tvAudioDuration = findViewById(R.id.tvAudioDuration);

        audioPlayerCard.setVisibility(View.GONE);
    }


    // ==========================================
    // 7. LOAD MEMORY DETAILS
    // ==========================================

    private void loadMemoryDetails() {

        memoriesRef.child(memoryId)
                .get()

                .addOnSuccessListener(snapshot -> {

                    if (!snapshot.exists()) {

                        showMessage("Memory does not exist.");

                        finish();

                        return;
                    }


                    // ----------------------------------
                    // MEMORY INFORMATION
                    // ----------------------------------

                    String title =
                            getStringValue(snapshot, "title");

                    String date =
                            getStringValue(snapshot, "date");

                    String mood =
                            getStringValue(snapshot, "mood");

                    String description =
                            getStringValue(snapshot, "description");


                    // ----------------------------------
                    // LOCATION INFORMATION
                    // ----------------------------------
                    String locationName =
                            getStringValue(snapshot, "locationName");

                    String locationAddress =
                            getStringValue(snapshot, "locationAddress");

                    String locationDisplay;

                    if (!locationName.isEmpty()
                            && !locationAddress.isEmpty()
                            && !locationAddress.equalsIgnoreCase(locationName)) {

                        locationDisplay = locationName + ", " + locationAddress;

                    } else if (!locationAddress.isEmpty()) {

                        locationDisplay = locationAddress;

                    } else {

                        locationDisplay = locationName;
                    }

                    tvDetailLocation.setText(
                            locationDisplay.isEmpty()
                                    ? "Location not added"
                                    : locationDisplay
                    );
                    // ----------------------------------
                    // DISPLAY MEMORY INFORMATION
                    // ----------------------------------

                    tvDetailTitle.setText(
                            title.isEmpty()
                                    ? "Untitled Memory"
                                    : title
                    );

                    tvDetailDate.setText(
                            date.isEmpty()
                                    ? "No date available"
                                    : date
                    );

// Display the emoji based on the saved mood
                    String moodEmoji;

                    switch (mood) {
                        case "Happy":
                            moodEmoji = "😊";
                            break;

                        case "Calm":
                            moodEmoji = "😌";
                            break;

                        case "Excited":
                            moodEmoji = "🤩";
                            break;

                        case "Loved":
                            moodEmoji = "💗";
                            break;

                        case "Grateful":
                            moodEmoji = "🥰";
                            break;

                        case "Nostalgic":
                            moodEmoji = "🥹";
                            break;

                        case "Sad":
                            moodEmoji = "😢";
                            break;

                        case "Adventurous":
                            moodEmoji = "✨";
                            break;

                        default:
                            moodEmoji = "☺";
                            break;
                    }

                    tvDetailMood.setText(
                            mood.isEmpty()
                                    ? "☺ No mood"
                                    : moodEmoji + " " + mood
                    );

                    tvDetailDescription.setText(
                            description.isEmpty()
                                    ? "No story added yet."
                                    : description
                    );

                    tvDetailLocation.setText(
                            locationDisplay.isEmpty()
                                    ? "No location added."
                                    : locationDisplay
                    );


                    // ----------------------------------
                    // LOAD PHOTOS
                    // ----------------------------------

                    loadPhotos(snapshot);


                    // ----------------------------------
                    // LOAD AUDIO
                    // ----------------------------------

                    audioPath =
                            getStringValue(snapshot, "audioUrl");

                    if (!audioPath.isEmpty()) {

                        audioPlayerCard.setVisibility(View.VISIBLE);

                        prepareAudioPlayer();

                    } else {

                        audioPlayerCard.setVisibility(View.GONE);

                        releaseAudioPlayer();
                    }

                })

                .addOnFailureListener(error -> {

                    showMessage(
                            "Failed to load memory: "
                                    + error.getMessage()
                    );
                });
    }


    // ==========================================
    // 8. GET FIREBASE STRING VALUE
    // ==========================================

    private String getStringValue(
            DataSnapshot snapshot,
            String key
    ) {

        String value =
                snapshot.child(key).getValue(String.class);

        return value == null ? "" : value;
    }


    // ==========================================
    // 9. LOAD MULTIPLE PHOTOS
    // ==========================================

    private void loadPhotos(DataSnapshot snapshot) {

        photoPaths.clear();

        DataSnapshot photosSnapshot =
                snapshot.child("photos");


        if (photosSnapshot.exists()) {

            ArrayList<DataSnapshot> photoItems =
                    new ArrayList<>();

            for (DataSnapshot photo :
                    photosSnapshot.getChildren()) {

                photoItems.add(photo);
            }


            // Sort photo1, photo2, photo3...
            Collections.sort(
                    photoItems,
                    Comparator.comparing(
                            DataSnapshot::getKey,
                            Comparator.nullsLast(String::compareTo)
                    )
            );


            for (DataSnapshot photo : photoItems) {

                String path =
                        photo.getValue(String.class);

                if (path != null && !path.trim().isEmpty()) {

                    photoPaths.add(path);
                }
            }
        }


        // Support older memories using photoUrl
        if (photoPaths.isEmpty()) {

            String oldPhoto =
                    getStringValue(snapshot, "photoUrl");

            if (!oldPhoto.isEmpty()) {

                photoPaths.add(oldPhoto);
            }
        }


        displayPhotoGallery();
    }


    // ==========================================
    // 10. DISPLAY POLAROID PHOTO GALLERY
    // ==========================================
    private void displayPhotoGallery() {

        photoScroll.post(() -> {

            photoGallery.removeAllViews();

            if (photoPaths.isEmpty()) {
                tvPhotoCounter.setText("No photos");

                ImageView placeholder = createGalleryImage();
                placeholder.setImageResource(
                        android.R.drawable.ic_menu_gallery
                );

                photoGallery.addView(placeholder);
                return;
            }

            int frameWidth = photoScroll.getWidth();

            for (int i = 0; i < photoPaths.size(); i++) {

                ImageView imageView = new ImageView(this);

                LinearLayout.LayoutParams params =
                        new LinearLayout.LayoutParams(
                                frameWidth,
                                photoScroll.getHeight()
                        );

                imageView.setLayoutParams(params);
                imageView.setScaleType(
                        ImageView.ScaleType.CENTER_CROP
                );

                File imageFile = new File(photoPaths.get(i));

                if (imageFile.exists()) {
                    imageView.setImageURI(
                            Uri.fromFile(imageFile)
                    );
                } else {
                    imageView.setImageResource(
                            android.R.drawable.ic_menu_gallery
                    );
                }

                photoGallery.addView(imageView);
            }

            updatePhotoCounter(0);

            photoScroll.setOnScrollChangeListener(
                    (View v, int scrollX, int scrollY,
                     int oldScrollX, int oldScrollY) -> {

                        int index = Math.round(
                                (float) scrollX / frameWidth
                        );

                        index = Math.max(
                                0,
                                Math.min(index, photoPaths.size() - 1)
                        );

                        updatePhotoCounter(index);
                    }
            );
        });
    }
    // ==========================================
    // 11. CREATE POLAROID PHOTO FRAME
    // ==========================================
    private ImageView createGalleryImage() {

        ImageView image = new ImageView(this);

        LinearLayout.LayoutParams params =
                new LinearLayout.LayoutParams(
                        photoScroll.getWidth() > 0
                                ? photoScroll.getWidth()
                                : dp(300),
                        dp(345)
                );

        image.setLayoutParams(params);

        image.setScaleType(ImageView.ScaleType.CENTER_CROP);

        image.setAdjustViewBounds(false);

        return image;
    }
    //=====================================
    // 12. UPDATE PHOTO COUNTER
    // ==========================================

    private void updatePhotoCounter(int index) {

        currentPhotoIndex = index;

        if (photoPaths.isEmpty()) {

            tvPhotoCounter.setText("No photos");

            return;
        }

        tvPhotoCounter.setText(
                (index + 1) + " / " + photoPaths.size()
        );
    }


    // ==========================================
    // 13. VIEW FULL PHOTO
    // ==========================================

    private void showFullPhoto(int index) {

        if (index < 0 || index >= photoPaths.size()) {

            return;
        }


        File photoFile =
                new File(photoPaths.get(index));


        if (!photoFile.exists()) {

            showMessage("This photo is unavailable.");

            return;
        }


        ImageView fullImage =
                new ImageView(this);

        fullImage.setImageURI(
                Uri.fromFile(photoFile)
        );

        fullImage.setScaleType(
                ImageView.ScaleType.FIT_CENTER
        );

        fullImage.setBackgroundColor(Color.BLACK);


        AlertDialog dialog =
                new AlertDialog.Builder(this)
                        .setView(fullImage)
                        .setPositiveButton("Close", null)
                        .create();

        dialog.show();


        if (dialog.getWindow() != null) {

            dialog.getWindow().setBackgroundDrawableResource(
                    android.R.color.black
            );
        }


        updatePhotoCounter(index);
    }


    // ==========================================
    // 14. DELETE MEMORY CONFIRMATION
    // ==========================================

    private void confirmDelete() {

        new AlertDialog.Builder(this)

                .setTitle("Delete this memory?")

                .setMessage(
                        "Are you sure you want to delete this memory? "
                                + "This action cannot be undone."
                )

                .setNegativeButton(
                        "Keep Memory",
                        (dialog, which) -> dialog.dismiss()
                )

                .setPositiveButton(
                        "Delete",
                        (dialog, which) -> deleteMemory()
                )

                .show();
    }


    // ==========================================
    // 15. DELETE MEMORY FROM FIREBASE
    // ==========================================

    private void deleteMemory() {

        btnDeleteMemory.setEnabled(false);

        memoriesRef.child(memoryId)
                .removeValue()

                .addOnSuccessListener(unused -> {

                    releaseAudioPlayer();

                    Toast.makeText(
                            this,
                            "Memory deleted.",
                            Toast.LENGTH_SHORT
                    ).show();

                    finish();
                })

                .addOnFailureListener(error -> {

                    btnDeleteMemory.setEnabled(true);

                    showMessage(
                            "Unable to delete memory: "
                                    + error.getMessage()
                    );
                });
    }


    // ==========================================
    // 16. PREPARE AUDIO PLAYER
    // ==========================================

    private void prepareAudioPlayer() {

        if (audioPath == null || audioPath.isEmpty()) {
            return;
        }

        File audioFile = new File(audioPath);

        if (!audioFile.exists()) {
            showMessage("Audio recording is unavailable.");
            return;
        }

        try {

            releaseAudioPlayer();

            mediaPlayer = new MediaPlayer();
            mediaPlayer.setDataSource(audioPath);
            mediaPlayer.prepare();

            isAudioPrepared = true;

            seekBarAudio.setMax(mediaPlayer.getDuration());
            seekBarAudio.setProgress(0);

            btnPlayAudio.setImageResource(R.drawable.ic_play_outline);

            btnPlayAudio.setContentDescription("Play voice note");

            updateAudioDuration();

            mediaPlayer.setOnCompletionListener(mp -> {

                if (audioProgressRunnable != null) {
                    audioHandler.removeCallbacks(audioProgressRunnable);
                }

                btnPlayAudio.setImageResource(R.drawable.ic_play_outline);
                btnPlayAudio.setContentDescription("Play voice note");

                seekBarAudio.setProgress(0);

                updateAudioDuration();
            });

        } catch (Exception e) {

            isAudioPrepared = false;

            showMessage(
                    "Unable to load audio: " + e.getMessage()
            );
        }
    }

    // ==========================================
    // 17. PLAY OR PAUSE AUDIO
    // ==========================================
    private void playOrPauseAudio() {

        if (mediaPlayer == null || !isAudioPrepared) {
            showMessage("Audio is not ready to play.");
            return;
        }

        if (mediaPlayer.isPlaying()) {

            // PAUSE AUDIO
            mediaPlayer.pause();

            btnPlayAudio.setImageResource(R.drawable.ic_play_outline);
            btnPlayAudio.setContentDescription("Play voice note");

            if (audioProgressRunnable != null) {
                audioHandler.removeCallbacks(audioProgressRunnable);
            }

        } else {

            // PLAY AUDIO
            mediaPlayer.start();

            btnPlayAudio.setImageResource(R.drawable.ic_pause_outline);
            btnPlayAudio.setContentDescription("Pause voice note");

            startAudioProgressUpdater();
        }

        updateAudioDuration();
    }

    // ==========================================
    // 18. AUDIO PROGRESS UPDATER
    // ==========================================

    private void startAudioProgressUpdater() {

        if (audioProgressRunnable != null) {

            audioHandler.removeCallbacks(
                    audioProgressRunnable
            );
        }


        audioProgressRunnable = new Runnable() {

            @Override
            public void run() {

                if (mediaPlayer != null && isAudioPrepared && mediaPlayer.isPlaying()) {
                    seekBarAudio.setProgress(mediaPlayer.getCurrentPosition());
                    updateAudioDuration();
                    audioHandler.postDelayed(this, 500
                    );
                }
            }
        };

        audioHandler.post(audioProgressRunnable);
    }

    // ==========================================
    // 19. UPDATE AUDIO DURATION
    // ==========================================
    private void updateAudioDuration() {

        if (mediaPlayer == null || !isAudioPrepared) {
            return;
        }

        int current = mediaPlayer.getCurrentPosition();
        int total = mediaPlayer.getDuration();

        tvAudioDuration.setText(formatAudioTime(current) + " / " + formatAudioTime(total));
    }

    // ==========================================
    // 20. FORMAT AUDIO TIME
    // ==========================================

    private String formatAudioTime(int milliseconds) {

        int seconds = milliseconds / 1000;

        int minutes = seconds / 60;

        int remainingSeconds = seconds % 60;


        return String.format(
                Locale.getDefault(), "%02d:%02d", minutes, remainingSeconds
        );
    }

    // ==========================================
    // 21. RELEASE AUDIO PLAYER
    // ==========================================

    private void releaseAudioPlayer() {

        if (audioProgressRunnable != null) {

            audioHandler.removeCallbacks(
                    audioProgressRunnable
            );

            audioProgressRunnable = null;
        }


        if (mediaPlayer != null) {

            try {

                if (mediaPlayer.isPlaying()) {

                    mediaPlayer.stop();
                }

            } catch (IllegalStateException ignored) {
            }


            mediaPlayer.release();

            mediaPlayer = null;
        }


        isAudioPrepared = false;
    }


    // ==========================================
    // 22. DESIGN HELPER
    // ==========================================

    private int dp(int value) {

        return (int) (
                value
                        * getResources().getDisplayMetrics().density
                        + 0.5f
        );
    }


    // ==========================================
    // 23. SHOW MESSAGE
    // ==========================================

    private void showMessage(String message) {

        Toast.makeText(
                this,
                message,
                Toast.LENGTH_SHORT
        ).show();
    }


    // ==========================================
    // 24. REFRESH WHEN RETURNING TO PAGE
    // ==========================================

    @Override
    protected void onResume() {

        super.onResume();

        if (memoriesRef != null && memoryId != null) {

            loadMemoryDetails();
        }
    }


    // ==========================================
    // 25. DESTROY ACTIVITY
    // ==========================================

    @Override
    protected void onDestroy() {

        audioHandler.removeCallbacksAndMessages(null);

        releaseAudioPlayer();

        super.onDestroy();
    }
}
