package com.example.admin;

import android.graphics.Bitmap;
import android.util.Base64;
import android.util.Log;

import androidx.annotation.NonNull;

import com.google.android.gms.tasks.OnCompleteListener;
import com.google.android.gms.tasks.OnFailureListener;
import com.google.android.gms.tasks.OnSuccessListener;
import com.google.android.gms.tasks.Task;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;
import com.google.firebase.firestore.QuerySnapshot;

import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.List;

public class FirebaseHelper {
    private static final String TAG = "FirebaseHelper";
    private static final String POSTS_COLLECTION = "posts";

    private final FirebaseFirestore db;

    public FirebaseHelper() {
        db = FirebaseFirestore.getInstance();
    }
    
    public String convertImageToBase64(Bitmap bitmap) {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        bitmap.compress(Bitmap.CompressFormat.JPEG, 80, baos);
        return Base64.encodeToString(baos.toByteArray(), Base64.DEFAULT);
    }

    public void savePost(Post post, OnPostSaveListener listener) {
        Log.d(TAG, "Attempting to save post to Firestore...");
        Log.d(TAG, "Post userId: " + post.getUserId());
        Log.d(TAG, "Post caption: " + post.getCaption());
        Log.d(TAG, "Post has image: " + (post.getImageData() != null && !post.getImageData().isEmpty()));
        
        db.collection(POSTS_COLLECTION)
                .add(post)
                .addOnSuccessListener(documentReference -> {
                    Log.d(TAG, "Post saved successfully with ID: " + documentReference.getId());
                    post.setId(documentReference.getId());
                    listener.onPostSaveSuccess(post);
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Failed to save post: " + e.getMessage(), e);
                    listener.onPostSaveFailure(e.getMessage());
                });
    }

    public void loadPosts(OnPostsLoadListener listener) {
        loadPostsWithQuery(db.collection(POSTS_COLLECTION)
                .orderBy("timestamp", com.google.firebase.firestore.Query.Direction.DESCENDING), listener);
    }

    public void loadPostsByUser(String userId, OnPostsLoadListener listener) {
        loadPostsWithQuery(db.collection(POSTS_COLLECTION)
                .whereEqualTo("userId", userId)
                .orderBy("timestamp", com.google.firebase.firestore.Query.Direction.DESCENDING), listener);
    }

    public void loadPostsByTag(String tag, OnPostsLoadListener listener) {
        loadPostsWithQuery(db.collection(POSTS_COLLECTION)
                .whereArrayContains("tags", tag)
                .orderBy("timestamp", com.google.firebase.firestore.Query.Direction.DESCENDING), listener);
    }

    public void loadPostsByLocation(String location, OnPostsLoadListener listener) {
        loadPostsWithQuery(db.collection(POSTS_COLLECTION)
                .whereEqualTo("location", location)
                .orderBy("timestamp", com.google.firebase.firestore.Query.Direction.DESCENDING), listener);
    }

