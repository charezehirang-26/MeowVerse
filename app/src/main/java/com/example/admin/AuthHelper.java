package com.example.admin;

import android.content.Context;
import android.util.Log;
import android.widget.Toast;

import androidx.annotation.NonNull;

import com.google.android.gms.tasks.OnCompleteListener;
import com.google.android.gms.tasks.Task;
import com.google.firebase.auth.AuthResult;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.HashMap;
import java.util.Map;

public class AuthHelper {
    private static final String TAG = "AuthHelper";
    private static final String USERS_COLLECTION = "users";

    private final FirebaseAuth auth;
    private final FirebaseFirestore db;
    private final Context context;

    public AuthHelper(Context context) {
        this.context = context;
        this.auth = FirebaseAuth.getInstance();
        this.db = FirebaseFirestore.getInstance();
    }

    public void signUp(String email, String password, String username, OnAuthListener listener) {
        if (email.isEmpty() || password.isEmpty() || username.isEmpty()) {
            listener.onAuthFailure("Please fill in all fields");
            return;
        }

        if (password.length() < 6) {
            listener.onAuthFailure("Password must be at least 6 characters");
            return;
        }

        checkUsernameAvailability(username, new OnUsernameCheckListener() {
            @Override
            public void onUsernameAvailable() {
                auth.createUserWithEmailAndPassword(email, password)
                        .addOnCompleteListener(task -> {
                            if (task.isSuccessful()) {
                                FirebaseUser user = auth.getCurrentUser();
                                if (user != null) {
                                    createUserDocument(user.getUid(), email, username, listener);
                                } else {
                                    listener.onAuthFailure("Failed to create user");
                                }
                            } else {
                                String errorMessage = "Sign up failed: " + task.getException().getMessage();
                                Log.e(TAG, errorMessage);
                                listener.onAuthFailure(errorMessage);
                            }
                        });
            }

            @Override
            public void onUsernameTaken() {
                listener.onAuthFailure("Username is already taken");
            }

            @Override
            public void onUsernameCheckFailed(String error) {
                listener.onAuthFailure("Error checking username: " + error);
            }
        });
    }

