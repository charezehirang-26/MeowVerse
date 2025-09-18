package com.example.admin;

import android.graphics.Bitmap;
import android.util.Log;
import android.widget.ImageView;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * UserProfileSyncManager - Manages real-time synchronization of user profile pictures
 * across the entire Meowssenger application (MeowSpace, Meowssenger, profiles, etc.)
 * 
 * This singleton class provides:
 * - Real-time listeners for profile picture changes
 * - Observer pattern for UI components to receive updates
 * - Comprehensive synchronization across all app features
 * - Multi-source profile loading (parent_profiles, users collections)
 */
public class UserProfileSyncManager {
    private static final String TAG = "UserProfileSyncManager";
    private static UserProfileSyncManager instance;
    
    private FirebaseFirestore db;
    private FirebaseAuth auth;
    
    // Listeners for different user profile sources
    private Map<String, ListenerRegistration> parentProfileListeners = new HashMap<>();
    private Map<String, ListenerRegistration> userProfileListeners = new HashMap<>();
    
    // Observer pattern for UI updates
    private List<UserProfileUpdateListener> listeners = new ArrayList<>();
    
    // Cache for profile data to avoid redundant updates
    private Map<String, UserProfileData> profileCache = new HashMap<>();
    
    /**
     * Interface for components to receive user profile updates
     */
    public interface UserProfileUpdateListener {
        void onUserProfileUpdated(String userId, String displayName, String imageData, String imageUrl);
        void onUserProfileRemoved(String userId);
    }
    
    /**
     * Data class to hold user profile information
     */
    public static class UserProfileData {
        public String userId;
        public String displayName;
        public String imageData;
        public String imageUrl;
        public long lastUpdated;
        
        public UserProfileData(String userId, String displayName, String imageData, String imageUrl) {
            this.userId = userId;
            this.displayName = displayName;
            this.imageData = imageData;
            this.imageUrl = imageUrl;
            this.lastUpdated = System.currentTimeMillis();
        }
        
        @Override
        public boolean equals(Object obj) {
            if (this == obj) return true;
            if (obj == null || getClass() != obj.getClass()) return false;
            UserProfileData that = (UserProfileData) obj;
            return userId.equals(that.userId) &&
                   ((displayName == null && that.displayName == null) || (displayName != null && displayName.equals(that.displayName))) &&
                   ((imageData == null && that.imageData == null) || (imageData != null && imageData.equals(that.imageData))) &&
                   ((imageUrl == null && that.imageUrl == null) || (imageUrl != null && imageUrl.equals(that.imageUrl)));
        }
    }
    
    /**
     * Get singleton instance
     */
    public static synchronized UserProfileSyncManager getInstance() {
        if (instance == null) {
            instance = new UserProfileSyncManager();
        }
        return instance;
    }
    
    private UserProfileSyncManager() {
        db = FirebaseFirestore.getInstance();
        auth = FirebaseAuth.getInstance();
    }
    
    /**
     * Add a listener to receive user profile updates
     */
    public void addListener(UserProfileUpdateListener listener) {
        if (!listeners.contains(listener)) {
            listeners.add(listener);
            Log.d(TAG, "Added profile update listener. Total listeners: " + listeners.size());
        }
    }
    
    /**
     * Remove a listener
     */
    public void removeListener(UserProfileUpdateListener listener) {
        listeners.remove(listener);
        Log.d(TAG, "Removed profile update listener. Total listeners: " + listeners.size());
    }
    
    /**
     * Start listening for profile updates for a specific user
     */
    public void startListeningForUser(String userId) {
        if (userId == null || userId.isEmpty()) {
            Log.w(TAG, "Cannot start listening for null or empty userId");
            return;
        }
        
        Log.d(TAG, "Starting profile listeners for user: " + userId);
        
        // Listen to parent_profiles collection (higher priority)
        startParentProfileListener(userId);
        
        // Listen to users collection (fallback)
        startUserProfileListener(userId);
    }
    
    /**
     * Stop listening for profile updates for a specific user
     */
    public void stopListeningForUser(String userId) {
        if (userId == null || userId.isEmpty()) {
            return;
        }
        
        Log.d(TAG, "Stopping profile listeners for user: " + userId);
        
        // Stop parent profile listener
        ListenerRegistration parentListener = parentProfileListeners.get(userId);
        if (parentListener != null) {
            parentListener.remove();
            parentProfileListeners.remove(userId);
        }
        
        // Stop user profile listener
        ListenerRegistration userListener = userProfileListeners.get(userId);
        if (userListener != null) {
            userListener.remove();
            userProfileListeners.remove(userId);
        }
        
        // Remove from cache
        profileCache.remove(userId);
    }
    
