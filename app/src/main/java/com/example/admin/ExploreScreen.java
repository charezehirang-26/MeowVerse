package com.example.admin;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

public class ExploreScreen extends AppCompatActivity {

    ImageView btn_Careguide, btn_Meowsenger, btn_Clinics,
            btn_Catbot, btn_Meowspace, btn_hamburger, btn_customerService, btnBack;
    private FirebaseAuth mAuth;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_explore_screen);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        // Initialize Firebase Auth
        mAuth = FirebaseAuth.getInstance();

        // Verify user is authenticated before allowing access
        FirebaseUser currentUser = mAuth.getCurrentUser();
        if (currentUser == null) {
            // User is not authenticated, redirect to login
            Toast.makeText(this, "Please log in to continue", Toast.LENGTH_SHORT).show();
            Intent intent = new Intent(ExploreScreen.this, MainActivity3.class);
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
                        android.util.Log.d("ExploreScreen", "Authentication token invalid, signing out user");
                        mAuth.signOut();
                        Toast.makeText(ExploreScreen.this, "Session expired. Please log in again.", Toast.LENGTH_SHORT).show();
                        Intent intent = new Intent(ExploreScreen.this, MainActivity3.class);
                        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                        startActivity(intent);
                        finish();
                        return;
                    }
                    
                    // User is properly authenticated, continue with activity setup
                    android.util.Log.d("ExploreScreen", "User authenticated: " + currentUser.getEmail());
                    setupUI();
                });
    }

    private void setupUI() {
        btn_Careguide = findViewById(R.id.btn_Careguide);
        btn_Meowsenger = findViewById(R.id.btn_Meowsenger);
        btn_Clinics = findViewById(R.id.btn_Clinics);
        btn_Catbot = findViewById(R.id.btn_Catbot);
        btn_Meowspace = findViewById(R.id.btn_Meowspace);
        btn_hamburger = findViewById(R.id.btn_hamburger);
        btn_customerService = findViewById(R.id.btn_customerService);
        btnBack = findViewById(R.id.btnBack);

        View leftBackArea = findViewById(R.id.left_back_area);
        View rightBackArea = findViewById(R.id.right_back_area);

        if (btn_Careguide != null) {
            btn_Careguide.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    Intent intent = new Intent(ExploreScreen.this, Care_Guide_Screen.class);
                    startActivity(intent);
                }
            });
        }

        if (btn_Meowsenger != null) {
            btn_Meowsenger.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    Intent intent = new Intent(ExploreScreen.this, MeowssengerActivity.class);
                    startActivity(intent);
                }
            });
        }

        if (btn_Clinics != null) {
            btn_Clinics.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    Intent intent = new Intent(ExploreScreen.this, location_screen.class);
                    startActivity(intent);
                }
            });
        }

        if (btn_Catbot != null) {
            btn_Catbot.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    Intent intent = new Intent(ExploreScreen.this, CatbotActivity.class);
                    startActivity(intent);
                }
            });
        }

        if (btn_Meowspace != null) {
            btn_Meowspace.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    Intent intent = new Intent(ExploreScreen.this, MeowSpace_Screen.class);
                    startActivity(intent);
                }
            });
        }

        if (btn_hamburger != null) {
            btn_hamburger.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    Intent intent = new Intent(ExploreScreen.this, profileActivity.class);
                    startActivity(intent);
                }
            });
        }

        if (btn_customerService != null) {
            btn_customerService.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    Intent intent = new Intent(ExploreScreen.this, feedbackActivity.class);
                    startActivity(intent);
                }
            });
        }

        if (btnBack != null) {
            btnBack.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    finish();
                }
            });
        }

        if (leftBackArea != null) {
            leftBackArea.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    finish();
                }
            });
        }
        if (rightBackArea != null) {
            rightBackArea.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    finish();
                }
            });
        }
    }
}