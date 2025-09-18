package com.example.admin;

import com.google.firebase.Timestamp;

public class Notification {
    private String id;
    private String postId;
    private String postOwnerId;
    private String postOwnerEmail;
    private String actionUserId;
    private String actionUserEmail;
    private String actionUsername;
    private String type; // "like" or "comment"
    private String message;
    private String commentText; // for comment notifications
    private Timestamp timestamp;
    private boolean isRead;

    // Default constructor required for Firestore
    public Notification() {
        this.timestamp = Timestamp.now();
        this.isRead = false;
    }

    public Notification(String postId, String postOwnerId, String postOwnerEmail, 
                       String actionUserId, String actionUserEmail, String actionUsername, 
                       String type, String commentText) {
        this.postId = postId;
        this.postOwnerId = postOwnerId;
        this.postOwnerEmail = postOwnerEmail;
        this.actionUserId = actionUserId;
        this.actionUserEmail = actionUserEmail;
        this.actionUsername = actionUsername;
        this.type = type;
        this.commentText = commentText;
        this.timestamp = Timestamp.now();
        this.isRead = false;
        
        // Generate message based on type
        if ("like".equals(type)) {
            this.message = actionUsername + " liked your post";
        } else if ("comment".equals(type)) {
            this.message = actionUsername + " commented on your post";
        }
    }

    // Getters and Setters
    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getPostId() { return postId; }
    public void setPostId(String postId) { this.postId = postId; }

    public String getPostOwnerId() { return postOwnerId; }
    public void setPostOwnerId(String postOwnerId) { this.postOwnerId = postOwnerId; }

    public String getPostOwnerEmail() { return postOwnerEmail; }
    public void setPostOwnerEmail(String postOwnerEmail) { this.postOwnerEmail = postOwnerEmail; }

    public String getActionUserId() { return actionUserId; }
    public void setActionUserId(String actionUserId) { this.actionUserId = actionUserId; }

    public String getActionUserEmail() { return actionUserEmail; }
    public void setActionUserEmail(String actionUserEmail) { this.actionUserEmail = actionUserEmail; }

    public String getActionUsername() { return actionUsername; }
    public void setActionUsername(String actionUsername) { this.actionUsername = actionUsername; }

    public String getType() { return type; }
    public void setType(String type) { this.type = type; }

    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }

    public String getCommentText() { return commentText; }
    public void setCommentText(String commentText) { this.commentText = commentText; }

    public Timestamp getTimestamp() { return timestamp; }
    public void setTimestamp(Timestamp timestamp) { this.timestamp = timestamp; }

    public boolean isRead() { return isRead; }
    public void setRead(boolean read) { isRead = read; }
}
