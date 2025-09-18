package com.example.admin;

import android.Manifest;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Bundle;
import android.preference.PreferenceManager;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.google.firebase.firestore.ListenerRegistration;

import org.osmdroid.config.Configuration;
import org.osmdroid.tileprovider.tilesource.TileSourceFactory;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.Marker;
import androidx.appcompat.app.AlertDialog;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;

public class location_screen extends AppCompatActivity implements LocationListener {
    
    // VetClinic class to hold clinic information
    public static class VetClinic {
        private String name;
        private String vetName;
        private double latitude;
        private double longitude;
        private float distance;
        private String vetUid;
        
        public VetClinic(String name, String vetName, double latitude, double longitude, float distance, String vetUid) {
            this.name = name;
            this.vetName = vetName;
            this.latitude = latitude;
            this.longitude = longitude;
            this.distance = distance;
            this.vetUid = vetUid;
        }
        
        // Getters
        public String getName() { return name; }
        public String getVetName() { return vetName; }
        public double getLatitude() { return latitude; }
        public double getLongitude() { return longitude; }
        public float getDistance() { return distance; }
        public String getVetUid() { return vetUid; }
    }

    private static final int LOCATION_PERMISSION_REQUEST_CODE = 1;
    private MapView mapView;
    private LocationManager locationManager;
    private Marker currentLocationMarker;
    private Button btnFindVets;
    private Location userLocation;
    private List<Marker> veterinarianMarkers; // Track markers from veterinarians
    private RecyclerView vetClinicsRecycler;
    private LinearLayout vetClinicsContainer;
    private VetClinicsAdapter vetClinicsAdapter;
    private List<VetClinic> vetClinics;
    private SharedPreferences sharedPreferences;
    private FirebaseFirestore db;
    private ListenerRegistration vetLocationsListener;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_location_screen);
        
        // osmdroid config must be set before using the map
        Configuration.getInstance().load(getApplicationContext(), PreferenceManager.getDefaultSharedPreferences(getApplicationContext()));
        Configuration.getInstance().setUserAgentValue(getPackageName());

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        locationManager = (LocationManager) getSystemService(LOCATION_SERVICE);
        veterinarianMarkers = new ArrayList<>();
        vetClinics = new ArrayList<>();
        sharedPreferences = getSharedPreferences("LocationPrefs", MODE_PRIVATE);
        db = FirebaseFirestore.getInstance();

        mapView = findViewById(R.id.mapview);
        if (mapView != null) {
            mapView.setTileSource(TileSourceFactory.MAPNIK);
            mapView.setBuiltInZoomControls(true);
            mapView.setMultiTouchControls(true);
            mapView.getController().setZoom(15.0);

            // Default center (Manila, Philippines)
            GeoPoint defaultCenter = new GeoPoint(14.5995, 120.9842);
            mapView.getController().setCenter(defaultCenter);
        }
        
        // Initialize vet clinics container
        initializeVetClinicsContainer();
        
        // Initialize find vets button
        initializeFindVetsButton();
        
        // Load and display veterinarian locations
        loadVeterinarianLocations();
        
        // Check and request location permissions
        checkLocationPermissions();
        
        // Initialize back button
        findViewById(R.id.btn_back).setOnClickListener(v -> onBackPressed());
    }

    private void initializeVetClinicsContainer() {
        vetClinicsContainer = findViewById(R.id.vet_clinics_container);
        vetClinicsRecycler = findViewById(R.id.vet_clinics_recycler);
        
        // Set up RecyclerView
        vetClinicsAdapter = new VetClinicsAdapter(vetClinics);
        vetClinicsRecycler.setLayoutManager(new LinearLayoutManager(this));
        vetClinicsRecycler.setAdapter(vetClinicsAdapter);
    }
    
    private void initializeFindVetsButton() {
        btnFindVets = findViewById(R.id.btn_find_vets);
        
        btnFindVets.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                findAndDisplayVets();
            }
        });
    }
    
    private void findAndDisplayVets() {
        if (userLocation != null) {
            // Show user location on map
            showUserLocationOnMap();
            
            // Load and display veterinarian locations
            loadAndDisplayVeterinarianLocations();
            // Start realtime updates for visible vets
            startRealtimeVetLocationsListener();
            
            // Show the vet clinics container
            showVetClinicsContainer();
            
            Toast.makeText(this, "Showing nearby veterinary clinics", Toast.LENGTH_SHORT).show();
        } else {
            Toast.makeText(this, "Getting your location... Please try again in a moment.", Toast.LENGTH_LONG).show();
            // Request current location
            if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                    == PackageManager.PERMISSION_GRANTED ||
                    ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION)
                            == PackageManager.PERMISSION_GRANTED) {
                startLocationUpdates();
            }
            // Still start listening and show clinics based on available data
            startRealtimeVetLocationsListener();
            showVetClinicsContainer();
        }
    }
    
    private void showUserLocationOnMap() {
        if (userLocation != null && mapView != null) {
            GeoPoint userGeoPoint = new GeoPoint(userLocation.getLatitude(), userLocation.getLongitude());
            
            // Remove previous user location marker if exists
            if (currentLocationMarker != null) {
                mapView.getOverlays().remove(currentLocationMarker);
            }
            
            // Add user location marker
            currentLocationMarker = new Marker(mapView);
            currentLocationMarker.setPosition(userGeoPoint);
            currentLocationMarker.setTitle("Your Location");
            currentLocationMarker.setSnippet("You are here");
            currentLocationMarker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
            
            mapView.getOverlays().add(currentLocationMarker);
            
            // Center map on user location
            mapView.getController().animateTo(userGeoPoint);
            mapView.getController().setZoom(15.0);
            
            mapView.invalidate();
        }
    }
    
    private void showVetClinicsContainer() {
        if (vetClinicsContainer != null) {
            vetClinicsContainer.setVisibility(View.VISIBLE);
        }
    }
    
    private void hideVetClinicsContainer() {
        if (vetClinicsContainer != null) {
            vetClinicsContainer.setVisibility(View.GONE);
        }
    }
    
    private void loadAndDisplayVeterinarianLocations() {
        // Clear existing data
        vetClinics.clear();
        clearVeterinarianMarkers();
        
        // Load from Firestore first for cross-device visibility
        loadVetLocationsFromFirestore();
    }

    private void loadVetLocationsFromFirestore() {
        android.util.Log.d("LocationScreen", "Querying Firestore vet_locations (visible=true)...");
        db.collection("vet_locations")
                .whereEqualTo("visible", true)
                .get()
                .addOnSuccessListener(snap -> {
                    android.util.Log.d("LocationScreen", "Firestore returned " + snap.size() + " documents");
                    java.util.Map<String, VetClinic> uniqueVets = new java.util.HashMap<>();
                    for (QueryDocumentSnapshot doc : snap) {
                        try {
                            Double lat = doc.getDouble("latitude");
                            Double lng = doc.getDouble("longitude");
                            String vetName = doc.getString("name");
                            String clinicName = doc.getString("clinicName");
                            android.util.Log.d("LocationScreen", "Doc " + doc.getId() + ": " + vetName + ", " + clinicName + ", lat=" + lat + ", lng=" + lng);
                            if (lat == null || lng == null || vetName == null || clinicName == null) continue;
                            float distance = 0f;
                            if (userLocation != null) {
                                distance = calculateDistance(userLocation.getLatitude(), userLocation.getLongitude(), lat, lng);
                            }
                            VetClinic vetClinic = new VetClinic(clinicName, vetName, lat, lng, distance, doc.getId());
                            uniqueVets.put(vetName, vetClinic);
                        } catch (Exception e) {
                            android.util.Log.e("LocationScreen", "Error parsing Firestore doc " + doc.getId(), e);
                        }
                    }

                    // Merge local fallback
                    String vetLocationsJson = sharedPreferences.getString("veterinarian_locations", "");
                    if (!vetLocationsJson.isEmpty()) {
                        android.util.Log.d("LocationScreen", "Merging local locations: " + vetLocationsJson);
                        String[] locations = vetLocationsJson.split(";");
                        for (String location : locations) {
                            String[] parts = location.split(",");
                            if (parts.length >= 4) {
                                try {
                                    double lat = Double.parseDouble(parts[0]);
                                    double lng = Double.parseDouble(parts[1]);
                                    String vetName = parts[2];
                                    String clinicName = parts[3];
                                    float distance = 0f;
                                    if (userLocation != null) {
                                        distance = calculateDistance(userLocation.getLatitude(), userLocation.getLongitude(), lat, lng);
                                    }
                                    uniqueVets.put(vetName, new VetClinic(clinicName, vetName, lat, lng, distance, null));
                                } catch (NumberFormatException ignored) {}
                            }
                        }
                    }

                    vetClinics.clear();
                    vetClinics.addAll(uniqueVets.values());
                    android.util.Log.d("LocationScreen", "Total unique vets after merge: " + vetClinics.size());

                    clearVeterinarianMarkers();
                    for (VetClinic vc : uniqueVets.values()) {
                        addVeterinarianLocationMarker(vc.getLatitude(), vc.getLongitude(), vc.getVetName(), vc.getName(), vc.getVetUid());
                    }
                    mapView.invalidate();

                    // Sort and update list
                    vetClinics.sort((v1, v2) -> Float.compare(v1.getDistance(), v2.getDistance()));
                    if (vetClinicsAdapter != null) {
                        vetClinicsAdapter.notifyDataSetChanged();
                    }

                    if (vetClinics.isEmpty()) {
                        Toast.makeText(this, "No veterinarians are currently available in your area", Toast.LENGTH_SHORT).show();
                    } else {
                        Toast.makeText(this, "Showing " + vetClinics.size() + " clinics", Toast.LENGTH_SHORT).show();
                    }
                })
                .addOnFailureListener(e -> {
                    android.util.Log.e("LocationScreen", "Failed to load vet locations from Firestore", e);
                    String vetLocationsJson = sharedPreferences.getString("veterinarian_locations", "");
                    if (!vetLocationsJson.isEmpty()) {
                        parseAndDisplayVeterinarianLocations(vetLocationsJson);
                        if (vetClinicsAdapter != null) vetClinicsAdapter.notifyDataSetChanged();
                    } else {
                        Toast.makeText(this, "No veterinarians are currently available in your area", Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void startRealtimeVetLocationsListener() {
        try {
            if (vetLocationsListener != null) {
                vetLocationsListener.remove();
                vetLocationsListener = null;
            }
            android.util.Log.d("LocationScreen", "Starting realtime listener for vet_locations visible=true");
            vetLocationsListener = db.collection("vet_locations")
                    .whereEqualTo("visible", true)
                    .addSnapshotListener((snap, err) -> {
                        if (err != null) {
                            android.util.Log.e("LocationScreen", "Realtime vet_locations error: " + err.getMessage());
                            return;
                        }
                        if (snap == null) return;
                        android.util.Log.d("LocationScreen", "Realtime update with " + snap.size() + " visible vets");

                        java.util.Map<String, VetClinic> uniqueVets = new java.util.HashMap<>();
                        for (com.google.firebase.firestore.DocumentSnapshot doc : snap.getDocuments()) {
                            try {
                                Double lat = doc.getDouble("latitude");
                                Double lng = doc.getDouble("longitude");
                                String vetName = doc.getString("name");
                                String clinicName = doc.getString("clinicName");
                                if (lat == null || lng == null || vetName == null || clinicName == null) continue;
                                float distance = 0f;
                                if (userLocation != null) {
                                    distance = calculateDistance(userLocation.getLatitude(), userLocation.getLongitude(), lat, lng);
                                }
                                uniqueVets.put(vetName, new VetClinic(clinicName, vetName, lat, lng, distance, doc.getId()));
                            } catch (Exception e) {
                                android.util.Log.e("LocationScreen", "Error parsing realtime doc "+doc.getId(), e);
                            }
                        }

                        vetClinics.clear();
                        vetClinics.addAll(uniqueVets.values());
                        clearVeterinarianMarkers();
                        for (VetClinic vc : vetClinics) {
                            addVeterinarianLocationMarker(vc.getLatitude(), vc.getLongitude(), vc.getVetName(), vc.getName(), vc.getVetUid());
                        }
                        if (vetClinicsAdapter != null) vetClinicsAdapter.notifyDataSetChanged();
                        mapView.invalidate();
                    });
        } catch (Exception e) {
            android.util.Log.e("LocationScreen", "Failed to start realtime listener", e);
        }
    }
    
    // Method to add sample veterinarian data for testing
    private void addSampleVeterinarianData() {
        // removed: no longer injecting sample data
    }
    
    private void clearVeterinarianMarkers() {
        if (mapView != null && veterinarianMarkers != null) {
            for (Marker marker : veterinarianMarkers) {
                mapView.getOverlays().remove(marker);
            }
            veterinarianMarkers.clear();
            mapView.invalidate();
        }
    }
    
    private void loadVeterinarianLocations() {
        // Load veterinarian locations from SharedPreferences
        // This will be populated when veterinarians toggle their location visibility
        String vetLocationsJson = sharedPreferences.getString("veterinarian_locations", "");
        
        if (!vetLocationsJson.isEmpty()) {
            // Parse and display veterinarian locations
            parseAndDisplayVeterinarianLocations(vetLocationsJson);
        }
    }
    
    private void parseAndDisplayVeterinarianLocations(String locationsJson) {
        // Parse format: "lat,lng,vetName,clinicName;lat,lng,vetName,clinicName;"
        // Note: Only one location per veterinary account is displayed (most recent location)
        android.util.Log.d("LocationScreen", "Parsing veterinarian locations: " + locationsJson);
        
        if (!locationsJson.isEmpty()) {
            String[] locations = locationsJson.split(";");
            android.util.Log.d("LocationScreen", "Found " + locations.length + " location entries");
            
            // Use a map to track unique veterinarians and their latest location
            java.util.Map<String, VetClinic> uniqueVets = new java.util.HashMap<>();
            
            for (String location : locations) {
                android.util.Log.d("LocationScreen", "Processing location entry: " + location);
                String[] parts = location.split(",");
                android.util.Log.d("LocationScreen", "Location parts count: " + parts.length);
                
                if (parts.length >= 4) {
                    try {
                        double lat = Double.parseDouble(parts[0]);
                        double lng = Double.parseDouble(parts[1]);
                        String vetName = parts[2];
                        String clinicName = parts[3];
                        
                        android.util.Log.d("LocationScreen", "Parsed: lat=" + lat + ", lng=" + lng + 
                            ", vetName=" + vetName + ", clinicName=" + clinicName);
                        
                        // Calculate distance from user location
                        float distance = 0;
                        if (userLocation != null) {
                            distance = calculateDistance(
                                userLocation.getLatitude(), userLocation.getLongitude(),
                                lat, lng
                            );
                        }
                        
                        // Create VetClinic object
                        VetClinic vetClinic = new VetClinic(clinicName, vetName, lat, lng, distance, null);
                        
                        // If this vet already exists, keep only the most recent entry
                        // (in this case, we'll keep the last one processed)
                        uniqueVets.put(vetName, vetClinic);
                        
                    } catch (NumberFormatException e) {
                        android.util.Log.e("LocationScreen", "Error parsing location coordinates", e);
                        // Skip invalid entries
                    }
                } else {
                    android.util.Log.w("LocationScreen", "Invalid location format: " + location);
                }
            }
            
            android.util.Log.d("LocationScreen", "Unique veterinarians found: " + uniqueVets.size());
            
            // Add only unique veterinarians to the list
            vetClinics.clear();
            vetClinics.addAll(uniqueVets.values());
            
            // Add markers for unique veterinarians only
            for (VetClinic vetClinic : uniqueVets.values()) {
                android.util.Log.d("LocationScreen", "Adding marker for: " + vetClinic.getVetName() + 
                    " at " + vetClinic.getName());
                addVeterinarianLocationMarker(
                    vetClinic.getLatitude(), 
                    vetClinic.getLongitude(), 
                    vetClinic.getVetName(), 
                    vetClinic.getName(),
                    vetClinic.getVetUid()
                );
            }
            
            // Sort by distance
            vetClinics.sort((v1, v2) -> Float.compare(v1.getDistance(), v2.getDistance()));
        } else {
            android.util.Log.d("LocationScreen", "No veterinarian locations found in SharedPreferences");
        }
    }
    
    private void addVeterinarianLocationMarker(double lat, double lng, String vetName, String clinicName, String vetUid) {
        if (mapView != null) {
            GeoPoint vetGeoPoint = new GeoPoint(lat, lng);
            
            Marker vetMarker = new Marker(mapView);
            vetMarker.setPosition(vetGeoPoint);
            vetMarker.setTitle(clinicName);
            vetMarker.setSnippet("Dr. " + vetName + "\nTap to book appointment");
            vetMarker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
            
            // Add click listener for appointment booking
            vetMarker.setOnMarkerClickListener(new Marker.OnMarkerClickListener() {
                @Override
                public boolean onMarkerClick(Marker marker, MapView mapView) {
                    // If info window is already shown, navigate to CalendarActivity
                    if (marker.isInfoWindowShown()) {
                        android.util.Log.d("LocationScreen", "Marker second tap - navigating to CalendarActivity");
                        try {
                            Intent intent = new Intent(location_screen.this, CalendarActivity.class);
                            intent.putExtra("clinic_name", clinicName);
                            intent.putExtra("clinic_latitude", lat);
                            intent.putExtra("clinic_longitude", lng);
                            intent.putExtra("appointment_type", "veterinary");
                            intent.putExtra("vet_name", vetName);
                            if (vetUid != null) intent.putExtra("vet_uid", vetUid);
                            startActivity(intent);
                        } catch (Exception e) {
                            android.util.Log.e("LocationScreen", "Error starting CalendarActivity", e);
                            Toast.makeText(location_screen.this, "Error opening calendar: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                        }
                        return true;
                    }

                    // First tap: show info window
                    marker.showInfoWindow();
                    android.util.Log.d("LocationScreen", "Marker first tap - showing info window for " + clinicName);
                    return true;
                }
            });
            
            mapView.getOverlays().add(vetMarker);
            veterinarianMarkers.add(vetMarker);
            mapView.invalidate();
        }
    }
    

    
    
    
    
    
    
    
    
    
    
    
    private void checkLocationPermissions() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED &&
                ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION)
                        != PackageManager.PERMISSION_GRANTED) {

            // Request location permissions
            ActivityCompat.requestPermissions(this,
                    new String[]{
                            Manifest.permission.ACCESS_FINE_LOCATION,
                            Manifest.permission.ACCESS_COARSE_LOCATION
                    },
                    LOCATION_PERMISSION_REQUEST_CODE);
        } else {
            // Permissions already granted, start location updates
            startLocationUpdates();
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);

        if (requestCode == LOCATION_PERMISSION_REQUEST_CODE) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                // Permission granted, start location updates
                startLocationUpdates();
                Toast.makeText(this, "Location permission granted", Toast.LENGTH_SHORT).show();
            } else {
                // Permission denied
                Toast.makeText(this, "Location permission is required to show your current location",
                        Toast.LENGTH_LONG).show();
            }
        }
    }

    private void startLocationUpdates() {
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED ||
                ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION)
                        == PackageManager.PERMISSION_GRANTED) {

            // Request location updates from both GPS and Network providers
            if (locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                locationManager.requestLocationUpdates(LocationManager.GPS_PROVIDER,
                        10000, 10, this);
            }
            if (locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                locationManager.requestLocationUpdates(LocationManager.NETWORK_PROVIDER,
                        10000, 10, this);
            }

            // Try to get last known location
            Location lastKnownLocation = getLastKnownLocation();
            if (lastKnownLocation != null) {
                updateLocationOnMap(lastKnownLocation);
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

    private void updateLocationOnMap(Location location) {
        if (mapView != null && location != null) {
            userLocation = location; // Store user location for nearby searches
            GeoPoint currentLocation = new GeoPoint(location.getLatitude(), location.getLongitude());

            // Remove previous current location marker if exists
            if (currentLocationMarker != null) {
                mapView.getOverlays().remove(currentLocationMarker);
            }

            // Add new current location marker
            currentLocationMarker = new Marker(mapView);
            currentLocationMarker.setPosition(currentLocation);
            currentLocationMarker.setTitle("Your Current Location");
            currentLocationMarker.setSnippet("Lat: " + location.getLatitude() + ", Lng: " + location.getLongitude());
            currentLocationMarker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);

            // Set a different icon for current location (if you have one)
            // currentLocationMarker.setIcon(ContextCompat.getDrawable(this, R.drawable.ic_my_location));

            mapView.getOverlays().add(currentLocationMarker);

            // Center map on current location
            mapView.getController().animateTo(currentLocation);
            mapView.getController().setZoom(16.0);

            mapView.invalidate();
        }
    }

    // LocationListener implementation
    @Override
    public void onLocationChanged(@NonNull Location location) {
        updateLocationOnMap(location);
    }

    @Override
    public void onProviderEnabled(@NonNull String provider) {
        Toast.makeText(this, provider + " enabled", Toast.LENGTH_SHORT).show();
    }

    @Override
    public void onProviderDisabled(@NonNull String provider) {
        Toast.makeText(this, provider + " disabled", Toast.LENGTH_SHORT).show();
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Refresh vet locations whenever this screen becomes visible
        loadAndDisplayVeterinarianLocations();
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (mapView != null) mapView.onPause();

        // Stop location updates to save battery
        if (locationManager != null) {
            locationManager.removeUpdates(this);
        }
    }
    

    
    private float calculateDistance(double lat1, double lon1, double lat2, double lon2) {
        float[] results = new float[1];
        Location.distanceBetween(lat1, lon1, lat2, lon2, results);
        return results[0] / 1000f; // Convert to kilometers
    }
    
    // RecyclerView Adapter for vet clinics
    private class VetClinicsAdapter extends RecyclerView.Adapter<VetClinicsAdapter.VetClinicViewHolder> {
        private List<VetClinic> clinics;
        
        public VetClinicsAdapter(List<VetClinic> clinics) {
            this.clinics = clinics;
        }
        
        @NonNull
        @Override
        public VetClinicViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view = LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_suggestion, parent, false);
            return new VetClinicViewHolder(view);
        }
        
        @Override
        public void onBindViewHolder(@NonNull VetClinicViewHolder holder, int position) {
            VetClinic clinic = clinics.get(position);
            android.util.Log.d("VetClinicsAdapter", "Binding clinic at position " + position + 
                ": name=" + clinic.getName() + ", vetName=" + clinic.getVetName());
            holder.bind(clinic);
        }
        
        @Override
        public int getItemCount() {
            android.util.Log.d("VetClinicsAdapter", "Item count: " + clinics.size());
            return clinics.size();
        }
        
        class VetClinicViewHolder extends RecyclerView.ViewHolder {
            private TextView nameText;
            private TextView addressText;
            private TextView distanceText;
            private ImageView iconView;
            
            public VetClinicViewHolder(@NonNull View itemView) {
                super(itemView);
                nameText = itemView.findViewById(R.id.suggestion_name);
                addressText = itemView.findViewById(R.id.suggestion_address);
                distanceText = itemView.findViewById(R.id.suggestion_distance);
                iconView = itemView.findViewById(R.id.suggestion_icon);
                
                // Set click listener for the entire item
                itemView.setOnClickListener(v -> {
                    int position = getAdapterPosition();
                    if (position != RecyclerView.NO_POSITION) {
                        VetClinic selectedClinic = clinics.get(position);
                        
                        // Show confirmation dialog
                        new AlertDialog.Builder(itemView.getContext())
                                .setTitle("Set appointment?")
                                .setMessage("Do you want to set an appointment with " + selectedClinic.getVetName() + " at " + selectedClinic.getName() + "?")
                                .setPositiveButton("Yes", (dialog, which) -> {
                                    // Navigate to CalendarActivity
                                    try {
                                        Intent intent = new Intent(itemView.getContext(), CalendarActivity.class);
                                        intent.putExtra("clinic_name", selectedClinic.getName());
                                        intent.putExtra("clinic_latitude", selectedClinic.getLatitude());
                                        intent.putExtra("clinic_longitude", selectedClinic.getLongitude());
                                        intent.putExtra("appointment_type", "veterinary");
                                        intent.putExtra("vet_name", selectedClinic.getVetName());
                                        intent.putExtra("vet_uid", selectedClinic.getVetUid());
                                        itemView.getContext().startActivity(intent);
                                    } catch (Exception e) {
                                        android.util.Log.e("LocationScreen", "Error starting CalendarActivity from list", e);
                                        Toast.makeText(itemView.getContext(), "Unable to open calendar", Toast.LENGTH_SHORT).show();
                                    }
                                })
                                .setNegativeButton("Later", (dialog, which) -> {
                                    // Just navigate the map to the clinic position
                                    navigateToVetClinic(selectedClinic);
                                })
                                .show();
                    }
                });
            }
            
            public void bind(VetClinic clinic) {
                // Set clinic name
                nameText.setText(clinic.getName());
                
                // Set veterinarian name
                addressText.setText("Dr. " + clinic.getVetName());
                
                // Show distance
                if (clinic.getDistance() < 1.0f) {
                    distanceText.setText(String.format("%.0fm", clinic.getDistance() * 1000));
                } else {
                    distanceText.setText(String.format("%.1fkm", clinic.getDistance()));
                }
                distanceText.setVisibility(View.VISIBLE);
                
                // Set icon (you can use a veterinary icon if available)
                iconView.setImageResource(android.R.drawable.ic_dialog_map);
            }
        }
    }
    
    private void navigateToVetClinic(VetClinic clinic) {
        if (mapView != null) {
            // Navigate to the selected clinic location on map
            GeoPoint geoPoint = new GeoPoint(clinic.getLatitude(), clinic.getLongitude());
            
            // Animate to the selected location
            mapView.getController().animateTo(geoPoint);
            mapView.getController().setZoom(17.0);
            
            // Highlight the selected location marker
            highlightClinicMarker(clinic);
            
            Toast.makeText(this, "Showing " + clinic.getName(), Toast.LENGTH_SHORT).show();
        }
    }
    
    private void highlightClinicMarker(VetClinic clinic) {
        // Find and highlight the corresponding marker
        for (Marker marker : veterinarianMarkers) {
            GeoPoint markerPosition = marker.getPosition();
            if (Math.abs(markerPosition.getLatitude() - clinic.getLatitude()) < 0.0001 &&
                Math.abs(markerPosition.getLongitude() - clinic.getLongitude()) < 0.0001) {
                
                // Show info window for the selected marker
                marker.showInfoWindow();
                break;
            }
        }
        mapView.invalidate();
    }
}