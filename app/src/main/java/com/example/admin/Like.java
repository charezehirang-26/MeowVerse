package com.example.admin;

import com.google.firebase.Timestamp;

public class Like {
    private String id;
    private String postId;
    private String userId;
    private String userEmail;
    private String username;
    private Timestamp timestamp;

    // Default constructor for Firestore
    public Like() {
    }

    public Like(String postId, String userId, String userEmail, String username) {
        this.postId = postId;
        this.userId = userId;
        this.userEmail = userEmail;
        this.username = username;
        this.timestamp = Timestamp.now();
    }

    // Getters and Setters
    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getPostId() {
        return postId;
    }

    public void setPostId(String postId) {
        this.postId = postId;
    }

    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public String getUserEmail() {
        return userEmail;
    }

    public void setUserEmail(String userEmail) {
        this.userEmail = userEmail;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public Timestamp getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(Timestamp timestamp) {
        this.timestamp = timestamp;
    }
}
