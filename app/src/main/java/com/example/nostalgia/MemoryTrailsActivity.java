package com.example.nostalgia;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.location.Location;
import android.location.Geocoder;
import android.location.Address;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.EditText;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.content.Context;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.res.ResourcesCompat;

import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;
import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.OnMapReadyCallback;
import com.google.android.gms.maps.SupportMapFragment;
import com.google.android.gms.maps.model.BitmapDescriptorFactory;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.Marker;
import com.google.android.gms.maps.model.MarkerOptions;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Date;

public class MemoryTrailsActivity extends BaseActivity
        implements OnMapReadyCallback {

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

    private static final int LOCATION_PERMISSION_REQUEST = 45;

    // ==========================================
    // MAP
    // ==========================================

    private GoogleMap mMap;

    private FusedLocationProviderClient locationClient;

    private ImageButton btnBack;
    private ImageButton btnMyLocation;
    private ImageButton btnSearchLocation;
    private EditText etLocationSearch;
    private Marker searchMarker;

    // ==========================================
    // MEMORY PREVIEW
    // ==========================================

    private LinearLayout memoryPreviewCard;

    private ImageView ivMemoryPreview;

    private TextView tvMemoryTitle;
    private TextView tvMemoryLocation;
    private TextView tvMemoryDate;
    private TextView tvMemoryCount;
    private LinearLayout tvEmptyMessage;

    private TextView btnViewMemory;

    // ==========================================
    // BOTTOM NAVIGATION
    // ==========================================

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

    private final List<Memory> memoryList = new ArrayList<>();

    private final Map<Marker, Memory> markerMemoryMap =
            new HashMap<>();

    private Memory selectedMemory;

    private static class Memory {

        String id;
        String title;
        String date;
        String location;
        String photoPath;

        double latitude;
        double longitude;

        Memory(
                String id,
                String title,
                String date,
                String location,
                String photoPath,
                double latitude,
                double longitude
        ) {
            this.id = id;
            this.title = title;
            this.date = date;
            this.location = location;
            this.photoPath = photoPath;
            this.latitude = latitude;
            this.longitude = longitude;
        }
    }

    // ==========================================
    // ON CREATE
    // ==========================================

    @Override
    protected void onCreate(Bundle savedInstanceState) {

        super.onCreate(savedInstanceState);

        setContentView(R.layout.activity_memory_trails);

        connectViews();

        setupBackButton();

        setupBottomNavigation();

        locationClient =
                LocationServices.getFusedLocationProviderClient(this);

        setupFirebase();

        SupportMapFragment mapFragment =
                (SupportMapFragment)
                        getSupportFragmentManager()
                                .findFragmentById(R.id.memoryMap);

        if (mapFragment != null) {

            mapFragment.getMapAsync(this);
        }
    }

    // ==========================================
    // CONNECT VIEWS
    // ==========================================

    private void connectViews() {

        btnBack = findViewById(R.id.btnBack);
        btnMyLocation = findViewById(R.id.btnMyLocation);
        btnSearchLocation = findViewById(R.id.btnSearchLocation);
        etLocationSearch = findViewById(R.id.etLocationSearch);

        setupLocationSearch();

        memoryPreviewCard =
                findViewById(R.id.memoryPreviewCard);

        ivMemoryPreview =
                findViewById(R.id.ivMemoryPreview);

        tvMemoryTitle =
                findViewById(R.id.tvMemoryTitle);

        tvMemoryLocation =
                findViewById(R.id.tvMemoryLocation);

        tvMemoryDate =
                findViewById(R.id.tvMemoryDate);

        tvMemoryCount =
                findViewById(R.id.tvMemoryCount);

        tvEmptyMessage =
                findViewById(R.id.tvEmptyMessage);

        btnViewMemory =
                findViewById(R.id.btnViewMemory);

        navHome = findViewById(R.id.navHome);
        navCalendar = findViewById(R.id.navCalendar);
        navCreate = findViewById(R.id.navCreate);
        navLocation = findViewById(R.id.navLocation);
        navProfile = findViewById(R.id.navProfile);
    }

    // ==========================================
    // BACK BUTTON
    // ==========================================

    private void setupBackButton() {

        btnBack.setOnClickListener(v -> finish());
    }

    // ==========================================
    // LOCATION SEARCH
    // ==========================================

    private void setupLocationSearch() {

        btnSearchLocation.setOnClickListener(v -> searchLocation());

        etLocationSearch.setOnEditorActionListener((textView, actionId, event) -> {

            if (actionId == EditorInfo.IME_ACTION_SEARCH ||
                    actionId == EditorInfo.IME_ACTION_DONE) {

                searchLocation();
                return true;
            }

            return false;
        });
    }

    private void searchLocation() {

        String query = etLocationSearch.getText().toString().trim();

        if (query.isEmpty()) {
            etLocationSearch.setError("Enter a place to search");
            return;
        }

        if (mMap == null) {
            Toast.makeText(this, "Map is still loading. Please try again.",
                    Toast.LENGTH_SHORT).show();
            return;
        }

        // Hide the keyboard before searching.
        InputMethodManager inputMethodManager =
                (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);

        if (inputMethodManager != null) {
            inputMethodManager.hideSoftInputFromWindow(
                    etLocationSearch.getWindowToken(), 0);
        }
        etLocationSearch.clearFocus();

        btnSearchLocation.setEnabled(false);

        // Geocoder resolves the typed place name into map coordinates.
        new Thread(() -> {

            Address result = null;
            Exception searchError = null;

            try {
                Geocoder geocoder = new Geocoder(
                        MemoryTrailsActivity.this, Locale.getDefault());

                List<Address> results = geocoder.getFromLocationName(query, 1);

                if (results != null && !results.isEmpty()) {
                    result = results.get(0);
                }

            } catch (Exception e) {
                searchError = e;
            }

            Address finalResult = result;
            Exception finalError = searchError;

            runOnUiThread(() -> {

                btnSearchLocation.setEnabled(true);

                if (finalResult != null) {

                    LatLng searchedPosition = new LatLng(
                            finalResult.getLatitude(),
                            finalResult.getLongitude());

                    // Remove only the previous search marker. Saved memory markers remain.
                    if (searchMarker != null) {
                        searchMarker.remove();
                    }

                    String placeTitle = finalResult.getFeatureName();
                    if (placeTitle == null || placeTitle.trim().isEmpty()) {
                        placeTitle = query;
                    }

                    searchMarker = mMap.addMarker(
                            new MarkerOptions()
                                    .position(searchedPosition)
                                    .title(placeTitle)
                                    .snippet("Searched location — not saved")
                                    .icon(BitmapDescriptorFactory.defaultMarker(
                                            BitmapDescriptorFactory.HUE_AZURE))
                    );

                    mMap.animateCamera(
                            CameraUpdateFactory.newLatLngZoom(
                                    searchedPosition, 14f));

                } else {

                    String message = finalError != null
                            ? "Unable to search right now. Check your connection."
                            : "Location not found. Try another search.";

                    Toast.makeText(
                            MemoryTrailsActivity.this,
                            message,
                            Toast.LENGTH_LONG
                    ).show();
                }
            });

        }).start();
    }

    // ==========================================
    // GOOGLE MAP
    // ==========================================

    @Override
    public void onMapReady(@NonNull GoogleMap googleMap) {

        mMap = googleMap;

        mMap.setMapType(GoogleMap.MAP_TYPE_NORMAL);

        // Default camera position: Malaysia
        LatLng malaysia = new LatLng(4.2105, 101.9758);

        mMap.moveCamera(
                CameraUpdateFactory.newLatLngZoom(
                        malaysia,
                        5.5f
                )
        );

        // Select a memory marker
        mMap.setOnMarkerClickListener(marker -> {

            Memory memory = markerMemoryMap.get(marker);

            if (memory != null) {

                showMemoryPreview(memory);

                marker.showInfoWindow();
            }

            return true;
        });

        // My location button
        btnMyLocation.setOnClickListener(v ->
                checkLocationPermission());

        checkLocationPermission();

        // Load markers after map is ready
        loadMemories();
    }

    // ==========================================
    // FIREBASE CONNECTION
    // ==========================================

    private void setupFirebase() {

        mAuth = FirebaseAuth.getInstance();

        FirebaseUser user = mAuth.getCurrentUser();

        if (user == null) {

            goToLogin();

            return;
        }

        memoriesRef = FirebaseDatabase.getInstance()
                .getReference("nostalgia")
                .child("users")
                .child(user.getUid())
                .child("memories");
    }

    // ==========================================
    // LOAD SAVED MEMORIES
    // ==========================================

    private void loadMemories() {

        if (memoriesRef == null) {
            return;
        }

        memoriesListener = new ValueEventListener() {

            @Override
            public void onDataChange(DataSnapshot snapshot) {

                memoryList.clear();

                markerMemoryMap.clear();

                if (mMap != null) {
                    mMap.clear();
                }

                for (DataSnapshot item : snapshot.getChildren()) {

                    String id = item.getKey();

                    String title =
                            item.child("title").getValue(String.class);

                    String date =
                            item.child("date").getValue(String.class);

                    String location =
                            item.child("locationName").getValue(String.class);

                    if (location == null || location.isEmpty()) {

                        location =
                                item.child("location").getValue(String.class);
                    }

                    String photoPath =
                            item.child("photoUrl").getValue(String.class);

                    if (photoPath == null || photoPath.isEmpty()) {

                        for (DataSnapshot photo :
                                item.child("photos").getChildren()) {

                            photoPath = photo.getValue(String.class);

                            if (photoPath != null && !photoPath.isEmpty()) {
                                break;
                            }
                        }
                    }

                    Double latitude =
                            item.child("latitude").getValue(Double.class);

                    Double longitude =
                            item.child("longitude").getValue(Double.class);

                    if (latitude == null || longitude == null) {
                        continue;
                    }

                    // Ignore invalid coordinates
                    if (latitude == 0 || longitude == 0) {
                        continue;
                    }

                    if (id == null) {
                        continue;
                    }

                    Memory memory = new Memory(
                            id,
                            title != null && !title.isEmpty()
                                    ? title : "Untitled Memory",
                            date != null ? date : "",
                            location != null ? location : "Saved location",
                            photoPath != null ? photoPath : "",
                            latitude,
                            longitude
                    );

                    memoryList.add(memory);
                }

                updateMemoryMarkers();
            }

            @Override
            public void onCancelled(
                    @NonNull com.google.firebase.database.DatabaseError error) {

                Toast.makeText(
                        MemoryTrailsActivity.this,
                        "Unable to load memories: " + error.getMessage(),
                        Toast.LENGTH_LONG
                ).show();
            }
        };

        memoriesRef.addValueEventListener(memoriesListener);
    }

    // ==========================================
    // DISPLAY MEMORY MARKERS
    // ==========================================

    private void updateMemoryMarkers() {

        if (mMap == null) {
            return;
        }

        markerMemoryMap.clear();

        for (Memory memory : memoryList) {

            LatLng position = new LatLng(
                    memory.latitude,
                    memory.longitude
            );

            Marker marker = mMap.addMarker(
                    new MarkerOptions()
                            .position(position)
                            .title(memory.title)
                            .snippet(memory.location)
                            .icon(
                                    BitmapDescriptorFactory.defaultMarker(
                                            BitmapDescriptorFactory.HUE_ORANGE
                                    )
                            )
            );

            if (marker != null) {

                markerMemoryMap.put(marker, memory);
            }
        }

        tvMemoryCount.setText(
                memoryList.size() +
                        (memoryList.size() == 1
                                ? " saved location"
                                : " saved locations")
        );

        if (memoryList.isEmpty()) {

            tvEmptyMessage.setVisibility(View.VISIBLE);

            memoryPreviewCard.setVisibility(View.GONE);

        } else {

            tvEmptyMessage.setVisibility(View.GONE);

            // Zoom to show all saved memories
            if (memoryList.size() == 1) {

                Memory memory = memoryList.get(0);

                LatLng position = new LatLng(
                        memory.latitude,
                        memory.longitude
                );

                mMap.animateCamera(
                        CameraUpdateFactory.newLatLngZoom(
                                position,
                                12f
                        )
                );

            } else {

                // Start with Malaysia view for multiple locations
                LatLng malaysia = new LatLng(4.2105, 101.9758);

                mMap.animateCamera(
                        CameraUpdateFactory.newLatLngZoom(
                                malaysia,
                                5.5f
                        )
                );
            }
        }
    }

    // ==========================================
    // SHOW SELECTED MEMORY PREVIEW
    // ==========================================

    private void showMemoryPreview(Memory memory) {

        selectedMemory = memory;

        memoryPreviewCard.setVisibility(View.VISIBLE);

        tvMemoryTitle.setText(memory.title);

        tvMemoryLocation.setText(memory.location);

        tvMemoryDate.setText(formatDate(memory.date));

        // Default image
        ivMemoryPreview.setImageResource(
                R.drawable.nostalgia_logo
        );

        // Load saved local photo
        if (memory.photoPath != null &&
                !memory.photoPath.isEmpty()) {

            File photoFile = new File(memory.photoPath);

            if (photoFile.exists()) {

                ivMemoryPreview.setImageURI(
                        Uri.fromFile(photoFile)
                );
            }
        }

        btnViewMemory.setOnClickListener(v -> {

            if (selectedMemory != null) {

                Intent intent = new Intent(
                        MemoryTrailsActivity.this,
                        MemoryDetailsActivity.class
                );

                intent.putExtra(
                        "memoryId",
                        selectedMemory.id
                );

                startActivity(intent);
            }
        });
    }

    // ==========================================
    // CURRENT LOCATION PERMISSION
    // ==========================================

    private void checkLocationPermission() {

        if (ActivityCompat.checkSelfPermission(
                this,
                Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED ||

                ActivityCompat.checkSelfPermission(
                        this,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                ) == PackageManager.PERMISSION_GRANTED) {

            showCurrentLocation();

        } else {

            ActivityCompat.requestPermissions(
                    this,
                    new String[]{
                            Manifest.permission.ACCESS_FINE_LOCATION,
                            Manifest.permission.ACCESS_COARSE_LOCATION
                    },
                    LOCATION_PERMISSION_REQUEST
            );
        }
    }

    // ==========================================
    // SHOW CURRENT LOCATION
    // ==========================================

    private void showCurrentLocation() {

        if (mMap == null) {
            return;
        }

        if (ActivityCompat.checkSelfPermission(
                this,
                Manifest.permission.ACCESS_FINE_LOCATION
        ) != PackageManager.PERMISSION_GRANTED &&

                ActivityCompat.checkSelfPermission(
                        this,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                ) != PackageManager.PERMISSION_GRANTED) {

            return;
        }

        mMap.setMyLocationEnabled(true);

        locationClient.getCurrentLocation(
                Priority.PRIORITY_BALANCED_POWER_ACCURACY,
                null
        ).addOnSuccessListener(this, location -> {

            if (location != null) {

                LatLng currentPosition = new LatLng(
                        location.getLatitude(),
                        location.getLongitude()
                );

                mMap.animateCamera(
                        CameraUpdateFactory.newLatLngZoom(
                                currentPosition,
                                13f
                        )
                );

            } else {

                Toast.makeText(
                        this,
                        "Unable to get your current location.",
                        Toast.LENGTH_SHORT
                ).show();
            }
        });
    }

    // ==========================================
    // PERMISSION RESULT
    // ==========================================

    @Override
    public void onRequestPermissionsResult(
            int requestCode,
            @NonNull String[] permissions,
            @NonNull int[] grantResults
    ) {

        super.onRequestPermissionsResult(
                requestCode,
                permissions,
                grantResults
        );

        if (requestCode == LOCATION_PERMISSION_REQUEST) {

            if (grantResults.length > 0 &&
                    (grantResults[0] == PackageManager.PERMISSION_GRANTED ||
                            (grantResults.length > 1 &&
                                    grantResults[1] == PackageManager.PERMISSION_GRANTED))) {

                showCurrentLocation();

            } else {

                Toast.makeText(
                        this,
                        "Location permission was not granted.",
                        Toast.LENGTH_SHORT
                ).show();
            }
        }
    }

    // ==========================================
    // BOTTOM NAVIGATION
    // ==========================================

    private void setupBottomNavigation() {

        navHome.setOnClickListener(v -> {

            Intent intent = new Intent(
                    MemoryTrailsActivity.this,
                    HomeActivity.class
            );

            intent.addFlags(
                    Intent.FLAG_ACTIVITY_CLEAR_TOP |
                            Intent.FLAG_ACTIVITY_SINGLE_TOP
            );

            startActivity(intent);
        });

        navCalendar.setOnClickListener(v -> {

            Intent intent = new Intent(
                    MemoryTrailsActivity.this,
                    CalendarActivity.class
            );

            startActivity(intent);
        });

        navCreate.setOnClickListener(v -> {

            Intent intent = new Intent(
                    MemoryTrailsActivity.this,
                    CreateMemoryActivity.class
            );

            startActivity(intent);
        });

        navLocation.setOnClickListener(v -> {

            Toast.makeText(
                    this,
                    "You are already viewing Memory Trails.",
                    Toast.LENGTH_SHORT
            ).show();
        });

        navProfile.setOnClickListener(v -> {

            Intent intent = new Intent(
                    MemoryTrailsActivity.this,
                    ProfileActivity.class
            );

            startActivity(intent);
        });
    }

    // ==========================================
    // DATE FORMAT
    // ==========================================

    private String formatDate(String date) {

        if (date == null || date.isEmpty()) {
            return "Date not available";
        }

        try {

            SimpleDateFormat databaseFormat =
                    new SimpleDateFormat(
                            "yyyy-MM-dd",
                            Locale.ENGLISH
                    );

            Date parsedDate = databaseFormat.parse(date);

            if (parsedDate != null) {

                SimpleDateFormat displayFormat =
                        new SimpleDateFormat(
                                "dd MMM yyyy",
                                Locale.ENGLISH
                        );

                return displayFormat.format(parsedDate);
            }

        } catch (Exception ignored) {
        }

        return date;
    }

    // ==========================================
    // LOGIN
    // ==========================================

    private void goToLogin() {

        Intent intent = new Intent(
                MemoryTrailsActivity.this,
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
