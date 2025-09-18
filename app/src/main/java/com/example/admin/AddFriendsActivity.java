package com.example.admin;

import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import android.util.TypedValue;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.content.ContextCompat;

import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.auth.FirebaseUser;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class AddFriendsActivity extends AppCompatActivity {

    private static final String SEARCH_HISTORY_PREFS = "AddFriendsSearchHistory";
    private static final String SEARCH_HISTORY_KEY = "search_history";
    private static final int MAX_HISTORY_SIZE = 10;

    private ImageView btnBack;
    private EditText searchInput;
    private ImageView searchButton;
    private LinearLayout resultsContainer;
    private FirebaseFirestore db;
    private LinearLayout suggestedContainer;
    private LinearLayout searchHistoryContainer;
    private TextView clearHistoryBtn;
    private SharedPreferences searchHistoryPrefs;
    private AuthHelper authHelper;
    private FirebaseHelper firebaseHelper;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_add_friends);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        db = FirebaseFirestore.getInstance();
        searchHistoryPrefs = getSharedPreferences(SEARCH_HISTORY_PREFS, MODE_PRIVATE);
        authHelper = new AuthHelper(this);
        firebaseHelper = new FirebaseHelper();
        
        btnBack = findViewById(R.id.btnBack);
        searchInput = findViewById(R.id.search_input);
        searchButton = findViewById(R.id.search_button);
        resultsContainer = findViewById(R.id.results_container);
        suggestedContainer = findViewById(R.id.suggested_container);
        searchHistoryContainer = findViewById(R.id.search_history_container);
        clearHistoryBtn = findViewById(R.id.clear_history_btn);

        btnBack.setOnClickListener(v -> finish());
        searchButton.setOnClickListener(v -> performUserSearch());
        clearHistoryBtn.setOnClickListener(v -> clearSearchHistory());
        
        loadSuggestedFriends();
        loadSearchHistory();
    }

    private void performUserSearch() {
        String q = searchInput.getText().toString().trim();
        if (q.isEmpty()) {
            Toast.makeText(this, "Enter a username or email", Toast.LENGTH_SHORT).show();
            return;
        }

        resultsContainer.removeAllViews();

        // Search in Users or UserAccounts by username or email
        db.collection("Users")
                .whereGreaterThanOrEqualTo("username", q)
                .whereLessThanOrEqualTo("username", q + "\uf8ff")
                .get()
                .addOnSuccessListener(snap -> {
                    java.util.List<User> users = new java.util.ArrayList<>();
                    
                    for (com.google.firebase.firestore.DocumentSnapshot d : snap.getDocuments()) {
                        User u = new User();
                        u.setUid(d.getId());
                        
                        // Get the raw values from Firestore
                        String rawUsername = String.valueOf(d.get("username"));
                        String rawEmail = String.valueOf(d.get("email"));
                        
                        // Ensure we're using the correct field for display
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
                        
                        u.setUsername(displayUsername);
                        u.setEmail(rawEmail);
                        users.add(u);
                        
                        // Save each found username to search history
                        // This will accumulate with previous searches and only move duplicates to front
                        if (displayUsername != null && !displayUsername.equals("null") && !displayUsername.isEmpty()) {
                            saveSearchToHistory(displayUsername);
                        }
                    }
                    
                    renderUsers(users);
                })
                .addOnFailureListener(e -> Toast.makeText(this, "Search failed", Toast.LENGTH_SHORT).show());
    }

    private void loadSuggestedFriends() {
        // Simple heuristic: fetch a few users ordered by name; exclude current user when wired with auth
        db.collection("Users")
                .orderBy("username")
                .limit(10)
                .get()
                .addOnSuccessListener(snap -> {
                    suggestedContainer.removeAllViews();
                    for (com.google.firebase.firestore.DocumentSnapshot d : snap.getDocuments()) {
                        User u = new User();
                        u.setUid(d.getId());
                        
                        // Get the raw values from Firestore
                        String rawUsername = String.valueOf(d.get("username"));
                        String rawEmail = String.valueOf(d.get("email"));
                        
                        // Debug logging to see what's actually in the database
                        android.util.Log.d("AddFriends", "Document ID: " + d.getId());
                        android.util.Log.d("AddFriends", "Raw username field: " + rawUsername);
                        android.util.Log.d("AddFriends", "Raw email field: " + rawEmail);
                        
                        // Ensure we're using the correct field
                        String displayUsername = rawUsername;
                        
                        // If username field contains an email, try to extract username part
                        if (rawUsername != null && rawUsername.contains("@")) {
                            displayUsername = rawUsername.substring(0, rawUsername.indexOf("@"));
                            android.util.Log.d("AddFriends", "Username field contained email, extracted: " + displayUsername);
                            
                            // Custom username mapping (optional)
                            if ("mariel".equals(displayUsername)) {
                                displayUsername = "mars";
                            }
                        }
                        
                        // If username is null or "null", fallback to extracting from email
                        if (rawUsername == null || "null".equals(rawUsername) || rawUsername.trim().isEmpty()) {
                            if (rawEmail != null && rawEmail.contains("@")) {
                                displayUsername = rawEmail.substring(0, rawEmail.indexOf("@"));
                                android.util.Log.d("AddFriends", "Username was null, extracted from email: " + displayUsername);
                            } else {
                                displayUsername = "User";
                            }
                        }
                        
                        u.setUsername(displayUsername);
                        u.setEmail(rawEmail);
                        
                        android.util.Log.d("AddFriends", "Final display username: " + displayUsername);
                        
                        View chip = buildSuggestedChip(u);
                        suggestedContainer.addView(chip);
                    }
                })
                .addOnFailureListener(e -> {
                    android.util.Log.e("AddFriends", "Failed to load suggested friends", e);
                });
    }

    private View buildSuggestedChip(User user) {
        android.widget.LinearLayout chip = new android.widget.LinearLayout(this);
        chip.setOrientation(android.widget.LinearLayout.HORIZONTAL);
        chip.setPadding(dp(12), dp(8), dp(12), dp(8));
        chip.setBackgroundResource(R.drawable.rounded_card);
        chip.setElevation(dp(2));
        chip.setClickable(true);
        chip.setFocusable(true);
        // Resolve ripple selectable background properly from theme
        TypedValue out = new TypedValue();
        if (getTheme().resolveAttribute(android.R.attr.selectableItemBackgroundBorderless, out, true)) {
            chip.setForeground(ContextCompat.getDrawable(this, out.resourceId));
        }

        android.widget.ImageView avatar = new android.widget.ImageView(this);
        avatar.setImageResource(R.drawable.prof);
        android.widget.LinearLayout.LayoutParams avatarParams = new android.widget.LinearLayout.LayoutParams(dp(28), dp(28));
        avatar.setLayoutParams(avatarParams);
        avatar.setBackgroundResource(R.drawable.circle_shape);
        avatar.setScaleType(android.widget.ImageView.ScaleType.CENTER_CROP);

        android.widget.TextView name = new android.widget.TextView(this);
        name.setText(user.getUsername() != null ? user.getUsername() : "User");
        name.setTextColor(0xFF000000);
        name.setTextSize(14);
        name.setPadding(dp(8), 0, 0, 0);

        chip.addView(avatar);
        chip.addView(name);

        chip.setOnClickListener(v -> {
            // Send friend request
            sendFriendRequest(user);
        });

        android.widget.LinearLayout.LayoutParams lp = new android.widget.LinearLayout.LayoutParams(android.widget.LinearLayout.LayoutParams.WRAP_CONTENT, android.widget.LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, dp(8), 0);
        chip.setLayoutParams(lp);

        return chip;
    }

    private void renderUsers(List<User> users) {
        if (users.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText("No users found");
            empty.setTextColor(0xFF888888);
            empty.setPadding(dp(16), dp(12), dp(16), dp(12));
            resultsContainer.addView(empty);
            return;
        }

        for (User u : users) {
            View item = getLayoutInflater().inflate(R.layout.item_add_friend, resultsContainer, false);
            TextView name = item.findViewById(R.id.friend_name);
            TextView email = item.findViewById(R.id.friend_email);
            View addBtn = item.findViewById(R.id.add_friend_btn);
            name.setText(u.getUsername() != null ? u.getUsername() : "User");
            email.setText(u.getEmail() != null ? u.getEmail() : "");
            addBtn.setOnClickListener(v -> sendFriendRequest(u));
            resultsContainer.addView(item);
        }
    }

    private int dp(int value) {
        return Math.round(getResources().getDisplayMetrics().density * value);
    }

    private void saveSearchToHistory(String query) {
        // Get existing history as ordered list
        List<String> historyList = getSearchHistoryList();
        
        // Remove if exists (to avoid duplicates and put it at the front)
        historyList.remove(query);
        historyList.add(0, query); // Add to front
        
        // Limit history size
        if (historyList.size() > MAX_HISTORY_SIZE) {
            historyList = historyList.subList(0, MAX_HISTORY_SIZE);
        }
        
        // Save ordered history
        saveSearchHistoryList(historyList);
        
        // Refresh history display
        loadSearchHistory();
    }

    private void loadSearchHistory() {
        searchHistoryContainer.removeAllViews();
        List<String> historyList = getSearchHistoryList();
        
        if (historyList.isEmpty()) {
            TextView emptyText = new TextView(this);
            emptyText.setText("No search history");
            emptyText.setTextColor(0xFF888888);
            emptyText.setTextSize(12);
            emptyText.setPadding(dp(8), dp(4), dp(8), dp(4));
            searchHistoryContainer.addView(emptyText);
            return;
        }
        
        // Display history in chronological order (most recent first)
        for (String searchTerm : historyList) {
            View historyChip = buildHistoryChip(searchTerm);
            searchHistoryContainer.addView(historyChip);
        }
    }

    private View buildHistoryChip(String searchTerm) {
        // Create a card-style chip for search history
        androidx.cardview.widget.CardView chipCard = new androidx.cardview.widget.CardView(this);
        chipCard.setRadius(dp(16));
        chipCard.setCardElevation(dp(3));
        chipCard.setCardBackgroundColor(0xFFE3F2FD); // Light blue background
        chipCard.setClickable(true);
        chipCard.setFocusable(true);
        
        // Apply ripple effect
        TypedValue out = new TypedValue();
        if (getTheme().resolveAttribute(android.R.attr.selectableItemBackground, out, true)) {
            chipCard.setForeground(ContextCompat.getDrawable(this, out.resourceId));
        }

        // Inner container for the text
        LinearLayout innerContainer = new LinearLayout(this);
        innerContainer.setOrientation(LinearLayout.HORIZONTAL);
        innerContainer.setPadding(dp(12), dp(8), dp(12), dp(8));
        innerContainer.setGravity(android.view.Gravity.CENTER_VERTICAL);

        // Username text
        TextView searchText = new TextView(this);
        searchText.setText(searchTerm);
        searchText.setTextColor(0xFF1976D2); // Blue text color
        searchText.setTextSize(13);
        searchText.setMaxLines(1);
        searchText.setTypeface(searchText.getTypeface(), android.graphics.Typeface.BOLD);
        
        innerContainer.addView(searchText);
        chipCard.addView(innerContainer);
        
        chipCard.setOnClickListener(v -> {
            // Fill search input with history item and perform search
            searchInput.setText(searchTerm);
            performUserSearch();
        });

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, 
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        lp.setMargins(dp(4), 0, dp(4), 0);
        chipCard.setLayoutParams(lp);

        return chipCard;
    }

    private void clearSearchHistory() {
        searchHistoryPrefs.edit().remove(SEARCH_HISTORY_KEY + "_ordered").apply();
        loadSearchHistory();
        Toast.makeText(this, "Search history cleared", Toast.LENGTH_SHORT).show();
    }

    private List<String> getSearchHistoryList() {
        String historyString = searchHistoryPrefs.getString(SEARCH_HISTORY_KEY + "_ordered", "");
        List<String> historyList = new ArrayList<>();
        
        if (!historyString.isEmpty()) {
            String[] items = historyString.split("\\|");
            for (String item : items) {
                if (!item.trim().isEmpty()) {
                    historyList.add(item.trim());
                }
            }
        }
        
        return historyList;
    }

    private void saveSearchHistoryList(List<String> historyList) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < historyList.size(); i++) {
            if (i > 0) sb.append("|");
            sb.append(historyList.get(i));
        }
        searchHistoryPrefs.edit().putString(SEARCH_HISTORY_KEY + "_ordered", sb.toString()).apply();
    }

    private void sendFriendRequest(User targetUser) {
        FirebaseUser currentUser = authHelper.getCurrentUser();
        if (currentUser == null) {
            Toast.makeText(this, "Please log in to send friend requests", Toast.LENGTH_SHORT).show();
            return;
        }

        // Get current user's data
        authHelper.getUserData(currentUser.getUid(), new AuthHelper.OnUserDataListener() {
            @Override
            public void onUserDataSuccess(User currentUserData) {
                checkAlreadyFriendsAndSend(currentUserData, targetUser);
            }

            @Override
            public void onUserDataFailure(String error) {
                Toast.makeText(AddFriendsActivity.this, "Failed to send friend request: " + error, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void createFriendRequestNotification(User fromUser, User toUser) {
        // Create a friend request notification
        Notification friendRequest = new Notification();
        friendRequest.setType("friend_request");
        friendRequest.setActionUserId(fromUser.getUid());
        friendRequest.setActionUserEmail(fromUser.getEmail());
        friendRequest.setActionUsername(fromUser.getUsername());
        friendRequest.setPostOwnerId(toUser.getUid());
        friendRequest.setPostOwnerEmail(toUser.getEmail());
        friendRequest.setMessage(fromUser.getUsername() + " sent you a friend request");
        friendRequest.setRead(false);
        friendRequest.setTimestamp(com.google.firebase.Timestamp.now());

        // Save to Firestore
        firebaseHelper.createNotification(friendRequest, new FirebaseHelper.OnNotificationSaveListener() {
            @Override
            public void onNotificationSaveSuccess(Notification notification) {
                Toast.makeText(AddFriendsActivity.this, "Friend request sent to " + toUser.getUsername(), Toast.LENGTH_SHORT).show();
            }

            @Override
            public void onNotificationSaveFailure(String error) {
                Toast.makeText(AddFriendsActivity.this, "Failed to send friend request: " + error, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void checkAlreadyFriendsAndSend(User fromUser, User toUser) {
        try {
            FirebaseUser authUser = authHelper.getCurrentUser();
            if (authUser == null) {
                Toast.makeText(this, "Please log in to send friend requests", Toast.LENGTH_SHORT).show();
                return;
            }
            String myUid = authUser.getUid();
            String peerUid = toUser.getUid();
            FirebaseFirestore.getInstance()
                    .collection("userConversations").document(myUid)
                    .collection("peers").document(peerUid)
                    .get()
                    .addOnSuccessListener(snap -> {
                        if (snap != null && snap.exists()) {
                            Toast.makeText(AddFriendsActivity.this, toUser.getUsername() + " is already your friend", Toast.LENGTH_SHORT).show();
                        } else {
                            createFriendRequestNotification(fromUser, toUser);
                        }
                    })
                    .addOnFailureListener(e -> createFriendRequestNotification(fromUser, toUser));
        } catch (Exception e) {
            createFriendRequestNotification(fromUser, toUser);
        }
    }
}


