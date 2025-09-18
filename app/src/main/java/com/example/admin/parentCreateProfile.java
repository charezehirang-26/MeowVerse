package com.example.admin; // Use your package

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class parentCreateProfile extends AppCompatActivity {

    private static final int STORAGE_PERMISSION_CODE = 100;
    private Uri selectedImageUri;
    ImageView profileImage;
    androidx.appcompat.widget.AppCompatButton btnChooseImage;
    Button btnCreate;
    EditText edtPName, edtPAge;

    ActivityResultLauncher<Intent> imagePickerLauncher;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_parent_create_profile);
        
        // Note: Using Firestore with base64 images instead of Firebase Storage

        profileImage = findViewById(R.id.profileImage);
        btnChooseImage = findViewById(R.id.btnChooseImage);
        btnCreate = findViewById(R.id.btnCreate);
        edtPName = findViewById(R.id.edtPName);
        edtPAge = findViewById(R.id.edtPAge);

        // Ensure the ImageView clips to the circular outline
        profileImage.setClipToOutline(true);

        // Image picker result callback
        imagePickerLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> {
                    if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                        selectedImageUri = result.getData().getData();
                        loadImageAsCircle(selectedImageUri);
                    }
                }
        );

        btnChooseImage.setOnClickListener(v -> {
            if (checkStoragePermission()) {
                openGallery();
            } else {
                requestStoragePermission();
            }
        });

        btnCreate.setOnClickListener(v -> {
            String name = edtPName.getText().toString().trim();
            String age = edtPAge.getText().toString().trim();

            if (name.isEmpty()) {
                Toast.makeText(this, "Please enter your name", Toast.LENGTH_SHORT).show();
                return;
            }

            // Note: Using Firestore with base64 images instead of Firebase Storage

            saveParentProfile(name, age);
        });

        // Back button (if exists)
        ImageView btnBack = findViewById(R.id.btnback);
        if (btnBack != null) {
            btnBack.setOnClickListener(v -> finish());
        }
    }

    private void saveParentProfile(String name, String age) {
        String uid = FirebaseAuth.getInstance().getCurrentUser() != null ? FirebaseAuth.getInstance().getCurrentUser().getUid() : null;
        if (uid == null) {
            Toast.makeText(this, "You must be logged in", Toast.LENGTH_SHORT).show();
            return;
        }

        Log.d("ParentProfile", "Starting profile save for user: " + uid);

        // Convert image to base64 if selected
        String base64Image = null;
        if (selectedImageUri != null) {
            Log.d("ParentProfile", "Converting image to base64...");
            base64Image = ImageUtils.uriToBase64(this, selectedImageUri);
            if (base64Image != null) {
                Log.d("ParentProfile", "Image converted to base64 successfully, length: " + base64Image.length());
            } else {
                Log.w("ParentProfile", "Failed to convert image to base64, saving profile without image");
                Toast.makeText(this, "Failed to process image, saving profile without image", Toast.LENGTH_SHORT).show();
            }
        }

        // Save to Firestore with base64 image
        writeParentDoc(uid, name, age, base64Image);
    }

    private void writeParentDoc(String uid, String name, String age, String base64Image) {
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        Map<String, Object> doc = new HashMap<>();
        doc.put("uid", uid);
        doc.put("name", name);
        doc.put("age", age);
        if (base64Image != null) {
            doc.put("imageData", base64Image); // Store as base64 in Firestore
            Log.d("ParentProfile", "Saving profile with base64 image data");
        } else {
            Log.d("ParentProfile", "Saving profile without image");
        }
        doc.put("updatedAt", com.google.firebase.Timestamp.now());

        db.collection("parent_profiles").document(uid).set(doc)
            .addOnSuccessListener(a -> {
                Log.d("ParentProfile", "Profile saved successfully to Firestore");
                Toast.makeText(this, "Profile saved successfully!", Toast.LENGTH_SHORT).show();
                
                // Navigate to profile screen; it will fetch from Firestore
                Intent intent = new Intent(parentCreateProfile.this, catprofileActivity.class);
                intent.putExtra("parentName", name);
                intent.putExtra("parentAge", age);
                if (base64Image != null) intent.putExtra("parentImageData", base64Image);
                startActivity(intent);
                finish();
            })
            .addOnFailureListener(e -> {
                Log.e("ParentProfile", "Failed to save profile to Firestore", e);
                Toast.makeText(this, "Save failed: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            });
    }

    private void openGallery() {
        Intent intent = new Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
        intent.setType("image/*");
        imagePickerLauncher.launch(intent);
    }

    private boolean checkStoragePermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return ContextCompat.checkSelfPermission(this, Manifest.permission.READ_MEDIA_IMAGES)
                    == PackageManager.PERMISSION_GRANTED;
        } else {
            return ContextCompat.checkSelfPermission(this, Manifest.permission.READ_EXTERNAL_STORAGE)
                    == PackageManager.PERMISSION_GRANTED;
        }
    }

    private void requestStoragePermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.READ_MEDIA_IMAGES}, STORAGE_PERMISSION_CODE);
        } else {
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.READ_EXTERNAL_STORAGE}, STORAGE_PERMISSION_CODE);
        }
    }

    private void loadImageAsCircle(Uri imageUri) {
        profileImage.setImageURI(imageUri);
        profileImage.setClipToOutline(true);
        profileImage.post(() -> {
            profileImage.invalidate();
            profileImage.requestLayout();
        });
    }
}
