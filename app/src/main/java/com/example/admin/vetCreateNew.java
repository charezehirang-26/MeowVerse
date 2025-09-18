package com.example.admin;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import com.google.android.material.textfield.TextInputEditText;
import android.widget.ImageView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

public class vetCreateNew extends AppCompatActivity {

    private Button btnCreate;
    private TextInputEditText editTextUsername, editTextEmail, editTextPassword, editTextConfirmPassword;
    private ImageView btnBack;
    private AuthHelper authHelper;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_vet_create_new);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        try {
            // Initialize views first
            btnCreate = findViewById(R.id.btnSignUp);
            editTextUsername = findViewById(R.id.txtUserName);
            editTextEmail = findViewById(R.id.eMail);
            editTextPassword = findViewById(R.id.Password);
            editTextConfirmPassword = findViewById(R.id.reEnterPassword);
            btnBack = findViewById(R.id.btnback);
            
            // Check if all views are found
            if (btnCreate == null || editTextUsername == null || editTextEmail == null || 
                editTextPassword == null || editTextConfirmPassword == null || btnBack == null) {
                Toast.makeText(this, "Error: Some UI elements not found", Toast.LENGTH_LONG).show();
                return;
            }
            
            // Initialize AuthHelper for Firebase Authentication
            authHelper = new AuthHelper(this);
            
        } catch (Exception e) {
            Toast.makeText(this, "Error initializing: " + e.getMessage(), Toast.LENGTH_LONG).show();
            e.printStackTrace();
        }

        // Back button click listener
        if (btnBack != null) {
            btnBack.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    finish();
                }
            });
        }

        // Create account button click listener
        if (btnCreate != null) {
            btnCreate.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    createAccount();
                }
            });
        }
    }

    private void createAccount() {
        String username = editTextUsername.getText().toString().trim();
        String email = editTextEmail.getText().toString().trim();
        String password = editTextPassword.getText().toString();
        String confirmPassword = editTextConfirmPassword.getText().toString();

        // Validate input
        if (username.isEmpty() || email.isEmpty() || password.isEmpty() || confirmPassword.isEmpty()) {
            Toast.makeText(this, "Please fill in all fields", Toast.LENGTH_SHORT).show();
            return;
        }

        if (!password.equals(confirmPassword)) {
            Toast.makeText(this, "Passwords do not match", Toast.LENGTH_SHORT).show();
            return;
        }

        if (password.length() < 6) {
            Toast.makeText(this, "Password must be at least 6 characters", Toast.LENGTH_SHORT).show();
            return;
        }

        // Show loading state
        btnCreate.setEnabled(false);
        btnCreate.setText("Creating Account...");

        // Create Firebase Authentication account using AuthHelper
        authHelper.signUp(email, password, username, new AuthHelper.OnAuthListener() {
            @Override
            public void onAuthSuccess() {
                // Account created successfully
                Toast.makeText(vetCreateNew.this, "Account created successfully!", Toast.LENGTH_SHORT).show();
                
                // Navigate to profile creation
                try {
                    Intent intent = new Intent(vetCreateNew.this, vetCreateProfile.class);
                    startActivity(intent);
                    finish();
                } catch (Exception e) {
                    Toast.makeText(vetCreateNew.this, "Error navigating: " + e.getMessage(), Toast.LENGTH_LONG).show();
                    btnCreate.setEnabled(true);
                    btnCreate.setText("SIGN UP");
                    e.printStackTrace();
                }
            }

            @Override
            public void onAuthFailure(String error) {
                // Account creation failed
                Toast.makeText(vetCreateNew.this, "Account creation failed: " + error, Toast.LENGTH_LONG).show();
                btnCreate.setEnabled(true);
                btnCreate.setText("SIGN UP");
            }
        });
    }
}