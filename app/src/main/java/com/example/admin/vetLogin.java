package com.example.admin;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.textfield.TextInputEditText;

public class vetLogin extends AppCompatActivity {

    private Button btnLogin;
    private TextView textForgotPassword, textSignUp;
    private TextInputEditText editTextUsername, editTextEmail, editTextPassword;
    private AuthHelper authHelper;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_vet_login);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        try {
            // Initialize AuthHelper
            authHelper = new AuthHelper(this);

            // Initialize views
            btnLogin = findViewById(R.id.btnLogin);
            editTextUsername = findViewById(R.id.edittextusername);
            editTextEmail = findViewById(R.id.edittextemail);
            editTextPassword = findViewById(R.id.edittextpassword);
            textForgotPassword = findViewById(R.id.textForgotPassword);
            textSignUp = findViewById(R.id.textSignUp);
            
            // Initialize back button
            findViewById(R.id.btnback).setOnClickListener(v -> onBackPressed());
        } catch (Exception e) {
            Toast.makeText(this, "Error initializing: " + e.getMessage(), Toast.LENGTH_LONG).show();
            e.printStackTrace();
        }

        // Login button click listener - REMOVED DUPLICATE
        btnLogin.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                signIn();
            }
        });

        // Forgot password click listener
        textForgotPassword.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                // Navigate to forgot password screen
                Intent intent = new Intent(vetLogin.this, ForgotPasswordActivity.class);
                startActivity(intent);
                finish();
            }
        });

        // Sign up click listener
        textSignUp.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                try {
                    // Navigate to veterinarian signup
                    Intent intent = new Intent(vetLogin.this, vetCreateNew.class);
                    startActivity(intent);
                    finish();
                } catch (Exception e) {
                    Toast.makeText(vetLogin.this, "Error opening signup: " + e.getMessage(), Toast.LENGTH_LONG).show();
                    e.printStackTrace();
                }
            }
        });
    }

    private void signIn() {
        String email = editTextEmail.getText().toString().trim();
        String password = editTextPassword.getText().toString();

        // Validate input
        if (email.isEmpty() || password.isEmpty()) {
            Toast.makeText(this, "Please fill in all fields", Toast.LENGTH_SHORT).show();
            return;
        }

        // Show loading state
        btnLogin.setEnabled(false);
        btnLogin.setText("Signing In...");

        // Sign in with Firebase
        authHelper.signIn(email, password, new AuthHelper.OnAuthListener() {
            @Override
            public void onAuthSuccess() {
                Toast.makeText(vetLogin.this, "Welcome back!", Toast.LENGTH_SHORT).show();
                
                // Navigate to veterinarian main screen
                Intent intent = new Intent(vetLogin.this, vetExplore.class);
                intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                startActivity(intent);
                finish();
            }

            @Override
            public void onAuthFailure(String error) {
                Toast.makeText(vetLogin.this, error, Toast.LENGTH_LONG).show();
                
                // Reset button state
                btnLogin.setEnabled(true);
                btnLogin.setText("Login");
            }
        });
    }
}