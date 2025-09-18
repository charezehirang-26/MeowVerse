package com.example.admin;

import android.Manifest;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.util.Base64;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RelativeLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResult;
import androidx.activity.result.ActivityResultCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;

import java.io.ByteArrayOutputStream;
import java.io.FileNotFoundException;
import java.io.InputStream;

public class vetProfile extends AppCompatActivity {

    private static final String TAG = "VetProfile";
    
    private TextView vetName, vetSpecialty, vetContact, vetBio;
    private ImageView btnBack, vetImage;
    private Button btnLogout;
    private RelativeLayout imageContainer;
    private LinearLayout addImageOverlay;
    private SharedPreferences sharedPreferences;
    private FirebaseAuth auth;
    private FirebaseFirestore db;
    
    private static final int PERMISSION_REQUEST_CODE = 100;
    private ActivityResultLauncher<Intent> imagePickerLauncher;
    private ActivityResultLauncher<String> permissionLauncher;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_vet_profile);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });
        
        // Initialize Firebase
        auth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();
        
        // Initialize SharedPreferences
        sharedPreferences = getSharedPreferences("LocationPrefs", MODE_PRIVATE);
        
        // Initialize permission launcher
        initializePermissionLauncher();
        
        // Initialize image picker launcher
        initializeImagePicker();
        
        // Initialize views
        initializeViews();
        
        // Set up click listeners
        setupClickListeners();
        
        // Load and display vet profile data
        loadVetProfile();
    }
    
    private void initializePermissionLauncher() {
        permissionLauncher = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(),
            isGranted -> {
                if (isGranted) {
                    openImagePicker();
                } else {
                    Toast.makeText(this, "Permission denied. Cannot access images.", Toast.LENGTH_SHORT).show();
                }
            }
        );
    }
    
    private void initializeImagePicker() {
        imagePickerLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            new ActivityResultCallback<ActivityResult>() {
                @Override
                public void onActivityResult(ActivityResult result) {
                    if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                        Uri imageUri = result.getData().getData();
                        if (imageUri != null) {
                            loadAndSaveImage(imageUri);
                        }
                    }
                }
            }
        );
    }
    
    private void initializeViews() {
        vetName = findViewById(R.id.vetName);
        vetSpecialty = findViewById(R.id.vetSpecialty);
        vetContact = findViewById(R.id.vetContact);
        vetBio = findViewById(R.id.vetBio);
        btnBack = findViewById(R.id.btnback);
        btnLogout = findViewById(R.id.btnLogout);
        vetImage = findViewById(R.id.vetImage);
        imageContainer = findViewById(R.id.imageContainer);
        addImageOverlay = findViewById(R.id.addImageOverlay);
    }
    
    private void setupClickListeners() {
        btnBack.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                onBackPressed();
            }
        });
        
        btnLogout.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                logoutUser();
            }
        });
        
        imageContainer.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                checkPermissionAndOpenImagePicker();
            }
        });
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
        Intent intent = new Intent(vetProfile.this, vetLogin.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
    
    private void loadVetProfile() {
        FirebaseUser currentUser = auth.getCurrentUser();
        Log.d(TAG, "Current Firebase user: " + (currentUser != null ? currentUser.getUid() : "null"));
        
        if (currentUser == null) {
            // User not authenticated, redirect to login
            Log.w(TAG, "No authenticated user found, redirecting to login");
            Toast.makeText(this, "Please log in to view your profile", Toast.LENGTH_SHORT).show();
            Intent intent = new Intent(vetProfile.this, vetLogin.class);
            startActivity(intent);
            finish();
            return;
        }
        
        String userId = currentUser.getUid();
        Log.d(TAG, "Loading profile for user: " + userId);
        
        // First check if user exists in users collection
        db.collection("users").document(userId)
            .get()
            .addOnSuccessListener(userDocument -> {
                if (userDocument.exists()) {
                    Log.d(TAG, "User document exists, checking veterinarian profile");
                    // User exists, now check veterinarian profile
                    loadVeterinarianProfile(userId);
                } else {
                    Log.w(TAG, "User document not found in users collection");
                    Toast.makeText(vetProfile.this, "User account not found. Please create a new account.", Toast.LENGTH_LONG).show();
                    // Sign out and redirect to login
                    auth.signOut();
                    Intent intent = new Intent(vetProfile.this, vetLogin.class);
                    startActivity(intent);
                    finish();
                }
            })
            .addOnFailureListener(e -> {
                Log.e(TAG, "Error checking user document", e);
                // Fallback to SharedPreferences
                loadFromSharedPreferences();
            });
    }
    
    private void loadVeterinarianProfile(String userId) {
        // Load profile data from Firestore
        db.collection("veterinarians").document(userId)
            .get()
            .addOnSuccessListener(documentSnapshot -> {
                if (documentSnapshot.exists()) {
                    // Load from Firestore
                    String name = documentSnapshot.getString("name");
                    String contact = documentSnapshot.getString("contact");
                    String email = documentSnapshot.getString("email");
                    String specialty = documentSnapshot.getString("specialty");
                    String description = documentSnapshot.getString("description");
                    
                    Log.d(TAG, "Profile loaded from Firestore - Name: " + name + ", Email: " + email);
                    updateProfileUI(name, contact, email, specialty, description);
                } else {
                    // Fallback to SharedPreferences (for backward compatibility)
                    Log.d(TAG, "Veterinarian profile not found in Firestore, using SharedPreferences");
                    loadFromSharedPreferences();
                }
            })
            .addOnFailureListener(e -> {
                Log.e(TAG, "Error loading profile from Firestore", e);
                // Fallback to SharedPreferences
                loadFromSharedPreferences();
            });
    }
    
    private void loadFromSharedPreferences() {
        // Get saved profile data from SharedPreferences
        String name = sharedPreferences.getString("vet_name", "Dr. John Doe");
        String contact = sharedPreferences.getString("vet_contact", "Not provided");
        String email = sharedPreferences.getString("vet_email", "Not provided");
        String specialty = sharedPreferences.getString("vet_specialty", "Veterinarian");
        String description = sharedPreferences.getString("vet_description", "No description available");
        
        updateProfileUI(name, contact, email, specialty, description);
    }
    
    private void updateProfileUI(String name, String contact, String email, String specialty, String description) {
        // Update the TextViews with actual data
        vetName.setText("Dr. " + name);
        vetSpecialty.setText(specialty);
        
        // Format contact information
        String contactInfo = "📞 " + contact + "\n✉ " + email;
        vetContact.setText(contactInfo);
        
        // Set the bio/description
        vetBio.setText(description);
        
        // Load saved profile image
        loadProfileImage();
    }
    
    private void checkPermissionAndOpenImagePicker() {
        String permission;
        
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            // Android 13+ uses READ_MEDIA_IMAGES
            permission = Manifest.permission.READ_MEDIA_IMAGES;
        } else {
            // Android 12 and below uses READ_EXTERNAL_STORAGE
            permission = Manifest.permission.READ_EXTERNAL_STORAGE;
        }
        
        if (ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED) {
            openImagePicker();
        } else {
            // Request permission using the new launcher
            permissionLauncher.launch(permission);
        }
    }
    
    private void openImagePicker() {
        Intent intent = new Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
        intent.setType("image/*");
        imagePickerLauncher.launch(intent);
    }
    
    private void loadAndSaveImage(Uri imageUri) {
        try {
            InputStream inputStream = getContentResolver().openInputStream(imageUri);
            Bitmap bitmap = BitmapFactory.decodeStream(inputStream);
            
            // Resize bitmap to save storage space
            Bitmap resizedBitmap = resizeBitmap(bitmap, 300, 300);
            
            // Convert to base64 and save
            String encodedImage = bitmapToBase64(resizedBitmap);
            saveImageToPreferences(encodedImage);
            
            // Display the image
            vetImage.setImageBitmap(resizedBitmap);
            
            // Hide the overlay
            addImageOverlay.setVisibility(View.GONE);
            
            Toast.makeText(this, "Profile image updated!", Toast.LENGTH_SHORT).show();
            
        } catch (FileNotFoundException e) {
            Toast.makeText(this, "Error loading image", Toast.LENGTH_SHORT).show();
            e.printStackTrace();
        }
    }
    
    private Bitmap resizeBitmap(Bitmap bitmap, int maxWidth, int maxHeight) {
        int width = bitmap.getWidth();
        int height = bitmap.getHeight();
        
        float bitmapRatio = (float) width / (float) height;
        if (bitmapRatio > 1) {
            width = maxWidth;
            height = (int) (width / bitmapRatio);
        } else {
            height = maxHeight;
            width = (int) (height * bitmapRatio);
        }
        
        return Bitmap.createScaledBitmap(bitmap, width, height, true);
    }
    
    private String bitmapToBase64(Bitmap bitmap) {
        ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();
        bitmap.compress(Bitmap.CompressFormat.JPEG, 80, byteArrayOutputStream);
        byte[] byteArray = byteArrayOutputStream.toByteArray();
        return Base64.encodeToString(byteArray, Base64.DEFAULT);
    }
    
    private void saveImageToPreferences(String encodedImage) {
        FirebaseUser currentUser = auth.getCurrentUser();
        if (currentUser != null) {
            // Save with user ID to make it unique per user
            SharedPreferences.Editor editor = sharedPreferences.edit();
            editor.putString("vet_profile_image_" + currentUser.getUid(), encodedImage);
            editor.apply();
        }
    }
    
    private void loadProfileImage() {
        FirebaseUser currentUser = auth.getCurrentUser();
        String imageKey = currentUser != null ? "vet_profile_image_" + currentUser.getUid() : "vet_profile_image";
        
        String encodedImage = sharedPreferences.getString(imageKey, null);
        if (encodedImage != null && !encodedImage.isEmpty()) {
            try {
                byte[] decodedString = Base64.decode(encodedImage, Base64.DEFAULT);
                Bitmap bitmap = BitmapFactory.decodeByteArray(decodedString, 0, decodedString.length);
                vetImage.setImageBitmap(bitmap);
                addImageOverlay.setVisibility(View.GONE);
            } catch (Exception e) {
                // If there's an error loading the saved image, show the default
                addImageOverlay.setVisibility(View.VISIBLE);
                e.printStackTrace();
            }
        } else {
            // No saved image, show the overlay
            addImageOverlay.setVisibility(View.VISIBLE);
        }
    }
    
    @Override
    protected void onResume() {
        super.onResume();
        // Check if user is still authenticated
        if (auth.getCurrentUser() == null) {
            // User logged out, redirect to login
            Intent intent = new Intent(vetProfile.this, vetLogin.class);
            startActivity(intent);
            finish();
        }
    }
    
    @Override
    protected void onPause() {
        super.onPause();
    }
}