package com.example.admin;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

public class MainActivity3 extends AppCompatActivity {

	// Inputs
	private EditText emailEditText;
	private EditText passwordEditText;

	// Clickable widgets
	private TextView tvSignUp;
	private TextView tvForgotPassword;
	private Button btnLogin;
	private ImageView btnBack;
	
	// Firebase Auth
	private FirebaseAuth mAuth;

	@Override
	protected void onStart() {
		super.onStart();
		// Check if user is already signed in
		final boolean suppressAutoRedirect = getIntent() != null && getIntent().getBooleanExtra("suppressAutoRedirect", false);
		if (suppressAutoRedirect) {
			android.util.Log.d("MainActivity3", "Auto-redirect suppressed for this launch");
			return;
		}
		FirebaseUser currentUser = mAuth.getCurrentUser();
		if (currentUser != null) {
			// Verify the user is actually authenticated and not just cached
			currentUser.getIdToken(true)
					.addOnCompleteListener(task -> {
						if (task.isSuccessful()) {
							// User is properly authenticated, go to enter screen
							android.util.Log.d("MainActivity3", "User is authenticated: " + currentUser.getEmail());
							Intent intent = new Intent(MainActivity3.this, enter.class);
							startActivity(intent);
							finish();
						} else {
							// Token refresh failed, user needs to re-authenticate
							android.util.Log.d("MainActivity3", "Token refresh failed, signing out user");
							mAuth.signOut();
						}
					});
		}
	}

	@Override
	protected void onCreate(Bundle savedInstanceState) {
		super.onCreate(savedInstanceState);
		setContentView(R.layout.activity_main3);

		// Initialize Firebase Auth
		mAuth = FirebaseAuth.getInstance();

		// Initialize inputs
		emailEditText = findViewById(R.id.eMail);
		passwordEditText = findViewById(R.id.Password);

		// Initialize clickable widgets
		tvSignUp = findViewById(R.id.tvSignUp);
		tvForgotPassword = findViewById(R.id.tvForgotPassword);
		btnLogin = findViewById(R.id.btnLogin);
		btnBack = findViewById(R.id.btnback);

		tvSignUp.setOnClickListener(new View.OnClickListener() {
			@Override
			public void onClick(View v) {
				startActivity(new Intent(MainActivity3.this, MainActivity4.class));
			}
		});

		tvForgotPassword.setOnClickListener(new View.OnClickListener() {
			@Override
			public void onClick(View v) {
				startActivity(new Intent(MainActivity3.this, ForgotPasswordActivity.class));
			}
		});

		btnBack.setOnClickListener(new View.OnClickListener() {
			@Override
			public void onClick(View v) {
				startActivity(new Intent(MainActivity3.this, MainActivity2.class));
				finish();
			}
		});

		btnLogin.setOnClickListener(new View.OnClickListener() {
			@Override
			public void onClick(View v) {
				// Get input values
				String email = emailEditText.getText().toString().trim();
				String password = passwordEditText.getText().toString().trim();

				// Validate inputs
				if (TextUtils.isEmpty(email)) {
					Toast.makeText(MainActivity3.this, "Please enter email", Toast.LENGTH_SHORT).show();
					return;
				}
				if (TextUtils.isEmpty(password)) {
					Toast.makeText(MainActivity3.this, "Please enter password", Toast.LENGTH_SHORT).show();
					return;
				}

				// Show loading indicator
				btnLogin.setEnabled(false);
				btnLogin.setText("Logging in...");

				// Authenticate with Firebase
				mAuth.signInWithEmailAndPassword(email, password)
						.addOnCompleteListener(MainActivity3.this, task -> {
							if (task.isSuccessful()) {
								// Sign in success, update UI with the signed-in user's information
								FirebaseUser user = mAuth.getCurrentUser();
								Toast.makeText(MainActivity3.this, "Login successful!", Toast.LENGTH_SHORT).show();
								Intent intent = new Intent(MainActivity3.this, enter.class);
								startActivity(intent);
								finish();
							} else {
								// If sign in fails, display a message to the user.
								Toast.makeText(MainActivity3.this, "Authentication failed: " + task.getException().getMessage(),
										Toast.LENGTH_SHORT).show();
								// Re-enable login button
								btnLogin.setEnabled(true);
								btnLogin.setText("LOG IN");
							}
						});
			}
		});
	}
}


