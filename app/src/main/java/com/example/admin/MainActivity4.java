package com.example.admin;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.gms.tasks.OnCompleteListener;
import com.google.android.gms.tasks.Task;
import com.google.firebase.auth.AuthResult;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QuerySnapshot;
import com.google.firebase.firestore.QueryDocumentSnapshot;
import com.example.admin.AuthHelper;

public class MainActivity4 extends AppCompatActivity {

    Button btnSignUp;
    EditText txtUserName, eMail, Password, reEnterPassword;
    FirebaseAuth mAuth;
    FirebaseFirestore db;

    @Override
    public void onStart() {
        super.onStart();
        // Check if user is signed in (non-null) and update UI accordingly.
        if (mAuth != null) {
            FirebaseUser currentUser = mAuth.getCurrentUser();
            if(currentUser != null){
                Intent intent = new Intent(MainActivity4.this, enter.class);
                startActivity(intent);
                finish();
            }
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Log.d("MainActivity4", "onCreate started");
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main4);
        Log.d("MainActivity4", "Layout set successfully");

        mAuth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();
        txtUserName = findViewById(R.id.txtUserName);
        eMail = findViewById(R.id.eMail);
        Password = findViewById(R.id.Password);
        reEnterPassword = findViewById(R.id.reEnterPassword);
        btnSignUp = findViewById(R.id.btnSignUp);
        
        // Set up back button
        ImageView btnBack = findViewById(R.id.btnback);
        btnBack.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(MainActivity4.this, MainActivity3.class);
                startActivity(intent);
                finish();
            }
        });

        // Create AuthHelper instance
        AuthHelper authHelper = new AuthHelper(this);
        
        btnSignUp.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String username, email, password, rePassword;
                username = String.valueOf(txtUserName.getText()).trim();
                email = String.valueOf(eMail.getText()).trim();
                password = String.valueOf(Password.getText());
                rePassword = String.valueOf(reEnterPassword.getText());

                if(TextUtils.isEmpty(username)){
                    Toast.makeText(MainActivity4.this, "Please enter a username", Toast.LENGTH_SHORT).show();
                    return;
                }
                if(TextUtils.isEmpty(email)){
                    Toast.makeText(MainActivity4.this, "Please enter an email", Toast.LENGTH_SHORT).show();
                    return;
                }
                if(TextUtils.isEmpty(password)){
                    Toast.makeText(MainActivity4.this, "Please enter a password", Toast.LENGTH_SHORT).show();
                    return;
                }
                if(TextUtils.isEmpty(rePassword)){
                    Toast.makeText(MainActivity4.this, "Please re-enter your password", Toast.LENGTH_SHORT).show();
                    return;
                }
                if(!password.equals(rePassword)){
                    Toast.makeText(MainActivity4.this, "Passwords do not match", Toast.LENGTH_SHORT).show();
                    return;
                }

                // Show loading state
                btnSignUp.setEnabled(false);
                btnSignUp.setText("Creating Account...");

                // Use AuthHelper for proper user registration
                authHelper.signUp(email, password, username, new AuthHelper.OnAuthListener() {
                    @Override
                    public void onAuthSuccess() {
                        Toast.makeText(MainActivity4.this, "Account Created Successfully", Toast.LENGTH_SHORT).show();
                        Intent intent = new Intent(MainActivity4.this, enter.class);
                        startActivity(intent);
                        finish();
                    }

                    @Override
                    public void onAuthFailure(String error) {
                        Toast.makeText(MainActivity4.this, "Registration failed: " + error, Toast.LENGTH_SHORT).show();
                        btnSignUp.setEnabled(true);
                        btnSignUp.setText("Sign Up");
                    }
                });
            }
        });
    }


}