package com.example.admin;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.textfield.TextInputEditText;

public class ForgotPasswordActivity extends AppCompatActivity {
    private static final String TAG = "ForgotPasswordActivity";

    private Button btnResetPassword;
    private TextView textBackToLogin;
    private TextInputEditText editTextEmail;
    private ImageView btnBack;
    private AuthHelper authHelper;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_forgot_password);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        // Initialize AuthHelper
        authHelper = new AuthHelper(this);

        // Initialize views
        btnResetPassword = findViewById(R.id.btnResetPassword);
        textBackToLogin = findViewById(R.id.textBackToLogin);
        editTextEmail = findViewById(R.id.editTextEmail);
        btnBack = findViewById(R.id.btnback);

        // Reset password button click listener
        btnResetPassword.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                resetPassword();
            }
        });

        // Back button click listener
        btnBack.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });

        // Back to login click listener
        textBackToLogin.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });
    }

    private void resetPassword() {
        String email = editTextEmail.getText().toString().trim();
        Log.d(TAG, "Reset password requested for email: " + email);

        // Validate input
        if (TextUtils.isEmpty(email)) {
            Log.w(TAG, "Email field is empty");
            Toast.makeText(this, "Please enter your email address", Toast.LENGTH_SHORT).show();
            editTextEmail.requestFocus();
            return;
        }

        // Validate email format
        if (!android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            Log.w(TAG, "Invalid email format: " + email);
            Toast.makeText(this, "Please enter a valid email address", Toast.LENGTH_SHORT).show();
            editTextEmail.requestFocus();
            return;
        }

        Log.d(TAG, "Email validation passed, proceeding with reset request");

        // Show loading state
        btnResetPassword.setEnabled(false);
        btnResetPassword.setText("Sending...");

        // Send password reset email
        authHelper.resetPassword(email, new AuthHelper.OnPasswordResetListener() {
            @Override
            public void onPasswordResetSuccess() {
                Log.d(TAG, "Password reset email sent successfully to: " + email);
                Toast.makeText(ForgotPasswordActivity.this, 
                    "Password reset link sent to your email! Please check your inbox and spam folder.", Toast.LENGTH_LONG).show();
                
                // Clear the email field
                editTextEmail.setText("");
                
                // Navigate back to login after a short delay
                new android.os.Handler().postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        finish();
                    }
                }, 2000);
            }

            @Override
            public void onPasswordResetFailure(String error) {
                Log.e(TAG, "Password reset failed with error: " + error);
                // Provide user-friendly error messages
                String userFriendlyError = getErrorMessage(error);
                Toast.makeText(ForgotPasswordActivity.this, userFriendlyError, Toast.LENGTH_LONG).show();
                
                // Reset button state
                btnResetPassword.setEnabled(true);
                btnResetPassword.setText("Send Reset Link");
            }
        });
    }

    private String getErrorMessage(String error) {
        if (error.contains("user-not-found")) {
            return "No account found with this email address. Please check your email or create a new account.";
        } else if (error.contains("invalid-email")) {
            return "Invalid email address format. Please enter a valid email.";
        } else if (error.contains("too-many-requests")) {
            return "Too many password reset attempts. Please wait a few minutes before trying again.";
        } else if (error.contains("network")) {
            return "Network error. Please check your internet connection and try again.";
        } else {
            return "Failed to send reset email. Please try again later.";
        }
    }
}
