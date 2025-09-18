package com.example.admin;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;

public class notificationActivity extends AppCompatActivity {

    private static final String FP_NOTIF_PREF = "FurParentNotifications";

    private LinearLayout notificationContainer;
    private LinearLayout deleteToolbar;
    private TextView selectedCountText;
    private Button deleteSelectedButton;
    private FirebaseHelper firebaseHelper;
    private AuthHelper authHelper;
    private List<Notification> notifications = new ArrayList<>();
    private List<Notification> selectedNotifications = new ArrayList<>();
    private boolean isSelectionMode = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_notification);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        ImageView btnback = findViewById(R.id.btnback);
        notificationContainer = findViewById(R.id.notificationContainer);
        deleteToolbar = findViewById(R.id.delete_toolbar);
        selectedCountText = findViewById(R.id.selected_count);
        deleteSelectedButton = findViewById(R.id.delete_selected_btn);
        
        firebaseHelper = new FirebaseHelper();
        authHelper = new AuthHelper(this);

        btnback.setOnClickListener(new View.OnClickListener(){
            @Override
            public void onClick(View v){
                finish(); // Go back to previous screen
            }
        });

        deleteSelectedButton.setOnClickListener(v -> {
            deleteSelectedNotifications();
        });

        loadNotifications();
    }
    
    @Override
    protected void onResume() {
        super.onResume();
        // Refresh notifications when user returns to this activity
        Log.d("NotificationActivity", "onResume - refreshing notifications");
        loadNotifications();
    }

    private void loadNotifications() {
        FirebaseUser currentUser = authHelper.getCurrentUser();
        notificationContainer.removeAllViews();
        notifications.clear();
        
        if (currentUser != null) {
            Log.d("NotificationActivity", "Loading notifications for user: " + currentUser.getUid());
            // Load from Firestore first
            firebaseHelper.loadNotificationsForUser(currentUser.getUid(), new FirebaseHelper.OnNotificationsLoadListener() {
                @Override
                public void onNotificationsLoadSuccess(List<Notification> loadedNotifications) {
                    Log.d("NotificationActivity", "Loaded " + loadedNotifications.size() + " notifications from Firestore");
                    runOnUiThread(() -> {
                        notifications.addAll(loadedNotifications);
                        // Also load local appointment notifications
                        loadLocalAppointmentNotifications(currentUser);
                        
                        if (notifications.isEmpty()) {
                            addNoNotificationsMessage();
                        } else {
                            for (Notification notification : notifications) {
                                addNotificationView(notification);
                            }
                            // Mark all Firestore notifications as read
                            markAllNotificationsAsRead(currentUser.getUid());
                        }
                    });
                }

                @Override
                public void onNotificationsLoadFailure(String error) {
                    runOnUiThread(() -> {
                        Log.e("NotificationActivity", "Failed to load Firestore notifications: " + error);
                        // Even if Firestore fails, still show local appointment notifications
                        loadLocalAppointmentNotifications(currentUser);
                        if (notifications.isEmpty()) {
                            addNoNotificationsMessage();
                        } else {
                            for (Notification notification : notifications) {
                                addNotificationView(notification);
                            }
                        }
                    });
                }
            });
        } else {
            addNoNotificationsMessage();
        }
    }

    private void loadLocalAppointmentNotifications(FirebaseUser currentUser) {
        try {
            if (currentUser.getEmail() == null) return;
            String emailKey = currentUser.getEmail().toLowerCase();
            String spKey = "notifications_" + emailKey;
            SharedPreferences sp = getSharedPreferences(FP_NOTIF_PREF, MODE_PRIVATE);
            Set<String> entries = new HashSet<>(sp.getStringSet(spKey, new HashSet<>()));
            Log.d("NotificationActivity", "Loaded " + entries.size() + " local appointment notifications for " + emailKey);

            for (String entry : entries) {
                try {
                    int sep = entry.indexOf('|');
                    long ts = 0L;
                    String msg = entry;
                    if (sep > 0) {
                        ts = Long.parseLong(entry.substring(0, sep));
                        msg = entry.substring(sep + 1);
                    }
                    Notification n = new Notification();
                    n.setId("local|" + entry); // keep raw entry for deletion
                    n.setType("appointment");
                    n.setMessage(msg);
                    n.setRead(false);
                    n.setTimestamp(new com.google.firebase.Timestamp(new java.util.Date(ts > 0 ? ts : System.currentTimeMillis())));
                    notifications.add(n);
                } catch (Exception ignore) { }
            }
        } catch (Exception e) {
            Log.e("NotificationActivity", "Error loading local appointment notifications", e);
        }
    }

    private void addNotificationView(Notification notification) {
        View notificationView;
        
        // Use friend request layout ONLY for pending friend requests
        if ("friend_request".equals(notification.getType())) {
            notificationView = LayoutInflater.from(this).inflate(R.layout.friend_request_notification_item, notificationContainer, false);
        } else {
            // Use regular notification layout for accepted, declined, and all other types
            notificationView = LayoutInflater.from(this).inflate(R.layout.notification_item, notificationContainer, false);
        }
        
        TextView messageText = notificationView.findViewById(R.id.notification_message);
        TextView timeText = notificationView.findViewById(R.id.notification_time);
        TextView typeText = notificationView.findViewById(R.id.notification_type);
        CheckBox checkbox = notificationView.findViewById(R.id.notification_checkbox);
        View container = notificationView.findViewById(R.id.notification_item_container);
        
        // Create appropriate message based on notification type
        String message;
        if ("like".equals(notification.getType())) {
            message = notification.getActionUsername() + " liked your post";
        } else if ("comment".equals(notification.getType())) {
            String commentPreview = notification.getCommentText();
            if (commentPreview != null && commentPreview.length() > 50) {
                commentPreview = commentPreview.substring(0, 47) + "...";
            }
            message = notification.getActionUsername() + " commented: \"" + commentPreview + "\"";
        } else if ("appointment".equals(notification.getType())) {
            message = notification.getMessage();
            typeText.setText("📅");
        } else if ("friend_request".equals(notification.getType())) {
            message = notification.getActionUsername() + " sent you a friend request";
            typeText.setText("👤");
            // Only setup buttons for pending friend requests
            setupFriendRequestActions(notificationView, notification);
        } else if ("friend_request_accepted".equals(notification.getType())) {
            message = notification.getActionUsername() + " accepted your friend request. You are now friends! 🎉";
            typeText.setText("✅");
        } else if ("friend_request_declined".equals(notification.getType())) {
            message = notification.getActionUsername() + " declined your friend request";
            typeText.setText("❌");
        } else {
            message = notification.getMessage();
        }
        
        messageText.setText(message);
        
        // Format timestamp
        String timeAgo = formatTimeAgo(notification.getTimestamp());
        timeText.setText(timeAgo);
        
        // Set type indicator if not set for custom types
        if (typeText.getText() == null || typeText.getText().length() == 0) {
            if ("like".equals(notification.getType())) {
                typeText.setText("❤️");
            } else if ("comment".equals(notification.getType())) {
                typeText.setText("💬");
            }
        }
        
        // Set background based on read status
        if (!notification.isRead()) {
            container.setBackgroundColor(getResources().getColor(android.R.color.holo_blue_light));
        } else {
            container.setBackgroundColor(getResources().getColor(android.R.color.white));
        }
        
        container.setOnClickListener(v -> {
            if (isSelectionMode) {
                checkbox.setChecked(!checkbox.isChecked());
                if (checkbox.isChecked()) {
                    selectedNotifications.add(notification);
                } else {
                    selectedNotifications.remove(notification);
                }
                updateSelectedCount();
            } else {
                if ("appointment".equals(notification.getType())) {
                    // Show delete/close prompt instead of navigation
                    new AlertDialog.Builder(notificationActivity.this)
                            .setTitle("Appointment Response")
                            .setMessage(notification.getMessage())
                            .setPositiveButton("Delete", (d, w) -> {
                                deleteLocalAppointmentNotification(notification);
                                // Remove view from UI
                                notificationContainer.removeView(notificationView);
                            })
                            .setNegativeButton("Close", null)
                            .show();
                } else {
                    // Normal behavior for other types
                    markNotificationAsRead(notification);
                    container.setBackgroundColor(getResources().getColor(android.R.color.white));
                    navigateToNotificationTarget(notification);
                }
            }
        });
        
        container.setOnLongClickListener(v1 -> {
            if (!isSelectionMode) {
                enterSelectionMode();
                checkbox.setChecked(true);
                selectedNotifications.add(notification);
                updateSelectedCount();
                return true;
            }
            return false;
        });
        
        checkbox.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (isChecked) {
                selectedNotifications.add(notification);
            } else {
                selectedNotifications.remove(notification);
            }
            updateSelectedCount();
        });
        
        // Tag the view with notification ID for later reference
        notificationView.setTag(notification.getId());
        
        notificationContainer.addView(notificationView);
    }

    private void addNoNotificationsMessage() {
        TextView noNotificationsText = new TextView(this);
        noNotificationsText.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));
        noNotificationsText.setText("No notifications yet");
        noNotificationsText.setTextAlignment(View.TEXT_ALIGNMENT_CENTER);
        noNotificationsText.setTextSize(16);
        noNotificationsText.setPadding(24, 32, 24, 32);
        notificationContainer.addView(noNotificationsText);
    }

    private void markAllNotificationsAsRead(String userId) {
        firebaseHelper.markAllNotificationsAsRead(userId, new FirebaseHelper.OnNotificationUpdateListener() {
            @Override
            public void onNotificationUpdateSuccess() {
                Log.d("NotificationActivity", "All notifications marked as read");
            }

            @Override
            public void onNotificationUpdateFailure(String error) {
                Log.e("NotificationActivity", "Failed to mark notifications as read: " + error);
            }
        });
    }

    private void enterSelectionMode() {
        isSelectionMode = true;
        deleteToolbar.setVisibility(View.VISIBLE);
        selectedNotifications.clear();
        updateSelectedCount();
        
        // Show checkboxes for all notifications
        for (int i = 0; i < notificationContainer.getChildCount(); i++) {
            View child = notificationContainer.getChildAt(i);
            CheckBox checkbox = child.findViewById(R.id.notification_checkbox);
            if (checkbox != null) {
                checkbox.setVisibility(View.VISIBLE);
            }
        }
    }
    
    private void exitSelectionMode() {
        isSelectionMode = false;
        deleteToolbar.setVisibility(View.GONE);
        selectedNotifications.clear();
        updateSelectedCount();
        
        // Hide checkboxes for all notifications
        for (int i = 0; i < notificationContainer.getChildCount(); i++) {
            View child = notificationContainer.getChildAt(i);
            CheckBox checkbox = child.findViewById(R.id.notification_checkbox);
            if (checkbox != null) {
                checkbox.setVisibility(View.GONE);
                checkbox.setChecked(false);
            }
        }
    }
    
    private void updateSelectedCount() {
        selectedCountText.setText(selectedNotifications.size() + " selected");
    }
    
    private void markNotificationAsRead(Notification notification) {
        if (notification.getId() != null) {
            firebaseHelper.markNotificationAsRead(notification.getId(), new FirebaseHelper.OnNotificationUpdateListener() {
                @Override
                public void onNotificationUpdateSuccess() {
                    Log.d("NotificationActivity", "Notification marked as read: " + notification.getId());
                }

                @Override
                public void onNotificationUpdateFailure(String error) {
                    Log.e("NotificationActivity", "Failed to mark notification as read: " + error);
                }
            });
        }
    }
    
    private void deleteSelectedNotifications() {
        if (selectedNotifications.isEmpty()) {
            Toast.makeText(this, "No notifications selected", Toast.LENGTH_SHORT).show();
            return;
        }
        
        // Delete selected notifications from Firestore
        final int[] deletedCount = {0};
        final int totalToDelete = selectedNotifications.size();
        
        for (Notification notification : selectedNotifications) {
            if (notification.getId() != null) {
                firebaseHelper.deleteNotification(notification.getId(), new FirebaseHelper.OnNotificationDeleteListener() {
                    @Override
                    public void onNotificationDeleteSuccess() {
                        deletedCount[0]++;
                        Log.d("NotificationActivity", "Deleted notification: " + notification.getId());
                        
                        if (deletedCount[0] == totalToDelete) {
                            // All deletions completed
                            runOnUiThread(() -> {
                                // Remove from local list
                                notificationActivity.this.notifications.removeAll(selectedNotifications);
                                
                                // Refresh the UI
                                refreshNotificationList();
                                
                                // Exit selection mode
                                exitSelectionMode();
                                
                                Toast.makeText(notificationActivity.this, 
                                    deletedCount[0] + " notifications deleted", Toast.LENGTH_SHORT).show();
                            });
                        }
                    }

                    @Override
                    public void onNotificationDeleteFailure(String error) {
                        Log.e("NotificationActivity", "Failed to delete notification: " + error);
                        Log.e("NotificationActivity", "Notification ID: " + notification.getId());
                        Log.e("NotificationActivity", "Post Owner ID: " + notification.getPostOwnerId());
                        Log.e("NotificationActivity", "Current User ID: " + authHelper.getCurrentUser().getUid());
                        deletedCount[0]++;
                        
                        if (deletedCount[0] == totalToDelete) {
                            runOnUiThread(() -> {
                                Toast.makeText(notificationActivity.this, 
                                    "Some notifications could not be deleted: " + error, Toast.LENGTH_LONG).show();
                            });
                        }
                    }
                });
            }
        }
    }
    
    private void refreshNotificationList() {
        notificationContainer.removeAllViews();
        for (Notification notification : notifications) {
            addNotificationView(notification);
        }
    }
    
    private void navigateToNotificationTarget(Notification notification) {
        if (notification.getPostId() != null) {
            // Navigate to MeowSpace screen and scroll to the specific post
            Intent intent = new Intent(this, MeowSpace_Screen.class);
            intent.putExtra("scrollToPostId", notification.getPostId());
            intent.putExtra("notificationType", notification.getType());
            // Add flag to indicate this came from notification
            intent.putExtra("fromNotification", true);
            startActivity(intent);
            finish(); // Close notification activity
        } else {
            // If no post ID, just go to MeowSpace
            Intent intent = new Intent(this, MeowSpace_Screen.class);
            intent.putExtra("fromNotification", true);
            startActivity(intent);
            finish();
        }
    }
    
    private String formatTimeAgo(com.google.firebase.Timestamp timestamp) {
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
    
    private void deleteLocalAppointmentNotification(Notification notification) {
        try {
            FirebaseUser currentUser = authHelper.getCurrentUser();
            if (currentUser == null || currentUser.getEmail() == null) return;
            String emailKey = currentUser.getEmail().toLowerCase();
            String spKey = "notifications_" + emailKey;
            SharedPreferences sp = getSharedPreferences(FP_NOTIF_PREF, MODE_PRIVATE);
            Set<String> entries = new HashSet<>(sp.getStringSet(spKey, new HashSet<>()));
            String id = notification.getId();
            if (id != null && id.startsWith("local|")) {
                String raw = id.substring("local|".length());
                if (entries.remove(raw)) {
                    sp.edit().putStringSet(spKey, entries).apply();
                }
            }
        } catch (Exception e) {
            Log.e("NotificationActivity", "Error deleting local appointment notification", e);
        }
    }
    
    private void setupFriendRequestActions(View notificationView, Notification notification) {
        View acceptButton = notificationView.findViewById(R.id.accept_button);
        View declineButton = notificationView.findViewById(R.id.decline_button);
        View actionsContainer = notificationView.findViewById(R.id.friend_request_actions);
        
        // Only show buttons for pending friend requests
        if ("friend_request".equals(notification.getType())) {
            actionsContainer.setVisibility(View.VISIBLE);
            
            acceptButton.setOnClickListener(v -> {
                Log.d("NotificationActivity", "Accept button clicked for friend request from: " + notification.getActionUsername());
                Toast.makeText(this, "Processing accept request...", Toast.LENGTH_SHORT).show();
                acceptFriendRequest(notification);
                // Hide buttons immediately after clicking
                actionsContainer.setVisibility(View.GONE);
            });
            
            declineButton.setOnClickListener(v -> {
                Log.d("NotificationActivity", "Decline button clicked for friend request from: " + notification.getActionUsername());
                Toast.makeText(this, "Processing decline request...", Toast.LENGTH_SHORT).show();
                declineFriendRequest(notification);
                // Hide buttons immediately after clicking
                actionsContainer.setVisibility(View.GONE);
            });
        } else {
            // Hide buttons for already processed requests (accepted, declined, or other types)
            actionsContainer.setVisibility(View.GONE);
        }
    }
    
    private void acceptFriendRequest(Notification friendRequest) {
        Log.d("NotificationActivity", "acceptFriendRequest called for: " + friendRequest.getActionUsername());
        
        // Get current user info first
        FirebaseUser currentUser = authHelper.getCurrentUser();
        if (currentUser == null) {
            Log.e("NotificationActivity", "No current user found");
            Toast.makeText(this, "Please log in to accept friend requests", Toast.LENGTH_SHORT).show();
            return;
        }
        
        Log.d("NotificationActivity", "Current user UID: " + currentUser.getUid());

        // Get current user's data from the correct collection (Users with capital U)
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        db.collection("Users").document(currentUser.getUid()).get()
                .addOnSuccessListener(documentSnapshot -> {
                    if (documentSnapshot.exists()) {
                        // Extract username similar to AddFriendsActivity logic
                        String rawUsername = String.valueOf(documentSnapshot.get("username"));
                        String rawEmail = String.valueOf(documentSnapshot.get("email"));
                        
                        String displayUsername = rawUsername;
                        
                        // If username field contains an email, try to extract username part
                        if (rawUsername != null && rawUsername.contains("@")) {
                            displayUsername = rawUsername.substring(0, rawUsername.indexOf("@"));
                            // Custom username mapping (optional)
                            if ("mariel".equals(displayUsername)) {
                                displayUsername = "mars";
                            }
                        }
                        
                        // If username is null or "null", fallback to extracting from email
                        if (rawUsername == null || "null".equals(rawUsername) || rawUsername.trim().isEmpty()) {
                            if (rawEmail != null && rawEmail.contains("@")) {
                                displayUsername = rawEmail.substring(0, rawEmail.indexOf("@"));
                            } else {
                                displayUsername = "User";
                            }
                        }

                        // Create acceptance notification for the original requester
                        Notification acceptNotification = new Notification();
                        acceptNotification.setType("friend_request_accepted");
                        acceptNotification.setActionUserId(currentUser.getUid()); // Current user accepting
                        acceptNotification.setActionUserEmail(rawEmail);
                        acceptNotification.setActionUsername(displayUsername); // Proper username
                        acceptNotification.setPostOwnerId(friendRequest.getActionUserId()); // Original requester
                        acceptNotification.setPostOwnerEmail(friendRequest.getActionUserEmail());
                        acceptNotification.setMessage(displayUsername + " accepted your friend request. You are now friends! 🎉");
                        acceptNotification.setRead(false);
                        acceptNotification.setTimestamp(com.google.firebase.Timestamp.now());

                        // Log the notification details before saving
                        Log.d("NotificationActivity", "Creating accept notification:");
                        Log.d("NotificationActivity", "  Type: " + acceptNotification.getType());
                        Log.d("NotificationActivity", "  ActionUserId: " + acceptNotification.getActionUserId());
                        Log.d("NotificationActivity", "  ActionUsername: " + acceptNotification.getActionUsername());
                        Log.d("NotificationActivity", "  PostOwnerId: " + acceptNotification.getPostOwnerId());
                        Log.d("NotificationActivity", "  Message: " + acceptNotification.getMessage());

                        // Save acceptance notification and create conversation entries for both users
                        FirebaseHelper firebaseHelper = new FirebaseHelper();
                        // Capture variables as final for inner class usage
                        final String accepterUidFinal = currentUser.getUid();
                        final String accepterNameFinal = displayUsername;
                        final String requesterUidFinal = friendRequest.getActionUserId();
                        final String requesterNameFinal = friendRequest.getActionUsername();
                        final Notification friendRequestFinal = friendRequest;
                        firebaseHelper.createNotification(acceptNotification, new FirebaseHelper.OnNotificationSaveListener() {
                            @Override
                            public void onNotificationSaveSuccess(Notification notification) {
                                Log.d("NotificationActivity", "Accept notification saved successfully with ID: " + notification.getId());
                                Toast.makeText(notificationActivity.this, "Friend request accepted! " + requesterNameFinal + " will be notified.", Toast.LENGTH_SHORT).show();
                                // Update the original notification message and hide buttons
                                updateNotificationMessage(friendRequestFinal, "You accepted " + requesterNameFinal + "'s friend request");
                                // Also ensure buttons remain hidden
                                hideNotificationButtons(friendRequestFinal);
                                
                                // Create mutual conversation summaries for both users so they appear as mutual friends
                                createMutualConversationEntries(accepterUidFinal, accepterNameFinal, requesterUidFinal, requesterNameFinal);

                                // Optional: Show success message about being friends
                                new android.os.Handler().postDelayed(() -> {
                                    Toast.makeText(notificationActivity.this, "You are now friends with " + requesterNameFinal + "! 🎉", Toast.LENGTH_LONG).show();
                                }, 1500);
                            }

                            @Override
                            public void onNotificationSaveFailure(String error) {
                                Log.e("NotificationActivity", "Failed to save accept notification: " + error);
                                Toast.makeText(notificationActivity.this, "Friend request accepted but failed to notify sender: " + error, Toast.LENGTH_SHORT).show();
                            }
                        });
                    } else {
                        Toast.makeText(notificationActivity.this, "User data not found", Toast.LENGTH_SHORT).show();
                    }
                })
                .addOnFailureListener(e -> {
                    Toast.makeText(notificationActivity.this, "Failed to get user data: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
    }

    private void createMutualConversationEntries(String accepterUid, String accepterName, String requesterUid, String requesterName) {
        try {
            FirebaseFirestore db = FirebaseFirestore.getInstance();

            java.util.Map<String, Object> forAccepter = new java.util.HashMap<>();
            forAccepter.put("peerUid", requesterUid);
            forAccepter.put("peerName", sanitizeName(requesterName));
            forAccepter.put("lastMessage", "");
            forAccepter.put("updatedAt", com.google.firebase.firestore.FieldValue.serverTimestamp());

            java.util.Map<String, Object> forRequester = new java.util.HashMap<>();
            forRequester.put("peerUid", accepterUid);
            forRequester.put("peerName", sanitizeName(accepterName));
            forRequester.put("lastMessage", "");
            forRequester.put("updatedAt", com.google.firebase.firestore.FieldValue.serverTimestamp());

            db.collection("userConversations").document(accepterUid)
                    .collection("peers").document(requesterUid)
                    .set(forAccepter)
                    .addOnFailureListener(e -> Log.e("NotificationActivity", "Failed to create accepter conversation entry", e));

            db.collection("userConversations").document(requesterUid)
                    .collection("peers").document(accepterUid)
                    .set(forRequester)
                    .addOnFailureListener(e -> Log.e("NotificationActivity", "Failed to create requester conversation entry", e));
        } catch (Exception e) {
            Log.e("NotificationActivity", "Error creating mutual conversation entries", e);
        }
    }

    private String sanitizeName(String name) {
        if (name == null || name.trim().isEmpty() || "null".equalsIgnoreCase(name.trim())) return "Friend";
        if (name.contains("@")) return name.substring(0, name.indexOf("@"));
        return name;
    }
    
    private void declineFriendRequest(Notification friendRequest) {
        // Get current user info first
        FirebaseUser currentUser = authHelper.getCurrentUser();
        if (currentUser == null) {
            Toast.makeText(this, "Please log in to decline friend requests", Toast.LENGTH_SHORT).show();
            return;
        }

        // Get current user's data from the correct collection (Users with capital U)
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        db.collection("Users").document(currentUser.getUid()).get()
                .addOnSuccessListener(documentSnapshot -> {
                    if (documentSnapshot.exists()) {
                        // Extract username similar to AddFriendsActivity logic
                        String rawUsername = String.valueOf(documentSnapshot.get("username"));
                        String rawEmail = String.valueOf(documentSnapshot.get("email"));
                        
                        String displayUsername = rawUsername;
                        
                        // If username field contains an email, try to extract username part
                        if (rawUsername != null && rawUsername.contains("@")) {
                            displayUsername = rawUsername.substring(0, rawUsername.indexOf("@"));
                            // Custom username mapping (optional)
                            if ("mariel".equals(displayUsername)) {
                                displayUsername = "mars";
                            }
                        }
                        
                        // If username is null or "null", fallback to extracting from email
                        if (rawUsername == null || "null".equals(rawUsername) || rawUsername.trim().isEmpty()) {
                            if (rawEmail != null && rawEmail.contains("@")) {
                                displayUsername = rawEmail.substring(0, rawEmail.indexOf("@"));
                            } else {
                                displayUsername = "User";
                            }
                        }

                        // Create decline notification for the original requester
                        Notification declineNotification = new Notification();
                        declineNotification.setType("friend_request_declined");
                        declineNotification.setActionUserId(currentUser.getUid()); // Current user declining
                        declineNotification.setActionUserEmail(rawEmail);
                        declineNotification.setActionUsername(displayUsername); // Proper username
                        declineNotification.setPostOwnerId(friendRequest.getActionUserId()); // Original requester
                        declineNotification.setPostOwnerEmail(friendRequest.getActionUserEmail());
                        declineNotification.setMessage(displayUsername + " declined your friend request");
                        declineNotification.setRead(false);
                        declineNotification.setTimestamp(com.google.firebase.Timestamp.now());

                        // Log the notification details before saving
                        Log.d("NotificationActivity", "Creating decline notification:");
                        Log.d("NotificationActivity", "  Type: " + declineNotification.getType());
                        Log.d("NotificationActivity", "  ActionUserId: " + declineNotification.getActionUserId());
                        Log.d("NotificationActivity", "  ActionUsername: " + declineNotification.getActionUsername());
                        Log.d("NotificationActivity", "  PostOwnerId: " + declineNotification.getPostOwnerId());
                        Log.d("NotificationActivity", "  Message: " + declineNotification.getMessage());

                        // Save decline notification
                        FirebaseHelper firebaseHelper = new FirebaseHelper();
                        firebaseHelper.createNotification(declineNotification, new FirebaseHelper.OnNotificationSaveListener() {
                            @Override
                            public void onNotificationSaveSuccess(Notification notification) {
                                Log.d("NotificationActivity", "Decline notification saved successfully with ID: " + notification.getId());
                                Toast.makeText(notificationActivity.this, "Friend request declined. " + friendRequest.getActionUsername() + " will be notified.", Toast.LENGTH_SHORT).show();
                                // Update the original notification message and hide buttons
                                updateNotificationMessage(friendRequest, "You declined " + friendRequest.getActionUsername() + "'s friend request");
                                // Also ensure buttons remain hidden
                                hideNotificationButtons(friendRequest);
                            }

                            @Override
                            public void onNotificationSaveFailure(String error) {
                                Log.e("NotificationActivity", "Failed to save decline notification: " + error);
                                Toast.makeText(notificationActivity.this, "Friend request declined but failed to notify sender: " + error, Toast.LENGTH_SHORT).show();
                            }
                        });
                    } else {
                        Toast.makeText(notificationActivity.this, "User data not found", Toast.LENGTH_SHORT).show();
                    }
                })
                .addOnFailureListener(e -> {
                    Toast.makeText(notificationActivity.this, "Failed to get user data: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
    }
    
    private void hideNotificationButtons(Notification notification) {
        // Find the notification view in the container and hide its action buttons
        for (int i = 0; i < notificationContainer.getChildCount(); i++) {
            View notificationView = notificationContainer.getChildAt(i);
            if (notificationView.getTag() != null && notificationView.getTag().equals(notification.getId())) {
                View actionsContainer = notificationView.findViewById(R.id.friend_request_actions);
                if (actionsContainer != null) {
                    actionsContainer.setVisibility(View.GONE);
                    Log.d("NotificationActivity", "Hidden action buttons for notification: " + notification.getId());
                }
                break;
            }
        }
    }

    private String getCurrentUsername() {
        // Get current user's username - you might want to cache this
        FirebaseUser currentUser = authHelper.getCurrentUser();
        if (currentUser != null) {
            return currentUser.getDisplayName() != null ? currentUser.getDisplayName() : "You";
        }
        return "You";
    }
    
    private void updateNotificationMessage(Notification notification, String newMessage) {
        // Find the notification view and update its message
        for (int i = 0; i < notificationContainer.getChildCount(); i++) {
            View child = notificationContainer.getChildAt(i);
            TextView messageText = child.findViewById(R.id.notification_message);
            if (messageText != null && messageText.getText().toString().contains(notification.getActionUsername())) {
                messageText.setText(newMessage);
                break;
            }
        }
    }
    
    @Override
    public void onBackPressed() {
        if (isSelectionMode) {
            exitSelectionMode();
        } else {
            super.onBackPressed();
        }
    }
}

