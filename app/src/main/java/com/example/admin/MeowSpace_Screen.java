package com.example.admin;

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Base64;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import android.app.AlertDialog;
import android.view.ViewGroup;
import java.util.ArrayList;

import com.bumptech.glide.Glide;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.DocumentSnapshot;
import java.util.List;
import com.example.admin.Comment;
import com.example.admin.Like;
import com.example.admin.MainActivity;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

public class MeowSpace_Screen extends AppCompatActivity {

    private static final int ADD_POST_REQUEST_CODE = 1001;

    private ImageView btnback, notif, nav_home, nav_profile, nav_add, cat_in_circle, search_icon;
    private EditText search_input;
    private LinearLayout postContainer;
    private com.google.android.material.floatingactionbutton.FloatingActionButton fabAddPost;
    private TextView notificationBadge;
    private UserProfileSyncManager.UserProfileUpdateListener userProfileListener;
    private FirebaseHelper firebaseHelper;
    private AuthHelper authHelper;
    private java.util.Map<String, String> usernameCache = new java.util.HashMap<>();
    private java.util.Map<String, Boolean> likedPosts = new java.util.HashMap<>();
    private java.util.Map<String, List<Comment>> postComments = new java.util.HashMap<>();
    private String scrollToPostIdAfterLoad = null;
    private String notificationTypeAfterLoad = null;
    private boolean fromNotification = false;
    
