package com.example.admin;

import android.graphics.Bitmap;
import android.util.Log;
import android.widget.ImageView;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.util.ArrayList;
import java.util.List;

/**
 * Manager for real-time synchronization of cat profile pictures across the app
 */
public class CatProfileSyncManager {
    private static final String TAG = "CatProfileSyncManager";
    private static CatProfileSyncManager instance;
    
    private FirebaseFirestore db;
    private FirebaseAuth auth;
    private ListenerRegistration catProfileListener;
    private List<CatProfileUpdateListener> listeners;
    
    // Singleton pattern
    public static synchronized CatProfileSyncManager getInstance() {
        if (instance == null) {
            instance = new CatProfileSyncManager();
        }
        return instance;
    }
    
    private CatProfileSyncManager() {
        db = FirebaseFirestore.getInstance();
        auth = FirebaseAuth.getInstance();
        listeners = new ArrayList<>();
    }
    
    /**
     * Interface for components that want to be notified of cat profile updates
     */
    public interface CatProfileUpdateListener {
        void onCatProfileUpdated(String catName, String imageData, String imageUrl);
        void onCatProfileRemoved();
    }
    
    /**
     * Start listening for cat profile changes for the current user
     */
    public void startListening() {
        FirebaseUser currentUser = auth.getCurrentUser();
        if (currentUser == null) {
            Log.w(TAG, "No current user, cannot start listening for cat profile changes");
            return;
        }
        
        String userId = currentUser.getUid();
        Log.d(TAG, "Starting cat profile listener for user: " + userId);
        
        // Remove existing listener if any
        stopListening();
        
        // Set up real-time listener for cat profile changes
        catProfileListener = db.collection("cat_profiles")
            .whereEqualTo("ownerUid", userId)
            .addSnapshotListener((queryDocumentSnapshots, error) -> {
                if (error != null) {
                    Log.e(TAG, "Error listening for cat profile changes", error);
                    return;
                }
                
                if (queryDocumentSnapshots == null || queryDocumentSnapshots.isEmpty()) {
                    Log.d(TAG, "No cat profile found or cat profile removed");
                    notifyListeners(null, null, null);
                    return;
                }
                
                // Get the first (and should be only) cat profile for this user
                for (QueryDocumentSnapshot document : queryDocumentSnapshots) {
                    String catName = document.getString("name");
                    String imageData = document.getString("imageData");
                    String imageUrl = document.getString("imageUrl");
                    
                    Log.d(TAG, "Cat profile updated - Name: " + catName + 
                          ", Has imageData: " + (imageData != null && !imageData.isEmpty()) +
                          ", Has imageUrl: " + (imageUrl != null && !imageUrl.isEmpty()));
                    
                    notifyListeners(catName, imageData, imageUrl);
                    break; // Only process the first cat profile
                }
            });
    }
    
    /**
     * Stop listening for cat profile changes
     */
    public void stopListening() {
        if (catProfileListener != null) {
            catProfileListener.remove();
            catProfileListener = null;
            Log.d(TAG, "Stopped listening for cat profile changes");
        }
    }
    
    /**
     * Register a listener for cat profile updates
     */
    public void addListener(CatProfileUpdateListener listener) {
        if (listener != null && !listeners.contains(listener)) {
            listeners.add(listener);
            Log.d(TAG, "Added cat profile update listener. Total listeners: " + listeners.size());
        }
    }
    
    /**
     * Unregister a listener for cat profile updates
     */
    public void removeListener(CatProfileUpdateListener listener) {
        if (listener != null && listeners.contains(listener)) {
            listeners.remove(listener);
            Log.d(TAG, "Removed cat profile update listener. Total listeners: " + listeners.size());
        }
    }
    
    /**
     * Clear all listeners
     */
    public void clearListeners() {
        listeners.clear();
        Log.d(TAG, "Cleared all cat profile update listeners");
    }
    
    /**
     * Notify all registered listeners about cat profile updates
     */
    private void notifyListeners(String catName, String imageData, String imageUrl) {
        Log.d(TAG, "Notifying " + listeners.size() + " listeners about cat profile update");
        
        for (CatProfileUpdateListener listener : listeners) {
            try {
                if (catName != null) {
                    listener.onCatProfileUpdated(catName, imageData, imageUrl);
                } else {
                    listener.onCatProfileRemoved();
                }
            } catch (Exception e) {
                Log.e(TAG, "Error notifying cat profile update listener", e);
            }
        }
    }
    
    /**
     * Utility method to load cat profile image into an ImageView with circular styling
     */
    public static void loadCatProfileImage(String imageData, String imageUrl, ImageView imageView) {
        if (imageData != null && !imageData.isEmpty()) {
            // Load from base64 data
            try {
                Bitmap bitmap = ImageUtils.base64ToBitmap(imageData);
                if (bitmap != null) {
                    imageView.setImageBitmap(bitmap);
                    // Apply consistent circular styling
                    ProfileImageUtils.applyCircularStyling(imageView);
                    Log.d(TAG, "Cat profile image loaded from base64 data with circular styling");
                    return;
                }
            } catch (Exception e) {
                Log.e(TAG, "Error loading cat profile image from base64", e);
            }
        }
        
        if (imageUrl != null && !imageUrl.isEmpty()) {
            // Load from URL (placeholder for future implementation)
            Log.d(TAG, "Cat profile image URL available but URL loading not implemented: " + imageUrl);
            // Apply circular styling even if URL loading not implemented
            ProfileImageUtils.applyCircularStyling(imageView);
            // TODO: Implement URL loading if needed
        }
        
        // If no image data available, apply circular styling to current image
        ProfileImageUtils.applyCircularStyling(imageView);
        Log.d(TAG, "Applied circular styling to current cat profile image");
    }
    
    /**
     * Trigger manual refresh of cat profile data for current user
     */
    public void refreshCatProfile() {
        FirebaseUser currentUser = auth.getCurrentUser();
        if (currentUser == null) {
            Log.w(TAG, "No current user, cannot refresh cat profile");
            return;
        }
        
        String userId = currentUser.getUid();
        Log.d(TAG, "Manually refreshing cat profile for user: " + userId);
        
        db.collection("cat_profiles")
            .whereEqualTo("ownerUid", userId)
            .limit(1)
            .get()
            .addOnSuccessListener(queryDocumentSnapshots -> {
                if (queryDocumentSnapshots.isEmpty()) {
                    Log.d(TAG, "No cat profile found during manual refresh");
                    notifyListeners(null, null, null);
                    return;
                }
                
                for (QueryDocumentSnapshot document : queryDocumentSnapshots) {
                    String catName = document.getString("name");
                    String imageData = document.getString("imageData");
                    String imageUrl = document.getString("imageUrl");
                    
                    Log.d(TAG, "Manual refresh completed - Cat: " + catName);
                    notifyListeners(catName, imageData, imageUrl);
                    break;
                }
            })
            .addOnFailureListener(e -> {
                Log.e(TAG, "Error during manual cat profile refresh", e);
            });
    }
}
