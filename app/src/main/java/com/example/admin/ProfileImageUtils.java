package com.example.admin;

import android.graphics.Bitmap;
import android.util.Log;
import android.widget.ImageView;

import com.google.firebase.firestore.FirebaseFirestore;

/**
 * Utility class for loading user profile images from multiple sources
 * Priority order: parent_profiles -> users -> default image
 */
public class ProfileImageUtils {
    private static final String TAG = "ProfileImageUtils";
    
    public interface OnProfileImageLoadedListener {
        void onImageLoaded(boolean success, String source);
        void onImageLoadFailed();
    }
    
    /**
     * Load profile image for ANY user from all available sources - PUBLIC ACCESS
     * Priority: parent_profiles -> users collection -> default
     * This method allows viewing any user's profile picture (Facebook-like behavior)
     */
    public static void loadUserProfileImage(String userId, ImageView imageView, OnProfileImageLoadedListener listener) {
        if (userId == null || userId.isEmpty()) {
            Log.d(TAG, "No userId provided, using default image");
            if (listener != null) listener.onImageLoadFailed();
            return;
        }
        
        Log.d(TAG, "Loading PUBLIC profile image for user: " + userId);
        
        // Use the UserProfileSyncManager for public profile access with enhanced security rules
        UserProfileSyncManager.getInstance().loadPublicUserProfile(userId, new UserProfileSyncManager.OnPublicProfileLoadedListener() {
            @Override
            public void onProfileLoaded(String userId, String displayName, String imageData, String imageUrl, String source) {
                Log.d(TAG, "🎯 Public profile loaded for user: " + userId + " from: " + source);
                Log.d(TAG, "   - DisplayName: " + displayName);
                Log.d(TAG, "   - Has imageData: " + (imageData != null && !imageData.isEmpty()));
                Log.d(TAG, "   - Has imageUrl: " + (imageUrl != null && !imageUrl.isEmpty()));
                
                // Try to load image from base64 data first
                if (imageData != null && !imageData.isEmpty()) {
                    Log.d(TAG, "🖼️ Attempting to load base64 image for user: " + userId);
                    if (loadImageFromBase64(imageView, imageData)) {
                        Log.d(TAG, "✅ Successfully loaded base64 image for user: " + userId);
                        if (listener != null) listener.onImageLoaded(true, source + "_base64");
                        return;
                    } else {
                        Log.w(TAG, "❌ Failed to load base64 image for user: " + userId);
                    }
                }
                
                // Fallback to URL if base64 failed
                if (imageUrl != null && !imageUrl.isEmpty()) {
                    Log.d(TAG, "🖼️ Attempting to load URL image for user: " + userId);
                    if (loadImageFromUrl(imageView, imageUrl)) {
                        Log.d(TAG, "✅ Successfully loaded URL image for user: " + userId);
                        if (listener != null) listener.onImageLoaded(true, source + "_url");
                        return;
                    } else {
                        Log.w(TAG, "❌ Failed to load URL image for user: " + userId);
                    }
                }
                
                // No valid image found, but profile exists
                Log.w(TAG, "⚠️ Profile exists but no valid image found for user: " + userId);
                if (listener != null) listener.onImageLoadFailed();
            }
            
            @Override
            public void onProfileLoadFailed() {
                Log.w(TAG, "❌ No public profile found for user: " + userId);
                if (listener != null) listener.onImageLoadFailed();
            }
        });
    }
    
    /**
     * Load profile image from parent_profiles collection
     */
    private static void loadFromParentProfiles(String userId, ImageView imageView, OnProfileImageLoadedListener listener) {
        Log.d(TAG, "Querying parent_profiles for user: " + userId);
        
        FirebaseFirestore.getInstance()
            .collection("parent_profiles")
            .document(userId)
            .get()
            .addOnSuccessListener(documentSnapshot -> {
                if (documentSnapshot.exists()) {
                    String imageData = documentSnapshot.getString("imageData");
                    String imageUrl = documentSnapshot.getString("imageUrl");
                    String name = documentSnapshot.getString("name");
                    
                    Log.d(TAG, "Parent profile found for user: " + userId);
                    Log.d(TAG, "Parent name: " + name);
                    Log.d(TAG, "Has imageData: " + (imageData != null && !imageData.isEmpty()));
                    Log.d(TAG, "Has imageUrl: " + (imageUrl != null && !imageUrl.isEmpty()));
                    
                    // Try to load image - prefer base64 data over URL
                    if (imageData != null && !imageData.isEmpty()) {
                        if (loadImageFromBase64(imageView, imageData)) {
                            if (listener != null) listener.onImageLoaded(true, "parent_profiles_base64");
                            return;
                        }
                    }
                    
                    if (imageUrl != null && !imageUrl.isEmpty()) {
                        if (loadImageFromUrl(imageView, imageUrl)) {
                            if (listener != null) listener.onImageLoaded(true, "parent_profiles_url");
                            return;
                        }
                    }
                    
                    Log.d(TAG, "Parent profile exists but no valid image found");
                    if (listener != null) listener.onImageLoadFailed();
                } else {
                    Log.d(TAG, "No parent profile found for user: " + userId);
                    if (listener != null) listener.onImageLoadFailed();
                }
            })
            .addOnFailureListener(e -> {
                Log.e(TAG, "Error loading parent profile for user: " + userId, e);
                if (listener != null) listener.onImageLoadFailed();
            });
    }
    
