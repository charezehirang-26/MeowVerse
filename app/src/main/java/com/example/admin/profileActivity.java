package com.example.admin;

import android.content.Intent;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.util.Map;
import java.util.HashMap;

public class profileActivity extends AppCompatActivity {

    private static final String TAG = "profileActivity";
    
    ImageView btnback, pfp, catProfileImage;
    TextView pfName, catName;
    LinearLayout catProfileSection;
    FirebaseAuth mAuth;
    FirebaseUser user;
    FirebaseFirestore db;
    AuthHelper authHelper;
    Button btn_notif, btn_profile, logOut, btnCreateCat, btnSwitchAccount, btnCreateProfile;
    
    // Profile image upload
    private ActivityResultLauncher<Intent> profileImagePickerLauncher;
    private Uri selectedProfileImageUri;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_profile);

        mAuth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();
        authHelper = new AuthHelper(this);
        btnback = findViewById(R.id.btnback);
        pfp = findViewById(R.id.pfp);
        pfName = findViewById(R.id.pfName);
        catProfileSection = findViewById(R.id.catProfileSection);
        catProfileImage = findViewById(R.id.catProfileImage);
        catName = findViewById(R.id.catName);
        btnCreateCat = findViewById(R.id.btnCreateCat);
        btn_notif = findViewById(R.id.btn_notif);
        btnSwitchAccount = findViewById(R.id.btnSwitchAccount);
        btn_profile = findViewById(R.id.btn_profile);
        logOut = findViewById(R.id.logOut);
        btnCreateProfile = findViewById(R.id.btnCreateProfile);
        user = mAuth.getCurrentUser();

        // Initialize profile image picker
        profileImagePickerLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    selectedProfileImageUri = result.getData().getData();
                    if (selectedProfileImageUri != null) {
                        uploadProfileImage(selectedProfileImageUri);
                    }
                }
            }
        );

        // Ensure the profile image view is configured for circular clipping
        pfp.setClipToOutline(true);
        
        // Add click listener to profile image for uploading
        pfp.setOnClickListener(v -> openProfileImagePicker());

        if(user==null){
            Intent intent = new Intent(profileActivity.this, MainActivity4.class);
            startActivity(intent);
            finish();
            return;
        }

        // Check for existing profiles and update button text
        checkProfileExistence();
        
        // Set up cat profile synchronization
        setupCatProfileSync();

        btnback.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(profileActivity.this, ExploreScreen.class);
                startActivity(intent);
            }
        });

        btnCreateCat.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(profileActivity.this, createCatsprofile.class);
                startActivity(intent);
            }
        });

        btn_notif.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(profileActivity.this, notificationActivity.class);
                startActivity(intent);
            }
        });

        btn_profile.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(profileActivity.this, catprofileActivity.class);
                startActivity(intent);
            }
        });

        btnSwitchAccount.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(profileActivity.this, switchAccount.class);
                startActivity(intent);
            }
        });

        logOut.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                FirebaseAuth.getInstance().signOut();
                Intent intent = new Intent(profileActivity.this, MainActivity3.class);
                startActivity(intent);
                finish();
            }
        });

        btnCreateProfile.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(profileActivity.this, com.example.admin.parentCreateProfile.class);
                startActivity(intent);
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        Log.d(TAG, "onResume called, checking profile existence");
        
        // Refresh button text when returning to this activity
        if (user != null) {
            checkProfileExistence();
        }
        
        // Refresh cat profile in case it was updated in another screen
        CatProfileSyncManager.getInstance().refreshCatProfile();
    }
    
    @Override
    protected void onDestroy() {
        super.onDestroy();
        
        // Clean up cat profile sync listener
        CatProfileSyncManager.getInstance().removeListener(new CatProfileSyncManager.CatProfileUpdateListener() {
            @Override
            public void onCatProfileUpdated(String catName, String imageData, String imageUrl) {}
            
            @Override
            public void onCatProfileRemoved() {}
        });
    }

    private void checkProfileExistence() {
        if (user == null) {
            Log.w(TAG, "User is null, cannot check profile existence");
            return;
        }

        String userId = user.getUid();
        Log.d(TAG, "Checking profile existence for user: " + userId);

        // Load profile image using comprehensive utility (prioritizes parent_profiles)
        ProfileImageUtils.loadUserProfileImage(userId, pfp, new ProfileImageUtils.OnProfileImageLoadedListener() {
            @Override
            public void onImageLoaded(boolean success, String source) {
                Log.d(TAG, "Profile image loaded successfully from: " + source);
            }
            
            @Override
            public void onImageLoadFailed() {
                Log.d(TAG, "No profile image found, keeping default cat image");
            }
        });
        
        // Load display name using comprehensive utility
        ProfileImageUtils.getUserDisplayName(userId, new ProfileImageUtils.OnDisplayNameLoadedListener() {
            @Override
            public void onNameLoaded(String name, String source) {
                Log.d(TAG, "Display name loaded from " + source + ": " + name);
                pfName.setText(name);
            }
            
            @Override
            public void onNameLoadFailed() {
                Log.d(TAG, "No display name found, using default");
                pfName.setText("Name");
            }
        });

        // Check parent profile existence for button text
        db.collection("parent_profiles").document(userId)
            .get()
            .addOnSuccessListener(documentSnapshot -> {
                boolean hasParentProfile = documentSnapshot.exists();
                Log.d(TAG, "Parent profile exists: " + hasParentProfile);
                
                // Update parent profile button text
                if (hasParentProfile) {
                    btnCreateProfile.setText("Edit your Profile");
                    Log.d(TAG, "Updated parent profile button to 'Edit your Profile'");
                } else {
                    btnCreateProfile.setText("Create your Profile");
                    Log.d(TAG, "Updated parent profile button to 'Create your Profile'");
                }
            })
            .addOnFailureListener(e -> {
                Log.e(TAG, "Error checking parent profile existence", e);
                // Default to "Create" if there's an error
                btnCreateProfile.setText("Create your Profile");
        });
        
        // Load and display cat profile if it exists
        loadCatProfile(userId);
        
        // Check cat profile existence
        db.collection("cat_profiles")
            .whereEqualTo("ownerUid", userId)
            .limit(1)
            .get()
            .addOnSuccessListener(queryDocumentSnapshots -> {
                boolean hasCatProfile = !queryDocumentSnapshots.isEmpty();
                Log.d(TAG, "Cat profile exists: " + hasCatProfile);
                
                // Update cat profile button text
                if (hasCatProfile) {
                    btnCreateCat.setText("Edit your Cat's Profile");
                    Log.d(TAG, "Updated cat profile button to 'Edit your Cat's Profile'");
                } else {
                    btnCreateCat.setText("Create your Cat's Profile");
                    Log.d(TAG, "Updated cat profile button to 'Create your Cat's Profile'");
                }
            })
            .addOnFailureListener(e -> {
                Log.e(TAG, "Error checking cat profile existence", e);
                // Default to "Create" if there's an error
                btnCreateCat.setText("Create your Cat's Profile");
            });
    }
    
    private void setupCatProfileSync() {
        // Register for real-time cat profile updates
        CatProfileSyncManager.getInstance().addListener(new CatProfileSyncManager.CatProfileUpdateListener() {
            @Override
            public void onCatProfileUpdated(String catNameText, String imageData, String imageUrl) {
                Log.d(TAG, "Received real-time cat profile update in main profile: " + catNameText);
                runOnUiThread(() -> {
                    // Update cat profile image
                    if (imageData != null && !imageData.isEmpty()) {
                        CatProfileSyncManager.loadCatProfileImage(imageData, imageUrl, catProfileImage);
                    }
                    // Update cat name
                    if (catNameText != null && !catNameText.isEmpty()) {
                        catName.setText(catNameText);
                    }
                    // Show cat profile section
                    catProfileSection.setVisibility(View.VISIBLE);
                });
            }
            
            @Override
            public void onCatProfileRemoved() {
                Log.d(TAG, "Cat profile removed via real-time update in main profile");
                runOnUiThread(() -> {
                    // Hide cat profile section
                    catProfileSection.setVisibility(View.GONE);
                });
            }
        });
        
        // Start listening for changes
        CatProfileSyncManager.getInstance().startListening();
    }

    private void loadCatProfile(String userId) {
        if (userId == null || userId.isEmpty()) {
            Log.d(TAG, "No userId provided for cat profile loading");
            return;
        }
        
        // Load cat profile image
        ProfileImageUtils.loadUserCatProfileImage(userId, catProfileImage, new ProfileImageUtils.OnProfileImageLoadedListener() {
            @Override
            public void onImageLoaded(boolean success, String source) {
                Log.d(TAG, "Cat profile image loaded from: " + source);
                catProfileSection.setVisibility(View.VISIBLE);
            }
            
            @Override
            public void onImageLoadFailed() {
                Log.d(TAG, "No cat profile image found, hiding cat section");
                catProfileSection.setVisibility(View.GONE);
            }
        });
        
        // Load cat name
        ProfileImageUtils.getUserCatName(userId, new ProfileImageUtils.OnDisplayNameLoadedListener() {
            @Override
            public void onNameLoaded(String name, String source) {
                Log.d(TAG, "Cat name loaded: " + name);
                catName.setText(name);
                catProfileSection.setVisibility(View.VISIBLE);
            }
            
            @Override
            public void onNameLoadFailed() {
                Log.d(TAG, "No cat name found");
                catName.setText("My Cat");
            }
        });
    }

    private void openProfileImagePicker() {
        Intent intent = new Intent(Intent.ACTION_PICK);
        intent.setType("image/*");
        profileImagePickerLauncher.launch(intent);
    }

    private void uploadProfileImage(Uri imageUri) {
        if (user == null) {
            Toast.makeText(this, "You must be logged in to upload a profile picture", Toast.LENGTH_SHORT).show();
            return;
        }

        Log.d(TAG, "Starting profile image upload for user: " + user.getUid());
        
        // Convert image to base64
        String base64Image = ImageUtils.uriToBase64(this, imageUri);
        if (base64Image != null) {
            Log.d(TAG, "Image converted to base64 successfully, uploading...");
            
            // Update the profile image immediately for better UX
            Bitmap bitmap = ImageUtils.uriToBitmap(this, imageUri);
            if (bitmap != null) {
                pfp.setImageBitmap(bitmap);
                pfp.setClipToOutline(true);
            }
            
            // Upload to Firestore
            authHelper.updateUserProfileImage(user.getUid(), base64Image, new AuthHelper.OnProfileImageUpdateListener() {
                @Override
                public void onProfileImageUpdateSuccess() {
                    // Also update parent_profiles collection if it exists
                    updateParentProfileImage(user.getUid(), base64Image);
                    
                    Log.d(TAG, "Profile image uploaded successfully");
                    Toast.makeText(profileActivity.this, "Profile picture updated successfully!", Toast.LENGTH_SHORT).show();
                }

                @Override
                public void onProfileImageUpdateFailure(String error) {
                    Log.e(TAG, "Failed to upload profile image: " + error);
                    Toast.makeText(profileActivity.this, "Failed to update profile picture: " + error, Toast.LENGTH_LONG).show();
                    
                    // Reload the original profile data on failure
                    if (user != null) {
                        checkProfileExistence();
                    }
                }
            });
        } else {
            Log.e(TAG, "Failed to convert image to base64");
            Toast.makeText(this, "Failed to process image. Please try again.", Toast.LENGTH_SHORT).show();
        }
    }

    private void loadImageFromBase64(ImageView imageView, String base64Data) {
        try {
            Bitmap bitmap = ImageUtils.base64ToBitmap(base64Data);
            if (bitmap != null) {
                imageView.setImageBitmap(bitmap);
                
                // Ensure the image is displayed as a circle
                imageView.setClipToOutline(true);
                imageView.post(() -> {
                    imageView.invalidate();
                    imageView.requestLayout();
                });
                
                Log.d(TAG, "Base64 image loaded successfully with circular clipping");
            } else {
                Log.e(TAG, "Failed to convert base64 to bitmap");
            }
        } catch (Exception e) {
            Log.e(TAG, "Error loading base64 image", e);
        }
    }

    private void loadImageFromUrl(ImageView imageView, String imageUrl) {
        try {
            // For now, we'll use a simple approach since we don't have Glide in this activity
            // You might want to add Glide dependency or use a different image loading method
            Log.d(TAG, "Image URL loading not implemented yet: " + imageUrl);
            
            // Ensure circular clipping even for URL images (when implemented)
            imageView.setClipToOutline(true);
            imageView.post(() -> {
                imageView.invalidate();
                imageView.requestLayout();
            });
            
            // TODO: Implement URL image loading if needed
        } catch (Exception e) {
            Log.e(TAG, "Error loading image from URL", e);
        }
    }
    
    /**
     * Update parent_profiles collection with image data for consistency
     */
    private void updateParentProfileImage(String uid, String base64Image) {
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        
        // Check if parent profile exists first
        db.collection("parent_profiles").document(uid)
            .get()
            .addOnSuccessListener(documentSnapshot -> {
                if (documentSnapshot.exists()) {
                    // Parent profile exists, update it with the new image
                    Map<String, Object> updateData = new HashMap<>();
                    updateData.put("imageData", base64Image);
                    updateData.put("updatedAt", com.google.firebase.Timestamp.now());
                    
                    db.collection("parent_profiles").document(uid)
                        .update(updateData)
                        .addOnSuccessListener(aVoid -> {
                            Log.d(TAG, "✅ Successfully updated parent_profiles with new image");
                        })
                        .addOnFailureListener(e -> {
                            Log.e(TAG, "❌ Failed to update parent_profiles: " + e.getMessage());
                        });
                } else {
                    Log.d(TAG, "ℹ️ No parent profile exists, image saved to users collection only");
                }
            })
            .addOnFailureListener(e -> {
                Log.e(TAG, "❌ Error checking parent profile existence: " + e.getMessage());
            });
    }
}