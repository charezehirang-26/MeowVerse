package com.example.admin;

import android.os.Bundle;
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

public class ChangePasswordActivity extends AppCompatActivity {

    private Button btnChangePassword;
    private ImageView btnBack;
    private TextView textBack;
    private TextInputEditText editTextCurrentPassword, editTextNewPassword, editTextConfirmNewPassword;
    private AuthHelper authHelper;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_change_password);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        // Initialize AuthHelper
        authHelper = new AuthHelper(this);

        // Initialize views
        btnChangePassword = findViewById(R.id.btnChangePassword);
        btnBack = findViewById(R.id.btnBack);
        textBack = findViewById(R.id.textBack);
        editTextCurrentPassword = findViewById(R.id.editTextCurrentPassword);
        editTextNewPassword = findViewById(R.id.editTextNewPassword);
        editTextConfirmNewPassword = findViewById(R.id.editTextConfirmNewPassword);

        btnBack.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });

        // Change password button click listener
        btnChangePassword.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                changePassword();
            }
        });

        // Back button click listener
        textBack.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });
    }

    private void changePassword() {
        String currentPassword = editTextCurrentPassword.getText().toString();
        String newPassword = editTextNewPassword.getText().toString();
        String confirmNewPassword = editTextConfirmNewPassword.getText().toString();

        // Validate input
        if (currentPassword.isEmpty() || newPassword.isEmpty() || confirmNewPassword.isEmpty()) {
            Toast.makeText(this, "Please fill in all fields", Toast.LENGTH_SHORT).show();
            return;
        }

        if (!newPassword.equals(confirmNewPassword)) {
            Toast.makeText(this, "New passwords do not match", Toast.LENGTH_SHORT).show();
            return;
        }

        if (newPassword.length() < 6) {
            Toast.makeText(this, "New password must be at least 6 characters", Toast.LENGTH_SHORT).show();
            return;
        }

        if (currentPassword.equals(newPassword)) {
            Toast.makeText(this, "New password must be different from current password", Toast.LENGTH_SHORT).show();
            return;
        }

        // Show loading state
        btnChangePassword.setEnabled(false);
        btnChangePassword.setText("Changing Password...");

        // Change password with Firebase
        authHelper.changePassword(currentPassword, newPassword, new AuthHelper.OnPasswordChangeListener() {
            @Override
            public void onPasswordChangeSuccess() {
                Toast.makeText(ChangePasswordActivity.this, 
                    "Password changed successfully!", Toast.LENGTH_LONG).show();
                
                // Clear input fields
                editTextCurrentPassword.setText("");
                editTextNewPassword.setText("");
                editTextConfirmNewPassword.setText("");
                
                // Navigate back
                finish();
            }

            @Override
            public void onPasswordChangeFailure(String error) {
                Toast.makeText(ChangePasswordActivity.this, error, Toast.LENGTH_LONG).show();
                
                // Reset button state
                btnChangePassword.setEnabled(true);
                btnChangePassword.setText("Change Password");
            }
        });
    }
}
