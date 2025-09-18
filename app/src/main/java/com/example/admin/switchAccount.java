package com.example.admin;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

public class switchAccount extends AppCompatActivity {
    private Button btnLogin;
    private EditText emailEditText, passwordEditText;
    private ImageView btnBack;
    private FirebaseAuth mAuth;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_switch_account);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        // Initialize Firebase Auth
        mAuth = FirebaseAuth.getInstance();

        // Initialize UI elements
        btnLogin = findViewById(R.id.btnLogin);
        emailEditText = findViewById(R.id.Email);
        passwordEditText = findViewById(R.id.Password);
        btnBack = findViewById(R.id.btnback);

        // Back button click listener
        btnBack.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });

        // Login button click listener
        btnLogin.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                // Get input values
                String email = emailEditText.getText().toString().trim();
                String password = passwordEditText.getText().toString().trim();

                // Validate inputs
                if (TextUtils.isEmpty(email)) {
                    Toast.makeText(switchAccount.this, "Please enter email", Toast.LENGTH_SHORT).show();
                    return;
                }
                if (TextUtils.isEmpty(password)) {
                    Toast.makeText(switchAccount.this, "Please enter password", Toast.LENGTH_SHORT).show();
                    return;
                }

                // Validate email format
                if (!android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                    Toast.makeText(switchAccount.this, "Please enter a valid email address", Toast.LENGTH_SHORT).show();
                    return;
                }

                // Show loading indicator
                btnLogin.setEnabled(false);
                btnLogin.setText("Logging in...");

                // Authenticate with Firebase
                mAuth.signInWithEmailAndPassword(email, password)
                        .addOnCompleteListener(switchAccount.this, task -> {
                            if (task.isSuccessful()) {
                                // Sign in success, update UI with the signed-in user's information
                                FirebaseUser user = mAuth.getCurrentUser();
                                Toast.makeText(switchAccount.this, "Login successful!", Toast.LENGTH_SHORT).show();
                                Intent intent = new Intent(switchAccount.this, enter.class);
                                intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                                startActivity(intent);
                                finish();
                            } else {
                                // If sign in fails, display a message to the user.
                                String errorMessage = "Authentication failed";
                                if (task.getException() != null) {
                                    if (task.getException().getMessage().contains("invalid-email")) {
                                        errorMessage = "Invalid email address";
                                    } else if (task.getException().getMessage().contains("user-not-found")) {
                                        errorMessage = "No account found with this email";
                                    } else if (task.getException().getMessage().contains("wrong-password")) {
                                        errorMessage = "Incorrect password";
                                    } else if (task.getException().getMessage().contains("too-many-requests")) {
                                        errorMessage = "Too many failed attempts. Please try again later";
                                    } else {
                                        errorMessage = "Authentication failed: " + task.getException().getMessage();
                                    }
                                }
                                Toast.makeText(switchAccount.this, errorMessage, Toast.LENGTH_LONG).show();
                                
                                // Re-enable login button
                                btnLogin.setEnabled(true);
                                btnLogin.setText("LOG IN");
                            }
                        });
            }
        });
    }
}