    /**
     * Load profile image from users collection
     */
    private static void loadFromUsersCollection(String userId, ImageView imageView, OnProfileImageLoadedListener listener) {
        Log.d(TAG, "Querying users collection for user: " + userId);
        
        FirebaseFirestore.getInstance()
            .collection("users")
            .document(userId)
            .get()
            .addOnSuccessListener(documentSnapshot -> {
                if (documentSnapshot.exists()) {
                    String profileImageData = documentSnapshot.getString("profileImageData");
                    String profileImageUrl = documentSnapshot.getString("profileImageUrl");
                    String username = documentSnapshot.getString("username");
                    String displayName = documentSnapshot.getString("displayName");
                    
                    Log.d(TAG, "User profile found for user: " + userId);
                    Log.d(TAG, "Username: " + username);
                    Log.d(TAG, "Display name: " + displayName);
                    Log.d(TAG, "Has profileImageData: " + (profileImageData != null && !profileImageData.isEmpty()));
                    Log.d(TAG, "Has profileImageUrl: " + (profileImageUrl != null && !profileImageUrl.isEmpty()));
                    
                    // Try to load image - prefer base64 data over URL
                    if (profileImageData != null && !profileImageData.isEmpty()) {
                        if (loadImageFromBase64(imageView, profileImageData)) {
                            if (listener != null) listener.onImageLoaded(true, "users_base64");
                            return;
                        }
                    }
                    
                    if (profileImageUrl != null && !profileImageUrl.isEmpty()) {
                        if (loadImageFromUrl(imageView, profileImageUrl)) {
                            if (listener != null) listener.onImageLoaded(true, "users_url");
                            return;
                        }
                    }
                    
                    Log.d(TAG, "User profile exists but no valid image found");
                    if (listener != null) listener.onImageLoadFailed();
                } else {
                    Log.d(TAG, "No user profile found for user: " + userId);
                    if (listener != null) listener.onImageLoadFailed();
                }
            })
            .addOnFailureListener(e -> {
                Log.e(TAG, "Error loading user profile for user: " + userId, e);
                if (listener != null) listener.onImageLoadFailed();
            });
    }
    
    /**
     * Load image from base64 data with circular styling
     */
    private static boolean loadImageFromBase64(ImageView imageView, String base64Data) {
        try {
            Bitmap bitmap = ImageUtils.base64ToBitmap(base64Data);
            if (bitmap != null) {
                imageView.setImageBitmap(bitmap);
                
                // Apply consistent circular styling
                applyCircularStyling(imageView);
                
                Log.d(TAG, "Profile image loaded successfully from base64 with circular styling");
                return true;
            } else {
                Log.e(TAG, "Failed to convert base64 to bitmap");
                return false;
            }
        } catch (Exception e) {
            Log.e(TAG, "Error loading image from base64", e);
            return false;
        }
    }
    
    /**
     * Load image from URL (placeholder implementation) with circular styling
     */
    private static boolean loadImageFromUrl(ImageView imageView, String imageUrl) {
        try {
            // For now, we'll use a simple approach since URL loading would require Glide
            // This is a placeholder - in a real implementation, you'd use Glide or similar
            Log.d(TAG, "URL image loading not fully implemented: " + imageUrl);
            
            // Apply consistent circular styling even for URL images (when implemented)
            applyCircularStyling(imageView);
            
            // TODO: Implement URL image loading if needed
            return false; // Return false for now since not implemented
        } catch (Exception e) {
            Log.e(TAG, "Error loading image from URL", e);
            return false;
        }
    }
    
    /**
     * Apply consistent circular styling to profile images
     */
    public static void applyCircularStyling(ImageView imageView) {
        // Set circular background
        imageView.setBackgroundResource(R.drawable.circular_image_background);
        
        // Enable clipping to circular outline
        imageView.setClipToOutline(true);
        
        // Set scale type for proper image fitting
        imageView.setScaleType(ImageView.ScaleType.CENTER_CROP);
        
        // Force UI update to apply changes
        imageView.post(() -> {
            imageView.invalidate();
            imageView.requestLayout();
        });
        
        Log.d(TAG, "Applied consistent circular styling to ImageView");
    }
    
