package com.example.admin;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

public class enter extends AppCompatActivity {

    private FirebaseAuth mAuth;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.enter);

        // Initialize Firebase Auth
        mAuth = FirebaseAuth.getInstance();

        // Verify user is authenticated before allowing access
        FirebaseUser currentUser = mAuth.getCurrentUser();
        if (currentUser == null) {
            // User is not authenticated, redirect to login
            Toast.makeText(this, "Please log in to continue", Toast.LENGTH_SHORT).show();
            Intent intent = new Intent(enter.this, MainActivity3.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            finish();
            return;
        }

        // Verify authentication token is still valid
        currentUser.getIdToken(true)
                .addOnCompleteListener(task -> {
                    if (!task.isSuccessful()) {
                        // Token is invalid, sign out and redirect to login
                        android.util.Log.d("enter", "Authentication token invalid, signing out user");
                        mAuth.signOut();
                        Toast.makeText(enter.this, "Session expired. Please log in again.", Toast.LENGTH_SHORT).show();
                        Intent intent = new Intent(enter.this, MainActivity3.class);
                        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                        startActivity(intent);
                        finish();
                        return;
                    }
                    
                    // User is properly authenticated, continue with activity setup
                    android.util.Log.d("enter", "User authenticated: " + currentUser.getEmail());
                    setupUI();
                });
    }

    private void setupUI() {
        TextView btnEnter = findViewById(R.id.btnEnter);

        btnEnter.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(enter.this, ExploreScreen.class);
                startActivity(intent);
            }
        });
    }
}