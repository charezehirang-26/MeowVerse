package com.example.admin;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.util.Log;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class createCatsprofile extends AppCompatActivity {

    private static final int STORAGE_PERMISSION_CODE = 201;

    Button btnCreate;
    androidx.appcompat.widget.AppCompatButton btnChooseImage;
    ImageView profileImage;
    EditText edtName, edtBreed, edtAddress, edtOwner;

    private Uri selectedImageUri;
    private ActivityResultLauncher<Intent> pickImageLauncher;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_create_catsprofile);
        
        // Note: Using Firestore with base64 images instead of Firebase Storage

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        // Find views
        btnCreate = findViewById(R.id.btnCreate);
        btnChooseImage = findViewById(R.id.btnChooseImage);
        profileImage = findViewById(R.id.profileImage);

        // Ensure the ImageView clips to the circular outline
        profileImage.setClipToOutline(true);

        edtName = findViewById(R.id.Name);
        edtBreed = findViewById(R.id.Breed);
        edtAddress = findViewById(R.id.Address);
        edtOwner = findViewById(R.id.Owner);

        // Image picker
        pickImageLauncher = registerForActivityResult(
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
            // Get data from inputs
            String name = edtName.getText().toString().trim();
            String breed = edtBreed.getText().toString().trim();
            String address = edtAddress.getText().toString().trim();
            String owner = edtOwner.getText().toString().trim();

            // Note: Using Firestore with base64 images instead of Firebase Storage

            saveCatProfile(name, breed, address, owner);
        });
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

    private void openGallery() {
        Intent intent = new Intent(Intent.ACTION_PICK);
        intent.setType("image/*");
        pickImageLauncher.launch(intent);
    }

    private void saveCatProfile(String name, String breed, String address, String owner) {
        String ownerUid = FirebaseAuth.getInstance().getCurrentUser() != null ? FirebaseAuth.getInstance().getCurrentUser().getUid() : null;
        if (ownerUid == null) {
            Toast.makeText(this, "You must be logged in", Toast.LENGTH_SHORT).show();
            return;
        }

        Log.d("CatProfile", "Starting cat profile save for user: " + ownerUid);

        // Convert image to base64 if selected
        String base64Image = null;
        if (selectedImageUri != null) {
            Log.d("CatProfile", "Converting image to base64...");
            base64Image = ImageUtils.uriToBase64(this, selectedImageUri);
            if (base64Image != null) {
                Log.d("CatProfile", "Image converted to base64 successfully, length: " + base64Image.length());
            } else {
                Log.w("CatProfile", "Failed to convert image to base64, saving profile without image");
                Toast.makeText(this, "Failed to process image, saving profile without image", Toast.LENGTH_SHORT).show();
            }
        }

        // Save to Firestore with base64 image
        writeCatDoc(ownerUid, name, breed, address, owner, base64Image);
    }

    private void writeCatDoc(String ownerUid, String name, String breed, String address, String owner, String base64Image) {
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        String docId = UUID.randomUUID().toString();
        Map<String, Object> doc = new HashMap<>();
        doc.put("id", docId);
        doc.put("ownerUid", ownerUid);
        doc.put("name", name);
        doc.put("breed", breed);
        doc.put("address", address);
        doc.put("owner", owner);
        if (base64Image != null) {
            doc.put("imageData", base64Image); // Store as base64 in Firestore
            Log.d("CatProfile", "Saving cat profile with base64 image data");
        } else {
            Log.d("CatProfile", "Saving cat profile without image");
        }
        doc.put("createdAt", com.google.firebase.Timestamp.now());

        Log.d("CatProfile", "Saving cat profile to Firestore with document ID: " + docId);
        Log.d("CatProfile", "Document data: " + doc.toString());

        db.collection("cat_profiles").document(docId).set(doc)
            .addOnSuccessListener(a -> {
                Log.d("CatProfile", "Cat profile saved successfully to Firestore!");
                Log.d("CatProfile", "Document ID: " + docId);
                Log.d("CatProfile", "Owner UID: " + ownerUid);
                Toast.makeText(this, "Cat profile saved successfully!", Toast.LENGTH_SHORT).show();
                
                // Navigate with data
                Intent intent = new Intent(createCatsprofile.this, catprofileActivity.class);
                intent.putExtra("catName", name);
                intent.putExtra("catBreed", breed);
                intent.putExtra("catAddress", address);
                intent.putExtra("catOwner", owner);
                if (base64Image != null) intent.putExtra("catImageData", base64Image);
                Log.d("CatProfile", "Navigating to catprofileActivity with Intent data");
                startActivity(intent);
                finish();
            })
            .addOnFailureListener(e -> {
                Log.e("CatProfile", "Failed to save cat profile to Firestore", e);
                Log.e("CatProfile", "Document ID: " + docId);
                Log.e("CatProfile", "Owner UID: " + ownerUid);
                Toast.makeText(this, "Save failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
            });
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
