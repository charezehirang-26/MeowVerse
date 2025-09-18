package com.example.admin;

import com.google.firebase.Timestamp;
import java.util.List;
import java.util.ArrayList;

public class Post {
    private String id;
    private String userId;
    private String username;
    private String userEmail;
    private String caption;
    private String imageData;
    private Timestamp timestamp;
    private int likes;
    private int comments;
    private String location;
    private List<String> tags;
    private double latitude;
    private double longitude;
    private String locationName;

    // Default constructor required for Firestore
    public Post() {
        this.tags = new ArrayList<>();
        this.timestamp = Timestamp.now();
        this.likes = 0;
        this.comments = 0;
    }

    public Post(String userId, String username, String userEmail, String caption, String imageData) {
        this(userId, username, userEmail, caption, imageData, null, new ArrayList<>(), 0.0, 0.0, null);
    }

    public Post(String userId, String username, String userEmail, String caption, String imageData, 
                String location, List<String> tags, double latitude, double longitude, String locationName) {
        this.userId = userId;
        this.username = username;
        this.userEmail = userEmail;
        this.caption = caption;
        this.imageData = imageData;
        this.location = location;
        this.tags = tags != null ? tags : new ArrayList<>();
        this.latitude = latitude;
        this.longitude = longitude;
        this.locationName = locationName;
        this.timestamp = Timestamp.now();
        this.likes = 0;
        this.comments = 0;
    }

    // Getters and Setters
    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }

    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }

    public String getUserEmail() { return userEmail; }
    public void setUserEmail(String userEmail) { this.userEmail = userEmail; }

    public String getCaption() { return caption; }
    public void setCaption(String caption) { this.caption = caption; }

    public String getImageData() { return imageData; }
    public void setImageData(String imageData) { this.imageData = imageData; }

    // Backward compatibility
    public String getImageUrl() { return imageData; }
    public void setImageUrl(String imageUrl) { this.imageData = imageUrl; }

    public Timestamp getTimestamp() { return timestamp; }
    public void setTimestamp(Timestamp timestamp) { this.timestamp = timestamp; }

    public int getLikes() { return likes; }
    public void setLikes(int likes) { this.likes = likes; }

    public int getComments() { return comments; }
    public void setComments(int comments) { this.comments = comments; }

    public String getLocation() { return location; }
    public void setLocation(String location) { this.location = location; }

    public List<String> getTags() { return tags != null ? tags : new ArrayList<>(); }
    public void setTags(List<String> tags) { this.tags = tags != null ? tags : new ArrayList<>(); }

    public double getLatitude() { return latitude; }
    public void setLatitude(double latitude) { this.latitude = latitude; }

    public double getLongitude() { return longitude; }
    public void setLongitude(double longitude) { this.longitude = longitude; }

    public String getLocationName() { return locationName; }
    public void setLocationName(String locationName) { this.locationName = locationName; }

    // Helper methods
    public void addTag(String tag) {
        if (this.tags == null) this.tags = new ArrayList<>();
        if (tag != null && !tag.trim().isEmpty() && !this.tags.contains(tag.trim())) {
            this.tags.add(tag.trim());
        }
    }

    public boolean hasLocation() { return location != null && !location.trim().isEmpty(); }
    public boolean hasTags() { return tags != null && !tags.isEmpty(); }
    public boolean hasImage() { return imageData != null && !imageData.trim().isEmpty(); }
}