    /**
     * Stop all listeners (call in onDestroy)
     */
    public void stopAllListeners() {
        Log.d(TAG, "Stopping all profile listeners");
        
        // Stop all parent profile listeners
        for (ListenerRegistration listener : parentProfileListeners.values()) {
            if (listener != null) listener.remove();
        }
        parentProfileListeners.clear();
        
        // Stop all user profile listeners
        for (ListenerRegistration listener : userProfileListeners.values()) {
            if (listener != null) listener.remove();
        }
        userProfileListeners.clear();
        
        // Clear cache
        profileCache.clear();
        
        // Clear listeners
        listeners.clear();
    }
    
    /**
     * Manually refresh profile data for a user
     */
    public void refreshUserProfile(String userId) {
        if (userId == null || userId.isEmpty()) {
            return;
        }
        
        Log.d(TAG, "Manually refreshing profile for user: " + userId);
        
        // Load from parent_profiles first
        db.collection("parent_profiles")
            .document(userId)
            .get()
            .addOnSuccessListener(documentSnapshot -> {
                if (documentSnapshot.exists()) {
                    processParentProfileUpdate(userId, documentSnapshot);
                } else {
                    // Fallback to users collection
                    loadFromUsersCollection(userId);
                }
            })
            .addOnFailureListener(e -> {
                Log.e(TAG, "Error refreshing parent profile for user: " + userId, e);
                // Fallback to users collection
                loadFromUsersCollection(userId);
            });
    }
    
    /**
     * Start listening to parent_profiles collection for a user
     */
    private void startParentProfileListener(String userId) {
        // Remove existing listener if any
        ListenerRegistration existingListener = parentProfileListeners.get(userId);
        if (existingListener != null) {
            existingListener.remove();
        }
        
        ListenerRegistration listener = db.collection("parent_profiles")
            .document(userId)
            .addSnapshotListener((documentSnapshot, e) -> {
                if (e != null) {
                    Log.e(TAG, "Error listening to parent profile for user: " + userId, e);
                    return;
                }
                
                if (documentSnapshot != null && documentSnapshot.exists()) {
                    Log.d(TAG, "Parent profile updated for user: " + userId);
                    processParentProfileUpdate(userId, documentSnapshot);
                } else {
                    Log.d(TAG, "Parent profile removed or doesn't exist for user: " + userId);
                    // Don't notify removal yet, check users collection first
                }
            });
        
        parentProfileListeners.put(userId, listener);
    }
    
    /**
     * Start listening to users collection for a user
     */
    private void startUserProfileListener(String userId) {
        // Remove existing listener if any
        ListenerRegistration existingListener = userProfileListeners.get(userId);
        if (existingListener != null) {
            existingListener.remove();
        }
        
        ListenerRegistration listener = db.collection("users")
            .document(userId)
            .addSnapshotListener((documentSnapshot, e) -> {
                if (e != null) {
                    Log.e(TAG, "Error listening to user profile for user: " + userId, e);
                    return;
                }
                
                if (documentSnapshot != null && documentSnapshot.exists()) {
                    Log.d(TAG, "User profile updated for user: " + userId);
                    processUserProfileUpdate(userId, documentSnapshot);
                } else {
                    Log.d(TAG, "User profile removed or doesn't exist for user: " + userId);
                    notifyUserProfileRemoved(userId);
                }
            });
        
        userProfileListeners.put(userId, listener);
    }
    
    /**
     * Load from users collection (fallback method)
     */
    private void loadFromUsersCollection(String userId) {
        db.collection("users")
            .document(userId)
            .get()
            .addOnSuccessListener(documentSnapshot -> {
                if (documentSnapshot.exists()) {
                    processUserProfileUpdate(userId, documentSnapshot);
                } else {
                    Log.d(TAG, "No user profile found for user: " + userId);
                    notifyUserProfileRemoved(userId);
                }
            })
            .addOnFailureListener(e -> {
                Log.e(TAG, "Error loading user profile for user: " + userId, e);
                notifyUserProfileRemoved(userId);
            });
    }
    
