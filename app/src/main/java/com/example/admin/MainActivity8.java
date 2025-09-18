package com.example.admin;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.animation.Animation;
import android.view.animation.AnimationUtils;
import android.widget.TextView;
import android.widget.FrameLayout;
import android.os.Handler;
import android.os.Looper;
import java.util.Random;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.AppCompatButton;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

public class MainActivity8 extends AppCompatActivity {

    AppCompatButton btnNext2;
    TextView congratsText;
    FrameLayout animationContainer;
    Handler handler;
    Random random;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main8);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        btnNext2 = findViewById(R.id.btnNext2);
        congratsText = findViewById(R.id.congratsText);
        animationContainer = findViewById(R.id.animationContainer);
        
        handler = new Handler(Looper.getMainLooper());
        random = new Random();

        // Start animations
        startCongratsAnimation();
        startPawPrintAnimation();

        btnNext2.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(MainActivity8.this, MainActivity3.class);
                startActivity(intent);
            }
        });
    }

    private void startCongratsAnimation() {
        Animation congratsAnimation = AnimationUtils.loadAnimation(this, R.anim.congrats_bounce);
        congratsText.startAnimation(congratsAnimation);
    }

    private void startPawPrintAnimation() {
        // Create paw prints with random timing for 5 seconds
        for (int i = 0; i < 30; i++) {
            handler.postDelayed(new Runnable() {
                @Override
                public void run() {
                    createPawPrint();
                }
            }, random.nextInt(5000)); // Random start time within 5 seconds
        }
    }

        private void createPawPrint() {
        TextView pawPrint = new TextView(this);
        pawPrint.setText("🐾");
        pawPrint.setTextSize(24);

        // Get screen dimensions
        int screenWidth = getResources().getDisplayMetrics().widthPixels;
        int screenHeight = getResources().getDisplayMetrics().heightPixels;
        
        // Random X position across the screen width
        int randomX = random.nextInt(screenWidth - 100);

        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT
        );
        params.leftMargin = randomX;
        params.topMargin = -50;

        pawPrint.setLayoutParams(params);
        animationContainer.addView(pawPrint);

        // Create animation with random properties
        Animation pawAnimation = AnimationUtils.loadAnimation(this, R.anim.paw_fall);
        
        // Randomize the duration (2.5 to 4 seconds)
        long randomDuration = 2500 + random.nextInt(1500);
        pawAnimation.setDuration(randomDuration);
        
        // Randomize the start offset (0 to 1000ms)
        long randomStartOffset = random.nextInt(1000);
        pawAnimation.setStartOffset(randomStartOffset);
        
        // Since animation is infinite, we'll remove paw prints after a delay
        handler.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (animationContainer != null && pawPrint.getParent() != null) {
                    animationContainer.removeView(pawPrint);
                }
            }
        }, randomDuration + 1000); // Remove after animation duration + 1 second
        
        pawPrint.startAnimation(pawAnimation);
    }


}