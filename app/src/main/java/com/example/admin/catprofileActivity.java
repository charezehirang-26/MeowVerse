package com.example.admin;

import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.tabs.TabLayout;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;
import com.bumptech.glide.Glide;

public class catprofileActivity extends AppCompatActivity {

    private static final String TAG = "catprofileActivity";
    
    TabLayout tabLayout;
    LinearLayout catProfileLayout, userProfileLayout;
    ImageView btnback, catImage, userImage;
    TextView tvName, tvBreed, tvAddress, tvOwner, userName, userAge;
    
    private FirebaseAuth auth;
    private FirebaseFirestore db;


    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_catprofile); // XML file name

        // Initialize Firebase
        auth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();
        
        // Set up cat profile synchronization
        setupCatProfileSync();

        // Find views
        btnback = findViewById(R.id.btnback);
        tabLayout = findViewById(R.id.tabLayout);
        catProfileLayout = findViewById(R.id.catProfileLayout);
        userProfileLayout = findViewById(R.id.userProfileLayout);

        tvName = findViewById(R.id.tvName);
        tvBreed = findViewById(R.id.tvBreed);
        tvAddress = findViewById(R.id.tvAddress);
        tvOwner = findViewById(R.id.tvOwner);
        catImage = findViewById(R.id.catImage);
        userName = findViewById(R.id.userName);
        userAge = findViewById(R.id.userAge);
        userImage = findViewById(R.id.userImage);


        // Back button
        btnback.setOnClickListener(v -> finish());

        // Add tabs
        tabLayout.addTab(tabLayout.newTab().setText("Cat's Profile"));
        tabLayout.addTab(tabLayout.newTab().setText("User Profile"));

        // Default: show cat profile and select first tab
        tabLayout.selectTab(tabLayout.getTabAt(0)); // Select "Cat's Profile" tab
        showWithFade(catProfileLayout, userProfileLayout);

        tabLayout.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override
            public void onTabSelected(TabLayout.Tab tab) {
                if (tab.getPosition() == 0) {
                    showWithFade(catProfileLayout, userProfileLayout);
                } else {
                    showWithFade(userProfileLayout, catProfileLayout);
                }
            }

            @Override
            public void onTabUnselected(TabLayout.Tab tab) {
            }

            @Override
            public void onTabReselected(TabLayout.Tab tab) {
            }
        });

        // ===== Load data =====
        // First check if data was passed through Intent extras
        String name = getIntent().getStringExtra("catName");
        String breed = getIntent().getStringExtra("catBreed");
        String address = getIntent().getStringExtra("catAddress");
        String owner = getIntent().getStringExtra("catOwner");
        String imageUriStr = getIntent().getStringExtra("catImageUri");
        String imageUrlStr = getIntent().getStringExtra("catImageUrl");

        String pName = getIntent().getStringExtra("parentName");
        String pAge = getIntent().getStringExtra("parentAge");
        String parentImageUriStr = getIntent().getStringExtra("parentImageUri");
        String parentImageUrlStr = getIntent().getStringExtra("parentImageUrl");
        String parentImageData = getIntent().getStringExtra("parentImageData");
        String catImageData = getIntent().getStringExtra("catImageData");

        // Debug: Log what data we received from Intent
        Log.d(TAG, "Intent extras received:");
        Log.d(TAG, "  - catName: " + name);
        Log.d(TAG, "  - catBreed: " + breed);
        Log.d(TAG, "  - catAddress: " + address);
        Log.d(TAG, "  - catOwner: " + owner);
        Log.d(TAG, "  - catImageData: " + (catImageData != null ? "present" : "null"));
        Log.d(TAG, "  - parentName: " + pName);
        Log.d(TAG, "  - parentAge: " + pAge);
        Log.d(TAG, "  - parentImageData: " + (parentImageData != null ? "present" : "null"));

        // If no data passed through Intent, load from Firestore
        if (name == null && pName == null) {
            Log.d(TAG, "No Intent data found, loading profiles from Firestore");
            loadSavedProfiles();
        } else {
            Log.d(TAG, "Intent data found, displaying profiles from Intent extras");
            // Use data from Intent extras
            displayProfileData(name, breed, address, owner, imageUriStr, imageUrlStr, catImageData,
                             pName, pAge, parentImageUriStr, parentImageUrlStr, parentImageData);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        Log.d(TAG, "onResume called");
        
        // If we don't have Intent data, reload profiles from Firestore
        // This ensures profiles are refreshed when returning to this activity
        String catName = getIntent().getStringExtra("catName");
        String parentName = getIntent().getStringExtra("parentName");
        
        if (catName == null && parentName == null) {
            Log.d(TAG, "No Intent data in onResume, reloading profiles from Firestore");
            loadSavedProfiles();
        }
        
        // Refresh cat profile when returning to this screen
        CatProfileSyncManager.getInstance().refreshCatProfile();
    }

    // Fade animation for switching tabs
    private void showWithFade(View showView, View hideView) {
        if (showView == hideView) return;

        if (hideView.getVisibility() == View.VISIBLE) {
            hideView.animate()
                    .alpha(0f)
                    .setDuration(160)
                    .withEndAction(() -> {
                        hideView.setVisibility(View.GONE);
                        showView.setAlpha(0f);
                        showView.setVisibility(View.VISIBLE);
                        showView.animate().alpha(1f).setDuration(160).start();
                    }).start();
        } else {
            showView.setAlpha(0f);
            showView.setVisibility(View.VISIBLE);
            showView.animate().alpha(1f).setDuration(160).start();
        }
    }

    // Helper method to load images as circles
    private void loadImageAsCircle(ImageView imageView, Uri imageUri) {
        imageView.setImageURI(imageUri);
        // Ensure clipping is enabled
        imageView.setClipToOutline(true);
        // Force the view to redraw to ensure circular clipping
        imageView.post(() -> {
            imageView.invalidate();
            imageView.requestLayout();
        });
    }

    // Load saved profiles from Firestore
    private void loadSavedProfiles() {
        FirebaseUser currentUser = auth.getCurrentUser();
        if (currentUser == null) {
            Log.e(TAG, "No authenticated user found");
            Toast.makeText(this, "Please log in to view your profile", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        String userId = currentUser.getUid();
        Log.d(TAG, "Loading saved profiles for user: " + userId);
        Log.d(TAG, "User email: " + currentUser.getEmail());

        // Load parent profile
        Log.d(TAG, "Starting to load parent profile...");
        loadParentProfile(userId);
        
        // Load cat profile
        Log.d(TAG, "Starting to load cat profile...");
        loadCatProfile(userId);
    }
    
    private void setupCatProfileSync() {
        // Register for cat profile updates to refresh display in real-time
        CatProfileSyncManager.getInstance().addListener(new CatProfileSyncManager.CatProfileUpdateListener() {
            @Override
            public void onCatProfileUpdated(String catName, String imageData, String imageUrl) {
                Log.d(TAG, "Received real-time cat profile update: " + catName);
                runOnUiThread(() -> {
                    // Update cat image if we have the data
                    if (imageData != null && !imageData.isEmpty()) {
                        loadImageFromBase64(catImage, imageData);
                    }
                    // Update cat name
                    if (catName != null && !catName.isEmpty()) {
                        tvName.setText(catName);
                    }
                });
            }
            
            @Override
            public void onCatProfileRemoved() {
                Log.d(TAG, "Cat profile removed via real-time update");
                runOnUiThread(() -> {
                    // Reset to default values
                    tvName.setText("Cat Name");
                    tvBreed.setText("Breed");
                    tvAddress.setText("Address");
                    tvOwner.setText("Owner");
                    catImage.setImageResource(R.drawable.img_cat);
                });
            }
        });
        
        // Start listening for changes
        CatProfileSyncManager.getInstance().startListening();
    }
    
    @Override
    protected void onDestroy() {
        super.onDestroy();
        // Clean up listener to prevent memory leaks
        CatProfileSyncManager.getInstance().removeListener(new CatProfileSyncManager.CatProfileUpdateListener() {
            @Override
            public void onCatProfileUpdated(String catName, String imageData, String imageUrl) {}
            
            @Override
            public void onCatProfileRemoved() {}
        });
    }

    // Load parent profile from Firestore
    private void loadParentProfile(String userId) {
        db.collection("parent_profiles").document(userId)
            .get()
            .addOnSuccessListener(documentSnapshot -> {
                if (documentSnapshot.exists()) {
                    String name = documentSnapshot.getString("name");
                    String age = documentSnapshot.getString("age");
                    String imageUrl = documentSnapshot.getString("imageUrl");
                    String imageData = documentSnapshot.getString("imageData");
                    
                    Log.d(TAG, "Parent profile loaded: " + name);
                    
                    // Update UI with parent data
                    if (name != null) userName.setText(name);
                    if (age != null) userAge.setText(age);
                    
                    // Load parent image - prefer base64 data over URL
                    if (imageData != null && !imageData.isEmpty()) {
                        loadImageFromBase64(userImage, imageData);
                    } else if (imageUrl != null && !imageUrl.isEmpty()) {
                        loadImageFromUrl(userImage, imageUrl);
                    }
                } else {
                    Log.d(TAG, "No parent profile found");
                }
            })
            .addOnFailureListener(e -> {
                Log.e(TAG, "Error loading parent profile", e);
                Toast.makeText(this, "Failed to load parent profile", Toast.LENGTH_SHORT).show();
            });
    }

    // Load cat profile from Firestore
    private void loadCatProfile(String userId) {
        Log.d(TAG, "Starting to load cat profile for user: " + userId);
        
        db.collection("cat_profiles")
            .whereEqualTo("ownerUid", userId)
            .limit(1) // Get the first cat profile for this user
            .get()
            .addOnSuccessListener(queryDocumentSnapshots -> {
                Log.d(TAG, "Cat profile query completed. Document count: " + queryDocumentSnapshots.size());
                
                if (!queryDocumentSnapshots.isEmpty()) {
                    QueryDocumentSnapshot document = (QueryDocumentSnapshot) queryDocumentSnapshots.getDocuments().get(0);
                    String name = document.getString("name");
                    String breed = document.getString("breed");
                    String address = document.getString("address");
                    String owner = document.getString("owner");
                    String imageUrl = document.getString("imageUrl");
                    String imageData = document.getString("imageData");
                    String ownerUid = document.getString("ownerUid");
                    
                    Log.d(TAG, "Cat profile document found:");
                    Log.d(TAG, "  - Document ID: " + document.getId());
                    Log.d(TAG, "  - Owner UID: " + ownerUid);
                    Log.d(TAG, "  - Name: " + name);
                    Log.d(TAG, "  - Breed: " + breed);
                    Log.d(TAG, "  - Address: " + address);
                    Log.d(TAG, "  - Owner: " + owner);
                    Log.d(TAG, "  - Has imageData: " + (imageData != null && !imageData.isEmpty()));
                    Log.d(TAG, "  - Has imageUrl: " + (imageUrl != null && !imageUrl.isEmpty()));
                    
                    // Update UI with cat data
                    if (name != null) {
                        tvName.setText(name);
                        Log.d(TAG, "Set cat name in UI: " + name);
                    }
                    if (breed != null) {
                        tvBreed.setText(breed);
                        Log.d(TAG, "Set cat breed in UI: " + breed);
                    }
                    if (address != null) {
                        tvAddress.setText(address);
                        Log.d(TAG, "Set cat address in UI: " + address);
                    }
                    if (owner != null) {
                        tvOwner.setText(owner);
                        Log.d(TAG, "Set cat owner in UI: " + owner);
                    }
                    
                    // Load cat image - prefer base64 data over URL
                    if (imageData != null && !imageData.isEmpty()) {
                        Log.d(TAG, "Loading cat image from base64 data");
                        loadImageFromBase64(catImage, imageData);
                    } else if (imageUrl != null && !imageUrl.isEmpty()) {
                        Log.d(TAG, "Loading cat image from URL: " + imageUrl);
                        loadImageFromUrl(catImage, imageUrl);
                    } else {
                        Log.d(TAG, "No cat image data found");
                    }
                } else {
                    Log.w(TAG, "No cat profile found for user: " + userId);
                    Log.w(TAG, "This might mean:");
                    Log.w(TAG, "  1. Cat profile was not saved properly");
                    Log.w(TAG, "  2. User UID mismatch");
                    Log.w(TAG, "  3. Cat profile was deleted");
                }
            })
            .addOnFailureListener(e -> {
                Log.e(TAG, "Error loading cat profile for user: " + userId, e);
                Toast.makeText(this, "Failed to load cat profile: " + e.getMessage(), Toast.LENGTH_LONG).show();
            });
    }

    // Display profile data from Intent extras
    private void displayProfileData(String name, String breed, String address, String owner,
                                  String imageUriStr, String imageUrlStr, String catImageData,
                                  String pName, String pAge, String parentImageUriStr, String parentImageUrlStr, String parentImageData) {
        // Set cat profile data
        if (name != null) tvName.setText(name);
        if (breed != null) tvBreed.setText(breed);
        if (address != null) tvAddress.setText(address);
        if (owner != null) tvOwner.setText(owner);

        // Set parent profile data
        if (pName != null) userName.setText(pName);
        if (pAge != null) userAge.setText(pAge);

        // Ensure both images clip to circular outline
        catImage.setClipToOutline(true);
        userImage.setClipToOutline(true);

        // Load cat image - prefer base64 data, then URL, then local Uri
        if (catImageData != null && !catImageData.isEmpty()) {
            loadImageFromBase64(catImage, catImageData);
        } else if (imageUrlStr != null) {
            loadImageFromUrl(catImage, imageUrlStr);
        } else if (imageUriStr != null) {
            Uri imageUri = Uri.parse(imageUriStr);
            loadImageAsCircle(catImage, imageUri);
        }

        // Load parent image using comprehensive utility (if no specific data provided)
        if (parentImageData != null && !parentImageData.isEmpty()) {
            loadImageFromBase64(userImage, parentImageData);
        } else if (parentImageUrlStr != null) {
            loadImageFromUrl(userImage, parentImageUrlStr);
        } else if (parentImageUriStr != null) {
            Uri pImageUri = Uri.parse(parentImageUriStr);
            loadImageAsCircle(userImage, pImageUri);
        } else {
            // Fallback to comprehensive profile loading
            FirebaseUser currentUser = auth.getCurrentUser();
            if (currentUser != null) {
                ProfileImageUtils.loadUserProfileImage(currentUser.getUid(), userImage, new ProfileImageUtils.OnProfileImageLoadedListener() {
                    @Override
                    public void onImageLoaded(boolean success, String source) {
                        Log.d(TAG, "Parent profile image loaded from: " + source);
                    }
                    
                    @Override
                    public void onImageLoadFailed() {
                        Log.d(TAG, "No parent profile image found, keeping default");
                    }
                });
            }
        }
    }

    // Load image from URL using Glide
    private void loadImageFromUrl(ImageView imageView, String imageUrl) {
        Glide.with(this)
            .load(imageUrl)
            .into(imageView);
        
        // Ensure clipping is enabled after image loads
        imageView.setClipToOutline(true);
        imageView.post(() -> {
            imageView.invalidate();
            imageView.requestLayout();
        });
    }

    // Load image from base64 string
    private void loadImageFromBase64(ImageView imageView, String base64Data) {
        try {
            Bitmap bitmap = ImageUtils.base64ToBitmap(base64Data);
            if (bitmap != null) {
                imageView.setImageBitmap(bitmap);
                Log.d(TAG, "Base64 image loaded successfully");
            } else {
                Log.e(TAG, "Failed to convert base64 to bitmap");
            }
        } catch (Exception e) {
            Log.e(TAG, "Error loading base64 image", e);
        }
        
        // Ensure clipping is enabled after image loads
        imageView.setClipToOutline(true);
        imageView.post(() -> {
            imageView.invalidate();
            imageView.requestLayout();
        });
    }
}