    // Search functionality
    private androidx.cardview.widget.CardView searchResultsCard;
    private androidx.recyclerview.widget.RecyclerView searchResultsRecycler;
    private TextView noResultsText;
    private SearchResultAdapter searchResultAdapter;
    private List<User> currentSearchResults = new ArrayList<>();
    private String currentSearchUserId = null;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_meow_space_screen);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        initializeViews();
        setupClickListeners();
        setupSearchFunctionality();
        FirebaseConfigChecker.checkFirebaseConfiguration(this);
        firebaseHelper = new FirebaseHelper();
        authHelper = new AuthHelper(this);
        loadPostsFromFirebase();
        loadNotificationCount();
        
        // Handle navigation from notification
        handleNotificationNavigation();
    }

    private void initializeViews() {
        btnback = findViewById(R.id.btnback);
        notif = findViewById(R.id.notif);
        nav_home = findViewById(R.id.nav_home);
        nav_profile = findViewById(R.id.nav_profile);
        nav_add = findViewById(R.id.nav_add);
        cat_in_circle = findViewById(R.id.cat_in_circle);
        search_icon = findViewById(R.id.search_icon);
        search_input = findViewById(R.id.search_input);
        
        // EMERGENCY TEST: Long press search input to test profile loading
        search_input.setOnLongClickListener(v -> {
            Log.d("MeowSpace_Screen", "🚨 EMERGENCY TEST TRIGGERED: Long press on search input");
            testCurrentUserProfile();
            Toast.makeText(this, "Testing profile loading - check logs!", Toast.LENGTH_LONG).show();
            return true;
        });
        postContainer = findViewById(R.id.postContainer);
        fabAddPost = findViewById(R.id.fabAddPost);
        notificationBadge = findViewById(R.id.notification_badge);
        
        // Initialize search results views
        searchResultsCard = findViewById(R.id.search_results_card);
        searchResultsRecycler = findViewById(R.id.search_results_recycler);
        noResultsText = findViewById(R.id.no_results_text);
        
        // Setup RecyclerView for search results
        searchResultsRecycler.setLayoutManager(new androidx.recyclerview.widget.LinearLayoutManager(this));
        searchResultAdapter = new SearchResultAdapter(currentSearchResults, this::onUserSelected);
        searchResultsRecycler.setAdapter(searchResultAdapter);
    }

    private void setupClickListeners() {
        // Navigation buttons
        btnback.setOnClickListener(v -> navigateTo(ExploreScreen.class));
        notif.setOnClickListener(v -> navigateTo(notificationActivity.class));
        cat_in_circle.setOnClickListener(v -> navigateTo(catprofileActivity.class));
        nav_home.setOnClickListener(v -> navigateTo(ExploreScreen.class));
        nav_profile.setOnClickListener(v -> navigateTo(catprofileActivity.class));
        nav_add.setOnClickListener(v -> {
            Intent intent = new Intent(this, AddFriendsActivity.class);
            startActivity(intent);
        });
        fabAddPost.setOnClickListener(v -> startAddPostActivity());
        
        // Set up cat profile synchronization
        setupCatProfileSync();
        
        // Set up user profile synchronization for real-time updates
        setupUserProfileSync();
    }
    
    private void setupCatProfileSync() {
        // Ensure the cat icon has consistent circular styling
        ProfileImageUtils.applyCircularStyling(cat_in_circle);
        
        // Register for cat profile updates
        CatProfileSyncManager.getInstance().addListener(new CatProfileSyncManager.CatProfileUpdateListener() {
            @Override
            public void onCatProfileUpdated(String catName, String imageData, String imageUrl) {
                Log.d("MeowSpace_Screen", "Received cat profile update: " + catName);
                runOnUiThread(() -> {
                    CatProfileSyncManager.loadCatProfileImage(imageData, imageUrl, cat_in_circle);
                });
            }
            
            @Override
            public void onCatProfileRemoved() {
                Log.d("MeowSpace_Screen", "Cat profile removed, reverting to default icon");
                runOnUiThread(() -> {
                    cat_in_circle.setImageResource(R.drawable.cat_in_circle);
                });
            }
        });
        
        // Start listening for cat profile changes
        CatProfileSyncManager.getInstance().startListening();
        
        // Load initial cat profile image
        loadInitialCatProfile();
    }
    
    private void loadInitialCatProfile() {
        // Load the current cat profile image immediately
        FirebaseAuth auth = FirebaseAuth.getInstance();
        FirebaseUser currentUser = auth.getCurrentUser();
        if (currentUser != null) {
            ProfileImageUtils.loadUserCatProfileImage(currentUser.getUid(), cat_in_circle, 
                new ProfileImageUtils.OnProfileImageLoadedListener() {
                    @Override
                    public void onImageLoaded(boolean success, String source) {
                        Log.d("MeowSpace_Screen", "Initial cat profile image loaded from: " + source);
                    }
                    
                    @Override
                    public void onImageLoadFailed() {
                        Log.d("MeowSpace_Screen", "No initial cat profile image found, keeping default");
                    }
                });
        }
    }
    
    private void setupUserProfileSync() {
        // Create and store the listener reference
        userProfileListener = new UserProfileSyncManager.UserProfileUpdateListener() {
            @Override
            public void onUserProfileUpdated(String userId, String displayName, String imageData, String imageUrl) {
                Log.d("MeowSpace_Screen", "Received real-time user profile update: " + userId + " - " + displayName);
                runOnUiThread(() -> {
                    // Update all visible posts for this user
                    updatePostProfileImages(userId, imageData, imageUrl);
                });
            }
            
            @Override
            public void onUserProfileRemoved(String userId) {
                Log.d("MeowSpace_Screen", "User profile removed: " + userId);
                runOnUiThread(() -> {
                    // Reset to default images for this user
                    updatePostProfileImages(userId, null, null);
                });
            }
        };
        
        // Register for real-time user profile updates
        UserProfileSyncManager.getInstance().addListener(userProfileListener);
        
        Log.d("MeowSpace_Screen", "User profile sync listener registered");
    }
    
    /**
     * Update profile images for all visible posts by a specific user
     */
    private void updatePostProfileImages(String userId, String imageData, String imageUrl) {
        try {
            // Find all post views for this user and update their profile images
            for (int i = 0; i < postContainer.getChildCount(); i++) {
                View postView = postContainer.getChildAt(i);
                if (postView != null) {
                    // Find the profile image view in the post
                    ImageView profileImageView = postView.findViewWithTag("post_user_profile_" + userId);
                    if (profileImageView != null) {
                        Log.d("MeowSpace_Screen", "Updating profile image for user " + userId + " in post " + i);
                        UserProfileSyncManager.loadUserProfileImage(userId, imageData, imageUrl, profileImageView);
                    }
                }
            }
        } catch (Exception e) {
            Log.e("MeowSpace_Screen", "Error updating post profile images for user: " + userId, e);
        }
    }
    
    /**
     * Refresh all visible user profiles when returning to the screen
     */
    private void refreshAllVisibleUserProfiles() {
        try {
            for (int i = 0; i < postContainer.getChildCount(); i++) {
                View postView = postContainer.getChildAt(i);
                if (postView != null) {
                    // Extract userId from the view tag or data
                    Object postData = postView.getTag();
                    if (postData instanceof Post) {
                        Post post = (Post) postData;
                        String userId = post.getUserId();
                        if (userId != null && !userId.isEmpty()) {
                            // Refresh profile for this user
                            UserProfileSyncManager.getInstance().refreshUserProfile(userId);
                        }
                    }
                }
            }
            Log.d("MeowSpace_Screen", "Refreshed all visible user profiles");
        } catch (Exception e) {
            Log.e("MeowSpace_Screen", "Error refreshing visible user profiles", e);
        }
    }

    private void navigateTo(Class<?> activityClass) {
        Intent intent = new Intent(this, activityClass);
        startActivity(intent);
        if (activityClass == ExploreScreen.class) finish();
    }

    private void startAddPostActivity() {
        Intent intent = new Intent(this, AddPostActivity.class);
        startActivityForResult(intent, ADD_POST_REQUEST_CODE);
    }

    private void setupSearchFunctionality() {
        search_icon.setOnClickListener(v -> performSearch());
        search_input.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (s.length() > 0) {
                    performSearch();
                } else {
                    hideSearchResults();
                    // If we were filtering by a user, clear the filter when search is cleared
                    if (currentSearchUserId != null) {
                        clearSearchFilter();
                    } else {
                        loadPostsFromFirebase();
                    }
                }
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });
        
        // Hide search results when clicking outside
        findViewById(R.id.main).setOnClickListener(v -> hideSearchResults());
        
        // Add long press on search icon to clear filter
        search_icon.setOnLongClickListener(v -> {
            if (currentSearchUserId != null) {
                clearSearchFilter();
                return true;
            }
            return false;
        });
    }

    private void performSearch() {
        String searchQuery = search_input.getText().toString().trim();
        if (!searchQuery.isEmpty()) {
            firebaseHelper.searchUsers(searchQuery, new FirebaseHelper.OnUsersSearchListener() {
                @Override
                public void onUsersSearchSuccess(List<User> users) {
                    runOnUiThread(() -> {
                        currentSearchResults = users;
                        searchResultAdapter.updateSearchResults(users);
                        
                        if (users.isEmpty()) {
                            showNoResults();
                        } else {
                            showSearchResults();
                        }
                    });
                }

                @Override
                public void onUsersSearchFailure(String error) {
                    runOnUiThread(() -> {
                        Toast.makeText(MeowSpace_Screen.this, "Search failed: " + error, Toast.LENGTH_SHORT).show();
                        hideSearchResults();
                    });
                }
            });
        } else {
            hideSearchResults();
        }
    }
    
    private void showSearchResults() {
        searchResultsCard.setVisibility(View.VISIBLE);
        noResultsText.setVisibility(View.GONE);
    }
    
    private void showNoResults() {
        searchResultsCard.setVisibility(View.VISIBLE);
        noResultsText.setVisibility(View.VISIBLE);
    }
    
    private void hideSearchResults() {
        searchResultsCard.setVisibility(View.GONE);
        noResultsText.setVisibility(View.GONE);
    }
    
    private void onUserSelected(User user) {
        // Hide search results
        hideSearchResults();
        
        // Clear search input
        search_input.setText("");
        
        // Store the selected user ID for filtering posts
        currentSearchUserId = user.getUid();
        
        // Show a toast with the selected user
        Toast.makeText(this, "Showing posts by: " + user.getUsername(), Toast.LENGTH_SHORT).show();
        
        // Load posts by the selected user
        loadPostsByUser(user.getUid());
    }
    
    private void clearSearchFilter() {
        currentSearchUserId = null;
        loadPostsFromFirebase();
        Toast.makeText(this, "Showing all posts", Toast.LENGTH_SHORT).show();
    }

    private void loadPostsFromFirebase() {
        // If a user is selected, load their posts only
        if (currentSearchUserId != null) {
            loadPostsByUser(currentSearchUserId);
            return;
        }
        
        firebaseHelper.loadPosts(new FirebaseHelper.OnPostsLoadListener() {
            @Override
            public void onPostsLoadSuccess(List<Post> posts) {
                runOnUiThread(() -> {
                    postContainer.removeAllViews();
                    // Clear cache to ensure fresh username lookups
                    usernameCache.clear();
                    for (Post post : posts) {
                        addPostFromFirebase(post);
                    }
                    
                    // After posts are loaded, scroll to the target post if needed
                    if (scrollToPostIdAfterLoad != null) {
                        Log.d("MeowSpace_Screen", "Posts loaded, attempting to scroll to: " + scrollToPostIdAfterLoad);
                        // Add a small delay to ensure views are properly laid out
                        postContainer.post(() -> {
                            scrollToPost(scrollToPostIdAfterLoad);
                            scrollToPostIdAfterLoad = null;
                            notificationTypeAfterLoad = null;
                        });
                    }
                });
            }
            
            @Override
            public void onPostsLoadFailure(String error) {
                runOnUiThread(() -> 
                    Toast.makeText(MeowSpace_Screen.this, "Failed to load posts: " + error, Toast.LENGTH_SHORT).show()
                );
            }
        });
    }
    
    private void loadPostsByUser(String userId) {
        firebaseHelper.loadPostsByUser(userId, new FirebaseHelper.OnPostsLoadListener() {
            @Override
            public void onPostsLoadSuccess(List<Post> posts) {
                runOnUiThread(() -> {
                    postContainer.removeAllViews();
                    // Clear cache to ensure fresh username lookups
                    usernameCache.clear();
                    for (Post post : posts) {
                        addPostFromFirebase(post);
                    }
                    
                    // After posts are loaded, scroll to the target post if needed
                    if (scrollToPostIdAfterLoad != null) {
                        Log.d("MeowSpace_Screen", "Posts loaded, attempting to scroll to: " + scrollToPostIdAfterLoad);
                        // Add a small delay to ensure views are properly laid out
                        postContainer.post(() -> {
                            scrollToPost(scrollToPostIdAfterLoad);
                            scrollToPostIdAfterLoad = null;
                            notificationTypeAfterLoad = null;
                        });
                    }
                });
            }
            
            @Override
            public void onPostsLoadFailure(String error) {
                runOnUiThread(() -> 
                    Toast.makeText(MeowSpace_Screen.this, "Failed to load posts: " + error, Toast.LENGTH_SHORT).show()
                );
            }
        });
    }

    private void addPostFromFirebase(Post post) {
        View postView = LayoutInflater.from(this).inflate(R.layout.post_item_layout, postContainer, false);
        
        // Get view references
        TextView username = postView.findViewById(R.id.post_username);
        TextView timestamp = postView.findViewById(R.id.post_timestamp);
        TextView caption = postView.findViewById(R.id.post_caption);
        ImageView postImage = postView.findViewById(R.id.post_image);
        ImageView userProfileImage = postView.findViewById(R.id.post_user_profile);
        LinearLayout locationContainer = postView.findViewById(R.id.post_location_container);
        TextView location = postView.findViewById(R.id.post_location);
        LinearLayout tagsContainer = postView.findViewById(R.id.post_tags_container);
        TextView tags = postView.findViewById(R.id.post_tags);
        
        // Set basic post data
        String displayUsername = post.getUsername();
        String userEmail = post.getUserEmail();
        
        // Debug logging
        Log.d("MeowSpace_Screen", "Post username: " + displayUsername);
        Log.d("MeowSpace_Screen", "Post userEmail: " + userEmail);
        
        // If username is null/empty or looks like an email, try to get the actual username
        if (displayUsername == null || displayUsername.isEmpty() || displayUsername.contains("@")) {
            // Try to get username from user data using email
            if (userEmail != null && !userEmail.isEmpty()) {
                fetchUsernameFromEmail(userEmail, username);
            } else {
                username.setText("Unknown User");
            }
        } else {
            username.setText(displayUsername);
        }
        
        timestamp.setText(post.getTimestamp() != null ? formatTimestamp(post.getTimestamp()) : "Just now");
        caption.setText(post.getCaption());
        
        // Set location
        if (post.getLocation() != null && !post.getLocation().isEmpty()) {
            locationContainer.setVisibility(View.VISIBLE);
            location.setText("📍 " + post.getLocation());
        } else {
            locationContainer.setVisibility(View.GONE);
        }
        
        // Set tags
        if (post.getTags() != null && !post.getTags().isEmpty()) {
            tagsContainer.setVisibility(View.VISIBLE);
            tags.setText(String.join(" ", post.getTags()));
        } else {
            tagsContainer.setVisibility(View.GONE);
        }
        
        // Load post image
        loadPostImage(post, postImage);
        
        // Load user profile image
        Log.d("MeowSpace_Screen", "🔍 About to load profile image for post:");
        Log.d("MeowSpace_Screen", "   - Post userId: " + post.getUserId());
        Log.d("MeowSpace_Screen", "   - Post username: " + post.getUsername());
        Log.d("MeowSpace_Screen", "   - Post userEmail: " + post.getUserEmail());
        Log.d("MeowSpace_Screen", "   - Profile ImageView found: " + (userProfileImage != null));
        
        // CRITICAL TEST: Check if userId is actually available
        String userId = post.getUserId();
        if (userId == null || userId.isEmpty()) {
            Log.e("MeowSpace_Screen", "❌ CRITICAL: Post has no userId! This is why profile images aren't loading!");
            Log.e("MeowSpace_Screen", "   - Post object: " + post.toString());
            Log.e("MeowSpace_Screen", "   - Will use default image");
        } else {
            Log.d("MeowSpace_Screen", "✅ Post has valid userId: " + userId);
            
            // EMERGENCY DEBUG: Check what's actually in Firestore
            debugUserData(userId);
            
            // AGGRESSIVE TEST: Try to load profile image directly
            Log.d("MeowSpace_Screen", "🧪 TESTING: Attempting direct profile image load for user: " + userId);
            
            // Test 1: Try to load from parent_profiles directly
            FirebaseFirestore.getInstance().collection("parent_profiles").document(userId)
                .get()
                .addOnSuccessListener(doc -> {
                    if (doc.exists()) {
                        String imageData = doc.getString("imageData");
                        String name = doc.getString("name");
                        Log.d("MeowSpace_Screen", "🧪 TEST: parent_profiles document exists for " + userId);
                        Log.d("MeowSpace_Screen", "   - Name: " + name);
                        Log.d("MeowSpace_Screen", "   - Has imageData: " + (imageData != null && !imageData.isEmpty()));
                        if (imageData != null && !imageData.isEmpty()) {
                            Log.d("MeowSpace_Screen", "   - ImageData length: " + imageData.length());
                        }
                    } else {
                        Log.d("MeowSpace_Screen", "🧪 TEST: No parent_profiles document for " + userId);
                    }
                })
                .addOnFailureListener(e -> {
                    Log.e("MeowSpace_Screen", "🧪 TEST: Error checking parent_profiles: " + e.getMessage());
                });
            
            // Test 2: Try to load from users collection directly
            FirebaseFirestore.getInstance().collection("users").document(userId)
                .get()
                .addOnSuccessListener(doc -> {
                    if (doc.exists()) {
                        String imageData = doc.getString("profileImageData");
                        String userUsername = doc.getString("username");
                        Log.d("MeowSpace_Screen", "🧪 TEST: users document exists for " + userId);
                        Log.d("MeowSpace_Screen", "   - Username: " + userUsername);
                        Log.d("MeowSpace_Screen", "   - Has profileImageData: " + (imageData != null && !imageData.isEmpty()));
                        if (imageData != null && !imageData.isEmpty()) {
                            Log.d("MeowSpace_Screen", "   - ProfileImageData length: " + imageData.length());
                        }
                    } else {
                        Log.d("MeowSpace_Screen", "🧪 TEST: No users document for " + userId);
                    }
                })
                .addOnFailureListener(e -> {
                    Log.e("MeowSpace_Screen", "🧪 TEST: Error checking users: " + e.getMessage());
                });
        }
        
        // EMERGENCY FIX: Try multiple approaches to load profile image
        loadUserProfileImage(post, userProfileImage);
        
        // Also try direct loading as backup
        if (userId != null && !userId.isEmpty()) {
            // Try direct Firestore access as emergency fallback
            FirebaseFirestore.getInstance().collection("parent_profiles").document(userId)
                .get()
                .addOnSuccessListener(doc -> {
                    if (doc.exists()) {
                        String imageData = doc.getString("imageData");
                        if (imageData != null && !imageData.isEmpty()) {
                            Log.d("MeowSpace_Screen", "🚨 EMERGENCY FIX: Found imageData in parent_profiles, loading directly");
                            try {
                                byte[] imageBytes = android.util.Base64.decode(imageData, android.util.Base64.DEFAULT);
                                android.graphics.Bitmap bitmap = android.graphics.BitmapFactory.decodeByteArray(imageBytes, 0, imageBytes.length);
                                if (bitmap != null) {
                                    runOnUiThread(() -> {
                                        userProfileImage.setImageBitmap(bitmap);
                                        ProfileImageUtils.applyCircularStyling(userProfileImage);
                                        Log.d("MeowSpace_Screen", "🚨 EMERGENCY FIX: Successfully loaded profile image directly");
                                    });
                                }
                            } catch (Exception e) {
                                Log.e("MeowSpace_Screen", "🚨 EMERGENCY FIX: Error loading image: " + e.getMessage());
                            }
                        }
                    }
                });
            
            // Try users collection as backup
            FirebaseFirestore.getInstance().collection("users").document(userId)
                .get()
                .addOnSuccessListener(doc -> {
                    if (doc.exists()) {
                        String imageData = doc.getString("profileImageData");
                        if (imageData != null && !imageData.isEmpty()) {
                            Log.d("MeowSpace_Screen", "🚨 EMERGENCY FIX: Found profileImageData in users, loading directly");
                            try {
                                byte[] imageBytes = android.util.Base64.decode(imageData, android.util.Base64.DEFAULT);
                                android.graphics.Bitmap bitmap = android.graphics.BitmapFactory.decodeByteArray(imageBytes, 0, imageBytes.length);
                                if (bitmap != null) {
                                    runOnUiThread(() -> {
                                        userProfileImage.setImageBitmap(bitmap);
                                        ProfileImageUtils.applyCircularStyling(userProfileImage);
                                        Log.d("MeowSpace_Screen", "🚨 EMERGENCY FIX: Successfully loaded profile image from users");
                                    });
                                }
                            } catch (Exception e) {
                                Log.e("MeowSpace_Screen", "🚨 EMERGENCY FIX: Error loading image from users: " + e.getMessage());
                            }
                        }
                    }
                });
        }
        
        // Setup action buttons
        setupPostActionButtons(postView, post);
        
        // Store post object as tag for scroll functionality
        postView.setTag(post);
        
        postContainer.addView(postView);
    }
    
    private void loadPostImage(Post post, ImageView postImage) {
        if (post.getImageData() != null && !post.getImageData().isEmpty()) {
            try {
                byte[] imageBytes = Base64.decode(post.getImageData(), Base64.DEFAULT);
                Bitmap bitmap = BitmapFactory.decodeByteArray(imageBytes, 0, imageBytes.length);
                postImage.setImageBitmap(bitmap != null ? bitmap : getDefaultImage());
            } catch (Exception e) {
                postImage.setImageResource(R.drawable.post_background);
            }
        } else if (post.getImageUrl() != null && !post.getImageUrl().isEmpty()) {
            Glide.with(this)
                    .load(post.getImageUrl())
                    .placeholder(R.drawable.post_background)
                    .error(R.drawable.post_background)
                    .into(postImage);
        } else {
            postImage.setImageResource(R.drawable.post_background);
        }
    }
    
    private Bitmap getDefaultImage() {
        return BitmapFactory.decodeResource(getResources(), R.drawable.post_background);
    }
    
    private void loadUserProfileImage(Post post, ImageView userProfileImage) {
        String userId = post.getUserId();
        if (userId == null || userId.isEmpty()) {
            Log.d("MeowSpace_Screen", "No userId found for post, using default profile image");
            return; // Keep default image
        }
        
        Log.d("MeowSpace_Screen", "🔍 Loading profile image for user: " + userId);
        
        // DEBUG: Test profile visibility
        UserProfileSyncManager.getInstance().debugProfileVisibility(userId);
        
        // DEBUG: Test current user for comparison
        FirebaseAuth auth = FirebaseAuth.getInstance();
        FirebaseUser currentUser = auth.getCurrentUser();
        if (currentUser != null && !currentUser.getUid().equals(userId)) {
            Log.d("MeowSpace_Screen", "🐛 DEBUG: Current user is " + currentUser.getUid() + ", trying to load profile for " + userId);
            UserProfileSyncManager.getInstance().debugProfileVisibility(currentUser.getUid());
        }
        
        // Use comprehensive profile image loading utility
        ProfileImageUtils.loadUserProfileImage(userId, userProfileImage, new ProfileImageUtils.OnProfileImageLoadedListener() {
            @Override
            public void onImageLoaded(boolean success, String source) {
                Log.d("MeowSpace_Screen", "Profile image loaded successfully from: " + source);
            }
            
            @Override
            public void onImageLoadFailed() {
                Log.d("MeowSpace_Screen", "No profile image found for user, keeping default");
            }
        });
        
        // Start listening for real-time updates for this user
        UserProfileSyncManager.getInstance().startListeningForUser(userId);
    }
    
    private void loadProfileImageFromBase64(ImageView imageView, String base64Data) {
        try {
            Bitmap bitmap = ImageUtils.base64ToBitmap(base64Data);
            if (bitmap != null) {
                imageView.setImageBitmap(bitmap);
                
                // Apply consistent circular styling
                ProfileImageUtils.applyCircularStyling(imageView);
                
                Log.d("MeowSpace_Screen", "Profile image loaded successfully from base64 with circular styling");
            } else {
                Log.e("MeowSpace_Screen", "Failed to convert base64 to bitmap for profile image");
            }
        } catch (Exception e) {
            Log.e("MeowSpace_Screen", "Error loading profile image from base64", e);
        }
    }
    
    private void loadProfileImageFromUrl(ImageView imageView, String imageUrl) {
        try {
            Glide.with(this)
                .load(imageUrl)
                .into(imageView);
            
            // Apply consistent circular styling
            ProfileImageUtils.applyCircularStyling(imageView);
            
            Log.d("MeowSpace_Screen", "Profile image loaded successfully from URL with circular styling");
        } catch (Exception e) {
            Log.e("MeowSpace_Screen", "Error loading profile image from URL", e);
        }
    }
    
    private String formatTimestamp(Timestamp timestamp) {
        if (timestamp == null) return "Just now";
        
        long timeDiff = System.currentTimeMillis() - timestamp.toDate().getTime();
        long minutes = timeDiff / (1000 * 60);
        long hours = minutes / 60;
        long days = hours / 24;
        
        if (days > 0) return days + " day" + (days > 1 ? "s" : "") + " ago";
        if (hours > 0) return hours + " hour" + (hours > 1 ? "s" : "") + " ago";
        if (minutes > 0) return minutes + " minute" + (minutes > 1 ? "s" : "") + " ago";
        return "Just now";
    }
    
    private void fetchUsernameFromEmail(String email, TextView usernameTextView) {
        // Check cache first
        if (usernameCache.containsKey(email)) {
            String cachedUsername = usernameCache.get(email);
            usernameTextView.setText(cachedUsername);
            Log.d("MeowSpace_Screen", "Using cached username for " + email + ": " + cachedUsername);
            return;
        }
        
        Log.d("MeowSpace_Screen", "Looking up username for email: " + email);
        
        // First try the "users" collection (AuthHelper users)
        FirebaseFirestore.getInstance()
                .collection("users")
                .whereEqualTo("email", email)
                .get()
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful() && !task.getResult().isEmpty()) {
                        // Found user in "users" collection
                        DocumentSnapshot document = task.getResult().getDocuments().get(0);
                        String username = document.getString("username");
                        Log.d("MeowSpace_Screen", "Found user in 'users' collection: " + document.getData());
                        
                        if (username != null && !username.isEmpty()) {
                            usernameCache.put(email, username);
                            runOnUiThread(() -> usernameTextView.setText(username));
                            Log.d("MeowSpace_Screen", "Found username for email " + email + ": " + username);
                            return;
                        }
                    }
                    
                    // If not found in "users" collection, try "UserAccounts" collection
                    FirebaseFirestore.getInstance()
                            .collection("UserAccounts")
                            .whereEqualTo("email", email)
                            .get()
                            .addOnCompleteListener(userAccountsTask -> {
                                if (userAccountsTask.isSuccessful() && !userAccountsTask.getResult().isEmpty()) {
                                    // Found user in "UserAccounts" collection
                                    DocumentSnapshot document = userAccountsTask.getResult().getDocuments().get(0);
                                    String username = document.getString("username");
                                    Log.d("MeowSpace_Screen", "Found user in 'UserAccounts' collection: " + document.getData());
                                    
                                    if (username != null && !username.isEmpty()) {
                                        usernameCache.put(email, username);
                                        runOnUiThread(() -> usernameTextView.setText(username));
                                        Log.d("MeowSpace_Screen", "Found username for email " + email + ": " + username);
                                        return;
                                    }
                                }
                                
                                // If still not found, use fallback
                                String fallbackUsername = extractUsernameFromEmail(email);
                                usernameCache.put(email, fallbackUsername);
                                runOnUiThread(() -> usernameTextView.setText(fallbackUsername));
                                Log.d("MeowSpace_Screen", "No user found in either collection, using fallback: " + fallbackUsername);
                            });
                });
    }
    
    private String extractUsernameFromEmail(String email) {
        if (email != null && email.contains("@")) {
            return email.substring(0, email.indexOf("@"));
        }
        return email != null ? email : "Unknown User";
    }

    private void loadNotificationCount() {
        com.google.firebase.auth.FirebaseUser currentUser = authHelper.getCurrentUser();
        if (currentUser != null) {
            Log.d("MeowSpace_Screen", "Loading notification count for user: " + currentUser.getUid());
            firebaseHelper.getUnreadNotificationCount(currentUser.getUid(), new FirebaseHelper.OnNotificationCountListener() {
                @Override
                public void onNotificationCountSuccess(int count) {
                    Log.d("MeowSpace_Screen", "Notification count loaded: " + count);
                    runOnUiThread(() -> updateNotificationBadge(count));
                }

                @Override
                public void onNotificationCountFailure(String error) {
                    Log.e("MeowSpace_Screen", "Failed to load notification count: " + error);
                }
            });
        } else {
            Log.d("MeowSpace_Screen", "No current user, cannot load notification count");
        }
    }

    private void updateNotificationBadge(int count) {
        Log.d("MeowSpace_Screen", "Updating notification badge with count: " + count);
        if (count > 0) {
            notificationBadge.setVisibility(View.VISIBLE);
            notificationBadge.setText(String.valueOf(count));
            Log.d("MeowSpace_Screen", "Notification badge set to visible with count: " + count);
        } else {
            notificationBadge.setVisibility(View.GONE);
            Log.d("MeowSpace_Screen", "Notification badge set to gone");
        }
    }

    public void createLikeNotification(Post post) {
        com.google.firebase.auth.FirebaseUser currentUser = authHelper.getCurrentUser();
        Log.d("MeowSpace_Screen", "Creating like notification for post: " + post.getId());
        if (currentUser != null && !currentUser.getUid().equals(post.getUserId())) {
            // Get current user's username
            authHelper.getUserData(currentUser.getUid(), new AuthHelper.OnUserDataListener() {
                @Override
                public void onUserDataSuccess(User user) {
                    String username = user.getUsername();
                    if (username == null || username.isEmpty()) {
                        username = extractUsernameFromEmail(currentUser.getEmail());
                    }
                    
                    Notification notification = new Notification(
                        post.getId(),
                        post.getUserId(),
                        post.getUserEmail(),
                        currentUser.getUid(),
                        currentUser.getEmail(),
                        username,
                        "like",
                        null
                    );
                    
                    firebaseHelper.createNotification(notification, new FirebaseHelper.OnNotificationSaveListener() {
                        @Override
                        public void onNotificationSaveSuccess(Notification savedNotification) {
                            Log.d("MeowSpace_Screen", "Like notification created successfully with ID: " + savedNotification.getId());
                            // Refresh notification count after creating notification
                            loadNotificationCount();
                        }

                        @Override
                        public void onNotificationSaveFailure(String error) {
                            Log.e("MeowSpace_Screen", "Failed to create like notification: " + error);
                        }
                    });
                }

                @Override
                public void onUserDataFailure(String error) {
                    Log.e("MeowSpace_Screen", "Failed to get user data for notification: " + error);
                }
            });
        }
    }

    public void createCommentNotification(Post post, String commentText) {
        com.google.firebase.auth.FirebaseUser currentUser = authHelper.getCurrentUser();
        Log.d("MeowSpace_Screen", "Creating comment notification for post: " + post.getId() + " with comment: " + commentText);
        if (currentUser != null && !currentUser.getUid().equals(post.getUserId())) {
            // Get current user's username
            authHelper.getUserData(currentUser.getUid(), new AuthHelper.OnUserDataListener() {
                @Override
                public void onUserDataSuccess(User user) {
                    String username = user.getUsername();
                    if (username == null || username.isEmpty()) {
                        username = extractUsernameFromEmail(currentUser.getEmail());
                    }
                    
                    Notification notification = new Notification(
                        post.getId(),
                        post.getUserId(),
                        post.getUserEmail(),
                        currentUser.getUid(),
                        currentUser.getEmail(),
                        username,
                        "comment",
                        commentText
                    );
                    
                    firebaseHelper.createNotification(notification, new FirebaseHelper.OnNotificationSaveListener() {
                        @Override
                        public void onNotificationSaveSuccess(Notification savedNotification) {
                            Log.d("MeowSpace_Screen", "Comment notification created successfully with ID: " + savedNotification.getId());
                            // Refresh notification count after creating notification
                            loadNotificationCount();
                        }

                        @Override
                        public void onNotificationSaveFailure(String error) {
                            Log.e("MeowSpace_Screen", "Failed to create comment notification: " + error);
                        }
                    });
                }

                @Override
                public void onUserDataFailure(String error) {
                    Log.e("MeowSpace_Screen", "Failed to get user data for notification: " + error);
                }
            });
        }
    }

    private void setupPostActionButtons(View postView, Post post) {
        // Like button functionality
        View likeButton = postView.findViewById(R.id.post_like_button);
        ImageView likeIcon = postView.findViewById(R.id.like_icon);
        TextView likeText = postView.findViewById(R.id.like_text);
        
        // Debug: Check if post ID is available
        Log.d("MeowSpace_Screen", "Setting up buttons for post ID: " + post.getId());
        
        // Load like count and check if current user has liked this post
        com.google.firebase.auth.FirebaseUser currentUser = authHelper.getCurrentUser();
        if (currentUser != null && post.getId() != null) {
            loadLikeCount(post.getId(), likeText);
            checkUserLikeStatus(post.getId(), currentUser.getUid(), likeIcon, likeText);
        }
        
        likeButton.setOnClickListener(v -> {
            Log.d("MeowSpace_Screen", "Like button clicked for post: " + post.getUsername());
            Toast.makeText(this, "Like button clicked!", Toast.LENGTH_SHORT).show();
            if (currentUser != null && post.getId() != null) {
                handleLikeClick(post, currentUser, likeIcon, likeText);
            } else {
                Toast.makeText(this, "Cannot like post - missing data", Toast.LENGTH_SHORT).show();
            }
        });
        
        // Comment button functionality
        postView.findViewById(R.id.post_comment_button).setOnClickListener(v -> {
            showCommentDialog(post);
        });
        
        // More options
        postView.findViewById(R.id.post_more_options).setOnClickListener(v -> 
            Toast.makeText(this, "More options for post by " + post.getUsername(), Toast.LENGTH_SHORT).show()
        );
        
        // Load comments for this post
        loadCommentsForPost(post, postView);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        
        if (requestCode == ADD_POST_REQUEST_CODE && resultCode == RESULT_OK && 
            data != null && data.getBooleanExtra("postCreated", false)) {
            Toast.makeText(this, "Post created successfully!", Toast.LENGTH_SHORT).show();
            loadPostsFromFirebase();
        }
    }

    private void loadLikeCount(String postId, TextView likeText) {
        firebaseHelper.getLikeCount(postId, new FirebaseHelper.OnLikeCountListener() {
            @Override
            public void onLikeCountSuccess(int count) {
                runOnUiThread(() -> {
                    String currentText = likeText.getText().toString();
                    if (currentText.contains("(")) {
                        likeText.setText(currentText.substring(0, currentText.indexOf("(")) + "(" + count + ")");
                    } else {
                        likeText.setText("Like (" + count + ")");
                    }
                });
            }

            @Override
            public void onLikeCountFailure(String error) {
                Log.e("MeowSpace_Screen", "Failed to load like count: " + error);
            }
        });
    }

    private void checkUserLikeStatus(String postId, String userId, ImageView likeIcon, TextView likeText) {
        firebaseHelper.checkIfUserLiked(postId, userId, new FirebaseHelper.OnLikeCheckListener() {
            @Override
            public void onLikeCheckSuccess(boolean isLiked) {
                runOnUiThread(() -> updateLikeButtonAppearance(likeIcon, likeText, isLiked));
            }

            @Override
            public void onLikeCheckFailure(String error) {
                Log.e("MeowSpace_Screen", "Failed to check like status: " + error);
            }
        });
    }

    private void handleLikeClick(Post post, com.google.firebase.auth.FirebaseUser currentUser, ImageView likeIcon, TextView likeText) {
        Log.d("MeowSpace_Screen", "Handling like click for post ID: " + post.getId());
        firebaseHelper.checkIfUserLiked(post.getId(), currentUser.getUid(), new FirebaseHelper.OnLikeCheckListener() {
            @Override
            public void onLikeCheckSuccess(boolean isLiked) {
                if (isLiked) {
                    // User has already liked, so unlike
                    firebaseHelper.removeLike(post.getId(), currentUser.getUid(), new FirebaseHelper.OnLikeDeleteListener() {
                        @Override
                        public void onLikeDeleteSuccess() {
                            runOnUiThread(() -> {
                                updateLikeButtonAppearance(likeIcon, likeText, false);
                                loadLikeCount(post.getId(), likeText);
                                Toast.makeText(MeowSpace_Screen.this, "Unliked post by " + post.getUsername(), Toast.LENGTH_SHORT).show();
                            });
                        }

                        @Override
                        public void onLikeDeleteFailure(String error) {
                            Log.e("MeowSpace_Screen", "Failed to remove like: " + error);
                        }
                    });
                } else {
                    // User hasn't liked, so like
                    authHelper.getUserData(currentUser.getUid(), new AuthHelper.OnUserDataListener() {
                        @Override
                        public void onUserDataSuccess(User user) {
                            String username = user.getUsername();
                            if (username == null || username.isEmpty()) {
                                username = extractUsernameFromEmail(currentUser.getEmail());
                            }
                            
                            Like like = new Like(
                                post.getId(),
                                currentUser.getUid(),
                                currentUser.getEmail(),
                                username
                            );
                            
                            firebaseHelper.addLike(like, new FirebaseHelper.OnLikeSaveListener() {
                                @Override
                                public void onLikeSaveSuccess(Like savedLike) {
                                    runOnUiThread(() -> {
                                        updateLikeButtonAppearance(likeIcon, likeText, true);
                                        loadLikeCount(post.getId(), likeText);
                                        createLikeNotification(post);
                                        Toast.makeText(MeowSpace_Screen.this, "Liked post by " + post.getUsername(), Toast.LENGTH_SHORT).show();
                                    });
                                }

                                @Override
                                public void onLikeSaveFailure(String error) {
                                    Log.e("MeowSpace_Screen", "Failed to add like: " + error);
                                }
                            });
                        }

                        @Override
                        public void onUserDataFailure(String error) {
                            Log.e("MeowSpace_Screen", "Failed to get user data for like: " + error);
                        }
                    });
                }
            }

            @Override
            public void onLikeCheckFailure(String error) {
                Log.e("MeowSpace_Screen", "Failed to check like status: " + error);
            }
        });
    }

    private void updateLikeButtonAppearance(ImageView likeIcon, TextView likeText, boolean isLiked) {
        if (isLiked) {
            likeIcon.setImageResource(R.drawable.ic_like_filled);
            likeText.setTextColor(getResources().getColor(android.R.color.holo_red_light));
        } else {
            likeIcon.setImageResource(R.drawable.ic_like);
            likeText.setTextColor(getResources().getColor(android.R.color.darker_gray));
        }
    }

    private void showCommentDialog(Post post) {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        LayoutInflater inflater = getLayoutInflater();
        View dialogView = inflater.inflate(R.layout.comment_dialog, null);
        
        EditText commentInput = dialogView.findViewById(R.id.comment_input);
        Button cancelButton = dialogView.findViewById(R.id.cancel_button);
        Button sendButton = dialogView.findViewById(R.id.send_button);
        
        AlertDialog dialog = builder.setView(dialogView).create();
        
        cancelButton.setOnClickListener(v -> dialog.dismiss());
        
        sendButton.setOnClickListener(v -> {
            String commentText = commentInput.getText().toString().trim();
            if (!commentText.isEmpty()) {
                addCommentToPost(post, commentText);
                dialog.dismiss();
            } else {
                Toast.makeText(this, "Please enter a comment", Toast.LENGTH_SHORT).show();
            }
        });
        
        dialog.show();
    }

    private void addCommentToPost(Post post, String commentText) {
        com.google.firebase.auth.FirebaseUser currentUser = authHelper.getCurrentUser();
        if (currentUser != null) {
            // Get current user's username
            authHelper.getUserData(currentUser.getUid(), new AuthHelper.OnUserDataListener() {
                @Override
                public void onUserDataSuccess(User user) {
                    String username = user.getUsername();
                    if (username == null || username.isEmpty()) {
                        username = extractUsernameFromEmail(currentUser.getEmail());
                    }
                    
                    Comment comment = new Comment(
                        post.getId(),
                        currentUser.getUid(),
                        currentUser.getEmail(),
                        username,
                        commentText
                    );
                    
                    firebaseHelper.addComment(comment, new FirebaseHelper.OnCommentSaveListener() {
                        @Override
                        public void onCommentSaveSuccess(Comment savedComment) {
                            // Create notification for the post owner
                            createCommentNotification(post, commentText);
                            
                            // Refresh comments for this post
                            loadCommentsForPost(post, null);
                            
                            Toast.makeText(MeowSpace_Screen.this, "Comment added successfully", Toast.LENGTH_SHORT).show();
                        }

                        @Override
                        public void onCommentSaveFailure(String error) {
                            Toast.makeText(MeowSpace_Screen.this, "Failed to add comment: " + error, Toast.LENGTH_SHORT).show();
                        }
                    });
                }

                @Override
                public void onUserDataFailure(String error) {
                    Toast.makeText(MeowSpace_Screen.this, "Failed to get user data: " + error, Toast.LENGTH_SHORT).show();
                }
            });
        }
    }

    private void loadCommentsForPost(Post post, View postView) {
        firebaseHelper.loadCommentsForPost(post.getId(), new FirebaseHelper.OnCommentsLoadListener() {
            @Override
            public void onCommentsLoadSuccess(List<Comment> comments) {
                postComments.put(post.getId(), comments);
                
                if (postView != null) {
                    runOnUiThread(() -> {
                        LinearLayout commentsContainer = postView.findViewById(R.id.comments_container);
                        LinearLayout commentsList = postView.findViewById(R.id.comments_list);
                        TextView commentsHeader = postView.findViewById(R.id.comments_header);
                        
                        commentsList.removeAllViews();
                        
                        if (comments.isEmpty()) {
                            commentsContainer.setVisibility(View.GONE);
                        } else {
                            commentsContainer.setVisibility(View.VISIBLE);
                            commentsHeader.setText(comments.size() + " Comment" + (comments.size() == 1 ? "" : "s"));
                            
                            for (Comment comment : comments) {
                                addCommentView(comment, commentsList);
                            }
                        }
                    });
                }
            }

            @Override
            public void onCommentsLoadFailure(String error) {
                Log.e("MeowSpace_Screen", "Failed to load comments: " + error);
            }
        });
    }

    private void addCommentView(Comment comment, LinearLayout commentsList) {
        View commentView = LayoutInflater.from(this).inflate(R.layout.comment_item, commentsList, false);
        
        TextView usernameText = commentView.findViewById(R.id.comment_username);
        TextView timestampText = commentView.findViewById(R.id.comment_timestamp);
        TextView commentText = commentView.findViewById(R.id.comment_text);
        ImageView commentUserProfile = commentView.findViewById(R.id.comment_user_profile);
        
        usernameText.setText(comment.getUsername());
        timestampText.setText(formatTimestamp(comment.getTimestamp()));
        commentText.setText(comment.getCommentText());
        
        // Load the commenter's profile picture (PUBLIC ACCESS)
        String commentUserId = comment.getUserId();
        if (commentUserId != null && !commentUserId.isEmpty()) {
            Log.d("MeowSpace_Screen", "Loading profile image for comment author: " + commentUserId);
            
            // Apply circular styling immediately
            ProfileImageUtils.applyCircularStyling(commentUserProfile);
            
            // Load actual profile picture
            ProfileImageUtils.loadUserProfileImage(commentUserId, commentUserProfile, new ProfileImageUtils.OnProfileImageLoadedListener() {
                @Override
                public void onImageLoaded(boolean success, String source) {
                    Log.d("MeowSpace_Screen", "Comment profile image loaded successfully from: " + source);
                }
                
                @Override
                public void onImageLoadFailed() {
                    Log.d("MeowSpace_Screen", "No profile image found for comment author, keeping default");
                }
            });
            
            // Start listening for real-time updates for this comment author
            UserProfileSyncManager.getInstance().startListeningForUser(commentUserId);
        } else {
            Log.d("MeowSpace_Screen", "No userId found for comment, using default profile image");
            ProfileImageUtils.applyCircularStyling(commentUserProfile);
        }
        
        commentsList.addView(commentView);
    }

    private void handleNotificationNavigation() {
        Intent intent = getIntent();
        String scrollToPostId = intent.getStringExtra("scrollToPostId");
        String notificationType = intent.getStringExtra("notificationType");
        fromNotification = intent.getBooleanExtra("fromNotification", false);
        
        Log.d("MeowSpace_Screen", "handleNotificationNavigation - scrollToPostId: " + scrollToPostId);
        Log.d("MeowSpace_Screen", "handleNotificationNavigation - notificationType: " + notificationType);
        Log.d("MeowSpace_Screen", "handleNotificationNavigation - fromNotification: " + fromNotification);
        
        if (scrollToPostId != null) {
            // Store the post ID to scroll to after posts are loaded
            scrollToPostIdAfterLoad = scrollToPostId;
            notificationTypeAfterLoad = notificationType;
            
            Log.d("MeowSpace_Screen", "Stored scrollToPostIdAfterLoad: " + scrollToPostIdAfterLoad);
            
            // Show a toast message based on notification type
            if ("like".equals(notificationType)) {
                Toast.makeText(this, "You have a new like!", Toast.LENGTH_SHORT).show();
            } else if ("comment".equals(notificationType)) {
                Toast.makeText(this, "You have a new comment!", Toast.LENGTH_SHORT).show();
            }
        }
    }
    
    private void scrollToPost(String postId) {
        Log.d("MeowSpace_Screen", "Attempting to scroll to post: " + postId);
        Log.d("MeowSpace_Screen", "Total posts in container: " + postContainer.getChildCount());
        
        // Find the post view and scroll to it
        for (int i = 0; i < postContainer.getChildCount(); i++) {
            View postView = postContainer.getChildAt(i);
            Post post = (Post) postView.getTag();
            Log.d("MeowSpace_Screen", "Checking post " + i + ": " + (post != null ? post.getId() : "null"));
            if (post != null && postId.equals(post.getId())) {
                Log.d("MeowSpace_Screen", "Found matching post! Scrolling...");
                // Scroll to this post
                postView.requestFocus();
                postView.setBackgroundColor(getResources().getColor(android.R.color.holo_blue_light));
                
                // Get the scroll view that contains the post container
                ScrollView scrollView = findViewById(R.id.postScroll);
                if (scrollView != null) {
                    // Use a simpler approach - scroll to the top of the post view
                    scrollView.post(() -> {
                        // Calculate the top position of the post view relative to the scroll view
                        int top = postView.getTop();
                        
                        // Scroll to the post with some offset for better visibility
                        scrollView.smoothScrollTo(0, top - 200);
                        
                        // Log for debugging
                        Log.d("MeowSpace_Screen", "Scrolling to post: " + postId + " at position: " + top);
                    });
                }
                
                // Remove highlight after 3 seconds
                postView.postDelayed(() -> {
                    postView.setBackgroundColor(getResources().getColor(android.R.color.transparent));
                }, 3000);
                
                break;
            }
        }
    }
    
    @Override
    public void onBackPressed() {
        if (fromNotification) {
            // If we came from notification, go back to the main activity instead
            Intent intent = new Intent(this, ExploreScreen.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            startActivity(intent);
            finish();
        } else {
            // Normal back behavior
            super.onBackPressed();
        }
    }
    
    @Override
    protected void onResume() {
        super.onResume();
        // Refresh notification count when returning to this screen
        loadNotificationCount();
        
        // Refresh cat profile in case it was updated in another screen
        CatProfileSyncManager.getInstance().refreshCatProfile();
        
        // Refresh user profiles for all visible posts
        refreshAllVisibleUserProfiles();
    }
    
    @Override
    protected void onDestroy() {
        super.onDestroy();
        
        // Clean up cat profile sync manager
        CatProfileSyncManager.getInstance().clearListeners();
        
        // Clean up user profile sync manager
        UserProfileSyncManager.getInstance().removeListener(userProfileListener);
        UserProfileSyncManager.getInstance().stopAllListeners();
    }
    
    /**
     * EMERGENCY DEBUG: Check what's actually in Firestore for a user
     */
    public void debugUserData(String userId) {
        Log.d("MeowSpace_Screen", "🚨 EMERGENCY DEBUG: Checking all data for user: " + userId);
        
        // Check parent_profiles
        FirebaseFirestore.getInstance().collection("parent_profiles").document(userId)
            .get()
            .addOnSuccessListener(doc -> {
                Log.d("MeowSpace_Screen", "🚨 PARENT_PROFILES for " + userId + ":");
                if (doc.exists()) {
                    Log.d("MeowSpace_Screen", "   - Document exists: YES");
                    Log.d("MeowSpace_Screen", "   - All fields: " + doc.getData());
                    Log.d("MeowSpace_Screen", "   - name: " + doc.getString("name"));
                    Log.d("MeowSpace_Screen", "   - imageData: " + (doc.getString("imageData") != null ? "EXISTS (" + doc.getString("imageData").length() + " chars)" : "NULL"));
                    Log.d("MeowSpace_Screen", "   - imageUrl: " + doc.getString("imageUrl"));
                } else {
                    Log.d("MeowSpace_Screen", "   - Document exists: NO");
                }
            })
            .addOnFailureListener(e -> {
                Log.e("MeowSpace_Screen", "🚨 Error checking parent_profiles: " + e.getMessage());
            });
        
        // Check users
        FirebaseFirestore.getInstance().collection("users").document(userId)
            .get()
            .addOnSuccessListener(doc -> {
                Log.d("MeowSpace_Screen", "🚨 USERS for " + userId + ":");
                if (doc.exists()) {
                    Log.d("MeowSpace_Screen", "   - Document exists: YES");
                    Log.d("MeowSpace_Screen", "   - All fields: " + doc.getData());
                    Log.d("MeowSpace_Screen", "   - username: " + doc.getString("username"));
                    Log.d("MeowSpace_Screen", "   - profileImageData: " + (doc.getString("profileImageData") != null ? "EXISTS (" + doc.getString("profileImageData").length() + " chars)" : "NULL"));
                    Log.d("MeowSpace_Screen", "   - email: " + doc.getString("email"));
                } else {
                    Log.d("MeowSpace_Screen", "   - Document exists: NO");
                }
            })
            .addOnFailureListener(e -> {
                Log.e("MeowSpace_Screen", "🚨 Error checking users: " + e.getMessage());
            });
    }
    
    /**
     * MANUAL TEST: Force load profile image for a specific user
     * Call this method to test if profile loading works at all
     */
    public void testProfileImageLoading(String userId) {
        Log.d("MeowSpace_Screen", "🧪 MANUAL TEST: Testing profile image loading for user: " + userId);
        
        // Create a test ImageView
        ImageView testImageView = new ImageView(this);
        testImageView.setLayoutParams(new android.view.ViewGroup.LayoutParams(100, 100));
        
        // Try to load profile image
        ProfileImageUtils.loadUserProfileImage(userId, testImageView, new ProfileImageUtils.OnProfileImageLoadedListener() {
            @Override
            public void onImageLoaded(boolean success, String source) {
                Log.d("MeowSpace_Screen", "🧪 MANUAL TEST RESULT: Image loaded successfully from: " + source);
                Toast.makeText(MeowSpace_Screen.this, "Profile image loaded from: " + source, Toast.LENGTH_LONG).show();
            }
            
            @Override
            public void onImageLoadFailed() {
                Log.d("MeowSpace_Screen", "🧪 MANUAL TEST RESULT: Image loading failed");
                Toast.makeText(MeowSpace_Screen.this, "Profile image loading failed", Toast.LENGTH_LONG).show();
            }
        });
    }
    
    /**
     * EMERGENCY TEST: Test profile loading for current user
     * Call this method to test if your own profile image can be loaded
     */
    public void testCurrentUserProfile() {
        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        if (currentUser != null) {
            String userId = currentUser.getUid();
            Log.d("MeowSpace_Screen", "🧪 TESTING CURRENT USER: " + userId);
            debugUserData(userId);
            testProfileImageLoading(userId);
        } else {
            Toast.makeText(this, "No user logged in", Toast.LENGTH_SHORT).show();
        }
    }
}
