package com.example.admin;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ArrayAdapter;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.HashMap;
import java.util.Map;

public class feedbackActivity extends AppCompatActivity {
    private static final String TAG = "CustomerServiceActivity";

    // UI Elements
    private ImageView btnBack;
    private Button btnSubmit, btnCallSupport, btnEmailSupport;
    private EditText editTextName, editTextEmail, editTextMessage;
    private Spinner spinnerCategory;
    private LinearLayout contactFormSection;

    // Firebase
    private FirebaseAuth mAuth;
    private FirebaseFirestore db;
    private FirebaseUser currentUser;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_feedback);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        // Initialize Firebase
        try {
            mAuth = FirebaseAuth.getInstance();
            db = FirebaseFirestore.getInstance();
            currentUser = mAuth.getCurrentUser();
            Log.d(TAG, "Firebase initialized successfully");
        } catch (Exception e) {
            Log.e(TAG, "Error initializing Firebase", e);
            Toast.makeText(this, "Firebase initialization failed", Toast.LENGTH_SHORT).show();
        }

        // Initialize views
        initializeViews();
        setupClickListeners();
        setupSpinner();
        preFillUserData();
    }

    private void initializeViews() {
        btnBack = findViewById(R.id.btnback);
        btnSubmit = findViewById(R.id.btnSubmit);
        btnCallSupport = findViewById(R.id.btnCallSupport);
        btnEmailSupport = findViewById(R.id.btnEmailSupport);
        editTextName = findViewById(R.id.editTextName);
        editTextEmail = findViewById(R.id.editTextEmail);
        editTextMessage = findViewById(R.id.editTextMessage);
        spinnerCategory = findViewById(R.id.spinnerCategory);
        contactFormSection = findViewById(R.id.contactFormSection);
    }

    private void setupClickListeners() {
        if (btnBack != null) {
            btnBack.setOnClickListener(v -> finish());
        }

        if (btnSubmit != null) {
            btnSubmit.setOnClickListener(v -> submitSupportRequest());
        }

        if (btnCallSupport != null) {
            btnCallSupport.setOnClickListener(v -> callSupport());
        }

        if (btnEmailSupport != null) {
            btnEmailSupport.setOnClickListener(v -> emailSupport());
        }
    }

    private void preFillUserData() {
        if (currentUser != null && editTextName != null && editTextEmail != null) {
            editTextName.setText(currentUser.getDisplayName() != null ? currentUser.getDisplayName() : "");
            editTextEmail.setText(currentUser.getEmail() != null ? currentUser.getEmail() : "");
        }
    }

    private void submitSupportRequest() {
        Log.d(TAG, "Starting support request submission");
        
        if (editTextName == null || editTextEmail == null || editTextMessage == null || btnSubmit == null) {
            Log.e(TAG, "Form not properly initialized");
            Toast.makeText(this, "Form not properly initialized", Toast.LENGTH_SHORT).show();
            return;
        }

        String name = editTextName.getText().toString().trim();
        String email = editTextEmail.getText().toString().trim();
        String message = editTextMessage.getText().toString().trim();
        String category = spinnerCategory != null ? spinnerCategory.getSelectedItem().toString() : "General";
        
        Log.d(TAG, "Form data - Name: " + name + ", Email: " + email + ", Category: " + category);

        // Validation
        if (TextUtils.isEmpty(name)) {
            editTextName.setError("Please enter your name");
            editTextName.requestFocus();
            return;
        }

        if (TextUtils.isEmpty(email)) {
            editTextEmail.setError("Please enter your email");
            editTextEmail.requestFocus();
            return;
        }

        if (!android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            editTextEmail.setError("Please enter a valid email address");
            editTextEmail.requestFocus();
            return;
        }

        if (TextUtils.isEmpty(message)) {
            editTextMessage.setError("Please enter your message");
            editTextMessage.requestFocus();
            return;
        }

        if (message.length() < 10) {
            editTextMessage.setError("Please provide more details (at least 10 characters)");
            editTextMessage.requestFocus();
            return;
        }

        // Show loading state
        btnSubmit.setEnabled(false);
        btnSubmit.setText("Submitting...");

        // Create support request data
        Map<String, Object> supportRequest = new HashMap<>();
        supportRequest.put("name", name);
        supportRequest.put("email", email);
        supportRequest.put("message", message);
        supportRequest.put("category", category);
        supportRequest.put("userId", currentUser != null ? currentUser.getUid() : "anonymous");
        supportRequest.put("timestamp", System.currentTimeMillis());
        supportRequest.put("status", "pending");

        // Always send email to admin first
        sendEmailToAdmin(name, email, category, message);
        
        // Try to save to Firestore if available
        if (db != null) {
            Log.d(TAG, "Attempting to save to Firestore");
            db.collection("support_requests")
                .add(supportRequest)
                .addOnSuccessListener(documentReference -> {
                    Log.d(TAG, "Support request submitted successfully to Firestore: " + documentReference.getId());
                    Toast.makeText(this, "Support request submitted successfully! We'll get back to you soon.", Toast.LENGTH_LONG).show();
                    
                    // Clear form
                    editTextMessage.setText("");
                    
                    // Reset button
                    btnSubmit.setEnabled(true);
                    btnSubmit.setText("SUBMIT");
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Error submitting support request to Firestore", e);
                    Toast.makeText(this, "Support request sent via email! We'll get back to you soon.", Toast.LENGTH_LONG).show();
                    
                    // Clear form
                    editTextMessage.setText("");
                    
                    // Reset button
                    btnSubmit.setEnabled(true);
                    btnSubmit.setText("SUBMIT");
                });
        } else {
            Log.w(TAG, "Firestore not available, only sending email");
            Toast.makeText(this, "Support request sent via email! We'll get back to you soon.", Toast.LENGTH_LONG).show();
            
            // Clear form
            editTextMessage.setText("");
            
            // Reset button
            btnSubmit.setEnabled(true);
            btnSubmit.setText("SUBMIT");
        }
    }


    private void sendEmailToAdmin(String name, String email, String category, String message) {
        try {
            Intent intent = new Intent(Intent.ACTION_SEND);
            intent.setType("message/rfc822");
            intent.putExtra(Intent.EXTRA_EMAIL, new String[]{"meowverseteam@gmail.com"});
            intent.putExtra(Intent.EXTRA_SUBJECT, "MeowVerse Support Request - " + category);
            intent.putExtra(Intent.EXTRA_TEXT, 
                "New support request from MeowVerse app:\n\n" +
                "Name: " + name + "\n" +
                "Email: " + email + "\n" +
                "Category: " + category + "\n" +
                "Message: " + message + "\n\n" +
                "Please respond to: " + email);
            
            if (intent.resolveActivity(getPackageManager()) != null) {
                startActivity(Intent.createChooser(intent, "Send support request to admin"));
            } else {
                Log.w(TAG, "No email app available to send admin notification");
            }
        } catch (Exception e) {
            Log.e(TAG, "Error sending email to admin", e);
        }
    }

    private void callSupport() {
        Intent intent = new Intent(Intent.ACTION_DIAL);
        intent.setData(Uri.parse("tel:09935606827")); // MeowVerse support number
        if (intent.resolveActivity(getPackageManager()) != null) {
            startActivity(intent);
        } else {
            Toast.makeText(this, "Phone app not available", Toast.LENGTH_SHORT).show();
        }
    }

    private void emailSupport() {
        try {
            Intent intent = new Intent(Intent.ACTION_SEND);
            intent.setType("message/rfc822");
            intent.putExtra(Intent.EXTRA_EMAIL, new String[]{"meowverseteam@gmail.com"});
            intent.putExtra(Intent.EXTRA_SUBJECT, "MeowVerse Support Request");
            intent.putExtra(Intent.EXTRA_TEXT, "Hi MeowVerse Support Team,\n\nI need help with:\n\n");
            
            if (intent.resolveActivity(getPackageManager()) != null) {
                startActivity(Intent.createChooser(intent, "Choose an email client"));
            } else {
                // Fallback to ACTION_SENDTO if no email app is available
                Intent fallbackIntent = new Intent(Intent.ACTION_SENDTO);
                fallbackIntent.setData(Uri.parse("mailto:meowverseteam@gmail.com?subject=MeowVerse Support Request&body=Hi MeowVerse Support Team,%0A%0AI need help with:%0A%0A"));
                if (fallbackIntent.resolveActivity(getPackageManager()) != null) {
                    startActivity(fallbackIntent);
                } else {
                    Toast.makeText(this, "No email app found. Please install an email app or contact us at meowverseteam@gmail.com", Toast.LENGTH_LONG).show();
                }
            }
        } catch (Exception e) {
            Log.e(TAG, "Error opening email app", e);
            Toast.makeText(this, "Error opening email app. Please contact us at meowverseteam@gmail.com", Toast.LENGTH_LONG).show();
        }
    }

    private void setupSpinner() {
        if (spinnerCategory != null) {
            String[] categories = {
                "General Inquiry",
                "Technical Support", 
                "Billing Question",
                "Feature Request",
                "Bug Report",
                "Account Issue"
            };
            
            ArrayAdapter<String> adapter = new ArrayAdapter<>(this, 
                android.R.layout.simple_spinner_item, categories);
            adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
            spinnerCategory.setAdapter(adapter);
        }
    }
}