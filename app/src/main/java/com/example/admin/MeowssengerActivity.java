package com.example.admin;

import android.content.Intent;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.bumptech.glide.Glide;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.gms.tasks.OnCompleteListener;
import com.google.android.gms.tasks.Task;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.QueryDocumentSnapshot;
import com.google.firebase.firestore.QuerySnapshot;
import com.google.firebase.firestore.ListenerRegistration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * MeowssengerActivity - Messaging functionality for fur parents only
 * 
 * This activity provides messaging capabilities exclusively for fur parents.
 * Veterinarians are filtered out from the suggested friends list since they
 * do not have access to messaging features.
 */
public class MeowssengerActivity extends AppCompatActivity {

    LinearLayout messageLayout;
    ImageView btnback;
    private EditText searchBar;
    private ImageView btnSearch;
    private TextView recipientNameTitle;
    private LinearLayout suggestedFriendsContainer;
    private FirebaseUser currentUser;
    private FirebaseFirestore db;
    private String currentUid;
    private String currentEmail;
    private UserProfileSyncManager.UserProfileUpdateListener userProfileListener;
    private String currentUsername;
    private ListenerRegistration conversationsListener;
    private ListenerRegistration usersListener;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_meowssenger);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(android.R.id.content), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        // Initialize views
        btnback = findViewById(R.id.btnback);
        messageLayout = findViewById(R.id.messageContainer);
        searchBar = findViewById(R.id.searchBar);
        btnSearch = findViewById(R.id.btnSearch);
        recipientNameTitle = findViewById(R.id.conversationTitle);
        suggestedFriendsContainer = findViewById(R.id.suggestedFriendsContainer);
        
        // Get the recipient name from intent
        String recipientName = getIntent().getStringExtra("recipient_name");
        if (recipientName != null && !recipientName.isEmpty()) {
            recipientNameTitle.setText(recipientName);
        }

        // Set up click listeners
        setupClickListeners();
        
        // Set up search functionality
        setupSearchFunctionality();
        
        // Init Firebase
        currentUser = FirebaseAuth.getInstance().getCurrentUser();
        db = FirebaseFirestore.getInstance();
        currentUid = currentUser != null ? currentUser.getUid() : null;
        currentEmail = currentUser != null ? currentUser.getEmail() : null;

        // Load Mutual Friends (based on accepted conversations/peers)
        startMutualFriendsListener();
        
        // Set up user profile synchronization for real-time updates
        setupUserProfileSync();
        
        // Set up conversation click listeners
        setupConversationClickListeners();

        // Load conversations from local cache first for immediate display
        loadConversationsFromLocalCache();

        // Get the message from intent (if any)
        // No inline message rendering in Meowssenger; messages are shown in ConversationActivity
        // Listen to conversation list and render persistently
        startConversationsListener();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (conversationsListener != null) {
            conversationsListener.remove();
            conversationsListener = null;
        }
        if (usersListener != null) {
            usersListener.remove();
            usersListener = null;
        }
        
        // Clean up user profile sync manager
        if (userProfileListener != null) {
            UserProfileSyncManager.getInstance().removeListener(userProfileListener);
            userProfileListener = null;
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        android.util.Log.d("Meowssenger", "onResume called - reinitializing listeners");
        
        // Reinitialize Firebase connections
        if (currentUser == null) {
            currentUser = FirebaseAuth.getInstance().getCurrentUser();
            currentUid = currentUser != null ? currentUser.getUid() : null;
            currentEmail = currentUser != null ? currentUser.getEmail() : null;
        }
        
        if (db == null) {
            db = FirebaseFirestore.getInstance();
        }
        
        // Restart all listeners to ensure they're properly connected
        if (currentUser != null) {
            // Restart conversations listener
            if (conversationsListener != null) {
                conversationsListener.remove();
                conversationsListener = null;
            }
            startConversationsListener();
            
            // Restart mutual friends listener
            if (usersListener != null) {
                usersListener.remove();
                usersListener = null;
            }
            startMutualFriendsListener();
            
            android.util.Log.d("Meowssenger", "All listeners restarted on resume");
        }
        
        // Force refresh conversations list to ensure nothing is missing
        new android.os.Handler().postDelayed(() -> {
            if (currentUser != null) {
                android.util.Log.d("Meowssenger", "Forcing conversation list refresh on resume");
                refreshConversationsList();
            }
        }, 1000); // 1 second delay to ensure listeners are set up
    }





    private void fetchCurrentUserProfileThenLoad() {
        if (currentUid == null) { 
            android.util.Log.d("Meowssenger", "No current UID, starting mutual friends listener directly");
            startMutualFriendsListener();
            return; 
        }
        
        android.util.Log.d("Meowssenger", "Fetching current user profile for UID: " + currentUid);
        
        db.collection("UserAccounts").document(currentUid).get()
                .addOnSuccessListener(snap -> {
                    if (snap != null && snap.exists()) {
                        Object name = snap.get("username");
                        if (name != null) {
                            currentUsername = String.valueOf(name);
                            android.util.Log.d("Meowssenger", "Current user username loaded: " + currentUsername);
                        } else {
                            android.util.Log.d("Meowssenger", "Current user document exists but username is null");
                        }
                    } else {
                        android.util.Log.d("Meowssenger", "Current user document does not exist");
                    }
                    android.util.Log.d("Meowssenger", "Now starting mutual friends listener with current username: " + currentUsername);
                    startMutualFriendsListener();
                })
                .addOnFailureListener(e -> {
                    android.util.Log.e("Meowssenger", "Error fetching current user profile: " + e.getMessage());
                    startMutualFriendsListener();
                });
    }

    private void ensureCurrentUserDoc(Runnable onDone) {
        if (currentUser == null) { onDone.run(); return; }
        db.collection("Users").document(currentUser.getUid()).get().addOnSuccessListener(snap -> {
            if (snap == null || !snap.exists()) {
                Map<String, Object> data = new HashMap<>();
                data.put("username", currentUser.getDisplayName() != null ? currentUser.getDisplayName() : (currentUser.getEmail() != null ? currentUser.getEmail().split("@")[0] : "User"));
                data.put("email", currentUser.getEmail());
                data.put("status", "online");
                data.put("lastSeen", FieldValue.serverTimestamp());
                data.put("createdAt", FieldValue.serverTimestamp());
                db.collection("Users").document(currentUser.getUid()).set(data);
            }
            onDone.run();
        }).addOnFailureListener(e -> onDone.run());
    }

    private void startInboxListener() {
        if (currentUser == null) return;
        String myUid = currentUser.getUid();
        messageLayout.removeAllViews();
        conversationsListener = db.collection("ChatRooms")
                .whereArrayContains("members", myUid)
                .addSnapshotListener((snap, err) -> {
                    if (err != null || snap == null) return;
                    messageLayout.removeAllViews();
                    for (QueryDocumentSnapshot doc : snap) {
                        List<String> members = (List<String>) doc.get("members");
                        String peerUid = null;
                        if (members != null) {
                            for (String id : members) { if (!id.equals(myUid)) { peerUid = id; break; } }
                        }
                        Map<String, Object> last = (Map<String, Object>) doc.get("lastMessage");
                        String lastText = last != null ? String.valueOf(last.get("text")) : "Tap to start chatting";
                        if (peerUid != null) fetchPeerAndAddRow(peerUid, lastText);
                    }
                });
    }

    private void fetchPeerAndAddRow(String peerUid, String lastText) {
        db.collection("Users").document(peerUid).get().addOnSuccessListener(snap -> {
            String name = snap != null && snap.exists() ? snap.getString("username") : "Friend";
            addConversationRow(name, peerUid, lastText);
        });
    }

    private void startMutualFriendsListener() {
        if (currentUser == null) return;
        if (db == null) db = FirebaseFirestore.getInstance();
        if (usersListener != null) usersListener.remove();

        String myUid = currentUser.getUid();
        // Mutual friends are represented by existing conversation peers
        usersListener = db.collection("userConversations").document(myUid)
                .collection("peers")
                .addSnapshotListener((snap, err) -> {
                    if (err != null) {
                        android.util.Log.e("Meowssenger", "Mutual friends listener error: " + err.getMessage());
                        return;
                    }
                    suggestedFriendsContainer.removeAllViews();
                    if (snap == null || snap.isEmpty()) {
                        // No mutual friends yet; keep empty as required
                        return;
                    }
                    for (QueryDocumentSnapshot doc : snap) {
                        final String docId = doc.getId();
                        final String peerUid = doc.getString("peerUid");
                        final String peerName = doc.getString("peerName");
                        if (peerUid == null) continue;
                        // Guard: remove incorrect self-entries
                        if (peerUid.equals(myUid) || docId.equals(myUid)) {
                            android.util.Log.d("Meowssenger", "Found incorrect self peer entry, deleting: " + docId);
                            doc.getReference().delete();
                            continue; // never show self
                        }
                        // Only include if reciprocal conversation entry exists (mutual)
                        db.collection("userConversations").document(peerUid)
                                .collection("peers").document(myUid)
                                .get()
                                .addOnSuccessListener(recip -> {
                                    if (recip != null && recip.exists()) {
                                        if (needsNameResolution(peerName)) {
                                            resolveDisplayName(peerUid, name -> addMutualFriendItem(name, peerUid));
                                        } else {
                                            addMutualFriendItem(peerName, peerUid);
                                        }
                                    } else {
                                        android.util.Log.d("Meowssenger", "Skipping non-reciprocal conversation peer: " + peerUid);
                                    }
                                });
                    }
                });
    }

    private void addMutualFriendItem(String username, String uid) {
        try {
            View friendItemView = getLayoutInflater().inflate(R.layout.suggested_friend_item, suggestedFriendsContainer, false);
            friendItemView.setTag(uid);

            TextView usernameText = friendItemView.findViewById(R.id.friend_username);
            if (usernameText != null) usernameText.setText(username);

            ImageView friendProfileImage = friendItemView.findViewById(R.id.friend_profile_image);
            if (friendProfileImage != null && uid != null && !uid.isEmpty()) {
                ProfileImageUtils.applyCircularStyling(friendProfileImage);
                ProfileImageUtils.loadUserProfileImage(uid, friendProfileImage, new ProfileImageUtils.OnProfileImageLoadedListener() {
                    @Override
                    public void onImageLoaded(boolean success, String source) {}
                    @Override
                    public void onImageLoadFailed() {}
                });
                UserProfileSyncManager.getInstance().startListeningForUser(uid);
            }

            // Hide add button in Mutual Friends
            ImageView addButton = friendItemView.findViewById(R.id.add_button);
            if (addButton != null) {
                addButton.setVisibility(View.GONE);
            }

            friendItemView.setOnClickListener(v -> startConversationActivity(username, uid));
            suggestedFriendsContainer.addView(friendItemView);
        } catch (Exception ignored) {}
    }

    private boolean needsNameResolution(String name) {
        return name == null || name.trim().isEmpty() || "null".equalsIgnoreCase(name.trim()) || name.contains("@");
    }

    private interface NameCallback { void onName(String name); }

    private void resolveDisplayName(String userId, NameCallback cb) {
        try {
            db.collection("Users").document(userId).get().addOnSuccessListener(u -> {
                String name = (u != null && u.exists()) ? u.getString("username") : null;
                if (needsNameResolution(name)) {
                    db.collection("UserAccounts").document(userId).get().addOnSuccessListener(ua -> {
                        String fallback = (ua != null && ua.exists()) ? ua.getString("username") : null;
                        if (needsNameResolution(fallback)) {
                            String email = (u != null && u.exists()) ? u.getString("email") : null;
                            if (email == null && ua != null && ua.exists()) email = ua.getString("email");
                            String derived = (email != null && email.contains("@")) ? email.substring(0, email.indexOf("@")) : "Friend";
                            cb.onName(derived);
                        } else {
                            cb.onName(fallback);
                        }
                    });
                } else {
                    cb.onName(name);
                }
            });
        } catch (Exception e) {
            cb.onName("Friend");
        }
    }

    private void renderSuggestedFriendsFromSnapshot(com.google.firebase.firestore.QuerySnapshot snap, String collectionName) {
        // Don't remove all views here, just add new ones or update existing ones
        java.util.List<com.google.firebase.firestore.QueryDocumentSnapshot> docs = new java.util.ArrayList<>();
        for (QueryDocumentSnapshot doc : snap) {
            docs.add(doc);
        }
        java.util.Collections.sort(docs, (a, b) -> {
            String ua = String.valueOf(a.getString("username")).toLowerCase();
            String ub = String.valueOf(b.getString("username")).toLowerCase();
            if (ua == null) ua = "";
            if (ub == null) ub = "";
            return ua.compareTo(ub);
        });
        
        int addedCount = 0;
        for (QueryDocumentSnapshot doc : docs) {
            String uid = doc.contains("uid") ? doc.getString("uid") : doc.getId();
            if (uid == null) continue;
            if (currentUid != null && currentUid.equals(uid)) continue;
            String username = doc.getString("username");
            if (username == null || username.trim().isEmpty()) continue;
            
            // Skip veterinarians (messaging is for fur parents only)
            String userType = doc.getString("userType");
            if ("veterinarian".equals(userType)) {
                android.util.Log.d("Meowssenger", "Realtime: Skipping veterinarian user: " + username + " (UID: " + uid + ")");
                continue;
            }
            
            // Check if user is already in conversations (don't show in suggested friends)
            if (isUserInConversations(uid)) {
                android.util.Log.d("Meowssenger", "Realtime: Skipping user already in conversations: " + username + " (UID: " + uid + ")");
                continue;
            }
            
            // Check if user already exists
            boolean userExists = false;
            for (int i = 0; i < suggestedFriendsContainer.getChildCount(); i++) {
                View child = suggestedFriendsContainer.getChildAt(i);
                String existingUid = (String) child.getTag();
                if (existingUid != null && existingUid.equals(uid)) {
                    userExists = true;
                    break;
                }
            }
            
            if (!userExists) {
                addSuggestedFriendItem(username, uid);
                addedCount++;
            }
        }
        
        android.util.Log.d("Meowssenger", "Realtime: Added " + addedCount + " new users from " + collectionName);
        
        // Remove placeholder message if users were found
        if (addedCount > 0) {
            for (int i = 0; i < suggestedFriendsContainer.getChildCount(); i++) {
                View child = suggestedFriendsContainer.getChildAt(i);
                if (child instanceof TextView) {
                    TextView textView = (TextView) child;
                    if (textView.getText().toString().contains("No users found")) {
                        suggestedFriendsContainer.removeView(child);
                        break;
                    }
                }
            }
        }
    }

    private void loadSuggestedFriendsFromFirestore() {
        android.util.Log.d("Meowssenger", "Starting to load suggested friends from Firestore");
        
        // Try to load from both "UserAccounts" and "users" collections
        loadUsersFromCollection("UserAccounts", () -> {
            // If no users found in UserAccounts, try the "users" collection
            loadUsersFromCollection("users", () -> {
                android.util.Log.d("Meowssenger", "Finished loading from both collections");
                if (suggestedFriendsContainer.getChildCount() == 0) {
                    android.util.Log.d("Meowssenger", "No users found in either collection");
                    // Add a placeholder message
                    addPlaceholderMessage();
                }
            });
        });
    }
    
    private void loadUsersFromCollection(String collectionName, Runnable onComplete) {
        android.util.Log.d("Meowssenger", "Loading users from collection: " + collectionName);
        
        FirebaseFirestore.getInstance()
                .collection(collectionName)
                .get()
                .addOnCompleteListener(new OnCompleteListener<QuerySnapshot>() {
                    @Override
                    public void onComplete(Task<QuerySnapshot> task) {
                        if (task.isSuccessful() && task.getResult() != null) {
                            final int totalUsers = task.getResult().size();
                            final int[] addedUsers = {0};
                            
                            android.util.Log.d("Meowssenger", "=== DEBUG INFO for " + collectionName + " ===");
                            android.util.Log.d("Meowssenger", "Current user UID: " + currentUid);
                            android.util.Log.d("Meowssenger", "Current user email: " + currentEmail);
                            android.util.Log.d("Meowssenger", "Current user username: " + currentUsername);
                            android.util.Log.d("Meowssenger", "Total users found in " + collectionName + ": " + totalUsers);
                            
                            // Process each user document
                            for (QueryDocumentSnapshot doc : task.getResult()) {
                                String uid = doc.contains("uid") ? doc.getString("uid") : doc.getId();
                                String username = doc.getString("username");
                                String email = doc.getString("email");
                                
                                android.util.Log.d("Meowssenger", "Processing document from " + collectionName + " - UID: " + uid + ", Username: " + username + ", Email: " + email);
                                
                                // Basic validation
                                if (uid == null) {
                                    android.util.Log.d("Meowssenger", "Skipping user with null UID");
                                    continue;
                                }
                                
                                if (username == null || username.trim().isEmpty()) {
                                    android.util.Log.d("Meowssenger", "Skipping user with null/empty username: " + uid);
                                    continue;
                                }
                                
                                // Skip current user by UID only
                                if (currentUid != null && currentUid.equals(uid)) {
                                    android.util.Log.d("Meowssenger", "Skipping current user by UID: " + uid);
                                    continue;
                                }
                                
                                // Skip veterinarians (messaging is for fur parents only)
                                String userType = doc.getString("userType");
                                if ("veterinarian".equals(userType)) {
                                    android.util.Log.d("Meowssenger", "Skipping veterinarian user: " + username + " (UID: " + uid + ")");
                                    continue;
                                }
                                
                                // Check if user is already in conversations (don't show in suggested friends)
                                if (isUserInConversations(uid)) {
                                    android.util.Log.d("Meowssenger", "Skipping user already in conversations: " + username + " (UID: " + uid + ")");
                                    continue;
                                }
                                
                                // Check if user already exists in suggested friends
                                boolean userExists = false;
                                for (int i = 0; i < suggestedFriendsContainer.getChildCount(); i++) {
                                    View child = suggestedFriendsContainer.getChildAt(i);
                                    String existingUid = (String) child.getTag();
                                    if (existingUid != null && existingUid.equals(uid)) {
                                        userExists = true;
                                        break;
                                    }
                                }
                                
                                if (!userExists) {
                                    // Add user to suggested friends
                                    android.util.Log.d("Meowssenger", "ADDING user to suggested friends: " + username + " (UID: " + uid + ") from " + collectionName);
                                    addSuggestedFriendItem(username, uid);
                                    addedUsers[0]++;
                                }
                            }
                            
                            android.util.Log.d("Meowssenger", "=== FINAL RESULTS for " + collectionName + " ===");
                            android.util.Log.d("Meowssenger", "Total users found in " + collectionName + ": " + totalUsers);
                            android.util.Log.d("Meowssenger", "Users added from " + collectionName + ": " + addedUsers[0]);
                            android.util.Log.d("Meowssenger", "Current items in suggestedFriendsContainer: " + suggestedFriendsContainer.getChildCount());
                            
                        } else {
                            android.util.Log.e("Meowssenger", "Error loading users from " + collectionName + ": " + (task.getException() != null ? task.getException().getMessage() : "Unknown error"));
                        }
                        
                        // Call the completion callback
                        if (onComplete != null) {
                            onComplete.run();
                        }
                    }
                });
    }
    
    private boolean isUserInConversations(String uid) {
        // Check if the user is already in the current user's conversations
        for (int i = 0; i < messageLayout.getChildCount(); i++) {
            View child = messageLayout.getChildAt(i);
            if (child instanceof LinearLayout) {
                LinearLayout conversationItem = (LinearLayout) child;
                String conversationUid = (String) conversationItem.getTag();
                if (conversationUid != null && conversationUid.equals(uid)) {
                    return true;
                }
            }
        }
        
        // Also check Firebase conversations (for cases where UI hasn't updated yet)
        if (currentUser != null) {
            // This is a synchronous check - in a real app you might want to cache this
            // For now, we'll rely on the UI check and the real-time listener
            return false;
        }
        
        return false;
    }
    
    private void addPlaceholderMessage() {
        // Add a placeholder message when no users are found
        TextView placeholderText = new TextView(this);
        placeholderText.setText("No users found. Make sure you have other users registered in the app.");
        placeholderText.setTextSize(14);
        placeholderText.setTextColor(getResources().getColor(android.R.color.darker_gray));
        placeholderText.setGravity(Gravity.CENTER);
        placeholderText.setPadding(32, 16, 32, 16);
        
        suggestedFriendsContainer.addView(placeholderText);
        
            // No users found, show appropriate message
    addPlaceholderMessage();
    }
    


    // Direct cleanup method to remove all orphaned accounts immediately
    private void cleanupOrphanedAccountsDirectly() {
        android.util.Log.d("Meowssenger", "Starting direct cleanup of orphaned accounts");
        
        db.collection("UserAccounts").get()
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        final int totalAccounts = task.getResult().size();
                        final java.util.concurrent.atomic.AtomicInteger processedCount = new java.util.concurrent.atomic.AtomicInteger(0);
                        
                        android.util.Log.d("Meowssenger", "Direct cleanup: Found " + totalAccounts + " accounts to check");
                        
                        for (QueryDocumentSnapshot doc : task.getResult()) {
                            String uid = doc.getString("uid");
                            String email = doc.getString("email");
                            String username = doc.getString("username");
                            
                            if (uid != null && email != null && username != null) {
                                // Keep valid documents - no need to verify with dummy authentication
                                android.util.Log.d("Meowssenger", "Keeping valid user document: " + email);
                                                                checkCleanupComplete(processedCount.incrementAndGet(), totalAccounts);
                            } else {
                                // Invalid document, delete it
                                android.util.Log.d("Meowssenger", "Direct cleanup: Deleting invalid document: " + doc.getId());
                                doc.getReference().delete()
                                        .addOnSuccessListener(aVoid -> {
                                            android.util.Log.d("Meowssenger", "Direct cleanup: Successfully deleted invalid document: " + doc.getId());
                                            checkCleanupComplete(processedCount.incrementAndGet(), totalAccounts);
                                        })
                                        .addOnFailureListener(e -> {
                                            android.util.Log.e("Meowssenger", "Direct cleanup: Error deleting invalid document: " + doc.getId(), e);
                                            checkCleanupComplete(processedCount.incrementAndGet(), totalAccounts);
                                        });
                            }
                        }
                    }
                });
    }

    private void checkCleanupComplete(int processed, int total) {
        if (processed >= total) {
            android.util.Log.d("Meowssenger", "Direct cleanup: Completed processing " + processed + " accounts");
            // Wait a bit for Firebase operations to complete, then refresh
            new android.os.Handler().postDelayed(() -> {
                android.util.Log.d("Meowssenger", "Direct cleanup: Refreshing suggested friends list");
                loadSuggestedFriendsFromFirestore();
            }, 2000); // 2 second delay
        }
    }

    private void deleteOrphanedUserDocument(String uid) {
        // Delete the orphaned Firestore document
        db.collection("UserAccounts").document(uid).delete()
                .addOnSuccessListener(aVoid -> {
                    android.util.Log.d("Meowssenger", "Successfully deleted orphaned user document: " + uid);
                })
                .addOnFailureListener(e -> {
                    android.util.Log.e("Meowssenger", "Error deleting orphaned user document: " + uid, e);
                });
    }

    private void addSuggestedFriendItem(String username, String uid) {
        android.util.Log.d("Meowssenger", "Creating suggested friend item for: " + username + " (UID: " + uid + ")");
        
        try {
            // Inflate the suggested friend item layout
            View friendItemView = getLayoutInflater().inflate(R.layout.suggested_friend_item, suggestedFriendsContainer, false);
            
            // Store the UID in the view's tag for later retrieval
            friendItemView.setTag(uid);

            // Set the username
            TextView usernameText = friendItemView.findViewById(R.id.friend_username);
            if (usernameText != null) {
                usernameText.setText(username);
                android.util.Log.d("Meowssenger", "Set username text to: " + username);
            } else {
                android.util.Log.e("Meowssenger", "Username TextView not found in layout");
            }

            // Load the friend's profile picture (PUBLIC ACCESS)
            ImageView friendProfileImage = friendItemView.findViewById(R.id.friend_profile_image);
            if (friendProfileImage != null && uid != null && !uid.isEmpty()) {
                android.util.Log.d("Meowssenger", "Loading profile image for suggested friend: " + uid);
                
                // Apply circular styling immediately
                ProfileImageUtils.applyCircularStyling(friendProfileImage);
                
                // Load actual profile picture
                ProfileImageUtils.loadUserProfileImage(uid, friendProfileImage, new ProfileImageUtils.OnProfileImageLoadedListener() {
                    @Override
                    public void onImageLoaded(boolean success, String source) {
                        android.util.Log.d("Meowssenger", "Suggested friend profile image loaded successfully from: " + source);
                    }
                    
                    @Override
                    public void onImageLoadFailed() {
                        android.util.Log.d("Meowssenger", "No profile image found for suggested friend, keeping default");
                    }
                });
                
                // Start listening for real-time updates for this suggested friend
                UserProfileSyncManager.getInstance().startListeningForUser(uid);
            } else {
                android.util.Log.d("Meowssenger", "No profile image view or UID found for suggested friend");
                if (friendProfileImage != null) {
                    ProfileImageUtils.applyCircularStyling(friendProfileImage);
                }
            }

            // Set up the add button click listener
            ImageView addButton = friendItemView.findViewById(R.id.add_button);
            if (addButton != null) {
                addButton.setOnClickListener(v -> {
                    // Handle add button click
                    handleAddFriendClick(uid, username, friendItemView);
                });
                android.util.Log.d("Meowssenger", "Set up add button click listener");
            } else {
                android.util.Log.e("Meowssenger", "Add button not found in layout");
            }

            // Set up the entire item click listener to start conversation
            friendItemView.setOnClickListener(v -> startConversationActivity(username, uid));

            suggestedFriendsContainer.addView(friendItemView);
            android.util.Log.d("Meowssenger", "Successfully added suggested friend item for: " + username + " to container with " + suggestedFriendsContainer.getChildCount() + " total items");
            
        } catch (Exception e) {
            android.util.Log.e("Meowssenger", "Error creating suggested friend item: " + e.getMessage(), e);
        }
    }
    
    private void handleAddFriendClick(String uid, String username, View friendItemView) {
        android.util.Log.d("Meowssenger", "Add button clicked for: " + username + " (UID: " + uid + ")");
        
        // Update the add button to show "Added" state
        ImageView addButton = friendItemView.findViewById(R.id.add_button);
        addButton.setImageResource(R.drawable.ic_check); // Change to checkmark
        addButton.setBackgroundResource(R.drawable.added_button_bg);
        addButton.setEnabled(false);
        
        // Create or find a direct ChatRoom so conversation exists
        ensureDirectRoom(uid, roomId -> {
            // After ensuring, you can optionally navigate
        });
        
        // Remove the friend from suggested friends immediately to prevent UI inconsistencies
            suggestedFriendsContainer.removeView(friendItemView);
        
        // Show success message
        android.widget.Toast.makeText(this, "Added " + username + " to conversations", android.widget.Toast.LENGTH_SHORT).show();
        
        // Immediately add the conversation to the UI as a fallback
        addConversationRow(username, uid, "Tap to start chatting");
        

    }

    private void ensureDirectRoom(String peerUid, java.util.function.Consumer<String> onReady) {
        String myUid = currentUser.getUid();
        db.collection("ChatRooms")
                .whereEqualTo("type", "direct")
                .whereArrayContains("members", myUid)
                .get()
                .addOnSuccessListener(snap -> {
                    String found = null;
                    for (QueryDocumentSnapshot d : snap) {
                        List<String> members = (List<String>) d.get("members");
                        if (members != null && members.size() == 2 && members.contains(peerUid)) { found = d.getId(); break; }
                    }
                    if (found != null) { onReady.accept(found); }
                    else {
                        Map<String, Object> room = new HashMap<>();
                        room.put("type", "direct");
                        room.put("members", java.util.Arrays.asList(myUid, peerUid));
                        room.put("createdBy", myUid);
                        room.put("createdAt", FieldValue.serverTimestamp());
                        room.put("updatedAt", FieldValue.serverTimestamp());
                        room.put("lastMessage", new HashMap<String, Object>());
                        db.collection("ChatRooms").add(room).addOnSuccessListener(ref -> onReady.accept(ref.getId()));
                    }
                });
    }

    private void setupClickListeners() {
        btnback.setOnClickListener(v -> {
            Intent intent = new Intent(MeowssengerActivity.this, ExploreScreen.class);
            startActivity(intent);
        });

        btnSearch.setOnClickListener(v -> performSearch());
        

    }

    private void setupSearchFunctionality() {
        // Search on text change
        searchBar.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                performSearch();
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });

        // Search on keyboard action
        searchBar.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH ||
                    (event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER
                            && event.getAction() == KeyEvent.ACTION_DOWN)) {
                performSearch();
                return true;
            }
            return false;
        });
    }

    private void performSearch() {
        String searchQuery = searchBar.getText().toString().trim().toLowerCase();
        
        // Filter mutual friends
        filterSuggestedFriends(searchQuery);
        
        // Filter conversations
        filterConversations(searchQuery);
    }

    private void filterSuggestedFriends(String query) {
        for (int i = 0; i < suggestedFriendsContainer.getChildCount(); i++) {
            View child = suggestedFriendsContainer.getChildAt(i);
            if (child instanceof LinearLayout) {
                LinearLayout friendItem = (LinearLayout) child;
                TextView nameText = friendItem.findViewById(R.id.friend_username);
                
                if (nameText != null) {
                    String name = nameText.getText().toString().toLowerCase();
                    if (query.isEmpty() || name.contains(query)) {
                        friendItem.setVisibility(View.VISIBLE);
                    } else {
                        friendItem.setVisibility(View.GONE);
                    }
                }
            }
        }
    }

    private void filterConversations(String query) {
        for (int i = 0; i < messageLayout.getChildCount(); i++) {
            View child = messageLayout.getChildAt(i);
            if (child instanceof LinearLayout) {
                LinearLayout conversationItem = (LinearLayout) child;
                TextView nameText = null;
                TextView messageText = null;
                
                // Find the TextViews with name and message
                LinearLayout textContainer = null;
                for (int j = 0; j < conversationItem.getChildCount(); j++) {
                    View grandChild = conversationItem.getChildAt(j);
                    if (grandChild instanceof LinearLayout) {
                        textContainer = (LinearLayout) grandChild;
                        break;
                    }
                }
                
                if (textContainer != null) {
                    for (int k = 0; k < textContainer.getChildCount(); k++) {
                        View textChild = textContainer.getChildAt(k);
                        if (textChild instanceof TextView) {
                            if (nameText == null) {
                                nameText = (TextView) textChild;
                            } else {
                                messageText = (TextView) textChild;
                                break;
                            }
                        }
                    }
                }
                
                if (nameText != null && messageText != null) {
                    String name = nameText.getText().toString().toLowerCase();
                    String message = messageText.getText().toString().toLowerCase();
                    if (query.isEmpty() || name.contains(query) || message.contains(query)) {
                        conversationItem.setVisibility(View.VISIBLE);
                    } else {
                        conversationItem.setVisibility(View.GONE);
                    }
                }
            }
        }
    }

    private void setupSuggestedFriendsClickListeners() {
        // Click listeners are now set up in addSuggestedFriendItem method
        // This method is kept for compatibility but is no longer needed
        android.util.Log.d("Meowssenger", "setupSuggestedFriendsClickListeners called - click listeners are set up in addSuggestedFriendItem");
    }



    private void addConversationToContainer(String friendName) {
        // Create a new conversation item
        LinearLayout conversationItem = new LinearLayout(this);
        conversationItem.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        ));
        conversationItem.setOrientation(LinearLayout.HORIZONTAL);
        conversationItem.setPadding(32, 16, 32, 16);
        conversationItem.setBackgroundResource(R.drawable.rounded_card);
        conversationItem.setClickable(true);
        conversationItem.setFocusable(true);
        
        // Add margin to separate conversations
        LinearLayout.LayoutParams params = (LinearLayout.LayoutParams) conversationItem.getLayoutParams();
        params.setMargins(0, 0, 0, 8);
        conversationItem.setLayoutParams(params);

        // Profile picture
        ImageView profilePic = new ImageView(this);
        LinearLayout.LayoutParams picParams = new LinearLayout.LayoutParams(48, 48);
        picParams.setMargins(0, 0, 16, 0);
        profilePic.setLayoutParams(picParams);
        profilePic.setImageResource(R.drawable.prof);
        profilePic.setScaleType(ImageView.ScaleType.CENTER_CROP);
        profilePic.setBackgroundResource(R.drawable.circle_shape);
        conversationItem.addView(profilePic);

        // Text container
        LinearLayout textContainer = new LinearLayout(this);
        LinearLayout.LayoutParams textContainerParams = new LinearLayout.LayoutParams(
                0,
                LinearLayout.LayoutParams.WRAP_CONTENT,
                1.0f
        );
        textContainer.setLayoutParams(textContainerParams);
        textContainer.setOrientation(LinearLayout.VERTICAL);
        conversationItem.addView(textContainer);

        // Friend name
        TextView nameText = new TextView(this);
        nameText.setText(friendName);
        nameText.setTextSize(16);
        nameText.setTextColor(getResources().getColor(android.R.color.black));
        nameText.setTypeface(null, android.graphics.Typeface.BOLD);
        textContainer.addView(nameText);

        // Status text
        TextView statusText = new TextView(this);
        statusText.setText("Tap to start chatting");
        statusText.setTextSize(12);
        statusText.setTextColor(getResources().getColor(android.R.color.darker_gray));
        statusText.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        ));
        textContainer.addView(statusText);

        // Time and status container
        LinearLayout timeStatusContainer = new LinearLayout(this);
        LinearLayout.LayoutParams timeStatusParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        timeStatusContainer.setLayoutParams(timeStatusParams);
        timeStatusContainer.setOrientation(LinearLayout.VERTICAL);
        timeStatusContainer.setGravity(Gravity.END);
        conversationItem.addView(timeStatusContainer);

        // Time
        TextView timeText = new TextView(this);
        timeText.setText(getCurrentTime());
        timeText.setTextSize(10);
        timeText.setTextColor(getResources().getColor(android.R.color.darker_gray));
        timeText.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        ));
        timeStatusContainer.addView(timeText);

        // Message status
        TextView statusIndicator = new TextView(this);
        statusIndicator.setText("•");
        statusIndicator.setTextSize(12);
        statusIndicator.setTextColor(getResources().getColor(android.R.color.holo_green_dark));
        statusIndicator.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        ));
        timeStatusContainer.addView(statusIndicator);

        // Set click listener to open conversation
        conversationItem.setOnClickListener(v -> {
            startConversationActivity(friendName);
        });

        // Add the conversation item to the messageContainer
        messageLayout.addView(conversationItem);
    }

    private String getCurrentTime() {
        java.text.SimpleDateFormat sdf = new java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault());
        return sdf.format(new java.util.Date());
    }

    private void setupConversationClickListeners() {
        // Set up click listeners for conversations
        for (int i = 0; i < messageLayout.getChildCount(); i++) {
            View child = messageLayout.getChildAt(i);
            if (child instanceof LinearLayout) {
                LinearLayout conversationItem = (LinearLayout) child;
                conversationItem.setOnClickListener(v -> {
                    // Get the conversation name
                    TextView nameText = null;
                    LinearLayout textContainer = null;
                    
                    for (int j = 0; j < conversationItem.getChildCount(); j++) {
                        View grandChild = conversationItem.getChildAt(j);
                        if (grandChild instanceof LinearLayout) {
                            textContainer = (LinearLayout) grandChild;
                            break;
                        }
                    }
                    
                    if (textContainer != null) {
                        for (int k = 0; k < textContainer.getChildCount(); k++) {
                            View textChild = textContainer.getChildAt(k);
                            if (textChild instanceof TextView) {
                                nameText = (TextView) textChild;
                                break;
                            }
                        }
                    }
                    
                    if (nameText != null) {
                        String conversationName = nameText.getText().toString();
                        startConversationActivity(conversationName);
                    }
                });
            }
        }
    }

    private void startConversationActivity(String recipientName) {
        // Try to find the recipient UID from the conversation items
        String recipientUid = findRecipientUidByName(recipientName);
        Intent intent = new Intent(this, ConversationActivity.class);
        intent.putExtra("recipient_name", recipientName);
        if (recipientUid != null) {
            intent.putExtra("recipient_uid", recipientUid);
        }
        startActivity(intent);
    }

    private void startConversationActivity(String recipientName, String recipientUid) {
        try {
            android.util.Log.d("Meowssenger", "startConversationActivity called with: " + recipientName + " (UID: " + recipientUid + ")");
            
            // Validate parameters
            if (recipientName == null || recipientName.isEmpty()) {
                android.util.Log.e("Meowssenger", "Recipient name is null or empty");
                Toast.makeText(this, "Error: Invalid recipient name", Toast.LENGTH_SHORT).show();
                return;
            }
            
            if (recipientUid == null || recipientUid.isEmpty()) {
                android.util.Log.e("Meowssenger", "Recipient UID is null or empty");
                Toast.makeText(this, "Error: Invalid recipient UID", Toast.LENGTH_SHORT).show();
                return;
            }
            
            // Create intent with validation
            Intent intent = new Intent(this, ConversationActivity.class);
            intent.putExtra("recipient_name", recipientName);
            intent.putExtra("recipient_uid", recipientUid);
            
            android.util.Log.d("Meowssenger", "Starting ConversationActivity with intent extras");
            startActivity(intent);
            
        } catch (Exception e) {
            android.util.Log.e("Meowssenger", "Error starting conversation activity: " + e.getMessage());
            e.printStackTrace();
            Toast.makeText(this, "Error opening conversation", Toast.LENGTH_SHORT).show();
        }
    }

    private String findRecipientUidByName(String recipientName) {
        // Search through conversation items to find the UID associated with this name
        for (int i = 0; i < messageLayout.getChildCount(); i++) {
            View child = messageLayout.getChildAt(i);
            if (child instanceof LinearLayout) {
                LinearLayout conversationItem = (LinearLayout) child;
                
                // Get the stored UID from the tag
                String storedUid = (String) conversationItem.getTag();
                
                // Find the name TextView to match
                TextView nameText = findNameTextView(conversationItem);
                if (nameText != null && nameText.getText().toString().equals(recipientName)) {
                    return storedUid;
                }
            }
        }
        return null;
    }

    private TextView findNameTextView(LinearLayout conversationItem) {
        // Find the text container within the conversation item
        for (int j = 0; j < conversationItem.getChildCount(); j++) {
            View grandChild = conversationItem.getChildAt(j);
            if (grandChild instanceof LinearLayout) {
                LinearLayout textContainer = (LinearLayout) grandChild;
                // Return the first TextView (which should be the name)
                for (int k = 0; k < textContainer.getChildCount(); k++) {
                    View textChild = textContainer.getChildAt(k);
                    if (textChild instanceof TextView) {
                        return (TextView) textChild;
                    }
                }
            }
        }
        return null;
    }

    private void ensureConversationSummaryForBothUsers(String peerUid, String peerName) {
        if (currentUser == null) return;
        String myUid = currentUser.getUid();
        
        // Safety check: never create conversations with the current user
        if (peerUid != null && peerUid.equals(myUid)) {
            android.util.Log.d("Meowssenger", "Preventing conversation creation with self: " + peerUid);
            return;
        }

        java.util.Map<String, Object> summaryForMe = new java.util.HashMap<>();
        summaryForMe.put("peerUid", peerUid);
        summaryForMe.put("peerName", peerName);
        summaryForMe.put("lastMessage", "");
        summaryForMe.put("updatedAt", FieldValue.serverTimestamp());

        android.util.Log.d("Meowssenger", "Creating conversation summary for: " + peerName + " (UID: " + peerUid + ")");
        
        // Save to local cache immediately for persistence
        saveConversationToLocalCache(peerUid, peerName, "");

        db.collection("userConversations").document(myUid)
                .collection("peers").document(peerUid)
                .set(summaryForMe)
                .addOnSuccessListener(aVoid -> {
                    android.util.Log.d("Meowssenger", "Successfully created conversation summary for: " + peerName);
                    // Force refresh the conversations list
                    refreshConversationsList();
                })
                .addOnFailureListener(e -> {
                    android.util.Log.e("Meowssenger", "Error creating conversation summary: " + e.getMessage());
                });

        // Do NOT create/update the peer's summary here to keep each account's
        // conversation list fully independent until they act on it.
    }

    private void startConversationsListener() {
        if (currentUser == null) {
            android.util.Log.e("Meowssenger", "Cannot start conversations listener - currentUser is null");
            return;
        }
        
        String myUid = currentUser.getUid();
        if (myUid == null) {
            android.util.Log.e("Meowssenger", "Cannot start conversations listener - currentUser UID is null");
            return;
        }
        
        android.util.Log.d("Meowssenger", "Starting conversations listener for user: " + myUid);
        
        // First, try to get existing conversations synchronously to ensure immediate display
        db.collection("userConversations").document(myUid)
                .collection("peers")
                .get()
                .addOnSuccessListener(snap -> {
                    android.util.Log.d("Meowssenger", "Initial load found " + snap.size() + " conversations");
                    
                    messageLayout.removeAllViews();
                    java.util.HashSet<String> seenPeerUids = new java.util.HashSet<>();
                    for (QueryDocumentSnapshot doc : snap) {
                        String peerName = doc.getString("peerName");
                        String peerUid = doc.getString("peerUid");
                        String lastMessage = doc.getString("lastMessage");
                        
                        android.util.Log.d("Meowssenger", "Initial load - Processing conversation: " + peerName + " (UID: " + peerUid + ")");
                        
                        // Safety check: never show conversations with the current user
                        if (peerUid != null && peerUid.equals(myUid)) {
                            android.util.Log.d("Meowssenger", "Initial load - Skipping conversation with self: " + peerUid);
                            continue;
                        }
                        
                        if (peerUid != null) seenPeerUids.add(peerUid);
                        addConversationRow(peerName != null ? peerName : "Friend", peerUid, lastMessage);
                        // Save to local cache for persistence
                        saveConversationToLocalCache(peerUid, peerName, lastMessage);
                    }
                    
                    // Refresh mutual friends to remove users who are now in conversations
                    refreshSuggestedFriendsAfterConversationChange();
                })
                .addOnFailureListener(e -> {
                    android.util.Log.e("Meowssenger", "Error in initial conversations load: " + e.getMessage());
                    // If Firebase fails, still show cached conversations
                    android.util.Log.d("Meowssenger", "Falling back to cached conversations");
                    loadConversationsFromLocalCache();
                });
        
        // Then set up the real-time listener for updates
        conversationsListener = db.collection("userConversations").document(myUid)
                .collection("peers")
                .addSnapshotListener((snap, err) -> {
                    if (err != null) {
                        android.util.Log.e("Meowssenger", "Conversations listener error: " + err.getMessage());
                        return;
                    }
                    if (snap == null) {
                        android.util.Log.d("Meowssenger", "Conversations snapshot is null");
                        return;
                    }
                    
                    android.util.Log.d("Meowssenger", "Real-time conversations listener triggered, found " + snap.size() + " conversations");
                    
                    // Always update UI to ensure we have the latest data
                    messageLayout.removeAllViews();
                    java.util.HashSet<String> seenPeerUids = new java.util.HashSet<>();
                    for (QueryDocumentSnapshot doc : snap) {
                        String peerName = doc.getString("peerName");
                        String peerUid = doc.getString("peerUid");
                        String lastMessage = doc.getString("lastMessage");
                        
                        android.util.Log.d("Meowssenger", "Real-time - Processing conversation: " + peerName + " (UID: " + peerUid + ")");
                        
                        // Safety check: never show conversations with the current user
                        if (peerUid != null && peerUid.equals(myUid)) {
                            android.util.Log.d("Meowssenger", "Real-time - Skipping conversation with self: " + peerUid);
                            continue;
                        }
                        
                        if (peerUid != null) seenPeerUids.add(peerUid);
                        addConversationRow(peerName != null ? peerName : "Friend", peerUid, lastMessage);
                        // Save to local cache for persistence
                        saveConversationToLocalCache(peerUid, peerName, lastMessage);
                    }
                    
                    // Refresh mutual friends to remove users who are now in conversations
                    refreshSuggestedFriendsAfterConversationChange();
                });
    }

    private void reconcileConversationsWithChatRooms(String myUid, java.util.Set<String> existingPeerUids) {
        try {
            db.collection("ChatRooms")
                .whereEqualTo("type", "direct")
                .whereArrayContains("members", myUid)
                .get()
                .addOnSuccessListener(snap -> {
                    for (QueryDocumentSnapshot d : snap) {
                        java.util.List<String> members = (java.util.List<String>) d.get("members");
                        if (members == null || members.size() != 2) continue;
                        String peerUid = members.get(0).equals(myUid) ? members.get(1) : members.get(0);
                        if (peerUid == null || peerUid.equals(myUid)) continue;
                        if (existingPeerUids != null && existingPeerUids.contains(peerUid)) continue;

                        // Create missing conversation summary for me
                        db.collection("Users").document(peerUid).get().addOnSuccessListener(u -> {
                            String peerName = (u != null && u.exists()) ? u.getString("username") : "Friend";
                            ensureConversationSummaryForBothUsers(peerUid, peerName != null ? peerName : "Friend");
                        });
                    }
                });
        } catch (Exception ignored) {}
    }
    
    private void refreshConversationsList() {
        if (currentUser == null) return;
        String myUid = currentUser.getUid();
        
        android.util.Log.d("Meowssenger", "Manually refreshing conversations list for user: " + myUid);
        
        db.collection("userConversations").document(myUid)
                .collection("peers")
                .get()
                .addOnSuccessListener(snap -> {
                    android.util.Log.d("Meowssenger", "Manual refresh found " + snap.size() + " conversations");
                    
                    messageLayout.removeAllViews();
                    for (QueryDocumentSnapshot doc : snap) {
                        String peerName = doc.getString("peerName");
                        String peerUid = doc.getString("peerUid");
                        String lastMessage = doc.getString("lastMessage");
                        
                        android.util.Log.d("Meowssenger", "Manual refresh - Processing conversation: " + peerName + " (UID: " + peerUid + ")");
                        
                        // Safety check: never show conversations with the current user
                        if (peerUid != null && peerUid.equals(myUid)) {
                            android.util.Log.d("Meowssenger", "Manual refresh - Skipping conversation with self: " + peerUid);
                            continue;
                        }
                        
                        addConversationRow(peerName != null ? peerName : "Friend", peerUid, lastMessage);
                        // Save to local cache for persistence
                        saveConversationToLocalCache(peerUid, peerName, lastMessage);
                    }
                    
                    // Refresh suggested friends to remove users who are now in conversations
                    refreshSuggestedFriendsAfterConversationChange();
                })
                .addOnFailureListener(e -> {
                    android.util.Log.e("Meowssenger", "Error in manual conversations refresh: " + e.getMessage());
                    // If Firebase fails, load from local cache
                    android.util.Log.d("Meowssenger", "Falling back to local cache");
                    loadConversationsFromLocalCache();
                });
    }
    
    private void refreshSuggestedFriendsAfterConversationChange() {
        // Remove users from suggested friends who are now in conversations
        for (int i = suggestedFriendsContainer.getChildCount() - 1; i >= 0; i--) {
            View child = suggestedFriendsContainer.getChildAt(i);
            if (child instanceof LinearLayout) {
                String suggestedUid = (String) child.getTag();
                if (suggestedUid != null && isUserInConversations(suggestedUid)) {
                    android.util.Log.d("Meowssenger", "Removing user from suggested friends (now in conversations): " + suggestedUid);
                    suggestedFriendsContainer.removeView(child);
                }
            }
        }
    }

    private void addConversationRow(String friendName, String friendUid, String lastMessage) {
        // Check if this conversation already exists to prevent duplicates
        for (int i = 0; i < messageLayout.getChildCount(); i++) {
            View child = messageLayout.getChildAt(i);
            if (child instanceof LinearLayout) {
                LinearLayout existingItem = (LinearLayout) child;
                String existingUid = (String) existingItem.getTag();
                if (existingUid != null && existingUid.equals(friendUid)) {
                    android.util.Log.d("Meowssenger", "Conversation already exists for: " + friendName + " (UID: " + friendUid + ")");
                    return; // Don't add duplicate
                }
            }
        }
        
        android.util.Log.d("Meowssenger", "Adding conversation row for: " + friendName + " (UID: " + friendUid + ")");
        
        // Build simplified row: [Icon] [Username] [Bell]
        LinearLayout conversationItem = new LinearLayout(this);
        conversationItem.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        ));
        conversationItem.setOrientation(LinearLayout.HORIZONTAL);
        conversationItem.setPadding(32, 16, 32, 16);
        conversationItem.setBackgroundResource(R.drawable.rounded_card);
        conversationItem.setClickable(true);
        conversationItem.setFocusable(true);
        
        // Store the friend UID as a tag for easy retrieval
        conversationItem.setTag(friendUid);

        LinearLayout.LayoutParams params = (LinearLayout.LayoutParams) conversationItem.getLayoutParams();
        params.setMargins(0, 0, 0, 8);
        conversationItem.setLayoutParams(params);

        ImageView profilePic = new ImageView(this);
        LinearLayout.LayoutParams picParams = new LinearLayout.LayoutParams(48, 48);
        picParams.setMargins(0, 0, 16, 0);
        profilePic.setLayoutParams(picParams);
        profilePic.setImageResource(R.drawable.prof); // Default image
        // Apply consistent circular styling
        ProfileImageUtils.applyCircularStyling(profilePic);
        conversationItem.addView(profilePic);
        
        // Load actual parent profile image
        android.util.Log.d("Meowssenger", "About to load profile image for friendUid: " + friendUid);
        loadUserProfileImageForConversation(friendUid, profilePic);

        // Username expands to fill available space
        TextView nameText = new TextView(this);
        LinearLayout.LayoutParams nameParams = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.0f);
        nameText.setLayoutParams(nameParams);
        nameText.setText(friendName);
        nameText.setTextSize(16);
        nameText.setTextColor(getResources().getColor(android.R.color.black));
        nameText.setTypeface(null, android.graphics.Typeface.BOLD);
        conversationItem.addView(nameText);

        // Notification bell (hidden by default)
        ImageView bellView = new ImageView(this);
        LinearLayout.LayoutParams bellParams = new LinearLayout.LayoutParams(32, 32);
        bellView.setLayoutParams(bellParams);
        bellView.setPadding(4, 4, 4, 4);
        bellView.setImageResource(android.R.drawable.ic_notification_overlay);
        bellView.setVisibility(View.GONE);
        conversationItem.addView(bellView);

        conversationItem.setOnClickListener(v -> {
            try {
                android.util.Log.d("Meowssenger", "Conversation clicked: " + friendName + " (UID: " + friendUid + ")");
                
                // Validate data before starting activity
                if (friendName == null || friendName.isEmpty()) {
                    android.util.Log.e("Meowssenger", "Friend name is null or empty");
                    Toast.makeText(MeowssengerActivity.this, "Error: Invalid friend name", Toast.LENGTH_SHORT).show();
                    return;
                }
                
                if (friendUid == null || friendUid.isEmpty()) {
                    android.util.Log.e("Meowssenger", "Friend UID is null or empty");
                    Toast.makeText(MeowssengerActivity.this, "Error: Invalid friend UID", Toast.LENGTH_SHORT).show();
                    return;
                }
                
                // Check if current user is authenticated
                if (currentUser == null) {
                    android.util.Log.e("Meowssenger", "Current user is null");
                    Toast.makeText(MeowssengerActivity.this, "Error: User not authenticated", Toast.LENGTH_SHORT).show();
                    return;
                }
                
                android.util.Log.d("Meowssenger", "Starting conversation activity with valid data");
                startConversationActivity(friendName, friendUid);
                
            } catch (Exception e) {
                android.util.Log.e("Meowssenger", "Error in conversation click: " + e.getMessage());
                e.printStackTrace();
                Toast.makeText(MeowssengerActivity.this, "Error opening conversation", Toast.LENGTH_SHORT).show();
            }
        });

        messageLayout.addView(conversationItem);

        // Update bell visibility based on last message sender
        updateBellForPeer(friendUid, bellView);
    }

    private void updateBellForPeer(String peerUid, ImageView bellView) {
        try {
            if (currentUser == null) return;
            String myUid = currentUser.getUid();
            // Find the direct room between me and peer and check lastMessage.senderId
            db.collection("ChatRooms")
                .whereEqualTo("type", "direct")
                .whereArrayContains("members", myUid)
                .get()
                .addOnSuccessListener(snap -> {
                    for (QueryDocumentSnapshot d : snap) {
                        java.util.List<String> members = (java.util.List<String>) d.get("members");
                        if (members != null && members.size() == 2 && members.contains(peerUid)) {
                            java.util.Map<String, Object> last = (java.util.Map<String, Object>) d.get("lastMessage");
                            if (last != null) {
                                Object sender = last.get("senderId");
                                java.util.List<String> readBy = (java.util.List<String>) last.get("readBy");
                                boolean isFromPeer = sender != null && !myUid.equals(String.valueOf(sender));
                                boolean isSeen = readBy != null && readBy.contains(myUid);
                                boolean show = isFromPeer && !isSeen;
                                bellView.setVisibility(show ? View.VISIBLE : View.GONE);
                            } else {
                                bellView.setVisibility(View.GONE);
                            }
                            break;
                        }
                    }
                })
                .addOnFailureListener(e -> bellView.setVisibility(View.GONE));
        } catch (Exception ignored) {}
    }

    private void saveConversationToLocalCache(String peerUid, String peerName, String lastMessage) {
        if (currentUser == null) return;
        String myUid = currentUser.getUid();
        
        android.content.SharedPreferences prefs = getSharedPreferences("MeowssengerCache", MODE_PRIVATE);
        android.content.SharedPreferences.Editor editor = prefs.edit();
        
        String conversationKey = "conversation_" + myUid + "_" + peerUid;
        editor.putString(conversationKey + "_name", peerName);
        editor.putString(conversationKey + "_uid", peerUid);
        editor.putString(conversationKey + "_message", lastMessage);
        editor.putLong(conversationKey + "_timestamp", System.currentTimeMillis());
        
        editor.apply();
        android.util.Log.d("Meowssenger", "Saved conversation to local cache: " + peerName);
    }

    private void loadConversationsFromLocalCache() {
        if (currentUser == null) return;
        String myUid = currentUser.getUid();
        
        android.content.SharedPreferences prefs = getSharedPreferences("MeowssengerCache", MODE_PRIVATE);
        java.util.Map<String, ?> allPrefs = prefs.getAll();
        
        android.util.Log.d("Meowssenger", "Loading conversations from local cache for user: " + myUid);
        
        for (String key : allPrefs.keySet()) {
            if (key.startsWith("conversation_" + myUid + "_") && key.endsWith("_name")) {
                String peerUid = key.substring(("conversation_" + myUid + "_").length(), key.length() - 5);
                String peerName = prefs.getString(key, "");
                String lastMessage = prefs.getString("conversation_" + myUid + "_" + peerUid + "_message", "");
                
                android.util.Log.d("Meowssenger", "Loading from cache: " + peerName + " (UID: " + peerUid + ")");
                addConversationRow(peerName, peerUid, lastMessage);
            }
        }
    }



    // Removed inline message bubble rendering; messageContainer lists conversations only
    
    private void loadUserProfileImageForConversation(String userId, ImageView profileImageView) {
        if (userId == null || userId.isEmpty()) {
            android.util.Log.d("Meowssenger", "No userId found for conversation, using default profile image");
            return; // Keep default image
        }
        
        android.util.Log.d("Meowssenger", "Loading profile image for conversation user: " + userId);
        
        // Use comprehensive profile image loading utility
        ProfileImageUtils.loadUserProfileImage(userId, profileImageView, new ProfileImageUtils.OnProfileImageLoadedListener() {
            @Override
            public void onImageLoaded(boolean success, String source) {
                android.util.Log.d("Meowssenger", "Profile image loaded successfully from: " + source);
            }
            
            @Override
            public void onImageLoadFailed() {
                android.util.Log.d("Meowssenger", "No profile image found for conversation user, keeping default");
            }
        });
        
        // Start listening for real-time updates for this user
        UserProfileSyncManager.getInstance().startListeningForUser(userId);
    }
    
    private void loadConversationProfileImageFromBase64(ImageView imageView, String base64Data) {
        try {
            Bitmap bitmap = ImageUtils.base64ToBitmap(base64Data);
            if (bitmap != null) {
                imageView.setImageBitmap(bitmap);
                
                // Apply consistent circular styling
                ProfileImageUtils.applyCircularStyling(imageView);
                
                android.util.Log.d("Meowssenger", "Conversation profile image loaded successfully from base64 with circular styling");
            } else {
                android.util.Log.e("Meowssenger", "Failed to convert base64 to bitmap for conversation profile image");
            }
        } catch (Exception e) {
            android.util.Log.e("Meowssenger", "Error loading conversation profile image from base64", e);
        }
    }
    
    private void loadConversationProfileImageFromUrl(ImageView imageView, String imageUrl) {
        try {
            Glide.with(this)
                .load(imageUrl)
                .into(imageView);
            
            // Apply consistent circular styling
            ProfileImageUtils.applyCircularStyling(imageView);
            
            android.util.Log.d("Meowssenger", "Conversation profile image loaded successfully from URL with circular styling");
        } catch (Exception e) {
            android.util.Log.e("Meowssenger", "Error loading conversation profile image from URL", e);
        }
    }
    
    private void setupUserProfileSync() {
        // Create and store the listener reference
        userProfileListener = new UserProfileSyncManager.UserProfileUpdateListener() {
            @Override
            public void onUserProfileUpdated(String userId, String displayName, String imageData, String imageUrl) {
                android.util.Log.d("Meowssenger", "Received real-time user profile update: " + userId + " - " + displayName);
                runOnUiThread(() -> {
                    // Update all visible conversation profile images for this user
                    updateConversationProfileImages(userId, imageData, imageUrl);
                });
            }
            
            @Override
            public void onUserProfileRemoved(String userId) {
                android.util.Log.d("Meowssenger", "User profile removed: " + userId);
                runOnUiThread(() -> {
                    // Reset to default images for this user
                    updateConversationProfileImages(userId, null, null);
                });
            }
        };
        
        // Register for real-time user profile updates
        UserProfileSyncManager.getInstance().addListener(userProfileListener);
        
        android.util.Log.d("Meowssenger", "User profile sync listener registered");
    }
    
    /**
     * Update profile images for all visible conversations for a specific user
     */
    private void updateConversationProfileImages(String userId, String imageData, String imageUrl) {
        try {
            // Find all conversation views for this user and update their profile images
            for (int i = 0; i < messageLayout.getChildCount(); i++) {
                View conversationView = messageLayout.getChildAt(i);
                if (conversationView instanceof LinearLayout) {
                    LinearLayout conversationItem = (LinearLayout) conversationView;
                    String existingUid = (String) conversationItem.getTag();
                    if (existingUid != null && existingUid.equals(userId)) {
                        // Find the profile image view in this conversation
                        for (int j = 0; j < conversationItem.getChildCount(); j++) {
                            View child = conversationItem.getChildAt(j);
                            if (child instanceof ImageView) {
                                ImageView profileImageView = (ImageView) child;
                                android.util.Log.d("Meowssenger", "Updating conversation profile image for user " + userId);
                                UserProfileSyncManager.loadUserProfileImage(userId, imageData, imageUrl, profileImageView);
                                break; // Profile image is the first ImageView
                            }
                        }
                    }
                }
            }
        } catch (Exception e) {
            android.util.Log.e("Meowssenger", "Error updating conversation profile images for user: " + userId, e);
        }
    }
}
