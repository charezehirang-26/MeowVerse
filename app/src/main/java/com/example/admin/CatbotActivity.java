package com.example.admin;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.admin.Chatbot.ChatbotActivity;

public class CatbotActivity extends AppCompatActivity {

    private ImageView btnback;
    private TextView btnAskCatBot;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_catbot);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });
        
        initializeViews();
        setupClickListeners();
    }
    
    private void initializeViews() {
        try {
            btnback = findViewById(R.id.btnback);
            btnAskCatBot = findViewById(R.id.btnAskCatBot);
        } catch (Exception e) {
            e.printStackTrace();
            Toast.makeText(this, "Error initializing views: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }
    
    private void setupClickListeners() {
        btnback.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                onBackPressed();
            }
        });
        
        btnAskCatBot.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                askCatBot();
            }
        });
    }
    
    private void askCatBot() {
        // Show a simple message for now
        //Toast.makeText(this, "CatBot: Hello! I'm here to help with cat-related questions!", Toast.LENGTH_LONG).show();
        
        startActivity(new Intent(this, ChatbotActivity.class));
    }
}