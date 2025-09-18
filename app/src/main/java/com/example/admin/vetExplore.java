package com.example.admin;

import android.content.Intent;
import android.content.SharedPreferences;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.CompoundButton;
import android.widget.ImageButton;
import android.widget.Switch;
import android.widget.Toast;
import android.Manifest;
import android.content.pm.PackageManager;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.SetOptions;

public class vetExplore extends AppCompatActivity implements LocationListener {

    private static final int LOCATION_PERMISSION_REQUEST_CODE = 1;
    ImageButton btnVetNotif, btnVetCalendar, btnVetProfile, btnVetCustomerService;
    Button btnLogout;
    Switch locationToggle;
    LocationManager locationManager;
    SharedPreferences sharedPreferences;
    Location currentLocation;
    private FirebaseAuth auth;
    private FirebaseFirestore db;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_vet_explore);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });
        
        // Initialize Firebase Auth
        auth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();
        
        // Check authentication first
        if (auth.getCurrentUser() == null) {
            Toast.makeText(this, "Please log in to access veterinarian features", Toast.LENGTH_SHORT).show();
            Intent intent = new Intent(vetExplore.this, vetLogin.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            finish();
            return;
        }
        
        // Initialize location services
        locationManager = (LocationManager) getSystemService(LOCATION_SERVICE);
        sharedPreferences = getSharedPreferences("LocationPrefs", MODE_PRIVATE);
        
        btnVetNotif = findViewById(R.id.btnVetNotif);
        btnVetCalendar = findViewById(R.id.btnVetCalendar);
        btnVetProfile = findViewById(R.id.btnVetProfile);
        btnVetCustomerService = findViewById(R.id.helpButton);
        btnLogout = findViewById(R.id.btnLogout);
        locationToggle = findViewById(R.id.location_toggle);

        btnVetNotif.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(vetExplore.this, vetNotif.class);
                startActivity(intent);
            }
        });

        btnVetCalendar.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(vetExplore.this, vetCalendar.class);
                startActivity(intent);
            }
        });

        btnVetProfile.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(vetExplore.this, vetProfile.class);
                startActivity(intent);
            }
        });

        btnVetCustomerService.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(vetExplore.this, feedbackActivity.class);
                startActivity(intent);
            }
        });
        
        btnLogout.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                logoutUser();
            }
        });
        
        // Set up location toggle
        initializeLocationToggle();
        
        // Check location permissions
        checkLocationPermissions();
    }
    
    private void logoutUser() {
        // Sign out from Firebase
        auth.signOut();
        
        // Clear SharedPreferences
        SharedPreferences.Editor editor = sharedPreferences.edit();
        editor.clear();
        editor.apply();
        
        Toast.makeText(this, "Logged out successfully", Toast.LENGTH_SHORT).show();
        
        // Navigate to login screen
        Intent intent = new Intent(vetExplore.this, vetLogin.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
    
    private void initializeLocationToggle() {
        String vetName = sharedPreferences.getString("vet_name", "Unknown");
        boolean isLocationVisible = sharedPreferences.getBoolean("vet_location_visible_" + vetName, false);
        locationToggle.setChecked(isLocationVisible);
        
        locationToggle.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                if (isChecked) {
                    if (currentLocation != null) {
                        maybeEnableLocationVisibility();
                    } else {
                        Toast.makeText(vetExplore.this, "Getting your location...", Toast.LENGTH_SHORT).show();
                        requestCurrentLocation();
                    }
                } else {
                    disableLocationVisibility();
                }
            }
        });
    }

    private void maybeEnableLocationVisibility() {
        String vetName = sharedPreferences.getString("vet_name", "Unknown");
        String clinicName = sharedPreferences.getString("vet_clinic_name", "Unknown Clinic");
        if (!"Unknown".equals(vetName) && !"Unknown Clinic".equals(clinicName)) {
            enableLocationVisibility();
            return;
        }
        // Fetch from Firestore
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) { enableLocationVisibility(); return; }
        String uid = user.getUid();
        db.collection("veterinarians").document(uid).get()
                .addOnSuccessListener(doc -> {
                    String fetchedName = doc.getString("name");
                    String fetchedClinic = doc.getString("clinicName");
                    if ((fetchedName == null || fetchedName.isEmpty()) || (fetchedClinic == null || fetchedClinic.isEmpty())) {
                        // fallback to users collection
                        db.collection("users").document(uid).get()
                                .addOnSuccessListener(userDoc -> {
                                    String dn = userDoc.getString("displayName");
                                    String cn = userDoc.getString("clinicName");
                                    persistIdentityIfPresent(dn, cn);
                                    enableLocationVisibility();
                                })
                                .addOnFailureListener(e -> enableLocationVisibility());
                    } else {
                        persistIdentityIfPresent(fetchedName, fetchedClinic);
                        enableLocationVisibility();
                    }
                })
                .addOnFailureListener(e -> enableLocationVisibility());
    }

    private void persistIdentityIfPresent(String name, String clinic) {
        if (name != null && !name.isEmpty() && clinic != null && !clinic.isEmpty()) {
            SharedPreferences.Editor editor = sharedPreferences.edit();
            editor.putString("vet_name", name);
            editor.putString("vet_clinic_name", clinic);
            editor.apply();
        }
    }
    
    private void checkLocationPermissions() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED &&
                ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION)
                        != PackageManager.PERMISSION_GRANTED) {

            ActivityCompat.requestPermissions(this,
                    new String[]{
                            Manifest.permission.ACCESS_FINE_LOCATION,
                            Manifest.permission.ACCESS_COARSE_LOCATION
                    },
                    LOCATION_PERMISSION_REQUEST_CODE);
        } else {
            startLocationUpdates();
        }
    }
    
    private void startLocationUpdates() {
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED ||
                ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION)
                        == PackageManager.PERMISSION_GRANTED) {

            if (locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                locationManager.requestLocationUpdates(LocationManager.GPS_PROVIDER,
                        10000, 10, this);
            }
            if (locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                locationManager.requestLocationUpdates(LocationManager.NETWORK_PROVIDER,
                        10000, 10, this);
            }

            // Get last known location
            Location lastKnownLocation = getLastKnownLocation();
            if (lastKnownLocation != null) {
                currentLocation = lastKnownLocation;
            }
        }
    }
    
    private Location getLastKnownLocation() {
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED &&
                ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION)
                        != PackageManager.PERMISSION_GRANTED) {
            return null;
        }

        Location gpsLocation = locationManager.getLastKnownLocation(LocationManager.GPS_PROVIDER);
        Location networkLocation = locationManager.getLastKnownLocation(LocationManager.NETWORK_PROVIDER);

        if (gpsLocation != null && networkLocation != null) {
            return gpsLocation.getTime() > networkLocation.getTime() ? gpsLocation : networkLocation;
        } else if (gpsLocation != null) {
            return gpsLocation;
        } else {
            return networkLocation;
        }
    }
    
    private void requestCurrentLocation() {
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED ||
                ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION)
                        == PackageManager.PERMISSION_GRANTED) {
            
            startLocationUpdates();
        } else {
            Toast.makeText(this, "Location permission required to show your location to patients", 
                Toast.LENGTH_LONG).show();
            locationToggle.setChecked(false);
        }
    }
    
    private void enableLocationVisibility() {
        if (currentLocation != null) {
            String vetName = sharedPreferences.getString("vet_name", "Unknown");
            String clinicName = sharedPreferences.getString("vet_clinic_name", "Unknown Clinic");

            // Save veterinarian's location visibility state locally
            SharedPreferences.Editor editor = sharedPreferences.edit();
            editor.putBoolean("vet_location_visible_" + vetName, true);
            editor.putFloat("vet_lat_" + vetName, (float) currentLocation.getLatitude());
            editor.putFloat("vet_lng_" + vetName, (float) currentLocation.getLongitude());
            editor.apply();

            // Publish to Firestore so other devices can see it
            FirebaseUser user = auth.getCurrentUser();
            if (user != null) {
                java.util.Map<String, Object> payload = new java.util.HashMap<>();
                payload.put("uid", user.getUid());
                payload.put("name", vetName);
                payload.put("clinicName", clinicName);
                payload.put("latitude", currentLocation.getLatitude());
                payload.put("longitude", currentLocation.getLongitude());
                payload.put("visible", true);
                payload.put("updatedAt", com.google.firebase.Timestamp.now());

                db.collection("vet_locations").document(user.getUid())
                        .set(payload, SetOptions.merge())
                        .addOnSuccessListener(aVoid -> android.util.Log.d("VetExplore", "Location published to Firestore"))
                        .addOnFailureListener(e -> android.util.Log.e("VetExplore", "Failed to publish location", e));
            }

            Toast.makeText(this, "Your location is now visible to patients looking for veterinarians nearby",
                    Toast.LENGTH_LONG).show();
        } else {
            Toast.makeText(this, "Unable to get your current location. Please try again.",
                    Toast.LENGTH_SHORT).show();
            locationToggle.setChecked(false);
        }
    }
    
    private String removeVetLocation(String locations, String vetName) {
        if (locations.isEmpty()) {
            return "";
        }
        
        String[] locationArray = locations.split(";");
        StringBuilder updatedLocations = new StringBuilder();
        
        for (String location : locationArray) {
            if (!location.isEmpty()) {
                String[] parts = location.split(",");
                if (parts.length >= 3) {
                    String locationVetName = parts[2];
                    // Keep all locations except the one for this veterinarian
                    if (!locationVetName.equals(vetName)) {
                        updatedLocations.append(location).append(";");
                    }
                }
            }
        }
        
        return updatedLocations.toString();
    }
    
    private void disableLocationVisibility() {
        String vetName = sharedPreferences.getString("vet_name", "Unknown");

        SharedPreferences.Editor editor = sharedPreferences.edit();
        editor.putBoolean("vet_location_visible_" + vetName, false);
        editor.apply();

        // Remove or mark invisible in Firestore
        FirebaseUser user = auth.getCurrentUser();
        if (user != null) {
            db.collection("vet_locations").document(user.getUid())
                    .set(new java.util.HashMap<String, Object>() {{ put("visible", false); put("updatedAt", com.google.firebase.Timestamp.now()); }}, SetOptions.merge())
                    .addOnSuccessListener(aVoid -> android.util.Log.d("VetExplore", "Location hidden in Firestore"))
                    .addOnFailureListener(e -> android.util.Log.e("VetExplore", "Failed to hide location", e));
        }

        Toast.makeText(this, "Your location is no longer visible to patients",
                Toast.LENGTH_SHORT).show();
    }
    
    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);

        if (requestCode == LOCATION_PERMISSION_REQUEST_CODE) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                startLocationUpdates();
                Toast.makeText(this, "Location permission granted", Toast.LENGTH_SHORT).show();
            } else {
                Toast.makeText(this, "Location permission is required to show your location to patients",
                        Toast.LENGTH_LONG).show();
                locationToggle.setChecked(false);
            }
        }
    }
    
    // LocationListener implementation
    @Override
    public void onLocationChanged(@NonNull Location location) {
        currentLocation = location;
        
        // If location toggle is on, update the stored location
        String vetName = sharedPreferences.getString("vet_name", "Unknown");
        boolean isLocationVisible = sharedPreferences.getBoolean("vet_location_visible_" + vetName, false);
        
        if (isLocationVisible) {
            enableLocationVisibility(); // Update with new location
        }
    }

    @Override
    public void onProviderEnabled(@NonNull String provider) {
        // Location provider enabled
    }

    @Override
    public void onProviderDisabled(@NonNull String provider) {
        // Location provider disabled
    }
    
    @Override
    protected void onPause() {
        super.onPause();
        if (locationManager != null) {
            locationManager.removeUpdates(this);
        }
    }
    
    @Override
    protected void onResume() {
        super.onResume();
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION)
                        == PackageManager.PERMISSION_GRANTED) {
            startLocationUpdates();
        }
    }
}