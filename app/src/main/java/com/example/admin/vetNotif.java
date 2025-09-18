package com.example.admin;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.ArrayList;
import java.util.List;

public class vetNotif extends AppCompatActivity {

    private static final String TAG = "VetNotif";
    private static final String PREF_NAME = "AppointmentPrefs";
    private static final String FP_NOTIF_PREF = "FurParentNotifications";
    
    private ImageView btnback;
    private LinearLayout appointmentsContainer;
    private FirebaseAuth mAuth;
    private FirebaseFirestore db;
    private FirebaseUser currentUser;
    private SharedPreferences sharedPreferences;
    private FirebaseHelper firebaseHelper;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_vet_notif);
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
            sharedPreferences = getSharedPreferences(PREF_NAME, MODE_PRIVATE);
            firebaseHelper = new FirebaseHelper();
            Log.d(TAG, "Firebase initialized successfully");
        } catch (Exception e) {
            Log.e(TAG, "Error initializing Firebase", e);
            Toast.makeText(this, "Firebase initialization failed", Toast.LENGTH_SHORT).show();
        }

        // Initialize views
        btnback = findViewById(R.id.btnback);
        appointmentsContainer = findViewById(R.id.appointmentsContainer);

        // Set up click listeners
        btnback.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                onBackPressed();
            }
        });

        // Load appointments
        loadAppointments();
    }

    private void loadAppointments() {
        try {
            String myUid = currentUser != null ? currentUser.getUid() : null;
            Log.d(TAG, "Loading appointments from Firestore for vet: " + myUid);

            if (myUid == null) {
                Log.d(TAG, "No veterinarian logged in, showing all appointments");
                loadAllAppointments();
                return;
            }

            db.collection("appointments")
                .whereEqualTo("vetId", myUid)
                .addSnapshotListener((querySnapshot, error) -> {
                    if (error != null) {
                        Log.e(TAG, "Firestore listener error", error);
                        showNoAppointmentsMessage();
                        return;
                    }
                    if (querySnapshot == null) {
                        Log.d(TAG, "No snapshot received");
                        showNoAppointmentsMessage();
                        return;
                    }
                    List<Appointment> appointments = new ArrayList<>();
                    for (com.google.firebase.firestore.QueryDocumentSnapshot document : querySnapshot) {
                        Appointment appointment = documentToAppointment(document);
                        if (appointment != null) appointments.add(appointment);
                    }
                    Log.d(TAG, "Loaded " + appointments.size() + " appointments for vet");
                    displayAppointments(appointments);
                });

        } catch (Exception e) {
            Log.e(TAG, "Error loading appointments", e);
            showNoAppointmentsMessage();
        }
    }

    private void loadAllAppointments() {
        try {
            db.collection("appointments")
                .addSnapshotListener((querySnapshot, error) -> {
                    if (error != null) {
                        Log.e(TAG, "Firestore listener error (all)", error);
                        showNoAppointmentsMessage();
                        return;
                    }
                    if (querySnapshot == null) {
                        Log.d(TAG, "No snapshot received (all)");
                        showNoAppointmentsMessage();
                        return;
                    }
                    List<Appointment> appointments = new ArrayList<>();
                    for (com.google.firebase.firestore.QueryDocumentSnapshot document : querySnapshot) {
                        Appointment appointment = documentToAppointment(document);
                        if (appointment != null) appointments.add(appointment);
                    }
                    Log.d(TAG, "Loaded " + appointments.size() + " total appointments");
                    displayAppointments(appointments);
                });

        } catch (Exception e) {
            Log.e(TAG, "Error loading all appointments", e);
            showNoAppointmentsMessage();
        }
    }

    private Appointment documentToAppointment(com.google.firebase.firestore.QueryDocumentSnapshot document) {
        try {
            Appointment appointment = new Appointment();
            appointment.setId(document.getId());
            appointment.setFirstName(document.getString("firstName"));
            appointment.setLastName(document.getString("lastName"));
            appointment.setEmail(document.getString("email"));
            appointment.setPhone(document.getString("phone"));
            appointment.setPurpose(document.getString("purpose"));
            appointment.setSelectedDate(document.getString("selectedDate"));
            appointment.setStatus(document.getString("status"));
            appointment.setVetId(document.getString("vetId"));
            appointment.setRequesterUid(document.getString("requesterUid"));
            appointment.setRequesterEmail(document.getString("requesterEmail"));
            appointment.setClinicName(document.getString("clinicName"));
            appointment.setVeterinarianName(document.getString("veterinarianName"));
            
            // Handle timestamp conversion
            if (document.getTimestamp("createdAt") != null) {
                appointment.setCreatedAt(document.getTimestamp("createdAt").toDate());
            }
            
            return appointment;
        } catch (Exception e) {
            Log.e(TAG, "Error parsing appointment document", e);
            return null;
        }
    }

    private void displayAppointments(List<Appointment> appointments) {
        appointmentsContainer.removeAllViews();
        
        // Keep only pending appointments (accepted/declined are hidden)
        List<Appointment> visible = new ArrayList<>();
        try {
            for (Appointment a : appointments) {
                String st = a.getStatus();
                if (st == null || st.isEmpty() || "pending".equalsIgnoreCase(st)) {
                    visible.add(a);
                }
            }
        } catch (Exception ignored) {}
        
        // Sort by creation time (newest first)
        sortAppointmentsLatestFirst(visible);
        
        if (visible.isEmpty()) {
            showNoAppointmentsMessage();
        } else {
            // Add header
            TextView header = new TextView(this);
            LinearLayout.LayoutParams headerParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            );
            headerParams.setMargins(dp(16), dp(8), dp(16), dp(16));
            header.setLayoutParams(headerParams);
            header.setText("Pending Appointments • " + visible.size());
            header.setTextColor(0xFF111111);
            header.setTextSize(18);
            header.setTypeface(null, android.graphics.Typeface.BOLD);
            appointmentsContainer.addView(header);
            
            // Display each appointment
            for (int i = 0; i < visible.size(); i++) {
                Appointment appointment = visible.get(i);
                createAppointmentView(appointment, i + 1);
            }
        }
    }

    private void sortAppointmentsLatestFirst(List<Appointment> appointments) {
        try {
            java.util.Comparator<Appointment> byCreatedAtDesc = (a, b) -> {
                java.util.Date ad = a.getCreatedAt();
                java.util.Date bd = b.getCreatedAt();
                if (ad == null && bd == null) return 0;
                if (ad == null) return 1;
                if (bd == null) return -1;
                return bd.compareTo(ad); // descending: newest first
            };
            java.util.Collections.sort(appointments, byCreatedAtDesc);
        } catch (Exception ignored) {}
    }

    private void createAppointmentView(Appointment appointment, int appointmentNumber) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        cardParams.setMargins(dp(16), dp(12), dp(16), dp(12));
        card.setLayoutParams(cardParams);
        card.setPadding(dp(16), dp(16), dp(16), dp(12));
        try {
            android.graphics.drawable.GradientDrawable cardBg = buildCardContainerBackground();
            if (android.os.Build.VERSION.SDK_INT >= 16) {
                card.setBackground(cardBg);
            } else {
                card.setBackgroundDrawable(cardBg);
            }
        } catch (Exception ignored) {}

        // Shadow/elevation for modern look
        try {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.LOLLIPOP) {
                card.setElevation(dp(16));
                card.setTranslationZ(dp(8));
                card.setOutlineProvider(android.view.ViewOutlineProvider.BACKGROUND);
                card.setClipToOutline(true);
            }
        } catch (Exception ignored) {}

        // Title with appointment number and date
        TextView title = new TextView(this);
        title.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        ));
        title.setText("Appointment " + appointmentNumber + " - " + appointment.getSelectedDate());
        title.setTextColor(0xFF000000);
        title.setTextSize(18);
        title.setPadding(0, 0, 0, dp(8));
        title.setTypeface(null, android.graphics.Typeface.BOLD);

        // Patient Name
        TextView nameText = new TextView(this);
        nameText.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        ));
        nameText.setText("Patient: " + appointment.getFullName());
        nameText.setTextColor(0xFF333333);
        nameText.setTextSize(16);
        nameText.setPadding(0, 0, 0, dp(4));

        // Email
        TextView emailText = new TextView(this);
        emailText.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        ));
        emailText.setText("Email: " + appointment.getEmail());
        emailText.setTextColor(0xFF555555);
        emailText.setTextSize(14);
        emailText.setPadding(0, 0, 0, dp(4));

        // Phone
        TextView phoneText = new TextView(this);
        phoneText.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        ));
        phoneText.setText("Phone: " + appointment.getPhone());
        phoneText.setTextColor(0xFF555555);
        phoneText.setTextSize(14);
        phoneText.setPadding(0, 0, 0, dp(4));

        // Purpose
        TextView purposeText = new TextView(this);
        purposeText.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        ));
        purposeText.setText("Purpose: " + appointment.getPurpose());
        purposeText.setTextColor(0xFF555555);
        purposeText.setTextSize(14);
        purposeText.setPadding(0, 0, 0, dp(8));

        // Status indicator (chip style)
        TextView statusText = new TextView(this);
        statusText.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        ));
        String status = appointment.getStatus();
        String statusLabel = (status == null || status.isEmpty()) ? "Pending" : status.substring(0,1).toUpperCase() + status.substring(1);
        int statusColor = getStatusColor(status == null ? "pending" : status);
        statusText.setText("Status: " + statusLabel);
        statusText.setTextColor(0xFF000000);
        statusText.setTextSize(12);
        statusText.setPadding(dp(10), dp(6), dp(10), dp(6));
        try {
            android.graphics.drawable.GradientDrawable chipBg = buildStatusChipBackground(statusColor);
            if (android.os.Build.VERSION.SDK_INT >= 16) {
                statusText.setBackground(chipBg);
            } else {
                statusText.setBackgroundDrawable(chipBg);
            }
        } catch (Exception ignored) {}

        // Divider
        View divider = new View(this);
        LinearLayout.LayoutParams divParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(1)
        );
        divParams.setMargins(0, dp(12), 0, dp(12));
        divider.setLayoutParams(divParams);
        divider.setBackgroundColor(0x14000000); // subtle line

        LinearLayout buttons = new LinearLayout(this);
        LinearLayout.LayoutParams buttonsParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        buttonsParams.setMargins(0, 0, 0, 0);
        buttons.setLayoutParams(buttonsParams);
        buttons.setOrientation(LinearLayout.HORIZONTAL);
        buttons.setGravity(android.view.Gravity.CENTER);

        android.widget.Button openButton = new android.widget.Button(this);
        openButton.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        openButton.setText("Details");
        openButton.setAllCaps(false);
        openButton.setBackgroundResource(R.drawable.shape);
        openButton.setOnClickListener(v -> openAppointmentDetails(appointment));

        android.widget.Button acceptButton = new android.widget.Button(this);
        LinearLayout.LayoutParams acceptParams = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        acceptParams.setMargins(dp(8), 0, dp(8), 0);
        acceptButton.setLayoutParams(acceptParams);
        acceptButton.setText("Accept");
        acceptButton.setAllCaps(false);
        acceptButton.setBackgroundResource(R.drawable.shape);
        acceptButton.setOnClickListener(v -> acceptAppointment(appointment));

        android.widget.Button declineButton = new android.widget.Button(this);
        declineButton.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        declineButton.setText("Decline");
        declineButton.setAllCaps(false);
        declineButton.setBackgroundResource(R.drawable.shape);
        declineButton.setOnClickListener(v -> declineAppointment(appointment));

        buttons.addView(openButton);
        buttons.addView(acceptButton);
        buttons.addView(declineButton);

        card.addView(title);
        card.addView(nameText);
        card.addView(emailText);
        card.addView(phoneText);
        card.addView(purposeText);
        card.addView(statusText);
        card.addView(divider);
        card.addView(buttons);

        appointmentsContainer.addView(card);
    }

    private android.graphics.drawable.GradientDrawable buildCardContainerBackground() {
        android.graphics.drawable.GradientDrawable d = new android.graphics.drawable.GradientDrawable();
        d.setColor(0xFFEDEAE6);
        d.setCornerRadius(dp(14));
        d.setStroke(dp(1), 0x26000000);
        return d;
    }

    private android.graphics.drawable.GradientDrawable buildStatusChipBackground(int baseColor) {
        int alphaColor = (0x44 << 24) | (baseColor & 0x00FFFFFF);
        android.graphics.drawable.GradientDrawable d = new android.graphics.drawable.GradientDrawable();
        d.setColor(alphaColor);
        d.setCornerRadius(dp(12));
        d.setStroke(dp(1), baseColor);
        return d;
    }

    private void openAppointmentDetails(Appointment appointment) {
        StringBuilder details = new StringBuilder();
        details.append("Patient Information:\n");
        details.append("Name: ").append(appointment.getFullName()).append("\n");
        details.append("Email: ").append(appointment.getEmail()).append("\n");
        details.append("Phone: ").append(appointment.getPhone()).append("\n\n");
        
        details.append("Appointment Details:\n");
        details.append("Date: ").append(appointment.getSelectedDate()).append("\n");
        details.append("Purpose: ").append(appointment.getPurpose()).append("\n");
        details.append("Status: ").append(appointment.getStatus()).append("\n");
        
        if (appointment.getClinicName() != null && !appointment.getClinicName().isEmpty()) {
            details.append("Clinic: ").append(appointment.getClinicName()).append("\n");
        }
        if (appointment.getVeterinarianName() != null && !appointment.getVeterinarianName().isEmpty()) {
            details.append("Veterinarian: ").append(appointment.getVeterinarianName()).append("\n");
        }
        
        if (appointment.getRequesterEmail() != null && !appointment.getRequesterEmail().isEmpty()) {
            details.append("Requester Email: ").append(appointment.getRequesterEmail()).append("\n");
        }

        new AlertDialog.Builder(this)
                .setTitle("Appointment Details")
                .setMessage(details.toString())
                .setPositiveButton("Accept", (d, w) -> acceptAppointment(appointment))
                .setNegativeButton("Decline", (d, w) -> promptDeclineReason(appointment))
                .setNeutralButton("Close", null)
                .show();
    }

    private void acceptAppointment(Appointment appointment) {
        appointment.setStatus("accepted");
        updateAppointmentStatus(appointment);
        updateAppointmentStatusInFirestore(appointment);
        notifyFurParent(appointment, "accepted", null);
        loadAppointments(); // Refresh the list
        Toast.makeText(this, "Appointment accepted", Toast.LENGTH_SHORT).show();
    }

    private void declineAppointment(Appointment appointment) {
        promptDeclineReason(appointment);
    }

    private void promptDeclineReason(Appointment appointment) {
        final android.widget.EditText reasonInput = new android.widget.EditText(this);
        reasonInput.setHint("Reason for decline");
        reasonInput.setMinLines(2);
        reasonInput.setPadding(dp(12), dp(8), dp(12), dp(8));

        new AlertDialog.Builder(this)
                .setTitle("Decline Appointment")
                .setMessage("Please provide a reason:")
                .setView(reasonInput)
                .setPositiveButton("Submit", (dialog, which) -> {
                    String reason = reasonInput.getText().toString().trim();
                    appointment.setStatus("declined");
                    updateAppointmentStatus(appointment);
                    updateAppointmentStatusInFirestore(appointment);
                    notifyFurParent(appointment, "declined", reason);
                    loadAppointments(); // Refresh the list
                    Toast.makeText(this, "Appointment declined", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void notifyFurParent(Appointment appointment, String status, String reason) {
        try {
            String emailKey = appointment.getRequesterEmail();
            String ownerUid = appointment.getRequesterUid();
            if (ownerUid == null || ownerUid.isEmpty()) {
                storeLocalNotification(appointment, status, reason);
                return;
            }

            Notification n = new Notification();
            n.setPostOwnerId(ownerUid);
            n.setPostOwnerEmail(emailKey);
            com.google.firebase.auth.FirebaseUser vet = FirebaseAuth.getInstance().getCurrentUser();
            if (vet != null) {
                n.setActionUserId(vet.getUid());
                n.setActionUserEmail(vet.getEmail());
                n.setActionUsername("Veterinarian");
            }
            n.setType("appointment");
            String message;
            if ("accepted".equals(status)) {
                message = "Your appointment on " + appointment.getSelectedDate() + " was accepted.";
            } else {
                message = "Your appointment on " + appointment.getSelectedDate() + " was declined" +
                        (reason != null && !reason.isEmpty() ? ": " + reason : ".");
            }
            n.setMessage(message);
            n.setRead(false);
            n.setTimestamp(com.google.firebase.Timestamp.now());

            firebaseHelper.createNotification(n, new FirebaseHelper.OnNotificationSaveListener() {
                @Override
                public void onNotificationSaveSuccess(Notification saved) {
                    Log.d(TAG, "Appointment notification saved to Firestore");
                }
                @Override
                public void onNotificationSaveFailure(String error) {
                    Log.e(TAG, "Failed to save appointment notification: " + error);
                    storeLocalNotification(appointment, status, reason);
                }
            });

        } catch (Exception e) {
            Log.e(TAG, "Error notifying fur parent", e);
            storeLocalNotification(appointment, status, reason);
        }
    }

    private void storeLocalNotification(Appointment appointment, String status, String reason) {
        try {
            String emailKey = appointment.getRequesterEmail() == null ? "unknown" : appointment.getRequesterEmail().toLowerCase();
            String notificationsKey = "notifications_" + emailKey;
            SharedPreferences notifPrefs = getSharedPreferences(FP_NOTIF_PREF, MODE_PRIVATE);

            java.util.Set<String> current = new java.util.HashSet<>(notifPrefs.getStringSet(notificationsKey, new java.util.HashSet<>()));
            String message;
            if ("accepted".equals(status)) {
                message = "Your appointment on " + appointment.getSelectedDate() + " was accepted.";
            } else {
                message = "Your appointment on " + appointment.getSelectedDate() + " was declined" +
                        (reason != null && !reason.isEmpty() ? ": " + reason : ".");
            }
            String entry = System.currentTimeMillis() + "|" + message;
            current.add(entry);
            notifPrefs.edit().putStringSet(notificationsKey, current).apply();
        } catch (Exception e) {
            Log.e(TAG, "Error storing local notification", e);
        }
    }

    private void updateAppointmentStatus(Appointment updatedAppointment) {
        try {
            List<Appointment> appointments = AppointmentActivity.getAppointments(sharedPreferences);
            for (int i = 0; i < appointments.size(); i++) {
                if (appointments.get(i).getId().equals(updatedAppointment.getId())) {
                    appointments.set(i, updatedAppointment);
                    break;
                }
            }
            AppointmentActivity.saveAppointments(sharedPreferences, appointments);
            Log.d(TAG, "Appointment status updated: " + updatedAppointment.getStatus());
        } catch (Exception e) {
            Log.e(TAG, "Error updating appointment status", e);
            Toast.makeText(this, "Error updating appointment status", Toast.LENGTH_SHORT).show();
        }
    }

    private void updateAppointmentStatusInFirestore(Appointment updatedAppointment) {
        try {
            com.google.firebase.firestore.FirebaseFirestore db = com.google.firebase.firestore.FirebaseFirestore.getInstance();
            db.collection("appointments")
                .document(updatedAppointment.getId())
                .update("status", updatedAppointment.getStatus(),
                        "updatedAt", com.google.firebase.Timestamp.now())
                .addOnSuccessListener(v -> {
                    android.util.Log.d(TAG, "Appointment status updated in Firestore: " + updatedAppointment.getStatus());
                })
                .addOnFailureListener(e -> {
                    android.util.Log.e(TAG, "Failed to update appointment status in Firestore", e);
                });
        } catch (Exception e) {
            android.util.Log.e(TAG, "Error updating appointment status in Firestore", e);
        }
    }

    private void showNoAppointmentsMessage() {
        TextView messageText = new TextView(this);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        );
        params.setMargins(dp(16), dp(16), dp(16), dp(8));
        messageText.setLayoutParams(params);
        messageText.setText("No pending appointments");
        messageText.setTextColor(0xFF888888);
        messageText.setTextSize(16);
        messageText.setGravity(android.view.Gravity.CENTER);
        appointmentsContainer.addView(messageText);
    }

    private int dp(int value) {
        return Math.round(getResources().getDisplayMetrics().density * value);
    }

    private int getStatusColor(String status) {
        switch (status.toLowerCase()) {
            case "accepted":
                return 0xFF4CAF50; // Green
            case "declined":
                return 0xFFF44336; // Red
            case "pending":
            default:
                return 0xFFFF9800; // Orange
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Reload appointments when returning to this screen
        loadAppointments();
    }
}