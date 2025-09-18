package com.example.admin;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

public class MainActivity2 extends AppCompatActivity {
    Button btnFurParent, btnVeterinarian;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main2);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });
        btnFurParent = findViewById(R.id.btnFurParent);

        btnFurParent.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                // Create an explicit Intent to start SecondActivity
                Intent intent = new Intent(MainActivity2.this, MainActivity3.class);
                intent.putExtra("suppressAutoRedirect", true);
                startActivity(intent);
            }
        });

        btnVeterinarian = findViewById(R.id.btnVeterinarian);

        btnVeterinarian.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                // Create an explicit Intent to start SecondActivity
                Intent intent = new Intent(MainActivity2.this, vetLogin.class);
                startActivity(intent);
            }
        });
    }
}