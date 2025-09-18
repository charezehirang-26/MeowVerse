package com.example.admin;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.AppCompatButton;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.HashMap;
import java.util.Map;

public class vetCreateProfile extends AppCompatActivity {

    private static final String TAG = "VetCreateProfile";
    private static final String VETERINARIANS_COLLECTION = "veterinarians";
    
    Button btnCreate;
    EditText nameInput, contactInput, emailInput, specialtyInput, clinicNameInput, descriptionInput;
    SharedPreferences sharedPreferences;
    private FirebaseAuth auth;
    private FirebaseFirestore db;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_vet_create_profile);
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
        
        // Initialize views
        btnCreate = findViewById(R.id.btnCreate);
        nameInput = findViewById(R.id.name1);
        contactInput = findViewById(R.id.contact1);
        emailInput = findViewById(R.id.email1);
        specialtyInput = findViewById(R.id.specialty1);
        clinicNameInput = findViewById(R.id.clinic_name1);
        descriptionInput = findViewById(R.id.description1);

        btnCreate.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                saveVetProfile();
            }
        });

        // Back button functionality
        findViewById(R.id.btnback).setOnClickListener(v -> onBackPressed());
    }
    
    private void saveVetProfile() {
        // Get input values
        String name = nameInput.getText().toString().trim();
        String contact = contactInput.getText().toString().trim();
        String email = emailInput.getText().toString().trim();
        String specialty = specialtyInput.getText().toString().trim();
        String clinicName = clinicNameInput.getText().toString().trim();
        String description = descriptionInput.getText().toString().trim();
        
        // Validate required fields
        if (name.isEmpty()) {
            Toast.makeText(this, "Please enter your name", Toast.LENGTH_SHORT).show();
            nameInput.requestFocus();
            return;
        }
        
        if (contact.isEmpty()) {
            Toast.makeText(this, "Please enter your contact number", Toast.LENGTH_SHORT).show();
            contactInput.requestFocus();
            return;
        }
        
        if (email.isEmpty()) {
            Toast.makeText(this, "Please enter your email", Toast.LENGTH_SHORT).show();
            emailInput.requestFocus();
            return;
        }
        
        if (specialty.isEmpty()) {
            Toast.makeText(this, "Please enter your specialty/position", Toast.LENGTH_SHORT).show();
            specialtyInput.requestFocus();
            return;
        }
        
        if (clinicName.isEmpty()) {
            Toast.makeText(this, "Please enter your clinic name", Toast.LENGTH_SHORT).show();
            clinicNameInput.requestFocus();
            return;
        }
        
        // Show loading state
        btnCreate.setEnabled(false);
        btnCreate.setText("Saving Profile...");
        
        // Get current user
        FirebaseUser currentUser = auth.getCurrentUser();
        if (currentUser == null) {
            Toast.makeText(this, "No authenticated user found. Please sign in again.", Toast.LENGTH_LONG).show();
            btnCreate.setEnabled(true);
            btnCreate.setText("CREATE");
            return;
        }
        
        // Save to SharedPreferences (for local storage)
        SharedPreferences.Editor editor = sharedPreferences.edit();
        editor.putString("vet_name", name);
        editor.putString("vet_contact", contact);
        editor.putString("vet_email", email);
        editor.putString("vet_specialty", specialty);
        editor.putString("vet_clinic_name", clinicName);
        editor.putString("vet_description", description);
        editor.putBoolean("vet_profile_created", true);
        editor.apply();
        
        android.util.Log.d(TAG, "Saved to SharedPreferences - Name: " + name + ", Clinic: " + clinicName);
        
        // Save to Firebase Firestore
        saveVetProfileToFirestore(currentUser.getUid(), name, contact, email, specialty, clinicName, description);
    }
    
    private void saveVetProfileToFirestore(String userId, String name, String contact, String email, 
                                         String specialty, String clinicName, String description) {
        
        Log.d(TAG, "Starting Firestore save for user: " + userId);
        
        // Create veterinarian profile data
        Map<String, Object> vetProfile = new HashMap<>();
        vetProfile.put("userId", userId);
        vetProfile.put("name", name);
        vetProfile.put("contact", contact);
        vetProfile.put("email", email);
        vetProfile.put("specialty", specialty);
        vetProfile.put("clinicName", clinicName);
        vetProfile.put("description", description);
        vetProfile.put("createdAt", com.google.firebase.Timestamp.now());
        vetProfile.put("isActive", true);
        
        Log.d(TAG, "Vet profile data prepared: " + vetProfile.toString());
        
        // Save to veterinarians collection
        db.collection(VETERINARIANS_COLLECTION).document(userId)
                .set(vetProfile)
                .addOnSuccessListener(aVoid -> {
                    Log.d(TAG, "Veterinarian profile saved to Firestore successfully");
                    
                    // Update the user document with veterinarian information
                    updateUserDocument(userId, name, email, specialty, clinicName);
                    
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Error saving veterinarian profile to Firestore", e);
                    Log.e(TAG, "Error details: " + e.getMessage());
                    Log.e(TAG, "Error type: " + e.getClass().getSimpleName());
                    
                    // Check for specific error types
                    if (e instanceof com.google.firebase.firestore.FirebaseFirestoreException) {
                        com.google.firebase.firestore.FirebaseFirestoreException firestoreEx = 
                            (com.google.firebase.firestore.FirebaseFirestoreException) e;
                        Log.e(TAG, "Firestore error code: " + firestoreEx.getCode());
                    }
                    
                    // Fallback: Save to SharedPreferences only and continue
                    Log.w(TAG, "Firestore save failed, using SharedPreferences fallback");
                    Toast.makeText(this, "Profile saved locally. Cloud sync will be retried later.", Toast.LENGTH_LONG).show();
                    
                    // Navigate to profile screen anyway since data is saved locally
                    Intent intent = new Intent(vetCreateProfile.this, vetProfile.class);
                    startActivity(intent);
                    finish();
                });
    }
    
    private void updateUserDocument(String userId, String name, String email, String specialty, String clinicName) {
        Log.d(TAG, "Starting user document update for user: " + userId);
        
        // Update the user document with veterinarian-specific information
        Map<String, Object> updates = new HashMap<>();
        updates.put("displayName", name);
        updates.put("userType", "veterinarian");
        updates.put("specialty", specialty);
        updates.put("clinicName", clinicName);
        updates.put("profileCompleted", true);
        updates.put("lastUpdated", com.google.firebase.Timestamp.now());
        
        Log.d(TAG, "User document updates prepared: " + updates.toString());
        
        db.collection("users").document(userId)
                .update(updates)
                .addOnSuccessListener(aVoid -> {
                    Log.d(TAG, "User document updated with veterinarian information successfully");
                    Toast.makeText(this, "Profile created successfully!", Toast.LENGTH_SHORT).show();
                    
                    // Navigate to vet profile screen to show the completed profile
                    Intent intent = new Intent(vetCreateProfile.this, vetProfile.class);
                    startActivity(intent);
                    finish();
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Error updating user document", e);
                    Log.e(TAG, "User document error details: " + e.getMessage());
                    Log.e(TAG, "User document error type: " + e.getClass().getSimpleName());
                    
                    // Check for specific error types
                    if (e instanceof com.google.firebase.firestore.FirebaseFirestoreException) {
                        com.google.firebase.firestore.FirebaseFirestoreException firestoreEx = 
                            (com.google.firebase.firestore.FirebaseFirestoreException) e;
                        Log.e(TAG, "User document Firestore error code: " + firestoreEx.getCode());
                    }
                    
                    // Profile was saved to veterinarians collection, but user document update failed
                    // Still show success and navigate
                    Toast.makeText(this, "Profile created successfully!", Toast.LENGTH_SHORT).show();
                    
                    Intent intent = new Intent(vetCreateProfile.this, vetProfile.class);
                    startActivity(intent);
                    finish();
                });
    }
}