    public void signIn(String email, String password, OnAuthListener listener) {
        if (email.isEmpty() || password.isEmpty()) {
            listener.onAuthFailure("Please fill in all fields");
            return;
        }

        // Enhanced validation
        if (!android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            listener.onAuthFailure("Please enter a valid email address");
            return;
        }

        if (password.length() < 6) {
            listener.onAuthFailure("Password must be at least 6 characters");
            return;
        }



        auth.signInWithEmailAndPassword(email, password)
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        FirebaseUser user = auth.getCurrentUser();
                        if (user != null) {
                            ensureUserDocumentExists(user, email, listener);
                        } else {
                            listener.onAuthFailure("Failed to sign in");
                        }
                    } else {
                        String errorMessage = "Sign in failed: " + task.getException().getMessage();
                        Log.e(TAG, errorMessage);
                        
                        // Provide user-friendly error messages
                        if (task.getException() instanceof com.google.firebase.auth.FirebaseAuthInvalidCredentialsException) {
                            listener.onAuthFailure("Invalid email or password");
                        } else if (task.getException() instanceof com.google.firebase.auth.FirebaseAuthInvalidUserException) {
                            listener.onAuthFailure("No account found with this email address");
                        } else {
                            listener.onAuthFailure("Authentication failed. Please try again.");
                        }
                    }
                });
    }

    public void signOut() {
        auth.signOut();
    }

    public FirebaseUser getCurrentUser() {
        return auth.getCurrentUser();
    }

    public void getUserData(String uid, OnUserDataListener listener) {
        db.collection(USERS_COLLECTION).document(uid).get()
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful() && task.getResult().exists()) {
                        User user = task.getResult().toObject(User.class);
                        if (user != null) {
                            listener.onUserDataSuccess(user);
                        } else {
                            listener.onUserDataFailure("Failed to parse user data");
                        }
                    } else {
                        createUserDocumentForExistingUser(uid, listener);
                    }
                });
    }

    public void changePassword(String currentPassword, String newPassword, OnPasswordChangeListener listener) {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) {
            listener.onPasswordChangeFailure("No user is signed in");
            return;
        }

        if (newPassword.length() < 6) {
            listener.onPasswordChangeFailure("New password must be at least 6 characters");
            return;
        }

        user.reauthenticate(com.google.firebase.auth.EmailAuthProvider.getCredential(user.getEmail(), currentPassword))
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        user.updatePassword(newPassword)
                                .addOnCompleteListener(updateTask -> {
                                    if (updateTask.isSuccessful()) {
                                        listener.onPasswordChangeSuccess();
                                    } else {
                                        String errorMessage = "Password change failed: " + updateTask.getException().getMessage();
                                        Log.e(TAG, errorMessage);
                                        listener.onPasswordChangeFailure(errorMessage);
                                    }
                                });
                    } else {
                        listener.onPasswordChangeFailure("Current password is incorrect");
                    }
                });
    }

    public void resetPassword(String email, OnPasswordResetListener listener) {
        if (email.isEmpty()) {
            listener.onPasswordResetFailure("Please enter your email address");
            return;
        }

        // Enhanced validation
        if (!android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            listener.onPasswordResetFailure("Please enter a valid email address");
            return;
        }

        auth.sendPasswordResetEmail(email)
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        Log.d(TAG, "Password reset email sent successfully to: " + email);
                        listener.onPasswordResetSuccess();
                    } else {
                        String errorMessage = task.getException().getMessage();
                        Log.e(TAG, "Password reset failed: " + errorMessage);
                        
                        // Provide specific error messages based on Firebase error codes
                        if (task.getException() instanceof com.google.firebase.auth.FirebaseAuthInvalidUserException) {
                            listener.onPasswordResetFailure("user-not-found");
                        } else if (task.getException() instanceof com.google.firebase.auth.FirebaseAuthInvalidCredentialsException) {
                            listener.onPasswordResetFailure("invalid-email");
                        } else if (errorMessage.contains("too-many-requests") || errorMessage.contains("TOO_MANY_ATTEMPTS_TRY_LATER")) {
                            listener.onPasswordResetFailure("too-many-requests");
                        } else {
                            listener.onPasswordResetFailure(errorMessage);
                        }
                    }
                });
    }

    private void checkUsernameAvailability(String username, OnUsernameCheckListener listener) {
        db.collection(USERS_COLLECTION)
                .whereEqualTo("username", username)
                .get()
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        if (task.getResult().isEmpty()) {
                            listener.onUsernameAvailable();
                        } else {
                            listener.onUsernameTaken();
                        }
                    } else {
                        listener.onUsernameCheckFailed(task.getException().getMessage());
                    }
                });
    }

    private void createUserDocument(String uid, String email, String username, OnAuthListener listener) {
        Map<String, Object> userData = new HashMap<>();
        userData.put("uid", uid);
        userData.put("email", email);
        userData.put("username", username);
        userData.put("displayName", username);
        userData.put("createdAt", com.google.firebase.Timestamp.now());

        db.collection(USERS_COLLECTION).document(uid)
                .set(userData)
                .addOnSuccessListener(aVoid -> {
                    Log.d(TAG, "User document created successfully");
                    listener.onAuthSuccess();
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Error creating user document", e);
                    listener.onAuthFailure("Failed to create user profile");
                });
    }

    private void ensureUserDocumentExists(FirebaseUser firebaseUser, String email, OnAuthListener listener) {
        db.collection(USERS_COLLECTION).document(firebaseUser.getUid()).get()
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful() && task.getResult().exists()) {
                        listener.onAuthSuccess();
                    } else {
                        String username = firebaseUser.getDisplayName() != null ? 
                            firebaseUser.getDisplayName() : generateUsernameFromEmail(email);
                        createUserDocument(firebaseUser.getUid(), email, username, listener);
                    }
                });
    }

    private void createUserDocumentForExistingUser(String uid, OnUserDataListener listener) {
        FirebaseUser firebaseUser = auth.getCurrentUser();
        if (firebaseUser != null) {
            String email = firebaseUser.getEmail();
            String username = firebaseUser.getDisplayName() != null ? 
                firebaseUser.getDisplayName() : generateUsernameFromEmail(email);
            
            Map<String, Object> userData = new HashMap<>();
            userData.put("uid", uid);
            userData.put("email", email);
            userData.put("username", username);
            userData.put("displayName", username);
            userData.put("createdAt", com.google.firebase.Timestamp.now());

            db.collection(USERS_COLLECTION).document(uid)
                    .set(userData)
                    .addOnSuccessListener(aVoid -> {
                        User user = new User();
                        user.setUid(uid);
                        user.setEmail(email);
                        user.setUsername(username);
                        user.setDisplayName(username);
                        listener.onUserDataSuccess(user);
                    })
                    .addOnFailureListener(e -> listener.onUserDataFailure("Failed to create user profile"));
        } else {
            listener.onUserDataFailure("User not authenticated");
        }
    }

    public void updateUserProfileImage(String uid, String base64ImageData, OnProfileImageUpdateListener listener) {
        if (uid == null || uid.isEmpty()) {
            listener.onProfileImageUpdateFailure("User ID is required");
            return;
        }

        Map<String, Object> updateData = new HashMap<>();
        updateData.put("profileImageData", base64ImageData);
        updateData.put("lastUpdated", com.google.firebase.Timestamp.now());

        db.collection(USERS_COLLECTION).document(uid)
                .update(updateData)
                .addOnSuccessListener(aVoid -> {
                    Log.d(TAG, "Profile image updated successfully for user: " + uid);
                    listener.onProfileImageUpdateSuccess();
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Error updating profile image for user: " + uid, e);
                    listener.onProfileImageUpdateFailure("Failed to update profile image: " + e.getMessage());
                });
    }

    private String generateUsernameFromEmail(String email) {
        if (email != null && email.contains("@")) {
            return email.substring(0, email.indexOf("@"));
        }
        return "user" + System.currentTimeMillis();
    }

    // Interfaces
    public interface OnAuthListener {
        void onAuthSuccess();
        void onAuthFailure(String error);
    }

    public interface OnUserDataListener {
        void onUserDataSuccess(User user);
        void onUserDataFailure(String error);
    }

    public interface OnUsernameCheckListener {
        void onUsernameAvailable();
        void onUsernameTaken();
        void onUsernameCheckFailed(String error);
    }

    public interface OnPasswordChangeListener {
        void onPasswordChangeSuccess();
        void onPasswordChangeFailure(String error);
    }

    public interface OnPasswordResetListener {
        void onPasswordResetSuccess();
        void onPasswordResetFailure(String error);
    }

    public interface OnProfileImageUpdateListener {
        void onProfileImageUpdateSuccess();
        void onProfileImageUpdateFailure(String error);
    }
}