    /**
     * Get display name from multiple sources
     */
    public static void getUserDisplayName(String userId, OnDisplayNameLoadedListener listener) {
        if (userId == null || userId.isEmpty()) {
            if (listener != null) listener.onNameLoadFailed();
            return;
        }
        
        // First try parent_profiles collection
        FirebaseFirestore.getInstance()
            .collection("parent_profiles")
            .document(userId)
            .get()
            .addOnSuccessListener(documentSnapshot -> {
                if (documentSnapshot.exists()) {
                    String name = documentSnapshot.getString("name");
                    if (name != null && !name.isEmpty()) {
                        Log.d(TAG, "Found display name from parent_profiles: " + name);
                        if (listener != null) listener.onNameLoaded(name, "parent_profiles");
                        return;
                    }
                }
                
                // Fallback to users collection
                FirebaseFirestore.getInstance()
                    .collection("users")
                    .document(userId)
                    .get()
                    .addOnSuccessListener(userDoc -> {
                        if (userDoc.exists()) {
                            String displayName = userDoc.getString("displayName");
                            String username = userDoc.getString("username");
                            String nameToUse = (displayName != null && !displayName.isEmpty()) ? displayName : username;
                            
                            if (nameToUse != null && !nameToUse.isEmpty()) {
                                Log.d(TAG, "Found display name from users: " + nameToUse);
                                if (listener != null) listener.onNameLoaded(nameToUse, "users");
                                return;
                            }
                        }
                        
                        Log.d(TAG, "No display name found for user: " + userId);
                        if (listener != null) listener.onNameLoadFailed();
                    })
                    .addOnFailureListener(e -> {
                        Log.e(TAG, "Error loading user name", e);
                        if (listener != null) listener.onNameLoadFailed();
                    });
            })
            .addOnFailureListener(e -> {
                Log.e(TAG, "Error loading parent profile name", e);
                if (listener != null) listener.onNameLoadFailed();
            });
    }
    
    public interface OnDisplayNameLoadedListener {
        void onNameLoaded(String name, String source);
        void onNameLoadFailed();
    }
    
    /**
     * Load cat profile image for a specific user (owner)
     */
    public static void loadUserCatProfileImage(String ownerUid, ImageView imageView, OnProfileImageLoadedListener listener) {
        if (ownerUid == null || ownerUid.isEmpty()) {
            Log.d(TAG, "No ownerUid provided for cat profile");
            if (listener != null) listener.onImageLoadFailed();
            return;
        }
        
        Log.d(TAG, "Loading cat profile image for owner: " + ownerUid);
        
        FirebaseFirestore.getInstance()
            .collection("cat_profiles")
            .whereEqualTo("ownerUid", ownerUid)
            .limit(1) // Get the first cat profile for this user
            .get()
            .addOnSuccessListener(queryDocumentSnapshots -> {
                if (!queryDocumentSnapshots.isEmpty()) {
                    for (com.google.firebase.firestore.QueryDocumentSnapshot document : queryDocumentSnapshots) {
                        String imageData = document.getString("imageData");
                        String imageUrl = document.getString("imageUrl");
                        String catName = document.getString("name");
                        
                        Log.d(TAG, "Cat profile found for owner: " + ownerUid);
                        Log.d(TAG, "Cat name: " + catName);
                        Log.d(TAG, "Has imageData: " + (imageData != null && !imageData.isEmpty()));
                        Log.d(TAG, "Has imageUrl: " + (imageUrl != null && !imageUrl.isEmpty()));
                        
                        // Try to load image - prefer base64 data over URL
                        if (imageData != null && !imageData.isEmpty()) {
                            if (loadImageFromBase64(imageView, imageData)) {
                                if (listener != null) listener.onImageLoaded(true, "cat_profile_base64");
                                return;
                            }
                        }
                        
                        if (imageUrl != null && !imageUrl.isEmpty()) {
                            if (loadImageFromUrl(imageView, imageUrl)) {
                                if (listener != null) listener.onImageLoaded(true, "cat_profile_url");
                                return;
                            }
                        }
                        
                        break; // Only process the first cat profile
                    }
                }
                
                Log.d(TAG, "No cat profile image found for owner: " + ownerUid);
                if (listener != null) listener.onImageLoadFailed();
            })
            .addOnFailureListener(e -> {
                Log.e(TAG, "Error loading cat profile for owner: " + ownerUid, e);
                if (listener != null) listener.onImageLoadFailed();
            });
    }
    
    /**
     * Get cat name for display
     */
    public static void getUserCatName(String ownerUid, OnDisplayNameLoadedListener listener) {
        if (ownerUid == null || ownerUid.isEmpty()) {
            if (listener != null) listener.onNameLoadFailed();
            return;
        }
        
        FirebaseFirestore.getInstance()
            .collection("cat_profiles")
            .whereEqualTo("ownerUid", ownerUid)
            .limit(1)
            .get()
            .addOnSuccessListener(queryDocumentSnapshots -> {
                if (!queryDocumentSnapshots.isEmpty()) {
                    for (com.google.firebase.firestore.QueryDocumentSnapshot document : queryDocumentSnapshots) {
                        String catName = document.getString("name");
                        if (catName != null && !catName.isEmpty()) {
                            Log.d(TAG, "Found cat name: " + catName);
                            if (listener != null) listener.onNameLoaded(catName, "cat_profile");
                            return;
                        }
                        break;
                    }
                }
                
                Log.d(TAG, "No cat name found for owner: " + ownerUid);
                if (listener != null) listener.onNameLoadFailed();
            })
            .addOnFailureListener(e -> {
                Log.e(TAG, "Error loading cat name", e);
                if (listener != null) listener.onNameLoadFailed();
            });
    }
}