    /**
     * Process parent profile update (highest priority)
     */
    private void processParentProfileUpdate(String userId, DocumentSnapshot documentSnapshot) {
        String name = documentSnapshot.getString("name");
        String imageData = documentSnapshot.getString("imageData");
        String imageUrl = documentSnapshot.getString("imageUrl");
        
        Log.d(TAG, "Processing parent profile update for user: " + userId);
        Log.d(TAG, "Name: " + name);
        Log.d(TAG, "Has imageData: " + (imageData != null && !imageData.isEmpty()));
        Log.d(TAG, "Has imageUrl: " + (imageUrl != null && !imageUrl.isEmpty()));
        
        UserProfileData newData = new UserProfileData(userId, name, imageData, imageUrl);
        UserProfileData cachedData = profileCache.get(userId);
        
        // Only notify if data has changed
        if (cachedData == null || !cachedData.equals(newData)) {
            profileCache.put(userId, newData);
            notifyUserProfileUpdated(userId, name, imageData, imageUrl);
        }
    }
    
    /**
     * Process user profile update (fallback priority)
     */
    private void processUserProfileUpdate(String userId, DocumentSnapshot documentSnapshot) {
        // Only use users collection data if no parent profile exists
        UserProfileData cachedData = profileCache.get(userId);
        if (cachedData != null && cachedData.lastUpdated > (System.currentTimeMillis() - 5000)) {
            // Recent parent profile data exists, ignore users collection update
            Log.d(TAG, "Ignoring user profile update - parent profile takes priority for user: " + userId);
            return;
        }
        
        String username = documentSnapshot.getString("username");
        String displayName = documentSnapshot.getString("displayName");
        String profileImageData = documentSnapshot.getString("profileImageData");
        String profileImageUrl = documentSnapshot.getString("profileImageUrl");
        
        // Use displayName if available, otherwise username
        String name = (displayName != null && !displayName.isEmpty()) ? displayName : username;
        
        Log.d(TAG, "Processing user profile update for user: " + userId);
        Log.d(TAG, "Username: " + username);
        Log.d(TAG, "Display name: " + displayName);
        Log.d(TAG, "Has profileImageData: " + (profileImageData != null && !profileImageData.isEmpty()));
        Log.d(TAG, "Has profileImageUrl: " + (profileImageUrl != null && !profileImageUrl.isEmpty()));
        
        UserProfileData newData = new UserProfileData(userId, name, profileImageData, profileImageUrl);
        
        // Only notify if data has changed
        if (cachedData == null || !cachedData.equals(newData)) {
            profileCache.put(userId, newData);
            notifyUserProfileUpdated(userId, name, profileImageData, profileImageUrl);
        }
    }
    
    /**
     * Notify all listeners of profile update
     */
    private void notifyUserProfileUpdated(String userId, String displayName, String imageData, String imageUrl) {
        Log.d(TAG, "Notifying " + listeners.size() + " listeners of profile update for user: " + userId);
        
        for (UserProfileUpdateListener listener : new ArrayList<>(listeners)) {
            try {
                listener.onUserProfileUpdated(userId, displayName, imageData, imageUrl);
            } catch (Exception e) {
                Log.e(TAG, "Error notifying user profile update listener", e);
            }
        }
    }
    
    /**
     * Notify all listeners of profile removal
     */
    private void notifyUserProfileRemoved(String userId) {
        Log.d(TAG, "Notifying " + listeners.size() + " listeners of profile removal for user: " + userId);
        
        // Remove from cache
        profileCache.remove(userId);
        
        for (UserProfileUpdateListener listener : new ArrayList<>(listeners)) {
            try {
                listener.onUserProfileRemoved(userId);
            } catch (Exception e) {
                Log.e(TAG, "Error notifying user profile removal listener", e);
            }
        }
    }
    
    /**
     * Utility method to load profile image into an ImageView with circular styling
     */
    public static void loadUserProfileImage(String userId, String imageData, String imageUrl, ImageView imageView) {
        if (imageData != null && !imageData.isEmpty()) {
            // Load from base64 data
            try {
                Bitmap bitmap = ImageUtils.base64ToBitmap(imageData);
                if (bitmap != null) {
                    imageView.setImageBitmap(bitmap);
                    // Apply consistent circular styling
                    ProfileImageUtils.applyCircularStyling(imageView);
                    Log.d(TAG, "User profile image loaded from base64 data with circular styling");
                    return;
                }
            } catch (Exception e) {
                Log.e(TAG, "Error loading user profile image from base64", e);
            }
        }
        
        if (imageUrl != null && !imageUrl.isEmpty()) {
            // Load from URL (placeholder for future implementation)
            Log.d(TAG, "User profile image URL available but URL loading not implemented: " + imageUrl);
            // Apply circular styling even if URL loading not implemented
            ProfileImageUtils.applyCircularStyling(imageView);
            // TODO: Implement URL loading if needed
        }
        
        // If no image data available, apply circular styling to current image
        ProfileImageUtils.applyCircularStyling(imageView);
        Log.d(TAG, "Applied circular styling to current user profile image for user: " + userId);
    }
    
