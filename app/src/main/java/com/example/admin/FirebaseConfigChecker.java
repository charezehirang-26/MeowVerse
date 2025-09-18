package com.example.admin;

import android.content.Context;
import android.util.Log;
import android.widget.Toast;

import com.google.firebase.FirebaseApp;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.storage.FirebaseStorage;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.util.Properties;

public class FirebaseConfigChecker {
    private static final String TAG = "FirebaseConfigChecker";

    public static void checkFirebaseConfiguration(Context context) {
        Log.d(TAG, "=== Firebase Configuration Check ===");
        
        // Check if google-services.json exists
        checkGoogleServicesFile(context);
        
        // Check Firebase App initialization
        checkFirebaseApp();
        
        // Check Firestore
        checkFirestore();
        
        // Check Storage
        checkStorage();
        
        Log.d(TAG, "=== Configuration Check Complete ===");
    }
    
    private static void checkGoogleServicesFile(Context context) {
        try {
            Log.d(TAG, "Checking for google-services.json...");
            
            // Try to read the file directly from assets or check if Firebase is working
            // Since the file is in the app/ folder, Firebase should be able to read it automatically
            try {
                // Check if Firebase App is initialized (this means google-services.json is working)
                FirebaseApp app = FirebaseApp.getInstance();
                Log.d(TAG, "✅ Firebase App is initialized, which means google-services.json is working!");
                Log.d(TAG, "Firebase App name: " + app.getName());
                Log.d(TAG, "Firebase Project ID: " + app.getOptions().getProjectId());
                
                // Try to get storage bucket from Firebase directly
                try {
                    FirebaseStorage storage = FirebaseStorage.getInstance();
                    String bucket = storage.getReference().getBucket();
                    Log.d(TAG, "✅ Storage bucket from Firebase: " + bucket);
                } catch (Exception e) {
                    Log.e(TAG, "Storage not available: " + e.getMessage());
                }
                
                return; // If we get here, Firebase is working
                
            } catch (Exception e) {
                Log.e(TAG, "Firebase App not initialized: " + e.getMessage());
            }
            
            // Fallback: Check file locations
            File[] possibleLocations = {
                new File(context.getFilesDir().getParent(), "google-services.json"),
                new File(context.getFilesDir().getParent() + "/app", "google-services.json"),
                new File(context.getExternalFilesDir(null), "google-services.json"),
                new File(context.getApplicationInfo().sourceDir).getParentFile() // APK directory
            };
            
            File foundFile = null;
            for (File file : possibleLocations) {
                Log.d(TAG, "Checking location: " + file.getAbsolutePath());
                if (file.exists()) {
                    foundFile = file;
                    Log.d(TAG, "✅ Found file at: " + file.getAbsolutePath());
                    break;
                }
            }
            
            if (foundFile != null) {
                Log.d(TAG, "✅ google-services.json found at: " + foundFile.getAbsolutePath());
                
                // Try to read the file as JSON
                try {
                    java.io.BufferedReader reader = new java.io.BufferedReader(new java.io.FileReader(foundFile));
                    StringBuilder content = new StringBuilder();
                    String line;
                    while ((line = reader.readLine()) != null) {
                        content.append(line);
                    }
                    reader.close();
                    
                    String jsonContent = content.toString();
                    
                    // Extract project_id
                    int projectIdStart = jsonContent.indexOf("\"project_id\": \"") + 15;
                    int projectIdEnd = jsonContent.indexOf("\"", projectIdStart);
                    String projectId = jsonContent.substring(projectIdStart, projectIdEnd);
                    
                    // Extract storage_bucket
                    int bucketStart = jsonContent.indexOf("\"storage_bucket\": \"") + 19;
                    int bucketEnd = jsonContent.indexOf("\"", bucketStart);
                    String storageBucket = jsonContent.substring(bucketStart, bucketEnd);
                    
                    Log.d(TAG, "Project ID: " + projectId);
                    Log.d(TAG, "Storage Bucket: " + storageBucket);
                    
                    if (storageBucket != null && !storageBucket.isEmpty()) {
                        Log.d(TAG, "✅ Storage bucket is configured: " + storageBucket);
                    } else {
                        Log.e(TAG, "❌ Storage bucket is not configured in google-services.json");
                    }
                    
                } catch (Exception e) {
                    Log.d(TAG, "File found but couldn't read JSON properties: " + e.getMessage());
                }
                
            } else {
                Log.e(TAG, "❌ google-services.json not found in any expected location!");
                Log.e(TAG, "Searched in:");
                for (File file : possibleLocations) {
                    Log.e(TAG, "  - " + file.getAbsolutePath());
                }
                
                // Check if the project is synced properly
                Log.e(TAG, "Make sure to:");
                Log.e(TAG, "1. Sync project in Android Studio (File -> Sync Project with Gradle Files)");
                Log.e(TAG, "2. Clean and rebuild project (Build -> Clean Project, then Build -> Rebuild Project)");
                Log.e(TAG, "3. Restart Android Studio if needed");
                
                Toast.makeText(context, "google-services.json not found! Please sync your project in Android Studio.", Toast.LENGTH_LONG).show();
            }
        } catch (Exception e) {
            Log.e(TAG, "Error checking google-services.json: " + e.getMessage());
        }
    }
    
    private static void checkFirebaseApp() {
        try {
            FirebaseApp app = FirebaseApp.getInstance();
            Log.d(TAG, "✅ Firebase App initialized: " + app.getName());
            Log.d(TAG, "Firebase App options: " + app.getOptions().getProjectId());
        } catch (Exception e) {
            Log.e(TAG, "❌ Firebase App initialization failed: " + e.getMessage());
        }
    }
    
    private static void checkFirestore() {
        try {
            FirebaseFirestore db = FirebaseFirestore.getInstance();
            Log.d(TAG, "✅ Firestore initialized successfully");
        } catch (Exception e) {
            Log.e(TAG, "❌ Firestore initialization failed: " + e.getMessage());
        }
    }
    
    private static void checkStorage() {
        try {
            FirebaseStorage storage = FirebaseStorage.getInstance();
            Log.d(TAG, "✅ Firebase Storage initialized successfully");
            
            // Test storage reference
            String bucket = storage.getReference().getBucket();
            Log.d(TAG, "Storage bucket: " + bucket);
            
            if (bucket == null || bucket.isEmpty()) {
                Log.e(TAG, "❌ Storage bucket is null or empty!");
            } else {
                Log.d(TAG, "✅ Storage bucket is properly configured");
            }
            
        } catch (Exception e) {
            Log.e(TAG, "❌ Firebase Storage initialization failed: " + e.getMessage());
            e.printStackTrace();
        }
    }
}
