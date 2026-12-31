package com.example.nostalgia;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.location.Address;
import android.location.Geocoder;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;
import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.OnMapReadyCallback;
import com.google.android.gms.maps.SupportMapFragment;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.Marker;
import com.google.android.gms.maps.model.MarkerOptions;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class LocationPickerActivity extends AppCompatActivity
        implements OnMapReadyCallback {

    private static final int LOCATION_PERMISSION_REQUEST_CODE = 44;

    private GoogleMap mMap;

    private FusedLocationProviderClient locationClient;

    private EditText etPlaceSearch;

    private ImageButton btnMapBack;
    private ImageButton btnSearchLocation;
    private ImageButton btnCurrentLocation;

    private Button btnConfirmLocation;

    private TextView tvSelectedLocation;
    private TextView tvSelectedLocationName;
    private TextView tvSelectedLocationCountry;

    private TextView tvRecentPlace1;
    private TextView tvRecentPlace2;

    private ListView lvLocationSuggestions;

    private ArrayAdapter<Address> suggestionAdapter;

    private ArrayList<Address> suggestionAddresses =
            new ArrayList<>();

    private Handler searchHandler =
            new Handler(Looper.getMainLooper());

    private Runnable searchRunnable;

    private LatLng selectedLatLng;

    private String selectedLocationName = "";
    private String selectedLocationAddress = "";

    private Marker selectedMarker;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        setContentView(R.layout.activity_location_picker);

        // Initialise views
        etPlaceSearch = findViewById(R.id.etPlaceSearch);

        btnMapBack = findViewById(R.id.btnMapBack);
        btnSearchLocation = findViewById(R.id.btnSearchLocation);
        btnCurrentLocation = findViewById(R.id.btnCurrentLocation);
        btnConfirmLocation = findViewById(R.id.btnConfirmLocation);

        tvSelectedLocation =
                findViewById(R.id.tvSelectedLocation);

        tvSelectedLocationName =
                findViewById(R.id.tvSelectedLocationName);

        tvSelectedLocationCountry =
                findViewById(R.id.tvSelectedLocationCountry);

        tvRecentPlace1 = findViewById(R.id.tvRecentPlace1);
        tvRecentPlace2 = findViewById(R.id.tvRecentPlace2);

        lvLocationSuggestions =
                findViewById(R.id.lvLocationSuggestions);

        // Initialise GPS
        locationClient =
                LocationServices.getFusedLocationProviderClient(this);

        // Initialise custom suggestion adapter
        suggestionAdapter = new ArrayAdapter<Address>(
                this, 0, suggestionAddresses) {

            @NonNull
            @Override
            public View getView(
                    int position,
                    View convertView,
                    @NonNull ViewGroup parent) {

                LinearLayout row;

                if (convertView instanceof LinearLayout) {
                    row = (LinearLayout) convertView;
                } else {
                    row = createSuggestionRow();
                }

                Address address = getItem(position);

                if (address != null) {

                    TextView nameView =
                            (TextView) row.getChildAt(0);

                    TextView addressView =
                            (TextView) row.getChildAt(1);

                    nameView.setText(getPlaceName(address));

                    addressView.setText(
                            getCountryAndRegion(address)
                    );
                }

                return row;
            }
        };

        lvLocationSuggestions.setAdapter(suggestionAdapter);
        lvLocationSuggestions.setVisibility(View.GONE);

        btnConfirmLocation.setEnabled(false);

        // Back button
        btnMapBack.setOnClickListener(v -> finish());

        // Search button
        btnSearchLocation.setOnClickListener(v -> {
            searchLocation();
            hideKeyboard();
        });

        // Automatic search suggestions
        etPlaceSearch.addTextChangedListener(new TextWatcher() {

            @Override
            public void beforeTextChanged(
                    CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(
                    CharSequence s, int start, int before, int count) {

                String query = s.toString().trim();

                if (searchRunnable != null) {
                    searchHandler.removeCallbacks(searchRunnable);
                }

                if (query.length() < 3) {

                    lvLocationSuggestions.setVisibility(View.GONE);

                    suggestionAddresses.clear();
                    suggestionAdapter.notifyDataSetChanged();

                    return;
                }

                searchRunnable = () ->
                        getLocationSuggestions(query);

                searchHandler.postDelayed(searchRunnable, 500);
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });

        // Select a search suggestion
        lvLocationSuggestions.setOnItemClickListener(
                (parent, view, position, id) -> {

                    if (position < suggestionAddresses.size()) {

                        Address address =
                                suggestionAddresses.get(position);

                        selectAddress(address);

                        hideKeyboard();
                    }
                }
        );

        // Search using keyboard
        etPlaceSearch.setOnEditorActionListener(
                (v, actionId, event) -> {

                    if (actionId == EditorInfo.IME_ACTION_SEARCH ||
                            (event != null &&
                                    event.getKeyCode() ==
                                            KeyEvent.KEYCODE_ENTER)) {

                        searchLocation();
                        hideKeyboard();

                        return true;
                    }

                    return false;
                }
        );

        // Current GPS location
        btnCurrentLocation.setOnClickListener(v ->
                checkLocationPermission());

        // Confirm selected location
        btnConfirmLocation.setOnClickListener(v ->
                confirmLocation());

        // Explore places
        tvRecentPlace1.setOnClickListener(v ->
                searchLocationByName("Melaka, Malaysia"));

        tvRecentPlace2.setOnClickListener(v ->
                searchLocationByName("Shah Alam, Malaysia"));

        // Initialise Google Map
        SupportMapFragment mapFragment =
                (SupportMapFragment)
                        getSupportFragmentManager()
                                .findFragmentById(R.id.map);

        if (mapFragment != null) {
            mapFragment.getMapAsync(this);
        }
    }

    // Create custom search suggestion row
    private LinearLayout createSuggestionRow() {

        LinearLayout row = new LinearLayout(this);

        row.setOrientation(LinearLayout.VERTICAL);
        row.setGravity(Gravity.CENTER_VERTICAL);

        row.setPadding(
                dp(14),
                dp(11),
                dp(14),
                dp(11)
        );

        TextView nameView = new TextView(this);

        nameView.setTextColor(
                ContextCompat.getColor(this, R.color.dark_brown)
        );

        nameView.setTextSize(14);
        nameView.setTypeface(
                Typeface.create("sans-serif-medium", Typeface.NORMAL)
        );

        nameView.setMaxLines(1);
        nameView.setEllipsize(
                android.text.TextUtils.TruncateAt.END
        );

        TextView addressView = new TextView(this);

        addressView.setTextColor(
                ContextCompat.getColor(this, R.color.text_secondary)
        );

        addressView.setTextSize(11);
        addressView.setMaxLines(1);

        addressView.setEllipsize(
                android.text.TextUtils.TruncateAt.END
        );

        LinearLayout.LayoutParams addressParams =
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                );

        addressParams.topMargin = dp(3);

        row.addView(
                nameView,
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                )
        );

        row.addView(addressView, addressParams);

        return row;
    }

    // Convert dp to pixels
    private int dp(int value) {

        return (int) (
                value * getResources()
                        .getDisplayMetrics().density
        );
    }

    // Get place name
    private String getPlaceName(Address address) {

        String name = address.getLocality();

        if (name == null || name.trim().isEmpty()) {
            name = address.getSubLocality();
        }

        if (name == null || name.trim().isEmpty()) {
            name = address.getFeatureName();
        }

        if (name == null || name.trim().isEmpty()) {
            name = address.getSubAdminArea();
        }

        if (name == null || name.trim().isEmpty()) {
            name = address.getCountryName();
        }

        if (name == null || name.trim().isEmpty()) {
            name = "Selected Location";
        }

        return name;
    }

    // Get region and country
    private String getCountryAndRegion(Address address) {

        List<String> parts = new ArrayList<>();

        String region = address.getAdminArea();
        String country = address.getCountryName();

        if (region != null && !region.trim().isEmpty()) {
            parts.add(region.trim());
        }

        if (country != null &&
                !country.trim().isEmpty() &&
                !country.equalsIgnoreCase(region)) {

            parts.add(country.trim());
        }

        if (parts.isEmpty()) {

            String locality = address.getLocality();

            if (locality != null && !locality.trim().isEmpty()) {
                parts.add(locality.trim());
            }
        }

        if (parts.isEmpty()) {
            return "Location details unavailable";
        }

        return android.text.TextUtils.join(", ", parts);
    }

    // Google Map ready
    @Override
    public void onMapReady(@NonNull GoogleMap googleMap) {

        mMap = googleMap;

        mMap.setMapType(GoogleMap.MAP_TYPE_NORMAL);

        // Default location: Kuala Lumpur
        LatLng defaultLocation =
                new LatLng(3.1390, 101.6869);

        mMap.moveCamera(
                CameraUpdateFactory.newLatLngZoom(
                        defaultLocation, 11f
                )
        );

        // Select location by tapping map
        mMap.setOnMapClickListener(latLng ->
                getAddressFromCoordinates(latLng));

        // Check GPS permission
        checkLocationPermission();
    }

    // Get automatic location suggestions
    private void getLocationSuggestions(String query) {

        if (!Geocoder.isPresent()) {
            return;
        }

        new Thread(() -> {

            try {

                Geocoder geocoder =
                        new Geocoder(this, Locale.getDefault());

                List<Address> results =
                        geocoder.getFromLocationName(query, 5);

                runOnUiThread(() -> {

                    // Ignore outdated search results
                    if (!etPlaceSearch.getText().toString()
                            .trim().equals(query)) {
                        return;
                    }

                    suggestionAddresses.clear();

                    if (results != null && !results.isEmpty()) {

                        suggestionAddresses.addAll(results);

                        suggestionAdapter.notifyDataSetChanged();

                        lvLocationSuggestions.setVisibility(
                                suggestionAddresses.isEmpty()
                                        ? View.GONE
                                        : View.VISIBLE
                        );

                    } else {

                        lvLocationSuggestions.setVisibility(View.GONE);
                    }
                });

            } catch (IOException e) {

                runOnUiThread(() ->
                        lvLocationSuggestions.setVisibility(View.GONE)
                );
            }

        }).start();
    }

    // Search location manually
    private void searchLocation() {

        String location = etPlaceSearch.getText()
                .toString().trim();

        if (location.isEmpty()) {

            etPlaceSearch.setError("Enter a location");
            return;
        }

        lvLocationSuggestions.setVisibility(View.GONE);

        searchLocationByName(location);
    }

    // Search location using Geocoder
    private void searchLocationByName(String locationName) {

        if (!Geocoder.isPresent()) {

            Toast.makeText(
                    this,
                    "Location search is not available",
                    Toast.LENGTH_SHORT
            ).show();

            return;
        }

        new Thread(() -> {

            try {

                Geocoder geocoder =
                        new Geocoder(this, Locale.getDefault());

                List<Address> addressList =
                        geocoder.getFromLocationName(locationName, 1);

                runOnUiThread(() -> {

                    if (addressList != null &&
                            !addressList.isEmpty()) {

                        selectAddress(addressList.get(0));

                        hideKeyboard();

                    } else {

                        Toast.makeText(
                                LocationPickerActivity.this,
                                "Location not found",
                                Toast.LENGTH_SHORT
                        ).show();
                    }
                });

            } catch (IOException e) {

                runOnUiThread(() ->
                        Toast.makeText(
                                LocationPickerActivity.this,
                                "Unable to search location",
                                Toast.LENGTH_SHORT
                        ).show()
                );
            }

        }).start();
    }

    // Select an address from search results
    private void selectAddress(Address address) {

        LatLng latLng = new LatLng(
                address.getLatitude(),
                address.getLongitude()
        );

        String name = getPlaceName(address);

        String fullAddress = address.getAddressLine(0);

        if (fullAddress == null || fullAddress.trim().isEmpty()) {
            fullAddress = getCountryAndRegion(address);
        }

        updateSelectedLocation(
                latLng,
                name,
                getCountryAndRegion(address),
                fullAddress
        );

        etPlaceSearch.setText(name);

        lvLocationSuggestions.setVisibility(View.GONE);
    }

    // Get address when user taps map
    private void getAddressFromCoordinates(LatLng latLng) {

        new Thread(() -> {

            try {

                Geocoder geocoder =
                        new Geocoder(this, Locale.getDefault());

                List<Address> addresses =
                        geocoder.getFromLocation(
                                latLng.latitude,
                                latLng.longitude,
                                1
                        );

                runOnUiThread(() -> {

                    String name = "Selected Location";
                    String regionCountry = "Location details unavailable";

                    String fullAddress =
                            latLng.latitude + ", " + latLng.longitude;

                    if (addresses != null && !addresses.isEmpty()) {

                        Address address = addresses.get(0);

                        name = getPlaceName(address);

                        regionCountry = getCountryAndRegion(address);

                        if (address.getAddressLine(0) != null) {
                            fullAddress = address.getAddressLine(0);
                        }
                    }

                    updateSelectedLocation(
                            latLng,
                            name,
                            regionCountry,
                            fullAddress
                    );
                });

            } catch (IOException e) {

                runOnUiThread(() -> {

                    updateSelectedLocation(
                            latLng,
                            "Selected Location",
                            "Location details unavailable",
                            latLng.latitude + ", " + latLng.longitude
                    );
                });
            }

        }).start();
    }

    // Update marker and selected location card
    private void updateSelectedLocation(
            LatLng latLng,
            String name,
            String regionCountry,
            String address) {

        if (mMap == null) {
            return;
        }

        selectedLatLng = latLng;

        selectedLocationName = name;
        selectedLocationAddress = address;

        // Remove previous marker
        if (selectedMarker != null) {
            selectedMarker.remove();
        }

        // Add new marker
        selectedMarker = mMap.addMarker(
                new MarkerOptions()
                        .position(latLng)
                        .title(name)
                        .snippet(address)
        );

        // Move camera
        mMap.animateCamera(
                CameraUpdateFactory.newLatLngZoom(
                        latLng, 15f
                )
        );

        // Update selected location card
        tvSelectedLocationName.setText(name);

        tvSelectedLocationCountry.setText(regionCountry);

        tvSelectedLocation.setText(address);

        btnConfirmLocation.setEnabled(true);

        lvLocationSuggestions.setVisibility(View.GONE);
    }

    // Check location permission
    private void checkLocationPermission() {

        boolean finePermission =
                ContextCompat.checkSelfPermission(
                        this,
                        Manifest.permission.ACCESS_FINE_LOCATION
                ) == PackageManager.PERMISSION_GRANTED;

        boolean coarsePermission =
                ContextCompat.checkSelfPermission(
                        this,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                ) == PackageManager.PERMISSION_GRANTED;

        if (!finePermission && !coarsePermission) {

            ActivityCompat.requestPermissions(
                    this,
                    new String[]{
                            Manifest.permission.ACCESS_FINE_LOCATION,
                            Manifest.permission.ACCESS_COARSE_LOCATION
                    },
                    LOCATION_PERMISSION_REQUEST_CODE
            );

        } else {

            enableMyLocation();
            getCurrentLocation();
        }
    }

    // Enable blue GPS location indicator
    private void enableMyLocation() {

        if (mMap == null) {
            return;
        }

        if (ActivityCompat.checkSelfPermission(
                this,
                Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED ||

                ActivityCompat.checkSelfPermission(
                        this,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                ) == PackageManager.PERMISSION_GRANTED) {

            mMap.setMyLocationEnabled(true);
        }
    }

    // Get current GPS location
    private void getCurrentLocation() {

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

        locationClient.getCurrentLocation(
                Priority.PRIORITY_HIGH_ACCURACY,
                null
        ).addOnSuccessListener(location -> {

            if (location != null) {

                LatLng currentLatLng = new LatLng(
                        location.getLatitude(),
                        location.getLongitude()
                );

                getAddressFromCoordinates(currentLatLng);

            } else {

                Toast.makeText(
                        this,
                        "Unable to get current location. Please try again.",
                        Toast.LENGTH_LONG
                ).show();
            }

        }).addOnFailureListener(e -> {

            Toast.makeText(
                    this,
                    "Unable to detect current location",
                    Toast.LENGTH_SHORT
            ).show();
        });
    }

    // Handle permission result
    @Override
    public void onRequestPermissionsResult(
            int requestCode,
            @NonNull String[] permissions,
            @NonNull int[] grantResults) {

        super.onRequestPermissionsResult(
                requestCode,
                permissions,
                grantResults
        );

        if (requestCode == LOCATION_PERMISSION_REQUEST_CODE) {

            if (grantResults.length > 0 &&
                    (grantResults[0] ==
                            PackageManager.PERMISSION_GRANTED ||

                            (grantResults.length > 1 &&
                                    grantResults[1] ==
                                            PackageManager.PERMISSION_GRANTED))) {

                enableMyLocation();
                getCurrentLocation();

            } else {

                Toast.makeText(
                        this,
                        "Location permission denied",
                        Toast.LENGTH_SHORT
                ).show();
            }
        }
    }

    // Hide keyboard
    private void hideKeyboard() {

        InputMethodManager inputMethodManager =
                (InputMethodManager)
                        getSystemService(Context.INPUT_METHOD_SERVICE);

        if (inputMethodManager != null) {

            inputMethodManager.hideSoftInputFromWindow(
                    etPlaceSearch.getWindowToken(), 0
            );
        }
    }

    // Return selected location to CreateMemoryActivity
    private void confirmLocation() {

        if (selectedLatLng == null) {

            Toast.makeText(
                    this,
                    "Please select a location first",
                    Toast.LENGTH_SHORT
            ).show();

            return;
        }

        Intent resultIntent = new Intent();

        resultIntent.putExtra(
                "locationName",
                selectedLocationName
        );

        resultIntent.putExtra(
                "locationAddress",
                selectedLocationAddress
        );

        resultIntent.putExtra(
                "latitude",
                selectedLatLng.latitude
        );

        resultIntent.putExtra(
                "longitude",
                selectedLatLng.longitude
        );

        setResult(RESULT_OK, resultIntent);

        finish();
    }

    @Override
    protected void onDestroy() {

        if (searchRunnable != null) {
            searchHandler.removeCallbacks(searchRunnable);
        }

        super.onDestroy();
    }
}