    /**
     * Get cached profile data for a user
     */
    public UserProfileData getCachedProfileData(String userId) {
        return profileCache.get(userId);
    }
    
    /**
     * Load any user's profile for public viewing (not just current user)
     * This enables Facebook-like behavior where users can see each other's profiles
     */
    public void loadPublicUserProfile(String userId, OnPublicProfileLoadedListener listener) {
        if (userId == null || userId.isEmpty()) {
            Log.w(TAG, "❌ Cannot load public profile for null or empty userId");
            if (listener != null) listener.onProfileLoadFailed();
            return;
        }
        
        Log.d(TAG, "🔍 Loading public profile for user: " + userId);
        
        // First try parent_profiles collection (highest priority)
        db.collection("parent_profiles")
            .document(userId)
            .get()
            .addOnSuccessListener(documentSnapshot -> {
                Log.d(TAG, "🔍 parent_profiles query successful for user: " + userId + ", exists: " + documentSnapshot.exists());
                
                if (documentSnapshot.exists()) {
                    String name = documentSnapshot.getString("name");
                    String imageData = documentSnapshot.getString("imageData");
                    String imageUrl = documentSnapshot.getString("imageUrl");
                    
                    Log.d(TAG, "✅ Public parent profile found for user: " + userId);
                    Log.d(TAG, "   - Name: " + name);
                    Log.d(TAG, "   - Has imageData: " + (imageData != null && !imageData.isEmpty()));
                    Log.d(TAG, "   - Has imageUrl: " + (imageUrl != null && !imageUrl.isEmpty()));
                    Log.d(TAG, "   - ImageData length: " + (imageData != null ? imageData.length() : 0));
                    
                    // CRITICAL FIX: Check if parent profile has actual image data
                    boolean hasImageData = (imageData != null && !imageData.isEmpty());
                    boolean hasImageUrl = (imageUrl != null && !imageUrl.isEmpty());
                    
                    if (hasImageData || hasImageUrl) {
                        // Parent profile has image data, use it
                        Log.d(TAG, "🎯 Using parent profile with image data");
                        if (listener != null) {
                            listener.onProfileLoaded(userId, name, imageData, imageUrl, "parent_profiles");
                        }
                    } else {
                        // Parent profile exists but no image data, fall back to users collection
                        Log.d(TAG, "⚠️ Parent profile exists but no image data, falling back to users collection");
                        loadPublicUserFromUsersCollection(userId, listener);
                    }
                } else {
                    Log.d(TAG, "⚠️ No parent profile found for user: " + userId + ", trying users collection");
                    // Fallback to users collection
                    loadPublicUserFromUsersCollection(userId, listener);
                }
            })
            .addOnFailureListener(e -> {
                Log.e(TAG, "❌ Error loading public parent profile for user: " + userId, e);
                Log.e(TAG, "   - Error message: " + e.getMessage());
                // Fallback to users collection
                loadPublicUserFromUsersCollection(userId, listener);
            });
    }
    
