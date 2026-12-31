package com.example.nostalgia;

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.util.Base64;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;

import com.google.firebase.auth.EmailAuthProvider;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

public class ProfileActivity extends BaseActivity {

    private FirebaseAuth auth;
    private DatabaseReference userRef;
    private DatabaseReference profileRef;
    private DatabaseReference memoriesRef;

    private TextView txtProfileInitial, txtProfileName, txtMemberSince;
    private ImageView imgProfilePhoto;
    private TextView txtMemoryCount, txtPhotoCount, txtVoiceCount;
    private TextView txtAccountName, txtAccountEmail;

    private ActivityResultLauncher<String> photoPicker;
    private String selectedPhotoBase64 = "";
    private ImageView dialogPhotoView;
    private TextView dialogPhotoInitial;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_profile);

        auth = FirebaseAuth.getInstance();
        FirebaseUser user = auth.getCurrentUser();

        if (user == null) {
            finish();
            return;
        }

        userRef = FirebaseDatabase.getInstance().getReference("nostalgia")
                .child("users").child(user.getUid());
        profileRef = userRef.child("profile");
        memoriesRef = userRef.child("memories");

        photoPicker = registerForActivityResult(
                new ActivityResultContracts.GetContent(),
                uri -> {
                    if (uri != null) handleSelectedPhoto(uri);
                });

        connectViews();

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());

        // Edit profile opens a small dialog on this page. No new Activity or XML page.
        findViewById(R.id.profilePhotoContainer).setOnClickListener(v -> showEditProfileDialog());
        findViewById(R.id.btnEditProfileCard).setOnClickListener(v -> showEditProfileDialog());

        findViewById(R.id.rowNotificationSettings).setOnClickListener(v ->
                startActivity(new Intent(this, NotificationSettingsActivity.class)));

        findViewById(R.id.btnChangePassword).setOnClickListener(v -> changePassword());
        findViewById(R.id.btnLogout).setOnClickListener(v -> logout());

        setupBottomNavigation();
        loadProfile(user);
        loadMemoryStatistics();
    }

    private void connectViews() {
        txtProfileInitial = findViewById(R.id.txtProfileInitial);
        imgProfilePhoto = findViewById(R.id.imgProfilePhoto);
        txtProfileName = findViewById(R.id.txtProfileName);
        txtMemberSince = findViewById(R.id.txtMemberSince);
        txtMemoryCount = findViewById(R.id.txtMemoryCount);
        txtPhotoCount = findViewById(R.id.txtPhotoCount);
        txtVoiceCount = findViewById(R.id.txtVoiceCount);
        txtAccountName = findViewById(R.id.txtAccountName);
        txtAccountEmail = findViewById(R.id.txtAccountEmail);
    }

    private void loadProfile(FirebaseUser user) {
        String email = user.getEmail() == null ? "" : user.getEmail();
        txtAccountEmail.setText(email.isEmpty() ? "Email unavailable" : email);

        if (user.getMetadata() != null && user.getMetadata().getCreationTimestamp() > 0) {
            SimpleDateFormat formatter =
                    new SimpleDateFormat("MMMM yyyy", Locale.getDefault());
            String date = formatter.format(new Date(user.getMetadata().getCreationTimestamp()));
            txtMemberSince.setText("Keeping memories since " + date);
        }

        String fallbackName = user.getDisplayName();
        if (fallbackName == null || fallbackName.trim().isEmpty()) {
            fallbackName = email.contains("@")
                    ? email.substring(0, email.indexOf("@")) : "NOSTALGIA User";
        }
        final String defaultName = fallbackName;

        profileRef.get().addOnSuccessListener(snapshot -> {
            String name = snapshot.child("name").getValue(String.class);
            String photo = snapshot.child("profileImageBase64").getValue(String.class);
            if (name == null || name.trim().isEmpty()) name = defaultName;

            txtProfileName.setText(name);
            txtAccountName.setText(name);
            txtProfileInitial.setText(name.substring(0, 1).toUpperCase(Locale.getDefault()));

            if (photo != null && !photo.isEmpty()) {
                showProfilePhoto(photo);
            } else {
                imgProfilePhoto.setVisibility(View.GONE);
                txtProfileInitial.setVisibility(View.VISIBLE);
            }
        }).addOnFailureListener(e -> {
            txtProfileName.setText(defaultName);
            txtAccountName.setText(defaultName);
            txtProfileInitial.setText(defaultName.substring(0, 1).toUpperCase(Locale.getDefault()));
        });
    }

    private void showProfilePhoto(String encoded) {
        try {
            byte[] bytes = Base64.decode(encoded, Base64.DEFAULT);
            Bitmap bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
            if (bitmap != null) {
                imgProfilePhoto.setImageBitmap(bitmap);
                imgProfilePhoto.setVisibility(View.VISIBLE);
                txtProfileInitial.setVisibility(View.GONE);
            }
        } catch (IllegalArgumentException ignored) {
            imgProfilePhoto.setVisibility(View.GONE);
            txtProfileInitial.setVisibility(View.VISIBLE);
        }
    }

    private void showEditProfileDialog() {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) return;

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        int horizontal = dp(24);
        content.setPadding(horizontal, dp(8), horizontal, dp(4));

        FrameLayout photoFrame = new FrameLayout(this);
        LinearLayout.LayoutParams photoParams =
                new LinearLayout.LayoutParams(dp(104), dp(104));
        photoParams.gravity = Gravity.CENTER_HORIZONTAL;
        photoParams.bottomMargin = dp(8);
        photoFrame.setLayoutParams(photoParams);
        photoFrame.setBackground(circleBackground(0xFFB95F3F));
        photoFrame.setClipToOutline(true);

        dialogPhotoInitial = new TextView(this);
        dialogPhotoInitial.setGravity(Gravity.CENTER);
        dialogPhotoInitial.setTextColor(0xFFFFFFFF);
        dialogPhotoInitial.setTextSize(TypedValue.COMPLEX_UNIT_SP, 40);
        dialogPhotoInitial.setText(txtProfileName.getText().toString().trim().isEmpty()
                ? "N" : txtProfileName.getText().toString().trim()
                .substring(0, 1).toUpperCase(Locale.getDefault()));
        photoFrame.addView(dialogPhotoInitial, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        dialogPhotoView = new ImageView(this);
        dialogPhotoView.setScaleType(ImageView.ScaleType.CENTER_CROP);
        photoFrame.addView(dialogPhotoView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        selectedPhotoBase64 = "";
        profileRef.child("profileImageBase64").get().addOnSuccessListener(snapshot -> {
            String existing = snapshot.getValue(String.class);
            if (existing != null && !existing.isEmpty()) {
                selectedPhotoBase64 = existing;
                showDialogPhoto(existing);
            } else {
                dialogPhotoView.setVisibility(View.GONE);
            }
        });

        TextView choosePhoto = new TextView(this);
        choosePhoto.setText("Change profile photo");
        choosePhoto.setTextColor(0xFFB4553A);
        choosePhoto.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        choosePhoto.setGravity(Gravity.CENTER);
        choosePhoto.setPadding(0, dp(5), 0, dp(14));
        choosePhoto.setOnClickListener(v -> photoPicker.launch("image/*"));

        EditText nameInput = createEditText("Full name");
        nameInput.setInputType(android.text.InputType.TYPE_CLASS_TEXT |
                android.text.InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        nameInput.setText(txtProfileName.getText().toString());

        EditText addressInput = createEditText("Address (optional)");
        addressInput.setInputType(android.text.InputType.TYPE_CLASS_TEXT |
                android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES |
                android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        addressInput.setMinLines(2);

        content.addView(photoFrame);
        content.addView(choosePhoto);
        content.addView(fieldLabel("NAME"));
        content.addView(nameInput);
        content.addView(fieldLabel("ADDRESS"));
        content.addView(addressInput);

        profileRef.child("address").get().addOnSuccessListener(snapshot -> {
            String address = snapshot.getValue(String.class);
            if (address != null) addressInput.setText(address);
        });

        android.app.AlertDialog dialog = new android.app.AlertDialog.Builder(this)
                .setTitle("Edit profile")
                .setView(content)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Save", null)
                .create();

        dialog.setOnShowListener(ignored -> dialog.getButton(
                android.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String name = nameInput.getText().toString().trim();
            String address = addressInput.getText().toString().trim();

            if (name.isEmpty()) {
                nameInput.setError("Please enter your name.");
                return;
            }
            if (name.length() > 40) {
                nameInput.setError("Name must be 40 characters or less.");
                return;
            }
            if (address.length() > 150) {
                addressInput.setError("Address must be 150 characters or less.");
                return;
            }

            Map<String, Object> updates = new HashMap<>();
            updates.put("name", name);
            updates.put("address", address);
            if (!selectedPhotoBase64.isEmpty()) {
                updates.put("profileImageBase64", selectedPhotoBase64);
            }

            dialog.getButton(android.app.AlertDialog.BUTTON_POSITIVE).setEnabled(false);
            user.updateProfile(new com.google.firebase.auth.UserProfileChangeRequest.Builder()
                    .setDisplayName(name).build()).addOnSuccessListener(unused ->
                    profileRef.updateChildren(updates).addOnSuccessListener(done -> {
                        txtProfileName.setText(name);
                        txtAccountName.setText(name);
                        txtProfileInitial.setText(name.substring(0, 1)
                                .toUpperCase(Locale.getDefault()));
                        if (!selectedPhotoBase64.isEmpty()) {
                            showProfilePhoto(selectedPhotoBase64);
                        }
                        Toast.makeText(this, "Profile updated successfully.",
                                Toast.LENGTH_SHORT).show();
                        dialog.dismiss();
                    }).addOnFailureListener(e -> {
                        dialog.getButton(android.app.AlertDialog.BUTTON_POSITIVE).setEnabled(true);
                        Toast.makeText(this, "Unable to save profile: " + e.getMessage(),
                                Toast.LENGTH_LONG).show();
                    })).addOnFailureListener(e -> {
                dialog.getButton(android.app.AlertDialog.BUTTON_POSITIVE).setEnabled(true);
                Toast.makeText(this, "Unable to update name: " + e.getMessage(),
                        Toast.LENGTH_LONG).show();
            });
        }));

        dialog.show();
    }

    private void handleSelectedPhoto(Uri uri) {
        try {
            Bitmap bitmap = decodeScaledPhoto(uri, 512);
            if (bitmap == null) {
                Toast.makeText(this, "Unable to read selected photo.", Toast.LENGTH_SHORT).show();
                return;
            }

            ByteArrayOutputStream output = new ByteArrayOutputStream();
            bitmap.compress(Bitmap.CompressFormat.JPEG, 65, output);
            byte[] bytes = output.toByteArray();
            if (bytes.length > 350 * 1024) {
                output.reset();
                bitmap.compress(Bitmap.CompressFormat.JPEG, 45, output);
                bytes = output.toByteArray();
            }

            selectedPhotoBase64 = Base64.encodeToString(bytes, Base64.NO_WRAP);
            if (dialogPhotoView != null) showDialogPhoto(selectedPhotoBase64);
            bitmap.recycle();
        } catch (Exception e) {
            Toast.makeText(this, "Unable to process photo.", Toast.LENGTH_SHORT).show();
        }
    }

    private Bitmap decodeScaledPhoto(Uri uri, int maxSize) throws Exception {
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        try (InputStream input = getContentResolver().openInputStream(uri)) {
            BitmapFactory.decodeStream(input, null, bounds);
        }

        int sample = 1;
        while (bounds.outWidth / sample > maxSize * 2 ||
                bounds.outHeight / sample > maxSize * 2) sample *= 2;

        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inSampleSize = sample;
        try (InputStream input = getContentResolver().openInputStream(uri)) {
            Bitmap bitmap = BitmapFactory.decodeStream(input, null, options);
            if (bitmap == null) return null;
            float scale = Math.min((float) maxSize / bitmap.getWidth(),
                    (float) maxSize / bitmap.getHeight());
            if (scale >= 1f) return bitmap;
            Bitmap resized = Bitmap.createScaledBitmap(bitmap,
                    Math.max(1, Math.round(bitmap.getWidth() * scale)),
                    Math.max(1, Math.round(bitmap.getHeight() * scale)), true);
            if (resized != bitmap) bitmap.recycle();
            return resized;
        }
    }

    private void showDialogPhoto(String encoded) {
        try {
            byte[] bytes = Base64.decode(encoded, Base64.DEFAULT);
            Bitmap bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
            if (bitmap != null && dialogPhotoView != null) {
                dialogPhotoView.setImageBitmap(bitmap);
                dialogPhotoView.setVisibility(View.VISIBLE);
                if (dialogPhotoInitial != null) dialogPhotoInitial.setVisibility(View.GONE);
            }
        } catch (IllegalArgumentException ignored) { }
    }

    private EditText createEditText(String hint) {
        EditText editText = new EditText(this);
        editText.setHint(hint);
        editText.setTextColor(0xFF2B211D);
        editText.setHintTextColor(0xFFA99A8D);
        editText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        editText.setSingleLine(false);
        editText.setPadding(dp(12), dp(10), dp(12), dp(10));
        return editText;
    }

    private TextView fieldLabel(String label) {
        TextView text = new TextView(this);
        text.setText(label);
        text.setTextColor(0xFFA99A8D);
        text.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        text.setLetterSpacing(0.1f);
        text.setPadding(0, dp(10), 0, dp(2));
        return text;
    }

    private GradientDrawable circleBackground(int color) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setShape(GradientDrawable.OVAL);
        drawable.setColor(color);
        return drawable;
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    private void loadMemoryStatistics() {
        memoriesRef.get().addOnSuccessListener(snapshot -> {
            int memories = 0, photos = 0, voiceNotes = 0;

            for (DataSnapshot memory : snapshot.getChildren()) {
                memories++;

                DataSnapshot photoList = memory.child("photos");
                if (photoList.exists()) {
                    for (DataSnapshot photo : photoList.getChildren()) {
                        String value = photo.getValue(String.class);
                        if (value != null && !value.trim().isEmpty()) photos++;
                    }
                } else {
                    String photoUrl = memory.child("photoUrl").getValue(String.class);
                    if (photoUrl != null && !photoUrl.trim().isEmpty()) photos++;
                }

                String audioUrl = memory.child("audioUrl").getValue(String.class);
                if (audioUrl != null && !audioUrl.trim().isEmpty()) voiceNotes++;
            }

            txtMemoryCount.setText(String.valueOf(memories));
            txtPhotoCount.setText(String.valueOf(photos));
            txtVoiceCount.setText(String.valueOf(voiceNotes));
        }).addOnFailureListener(e ->
                Toast.makeText(this, "Unable to load memory statistics.",
                        Toast.LENGTH_SHORT).show());
    }

    private void changePassword() {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null || user.getEmail() == null) return;

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(20);
        box.setPadding(pad, dp(8), pad, 0);

        EditText current = passwordInput("Current password");
        EditText next = passwordInput("New password");
        EditText confirm = passwordInput("Confirm new password");
        box.addView(current);
        box.addView(next);
        box.addView(confirm);

        android.app.AlertDialog dialog = new android.app.AlertDialog.Builder(this)
                .setTitle("Change password")
                .setView(box)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Update", null)
                .create();

        dialog.setOnShowListener(v -> dialog.getButton(
                android.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener(button -> {
            String oldPass = current.getText().toString().trim();
            String newPass = next.getText().toString().trim();
            String confirmPass = confirm.getText().toString().trim();

            if (oldPass.isEmpty() || newPass.isEmpty() || confirmPass.isEmpty()) {
                Toast.makeText(this, "Please complete all fields.", Toast.LENGTH_SHORT).show();
                return;
            }
            if (newPass.length() < 6) {
                next.setError("Use at least 6 characters.");
                return;
            }
            if (!newPass.equals(confirmPass)) {
                confirm.setError("Passwords do not match.");
                return;
            }
            if (oldPass.equals(newPass)) {
                next.setError("Choose a different password.");
                return;
            }

            user.reauthenticate(EmailAuthProvider.getCredential(user.getEmail(), oldPass))
                    .addOnSuccessListener(unused -> user.updatePassword(newPass)
                            .addOnSuccessListener(done -> {
                                Toast.makeText(this, "Password changed successfully.",
                                        Toast.LENGTH_SHORT).show();
                                dialog.dismiss();
                            })
                            .addOnFailureListener(e -> Toast.makeText(this,
                                    "Unable to update password: " + e.getMessage(),
                                    Toast.LENGTH_LONG).show()))
                    .addOnFailureListener(e -> Toast.makeText(this,
                            "Current password is incorrect.", Toast.LENGTH_SHORT).show());
        }));
        dialog.show();
    }

    private EditText passwordInput(String hint) {
        EditText input = new EditText(this);
        input.setHint(hint);
        input.setSingleLine(true);
        input.setInputType(android.text.InputType.TYPE_CLASS_TEXT |
                android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        return input;
    }


    private void setupBottomNavigation() {

        findViewById(R.id.navHome).setOnClickListener(v -> {
            startActivity(new Intent(this, HomeActivity.class));
        });

        findViewById(R.id.navCalendar).setOnClickListener(v -> {
            startActivity(new Intent(this, CalendarActivity.class));
        });

        findViewById(R.id.navCreate).setOnClickListener(v -> {
            startActivity(new Intent(this, CreateMemoryActivity.class));
        });

        findViewById(R.id.navLocation).setOnClickListener(v -> {
            startActivity(new Intent(this, MemoryTrailsActivity.class));
        });

        // Already on Profile
        findViewById(R.id.navProfile).setOnClickListener(v -> {
            Toast.makeText(this,
                    "You are already on the Profile.",
                    Toast.LENGTH_SHORT).show();
        });
    }

    private void logout() {
        new android.app.AlertDialog.Builder(this)
                .setTitle("Log out")
                .setMessage("Are you sure you want to log out?")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Log out", (dialog, which) -> {
                    auth.signOut();
                    Intent intent = new Intent(this, LoginActivity.class);
                    intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK |
                            Intent.FLAG_ACTIVITY_CLEAR_TASK);
                    startActivity(intent);
                    finish();
                }).show();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (auth != null && auth.getCurrentUser() != null && txtProfileName != null) {
            loadProfile(auth.getCurrentUser());
            loadMemoryStatistics();
        }
    }
}
