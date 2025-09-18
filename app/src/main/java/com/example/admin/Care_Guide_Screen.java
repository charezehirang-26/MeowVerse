package com.example.admin;

import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

public class Care_Guide_Screen extends AppCompatActivity {

    private EditText searchInput;
    private TextView btnGenerate;
    private ScrollView resultsContainer;
    private ImageView btnBack;
    
    // UI elements for displaying breed information
    private TextView breedName;
    private TextView breedDescription;
    private TextView breedOrigin;
    private TextView breedSize;
    private TextView breedWeight;
    private TextView breedLifespan;
    private TextView breedTemperament;
    private TextView breedGrooming;
    private TextView breedExercise;
    private TextView breedHealth;
    private TextView breedDiet;
    private TextView breedCareTips;
    
    private JSONArray breedsArray;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_care_guide_screen);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });
        
        initializeViews();
        loadBreedsData();
        setupClickListeners();
    }
    
    private void initializeViews() {
        searchInput = findViewById(R.id.search_input);
        btnGenerate = findViewById(R.id.btn_generate);
        resultsContainer = findViewById(R.id.results_container);
        btnBack = findViewById(R.id.btnBack);
        
        // Initialize breed information TextViews
        breedName = findViewById(R.id.breed_name);
        breedDescription = findViewById(R.id.breed_description);
        breedOrigin = findViewById(R.id.breed_origin);
        breedSize = findViewById(R.id.breed_size);
        breedWeight = findViewById(R.id.breed_weight);
        breedLifespan = findViewById(R.id.breed_lifespan);
        breedTemperament = findViewById(R.id.breed_temperament);
        breedGrooming = findViewById(R.id.breed_grooming);
        breedExercise = findViewById(R.id.breed_exercise);
        breedHealth = findViewById(R.id.breed_health);
        breedDiet = findViewById(R.id.breed_diet);
        breedCareTips = findViewById(R.id.breed_care_tips);
    }
    
    private void loadBreedsData() {
        try {
            String json = loadJSONFromAsset("breeds.json");
            JSONObject jsonObject = new JSONObject(json);
            breedsArray = jsonObject.getJSONArray("cat_breeds");
        } catch (JSONException e) {
            e.printStackTrace();
            Toast.makeText(this, "Error loading breed data", Toast.LENGTH_SHORT).show();
        }
    }
    
    private String loadJSONFromAsset(String filename) {
        String json = null;
        try {
            InputStream is = getAssets().open(filename);
            int size = is.available();
            byte[] buffer = new byte[size];
            is.read(buffer);
            is.close();
            json = new String(buffer, StandardCharsets.UTF_8);
        } catch (IOException ex) {
            ex.printStackTrace();
            return null;
        }
        return json;
    }
    
    private void setupClickListeners() {
        btnBack.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });
        
        btnGenerate.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                generateBreedInformation();
            }
        });
        
        // Also allow search on enter key press
        searchInput.setOnEditorActionListener((v, actionId, event) -> {
            generateBreedInformation();
            return true;
        });
    }
    
    private void generateBreedInformation() {
        String searchQuery = searchInput.getText().toString().trim();
        
        if (searchQuery.isEmpty()) {
            Toast.makeText(this, "Please enter a cat breed name", Toast.LENGTH_SHORT).show();
            return;
        }
        
        JSONObject breedInfo = findBreedByName(searchQuery);
        
        if (breedInfo != null) {
            displayBreedInformation(breedInfo);
            resultsContainer.setVisibility(View.VISIBLE);
            Toast.makeText(this, "Breed information generated!", Toast.LENGTH_SHORT).show();
        } else {
            resultsContainer.setVisibility(View.GONE);
            Toast.makeText(this, "Breed not found. Try: Persian, Maine Coon, Siamese, etc.", Toast.LENGTH_LONG).show();
        }
    }
    
    private JSONObject findBreedByName(String searchQuery) {
        if (breedsArray == null) return null;
        
        String query = searchQuery.toLowerCase().trim();
        
        try {
            // First try exact match
            for (int i = 0; i < breedsArray.length(); i++) {
                JSONObject breed = breedsArray.getJSONObject(i);
                String breedName = breed.getString("name").toLowerCase();
                if (breedName.equals(query)) {
                    return breed;
                }
            }
            
            // Then try partial match
            for (int i = 0; i < breedsArray.length(); i++) {
                JSONObject breed = breedsArray.getJSONObject(i);
                String breedName = breed.getString("name").toLowerCase();
                if (breedName.contains(query) || query.contains(breedName)) {
                    return breed;
                }
            }
            
        } catch (JSONException e) {
            e.printStackTrace();
        }
        
        return null;
    }
    
    private void displayBreedInformation(JSONObject breed) {
        try {
            // Set breed name
            breedName.setText(breed.getString("name"));
            
            // Set description
            breedDescription.setText(breed.getString("description"));
            
            // Set basic information
            breedOrigin.setText("Origin: " + breed.getString("origin"));
            breedSize.setText("Size: " + breed.getString("size"));
            breedWeight.setText("Weight: " + breed.getString("weight"));
            breedLifespan.setText("Lifespan: " + breed.getString("lifespan"));
            
            // Set personality and care
            breedTemperament.setText("Temperament: " + breed.getString("temperament"));
            breedGrooming.setText("Grooming: " + breed.getString("grooming"));
            breedExercise.setText("Exercise: " + breed.getString("exercise"));
            
            // Set health and diet
            breedHealth.setText("Health Issues: " + breed.getString("health_issues"));
            breedDiet.setText("Diet: " + breed.getString("diet"));
            
            // Set care tips
            breedCareTips.setText(breed.getString("care_tips"));
            
        } catch (JSONException e) {
            e.printStackTrace();
            Toast.makeText(this, "Error displaying breed information", Toast.LENGTH_SHORT).show();
        }
    }
}