    /**
     * Load from users collection for public viewing
     */
    private void loadPublicUserFromUsersCollection(String userId, OnPublicProfileLoadedListener listener) {
        Log.d(TAG, "🔍 Trying users collection for user: " + userId);
        
        db.collection("users")
            .document(userId)
            .get()
            .addOnSuccessListener(documentSnapshot -> {
                Log.d(TAG, "🔍 users query successful for user: " + userId + ", exists: " + documentSnapshot.exists());
                
                if (documentSnapshot.exists()) {
                    String username = documentSnapshot.getString("username");
                    String displayName = documentSnapshot.getString("displayName");
                    String profileImageData = documentSnapshot.getString("profileImageData");
                    String profileImageUrl = documentSnapshot.getString("profileImageUrl");
                    
                    // Use displayName if available, otherwise username
                    String name = (displayName != null && !displayName.isEmpty()) ? displayName : username;
                    
                    Log.d(TAG, "✅ Public user profile found for user: " + userId);
                    Log.d(TAG, "   - Username: " + username);
                    Log.d(TAG, "   - DisplayName: " + displayName);
                    Log.d(TAG, "   - Final name: " + name);
                    Log.d(TAG, "   - Has profileImageData: " + (profileImageData != null && !profileImageData.isEmpty()));
                    Log.d(TAG, "   - Has profileImageUrl: " + (profileImageUrl != null && !profileImageUrl.isEmpty()));
                    Log.d(TAG, "   - ProfileImageData length: " + (profileImageData != null ? profileImageData.length() : 0));
                    
                    if (listener != null) {
                        listener.onProfileLoaded(userId, name, profileImageData, profileImageUrl, "users");
                    }
                } else {
                    Log.w(TAG, "❌ No public profile found in any collection for user: " + userId);
                    if (listener != null) listener.onProfileLoadFailed();
                }
            })
            .addOnFailureListener(e -> {
                Log.e(TAG, "❌ Error loading public user profile for user: " + userId, e);
                Log.e(TAG, "   - Error message: " + e.getMessage());
                if (listener != null) listener.onProfileLoadFailed();
            });
    }
    
    /**
     * Interface for public profile loading callbacks
     */
    public interface OnPublicProfileLoadedListener {
        void onProfileLoaded(String userId, String displayName, String imageData, String imageUrl, String source);
        void onProfileLoadFailed();
    }
    
    /**
     * Check if user has a profile picture
     */
    public boolean hasProfilePicture(String userId) {
        UserProfileData data = profileCache.get(userId);
        return data != null && 
               ((data.imageData != null && !data.imageData.isEmpty()) || 
                (data.imageUrl != null && !data.imageUrl.isEmpty()));
    }
    
    /**
     * DEBUG: Test profile data visibility for troubleshooting
     */
    public void debugProfileVisibility(String userId) {
        Log.d(TAG, "🐛 DEBUG: Testing profile visibility for user: " + userId);
        
        // Check authentication first
        FirebaseUser currentUser = auth.getCurrentUser();
        if (currentUser == null) {
            Log.e(TAG, "🐛 DEBUG: No authenticated user! This will cause permission errors.");
            return;
        } else {
            Log.d(TAG, "🐛 DEBUG: Authenticated as user: " + currentUser.getUid());
            Log.d(TAG, "🐛 DEBUG: Trying to access profile for: " + userId);
        }
        
        // Test parent_profiles access
        db.collection("parent_profiles")
            .document(userId)
            .get()
            .addOnSuccessListener(doc -> {
                Log.d(TAG, "🐛 DEBUG parent_profiles access: " + doc.exists());
                if (doc.exists()) {
                    Log.d(TAG, "🐛 DEBUG parent_profiles data: " + doc.getData());
                    String imageData = doc.getString("imageData");
                    String imageUrl = doc.getString("imageUrl");
                    Log.d(TAG, "🐛 DEBUG parent_profiles imageData length: " + (imageData != null ? imageData.length() : 0));
                    Log.d(TAG, "🐛 DEBUG parent_profiles imageUrl: " + imageUrl);
                } else {
                    Log.w(TAG, "🐛 DEBUG: No parent_profiles document exists for user: " + userId);
                }
            })
            .addOnFailureListener(e -> {
                Log.e(TAG, "🐛 DEBUG parent_profiles error: " + e.getMessage());
                Log.e(TAG, "🐛 DEBUG parent_profiles error class: " + e.getClass().getSimpleName());
            });
        
        // Test users access
        db.collection("users")
            .document(userId)
            .get()
            .addOnSuccessListener(doc -> {
                Log.d(TAG, "🐛 DEBUG users access: " + doc.exists());
                if (doc.exists()) {
                    Log.d(TAG, "🐛 DEBUG users data: " + doc.getData());
                    String profileImageData = doc.getString("profileImageData");
                    String profileImageUrl = doc.getString("profileImageUrl");
                    Log.d(TAG, "🐛 DEBUG users profileImageData length: " + (profileImageData != null ? profileImageData.length() : 0));
                    Log.d(TAG, "🐛 DEBUG users profileImageUrl: " + profileImageUrl);
                } else {
                    Log.w(TAG, "🐛 DEBUG: No users document exists for user: " + userId);
                }
            })
            .addOnFailureListener(e -> {
                Log.e(TAG, "🐛 DEBUG users error: " + e.getMessage());
                Log.e(TAG, "🐛 DEBUG users error class: " + e.getClass().getSimpleName());
            });
    }
}
