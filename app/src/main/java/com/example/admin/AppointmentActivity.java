package com.example.admin;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.util.Log;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.Toast;
import com.google.android.material.textfield.TextInputEditText;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class AppointmentActivity extends AppCompatActivity {

    private static final String TAG = "AppointmentActivity";
    private static final String PREF_NAME = "AppointmentPrefs";
    private static final String KEY_APPOINTMENTS = "appointments";

    TextInputEditText inputFirstName, inputLastName, inputEmail, inputPhone, inputPurpose;
    Button btnSubmit;
    ImageView btnBack;
    String selectedDate;
    SharedPreferences sharedPreferences;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_appointment);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        // Initialize SharedPreferences
        sharedPreferences = getSharedPreferences(PREF_NAME, MODE_PRIVATE);

        // Get selected date from intent
        selectedDate = getIntent().getStringExtra("selected_date");
        if (selectedDate == null) {
            selectedDate = "No date selected";
        }

        inputFirstName = findViewById(R.id.inputFirstName);
        inputLastName = findViewById(R.id.inputLastName);
        inputEmail = findViewById(R.id.inputEmail);
        inputPhone = findViewById(R.id.inputPhone);
        inputPurpose = findViewById(R.id.inputPurpose);
        btnSubmit = findViewById(R.id.btnSubmit);
        btnBack = findViewById(R.id.btnBack);

        btnBack.setOnClickListener(v -> finish());

        btnSubmit.setOnClickListener(v -> {
            String firstName = inputFirstName.getText().toString().trim();
            String lastName = inputLastName.getText().toString().trim();
            String email = inputEmail.getText().toString().trim();
            String phone = inputPhone.getText().toString().trim();
            String purpose = inputPurpose.getText().toString().trim();

            if (firstName.isEmpty() || lastName.isEmpty() || email.isEmpty() || phone.isEmpty() || purpose.isEmpty()) {
                Toast.makeText(AppointmentActivity.this, "Please complete all fields", Toast.LENGTH_SHORT).show();
            } else {
                // Create appointment object
                Appointment appointment = new Appointment(firstName, lastName, email, phone, purpose, selectedDate, "default_vet_id");
                
                // Attach chosen clinic/vet from previous screens
                String clinicName = getIntent().getStringExtra("clinic_name");
                String vetName = getIntent().getStringExtra("vet_name");
                String vetUid = getIntent().getStringExtra("vet_uid");
                
                Log.d(TAG, "Creating appointment with:");
                Log.d(TAG, "  - Clinic: " + clinicName);
                Log.d(TAG, "  - Vet Name: " + vetName);
                Log.d(TAG, "  - Vet UID: " + vetUid);
                Log.d(TAG, "  - Date: " + selectedDate);
                
                if (clinicName != null) appointment.setClinicName(clinicName);
                if (vetName != null) appointment.setVeterinarianName(vetName);
                if (vetUid != null) {
                    appointment.setVetId(vetUid);
                    Log.d(TAG, "Set vetId to: " + vetUid);
                } else {
                    Log.d(TAG, "No vet_uid provided, using default_vet_id");
                }
                
                appointment.setId(java.util.UUID.randomUUID().toString());
                
                // Attach requester identity if available
                AuthHelper authHelper = new AuthHelper(this);
                com.google.firebase.auth.FirebaseUser current = authHelper.getCurrentUser();
                if (current != null) {
                    appointment.setRequesterUid(current.getUid());
                    appointment.setRequesterEmail(current.getEmail());
                    Log.d(TAG, "Set requester: " + current.getEmail() + " (UID: " + current.getUid() + ")");
                } else {
                    Log.d(TAG, "No current user found");
                }
                
                Log.d(TAG, "Final appointment vetId: " + appointment.getVetId());
                
                // Save appointment
                saveAppointment(appointment);
                
                // Notify vets via a simple shared flag (can be expanded later)
                SharedPreferences notifPrefs = getSharedPreferences("VetNotifications", MODE_PRIVATE);
                notifPrefs.edit().putBoolean("has_new_appointment", true).apply();
                
                Toast.makeText(AppointmentActivity.this, "Appointment submitted successfully!", Toast.LENGTH_SHORT).show();
                
                // Navigate back to location screen
                Intent i = new Intent(AppointmentActivity.this, location_screen.class);
                i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                startActivity(i);
                finish();
            }
        });
    }

    private void saveAppointment(Appointment appointment) {
        try {
            // Save to local storage first (backup)
            List<Appointment> appointments = getAppointments();
            appointments.add(appointment);
            saveAppointments(sharedPreferences, appointments);
            
            // Save to Firestore (primary storage)
            saveAppointmentToFirestore(appointment);
            
            Log.d(TAG, "Appointment saved locally: " + appointment.getDisplayText());
            
        } catch (Exception e) {
            Log.e(TAG, "Error saving appointment", e);
            Toast.makeText(this, "Error saving appointment", Toast.LENGTH_SHORT).show();
        }
    }

    private void saveAppointmentToFirestore(Appointment appointment) {
        try {
            com.google.firebase.firestore.FirebaseFirestore db = com.google.firebase.firestore.FirebaseFirestore.getInstance();
            
            // Convert appointment to Map for Firestore
            java.util.Map<String, Object> appointmentData = new java.util.HashMap<>();
            appointmentData.put("id", appointment.getId());
            appointmentData.put("firstName", appointment.getFirstName());
            appointmentData.put("lastName", appointment.getLastName());
            appointmentData.put("email", appointment.getEmail());
            appointmentData.put("phone", appointment.getPhone());
            appointmentData.put("purpose", appointment.getPurpose());
            appointmentData.put("selectedDate", appointment.getSelectedDate());
            appointmentData.put("status", appointment.getStatus());
            appointmentData.put("vetId", appointment.getVetId());
            appointmentData.put("requesterUid", appointment.getRequesterUid());
            appointmentData.put("requesterEmail", appointment.getRequesterEmail());
            appointmentData.put("clinicName", appointment.getClinicName());
            appointmentData.put("veterinarianName", appointment.getVeterinarianName());
            appointmentData.put("createdAt", com.google.firebase.Timestamp.now());
            appointmentData.put("updatedAt", com.google.firebase.Timestamp.now());
            
            // Save to Firestore
            db.collection("appointments")
                .document(appointment.getId())
                .set(appointmentData)
                .addOnSuccessListener(aVoid -> {
                    Log.d(TAG, "Appointment saved to Firestore successfully");
                    Toast.makeText(AppointmentActivity.this, "Appointment submitted to cloud!", Toast.LENGTH_SHORT).show();
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Error saving to Firestore", e);
                    Toast.makeText(AppointmentActivity.this, "Saved locally, cloud sync failed", Toast.LENGTH_SHORT).show();
                });
                
        } catch (Exception e) {
            Log.e(TAG, "Error in saveAppointmentToFirestore", e);
        }
    }

    public static List<Appointment> getAppointments(SharedPreferences sharedPreferences) {
        List<Appointment> appointments = new ArrayList<>();
        
        try {
            String appointmentsJson = sharedPreferences.getString(KEY_APPOINTMENTS, "[]");
            Gson gson = new Gson();
            Type type = new TypeToken<List<Appointment>>(){}.getType();
            appointments = gson.fromJson(appointmentsJson, type);
            
            if (appointments == null) {
                appointments = new ArrayList<>();
            }
            
        } catch (Exception e) {
            Log.e(TAG, "Error loading appointments", e);
        }
        
        return appointments;
    }

    public static void saveAppointments(SharedPreferences sharedPreferences, List<Appointment> appointments) {
        try {
            Gson gson = new Gson();
            String appointmentsJson = gson.toJson(appointments);
            SharedPreferences.Editor editor = sharedPreferences.edit();
            editor.putString(KEY_APPOINTMENTS, appointmentsJson);
            editor.apply();
        } catch (Exception e) {
            Log.e(TAG, "Error saving appointments list", e);
        }
    }

    private List<Appointment> getAppointments() {
        return getAppointments(sharedPreferences);
    }
}