    public void searchPostsByCaption(String searchTerm, OnPostsLoadListener listener) {
        db.collection(POSTS_COLLECTION)
                .orderBy("timestamp", com.google.firebase.firestore.Query.Direction.DESCENDING)
                .get()
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        List<Post> posts = new ArrayList<>();
                        String lowerSearchTerm = searchTerm.toLowerCase();
                        
                        for (QueryDocumentSnapshot document : task.getResult()) {
                            Post post = document.toObject(Post.class);
                            if (post != null) {
                                post.setId(document.getId());
                                
                                // Fix userId if missing (same as loadPostsWithQuery)
                                if (post.getUserId() == null || post.getUserId().isEmpty()) {
                                    String directUserId = document.getString("userId");
                                    if (directUserId != null && !directUserId.isEmpty()) {
                                        post.setUserId(directUserId);
                                    }
                                }
                                
                                if (post.getCaption().toLowerCase().contains(lowerSearchTerm) ||
                                    post.getLocation() != null && post.getLocation().toLowerCase().contains(lowerSearchTerm)) {
                                    posts.add(post);
                                }
                            }
                        }
                        listener.onPostsLoadSuccess(posts);
                    } else {
                        listener.onPostsLoadFailure(task.getException().getMessage());
                    }
                });
    }

    private void loadPostsWithQuery(com.google.firebase.firestore.Query query, OnPostsLoadListener listener) {
        query.get().addOnCompleteListener(task -> {
            if (task.isSuccessful()) {
                List<Post> posts = new ArrayList<>();
                for (QueryDocumentSnapshot document : task.getResult()) {
                    Log.d(TAG, "🔍 Loading post document: " + document.getId());
                    Log.d(TAG, "   - Document data: " + document.getData());
                    Log.d(TAG, "   - userId field: " + document.getString("userId"));
                    Log.d(TAG, "   - username field: " + document.getString("username"));
                    Log.d(TAG, "   - userEmail field: " + document.getString("userEmail"));
                    
                    Post post = document.toObject(Post.class);
                    if (post != null) {
                        post.setId(document.getId());
                        
                        // CRITICAL DEBUG: Check if userId was loaded correctly
                        Log.d(TAG, "🔍 Post object after toObject():");
                        Log.d(TAG, "   - Post userId: " + post.getUserId());
                        Log.d(TAG, "   - Post username: " + post.getUsername());
                        Log.d(TAG, "   - Post userEmail: " + post.getUserEmail());
                        
                        // If userId is null, try to get it from the document directly
                        if (post.getUserId() == null || post.getUserId().isEmpty()) {
                            String directUserId = document.getString("userId");
                            if (directUserId != null && !directUserId.isEmpty()) {
                                Log.d(TAG, "🔧 FIXING: Setting userId from document directly: " + directUserId);
                                post.setUserId(directUserId);
                            } else {
                                Log.e(TAG, "❌ CRITICAL: No userId found in document or post object!");
                            }
                        }
                        
                        posts.add(post);
                    }
                }
                listener.onPostsLoadSuccess(posts);
            } else {
                listener.onPostsLoadFailure(task.getException().getMessage());
            }
        });
    }

    public void deletePost(String postId, OnPostDeleteListener listener) {
        db.collection(POSTS_COLLECTION)
                .document(postId)
                .delete()
                .addOnSuccessListener(aVoid -> listener.onPostDeleteSuccess())
                .addOnFailureListener(e -> listener.onPostDeleteFailure(e.getMessage()));
    }

    // Interfaces for callbacks
    public interface OnPostSaveListener {
        void onPostSaveSuccess(Post post);
        void onPostSaveFailure(String error);
    }

    public interface OnPostsLoadListener {
        void onPostsLoadSuccess(List<Post> posts);
        void onPostsLoadFailure(String error);
    }

    public interface OnPostDeleteListener {
        void onPostDeleteSuccess();
        void onPostDeleteFailure(String error);
    }

    // Notification methods
    public void createNotification(Notification notification, OnNotificationSaveListener listener) {
        db.collection("notifications")
                .add(notification)
                .addOnSuccessListener(documentReference -> {
                    Log.d(TAG, "Notification saved successfully with ID: " + documentReference.getId());
                    notification.setId(documentReference.getId());
                    listener.onNotificationSaveSuccess(notification);
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Failed to save notification: " + e.getMessage(), e);
                    listener.onNotificationSaveFailure(e.getMessage());
                });
    }

    public void loadNotificationsForUser(String userId, OnNotificationsLoadListener listener) {
        db.collection("notifications")
                .whereEqualTo("postOwnerId", userId)
                .get()
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        List<Notification> notifications = new ArrayList<>();
                        for (com.google.firebase.firestore.QueryDocumentSnapshot document : task.getResult()) {
                            Notification notification = document.toObject(Notification.class);
                            if (notification != null) {
                                notification.setId(document.getId());
                                notifications.add(notification);
                            }
                        }
                        // Sort notifications by timestamp in descending order (newest first)
                        notifications.sort((n1, n2) -> {
                            if (n1.getTimestamp() == null && n2.getTimestamp() == null) return 0;
                            if (n1.getTimestamp() == null) return 1;
                            if (n2.getTimestamp() == null) return -1;
                            return n2.getTimestamp().compareTo(n1.getTimestamp());
                        });
                        listener.onNotificationsLoadSuccess(notifications);
                    } else {
                        listener.onNotificationsLoadFailure(task.getException().getMessage());
                    }
                });
    }

    public void getUnreadNotificationCount(String userId, OnNotificationCountListener listener) {
        db.collection("notifications")
                .whereEqualTo("postOwnerId", userId)
                .get()
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        int count = 0;
                        for (com.google.firebase.firestore.QueryDocumentSnapshot document : task.getResult()) {
                            Boolean isRead = document.getBoolean("isRead");
                            if (isRead != null && !isRead) {
                                count++;
                            }
                        }
                        listener.onNotificationCountSuccess(count);
                    } else {
                        listener.onNotificationCountFailure(task.getException().getMessage());
                    }
                });
    }

    public void markNotificationAsRead(String notificationId, OnNotificationUpdateListener listener) {
        db.collection("notifications")
                .document(notificationId)
                .update("isRead", true)
                .addOnSuccessListener(aVoid -> listener.onNotificationUpdateSuccess())
                .addOnFailureListener(e -> listener.onNotificationUpdateFailure(e.getMessage()));
    }

    public void markAllNotificationsAsRead(String userId, OnNotificationUpdateListener listener) {
        db.collection("notifications")
                .whereEqualTo("postOwnerId", userId)
                .get()
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        com.google.firebase.firestore.WriteBatch batch = db.batch();
                        for (com.google.firebase.firestore.QueryDocumentSnapshot document : task.getResult()) {
                            Boolean isRead = document.getBoolean("isRead");
                            if (isRead != null && !isRead) {
                                batch.update(document.getReference(), "isRead", true);
                            }
                        }
                        batch.commit()
                                .addOnSuccessListener(aVoid -> listener.onNotificationUpdateSuccess())
                                .addOnFailureListener(e -> listener.onNotificationUpdateFailure(e.getMessage()));
                    } else {
                        listener.onNotificationUpdateFailure(task.getException().getMessage());
                    }
                });
    }

    public void deleteNotification(String notificationId, OnNotificationDeleteListener listener) {
        db.collection("notifications")
                .document(notificationId)
                .delete()
                .addOnSuccessListener(aVoid -> listener.onNotificationDeleteSuccess())
                .addOnFailureListener(e -> listener.onNotificationDeleteFailure(e.getMessage()));
    }

    // Notification interfaces
    public interface OnNotificationSaveListener {
        void onNotificationSaveSuccess(Notification notification);
        void onNotificationSaveFailure(String error);
    }

    public interface OnNotificationsLoadListener {
        void onNotificationsLoadSuccess(List<Notification> notifications);
        void onNotificationsLoadFailure(String error);
    }

    public interface OnNotificationCountListener {
        void onNotificationCountSuccess(int count);
        void onNotificationCountFailure(String error);
    }

    public interface OnNotificationUpdateListener {
        void onNotificationUpdateSuccess();
        void onNotificationUpdateFailure(String error);
    }

    public interface OnNotificationDeleteListener {
        void onNotificationDeleteSuccess();
        void onNotificationDeleteFailure(String error);
    }

    // Comment methods
    public void addComment(Comment comment, OnCommentSaveListener listener) {
        db.collection("comments")
                .add(comment)
                .addOnSuccessListener(documentReference -> {
                    Log.d(TAG, "Comment saved successfully with ID: " + documentReference.getId());
                    comment.setId(documentReference.getId());
                    listener.onCommentSaveSuccess(comment);
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Failed to save comment: " + e.getMessage(), e);
                    listener.onCommentSaveFailure(e.getMessage());
                });
    }

    public void loadCommentsForPost(String postId, OnCommentsLoadListener listener) {
        db.collection("comments")
                .whereEqualTo("postId", postId)
                .get()
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        List<Comment> comments = new ArrayList<>();
                        for (com.google.firebase.firestore.QueryDocumentSnapshot document : task.getResult()) {
                            Comment comment = document.toObject(Comment.class);
                            if (comment != null) {
                                comment.setId(document.getId());
                                comments.add(comment);
                            }
                        }
                        // Sort comments by timestamp (oldest first)
                        comments.sort((c1, c2) -> {
                            if (c1.getTimestamp() == null && c2.getTimestamp() == null) return 0;
                            if (c1.getTimestamp() == null) return -1;
                            if (c2.getTimestamp() == null) return 1;
                            return c1.getTimestamp().compareTo(c2.getTimestamp());
                        });
                        listener.onCommentsLoadSuccess(comments);
                    } else {
                        listener.onCommentsLoadFailure(task.getException().getMessage());
                    }
                });
    }

    public void deleteComment(String commentId, OnCommentDeleteListener listener) {
        db.collection("comments")
                .document(commentId)
                .delete()
                .addOnSuccessListener(aVoid -> listener.onCommentDeleteSuccess())
                .addOnFailureListener(e -> listener.onCommentDeleteFailure(e.getMessage()));
    }

    // Comment interfaces
    public interface OnCommentSaveListener {
        void onCommentSaveSuccess(Comment comment);
        void onCommentSaveFailure(String error);
    }

    public interface OnCommentsLoadListener {
        void onCommentsLoadSuccess(List<Comment> comments);
        void onCommentsLoadFailure(String error);
    }

    public interface OnCommentDeleteListener {
        void onCommentDeleteSuccess();
        void onCommentDeleteFailure(String error);
    }

    // Like methods
    public void addLike(Like like, OnLikeSaveListener listener) {
        db.collection("likes")
                .add(like)
                .addOnSuccessListener(documentReference -> {
                    Log.d(TAG, "Like saved successfully with ID: " + documentReference.getId());
                    like.setId(documentReference.getId());
                    listener.onLikeSaveSuccess(like);
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Failed to save like: " + e.getMessage(), e);
                    listener.onLikeSaveFailure(e.getMessage());
                });
    }

    public void removeLike(String postId, String userId, OnLikeDeleteListener listener) {
        db.collection("likes")
                .whereEqualTo("postId", postId)
                .whereEqualTo("userId", userId)
                .get()
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful() && !task.getResult().isEmpty()) {
                        // Delete the like document
                        task.getResult().getDocuments().get(0).getReference().delete()
                                .addOnSuccessListener(aVoid -> listener.onLikeDeleteSuccess())
                                .addOnFailureListener(e -> listener.onLikeDeleteFailure(e.getMessage()));
                    } else {
                        listener.onLikeDeleteFailure("Like not found");
                    }
                });
    }

    public void getLikeCount(String postId, OnLikeCountListener listener) {
        db.collection("likes")
                .whereEqualTo("postId", postId)
                .get()
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        int count = task.getResult().size();
                        listener.onLikeCountSuccess(count);
                    } else {
                        listener.onLikeCountFailure(task.getException().getMessage());
                    }
                });
    }

    public void checkIfUserLiked(String postId, String userId, OnLikeCheckListener listener) {
        db.collection("likes")
                .whereEqualTo("postId", postId)
                .whereEqualTo("userId", userId)
                .get()
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        boolean isLiked = !task.getResult().isEmpty();
                        listener.onLikeCheckSuccess(isLiked);
                    } else {
                        listener.onLikeCheckFailure(task.getException().getMessage());
                    }
                });
    }

    // Like interfaces
    public interface OnLikeSaveListener {
        void onLikeSaveSuccess(Like like);
        void onLikeSaveFailure(String error);
    }

    public interface OnLikeDeleteListener {
        void onLikeDeleteSuccess();
        void onLikeDeleteFailure(String error);
    }

    public interface OnLikeCountListener {
        void onLikeCountSuccess(int count);
        void onLikeCountFailure(String error);
    }

    public interface OnLikeCheckListener {
        void onLikeCheckSuccess(boolean isLiked);
        void onLikeCheckFailure(String error);
    }

    // User search methods
    public void searchUsers(String searchTerm, OnUsersSearchListener listener) {
        // Search in both "users" and "UserAccounts" collections
        List<User> allResults = new ArrayList<>();
        
        // Search in "users" collection
        db.collection("users")
                .get()
                .addOnCompleteListener(usersTask -> {
                    if (usersTask.isSuccessful()) {
                        String lowerSearchTerm = searchTerm.toLowerCase();
                        
                        for (QueryDocumentSnapshot document : usersTask.getResult()) {
                            User user = document.toObject(User.class);
                            if (user != null && 
                                (user.getUsername() != null && user.getUsername().toLowerCase().contains(lowerSearchTerm) ||
                                 user.getEmail() != null && user.getEmail().toLowerCase().contains(lowerSearchTerm))) {
                                user.setUid(document.getId());
                                allResults.add(user);
                            }
                        }
                        
                        // Search in "UserAccounts" collection
                        db.collection("UserAccounts")
                                .get()
                                .addOnCompleteListener(userAccountsTask -> {
                                    if (userAccountsTask.isSuccessful()) {
                                        for (QueryDocumentSnapshot document : userAccountsTask.getResult()) {
                                            String username = document.getString("username");
                                            String email = document.getString("email");
                                            
                                            if ((username != null && username.toLowerCase().contains(lowerSearchTerm)) ||
                                                (email != null && email.toLowerCase().contains(lowerSearchTerm))) {
                                                
                                                // Create User object from UserAccounts data
                                                User user = new User();
                                                user.setUid(document.getId());
                                                user.setUsername(username);
                                                user.setEmail(email);
                                                allResults.add(user);
                                            }
                                        }
                                        
                                        // Remove duplicates based on email
                                        List<User> uniqueResults = new ArrayList<>();
                                        for (User user : allResults) {
                                            boolean isDuplicate = false;
                                            for (User existingUser : uniqueResults) {
                                                if (user.getEmail() != null && user.getEmail().equals(existingUser.getEmail())) {
                                                    isDuplicate = true;
                                                    break;
                                                }
                                            }
                                            if (!isDuplicate) {
                                                uniqueResults.add(user);
                                            }
                                        }
                                        
                                        listener.onUsersSearchSuccess(uniqueResults);
                                    } else {
                                        listener.onUsersSearchFailure(userAccountsTask.getException().getMessage());
                                    }
                                });
                    } else {
                        listener.onUsersSearchFailure(usersTask.getException().getMessage());
                    }
                });
    }

    public interface OnUsersSearchListener {
        void onUsersSearchSuccess(List<User> users);
        void onUsersSearchFailure(String error);
    }
}
