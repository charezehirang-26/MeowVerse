package com.example.admin;

import android.content.SharedPreferences;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.GridLayout;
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

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class vetCalendar extends AppCompatActivity {

    private static final String TAG = "VetCalendar";
    private static final String PREF_NAME = "AppointmentPrefs";
    
    private LinearLayout calendarContainer;
    private TextView monthYearText;
    private Button prevMonthButton, nextMonthButton;
    private GridLayout calendarGrid;
    private LinearLayout calendarSummary;
    private TextView totalAppointmentsText, pendingAppointmentsText, confirmedAppointmentsText;
    private Button refreshFab;
    private FirebaseAuth mAuth;
    private FirebaseFirestore db;
    private FirebaseUser currentUser;
    private SharedPreferences sharedPreferences;
    
    private Calendar currentCalendar;
    private List<Appointment> allAppointments;
    private Map<String, List<Appointment>> appointmentsByDate;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_vet_calendar);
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
            Log.d(TAG, "Firebase initialized successfully");
        } catch (Exception e) {
            Log.e(TAG, "Error initializing Firebase", e);
            Toast.makeText(this, "Firebase initialization failed", Toast.LENGTH_SHORT).show();
        }

        // Initialize views
        calendarContainer = findViewById(R.id.calendarContainer);
        monthYearText = findViewById(R.id.monthYearText);
        prevMonthButton = findViewById(R.id.prevMonthButton);
        nextMonthButton = findViewById(R.id.nextMonthButton);
        calendarGrid = findViewById(R.id.calendarGrid);
        calendarSummary = findViewById(R.id.calendarSummary);
        totalAppointmentsText = findViewById(R.id.totalAppointmentsText);
        pendingAppointmentsText = findViewById(R.id.pendingAppointmentsText);
        confirmedAppointmentsText = findViewById(R.id.confirmedAppointmentsText);
        refreshFab = findViewById(R.id.refreshFab);

        // Initialize calendar
        currentCalendar = Calendar.getInstance();
        allAppointments = new ArrayList<>();
        appointmentsByDate = new HashMap<>();

        // Set up click listeners
        findViewById(R.id.btnback).setOnClickListener(v -> onBackPressed());
        
        // Add long click on month text to refresh
        monthYearText.setOnLongClickListener(v -> {
            loadAppointments();
            Toast.makeText(this, "Refreshing appointments...", Toast.LENGTH_SHORT).show();
            return true;
        });
        prevMonthButton.setOnClickListener(v -> {
            animateMonthChange(-1);
        });
        nextMonthButton.setOnClickListener(v -> {
            animateMonthChange(1);
        });
        
        // Refresh button click listener
        refreshFab.setOnClickListener(v -> {
            refreshFab.animate()
                .rotation(360f)
                .setDuration(500)
                .start();
            loadAppointments();
            Toast.makeText(this, "Refreshing appointments...", Toast.LENGTH_SHORT).show();
        });

        // Load appointments and update calendar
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
                    allAppointments.clear();
                    appointmentsByDate.clear();
                    
                    for (com.google.firebase.firestore.QueryDocumentSnapshot document : querySnapshot) {
                        Appointment appointment = documentToAppointment(document);
                        if (appointment != null) {
                            allAppointments.add(appointment);
                            // Group appointments by date
                            String dateKey = appointment.getSelectedDate();
                            Log.d(TAG, "Processing appointment - Original date: '" + dateKey + "' - Status: " + appointment.getStatus() + " - Patient: " + appointment.getFullName());
                            
                            if (dateKey != null && !dateKey.isEmpty()) {
                                // Try to normalize the date format
                                String normalizedDateKey = normalizeDateFormat(dateKey);
                                Log.d(TAG, "Normalized date key: '" + normalizedDateKey + "'");
                                
                                if (!appointmentsByDate.containsKey(normalizedDateKey)) {
                                    appointmentsByDate.put(normalizedDateKey, new ArrayList<>());
                                }
                                appointmentsByDate.get(normalizedDateKey).add(appointment);
                                Log.d(TAG, "Added appointment to date " + normalizedDateKey + " - Status: " + appointment.getStatus() + " - Patient: " + appointment.getFullName());
                            } else {
                                Log.w(TAG, "Appointment has null or empty date: " + appointment.getFullName());
                            }
                        }
                    }
                    Log.d(TAG, "Loaded " + allAppointments.size() + " appointments for vet");
                    Log.d(TAG, "Appointments by date: " + appointmentsByDate.keySet().toString());
                    updateCalendar();
                    updateSummary();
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
                    allAppointments.clear();
                    appointmentsByDate.clear();
                    
                    for (com.google.firebase.firestore.QueryDocumentSnapshot document : querySnapshot) {
                        Appointment appointment = documentToAppointment(document);
                        if (appointment != null) {
                            allAppointments.add(appointment);
                            // Group appointments by date
                            String dateKey = appointment.getSelectedDate();
                            if (dateKey != null && !dateKey.isEmpty()) {
                                if (!appointmentsByDate.containsKey(dateKey)) {
                                    appointmentsByDate.put(dateKey, new ArrayList<>());
                                }
                                appointmentsByDate.get(dateKey).add(appointment);
                            }
                        }
                    }
                    Log.d(TAG, "Loaded " + allAppointments.size() + " total appointments");
                    updateCalendar();
                    updateSummary();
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

    private void animateMonthChange(int direction) {
        // Animate month change with smooth transition
        currentCalendar.add(Calendar.MONTH, direction);
        
        // Animate the month text change
        monthYearText.animate()
            .alpha(0f)
            .setDuration(150)
            .withEndAction(() -> {
                updateCalendar();
                monthYearText.animate()
                    .alpha(1f)
                    .setDuration(150)
                    .start();
            })
            .start();
    }

    private void updateCalendar() {
        // Update month/year text
        SimpleDateFormat monthYearFormat = new SimpleDateFormat("MMMM yyyy", Locale.getDefault());
        monthYearText.setText(monthYearFormat.format(currentCalendar.getTime()));
        
        // Debug: Log current calendar context
        Log.d(TAG, "Updating calendar for: " + monthYearFormat.format(currentCalendar.getTime()));
        Log.d(TAG, "Current month: " + (currentCalendar.get(Calendar.MONTH) + 1) + ", Year: " + currentCalendar.get(Calendar.YEAR));

        // Clear calendar grid with animation
        calendarGrid.removeAllViews();

        // Set up calendar grid (7 columns for days of week)
        calendarGrid.setColumnCount(7);

        // Add day headers (Responsive size)
        String[] dayHeaders = {"Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat"};
        for (String day : dayHeaders) {
            TextView dayHeader = new TextView(this);
            dayHeader.setText(day);
            dayHeader.setTextSize(14);
            dayHeader.setTextColor(0xFF000000);
            dayHeader.setTypeface(null, android.graphics.Typeface.BOLD);
            dayHeader.setGravity(android.view.Gravity.CENTER);
            dayHeader.setPadding(dp(4), dp(8), dp(4), dp(8));
            dayHeader.setMinHeight(dp(40));
            dayHeader.setBackground(createHeaderBackground());
            calendarGrid.addView(dayHeader);
        }

        // Get first day of month and number of days
        Calendar firstDayOfMonth = (Calendar) currentCalendar.clone();
        firstDayOfMonth.set(Calendar.DAY_OF_MONTH, 1);
        int firstDayOfWeek = firstDayOfMonth.get(Calendar.DAY_OF_WEEK);
        int daysInMonth = currentCalendar.getActualMaximum(Calendar.DAY_OF_MONTH);

        // Add empty cells for days before the first day of the month
        int cellSize = calculateCellSize();
        for (int i = 1; i < firstDayOfWeek; i++) {
            TextView emptyDay = new TextView(this);
            emptyDay.setText("");
            emptyDay.setMinHeight(cellSize);
            emptyDay.setMinWidth(cellSize);
            calendarGrid.addView(emptyDay);
        }

        // Add days of the month with staggered animation
        for (int day = 1; day <= daysInMonth; day++) {
            TextView dayView = createDayView(day);
            dayView.setAlpha(0f);
            dayView.setScaleX(0.8f);
            dayView.setScaleY(0.8f);
            calendarGrid.addView(dayView);
            
            // Staggered animation for each day
            dayView.animate()
                .alpha(1f)
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(200)
                .setStartDelay(day * 10) // Stagger by 10ms per day
                .start();
        }
    }

    private TextView createDayView(int day) {
        TextView dayView = new TextView(this);
        dayView.setText(String.valueOf(day));
        
        int cellSize = calculateCellSize();
        int textSize = calculateTextSize();
        
        dayView.setTextSize(textSize);
        dayView.setGravity(android.view.Gravity.CENTER);
        dayView.setMinHeight(cellSize);
        dayView.setMinWidth(cellSize);
        dayView.setPadding(dp(4), dp(6), dp(4), dp(6));

        // Create date string for this day
        String dateString = String.format(Locale.getDefault(), "%02d/%02d/%04d", 
            day, currentCalendar.get(Calendar.MONTH) + 1, currentCalendar.get(Calendar.YEAR));

        // Check if this date has appointments
        List<Appointment> dayAppointments = appointmentsByDate.get(dateString);
        if (dayAppointments != null && !dayAppointments.isEmpty()) {
            Log.d(TAG, "Date " + dateString + " has " + dayAppointments.size() + " appointments");
        } else {
            // Debug: Log when a date has no appointments
            if (day == 13 || day == 14) {
                Log.d(TAG, "Date " + dateString + " has NO appointments. Available dates: " + appointmentsByDate.keySet());
            }
        }
        
        if (dayAppointments != null && !dayAppointments.isEmpty()) {
            // This date has appointments - make it clickable and styled
            dayView.setBackground(createAppointmentDayBackground());
            dayView.setTextColor(0xFFFFFFFF); // White text
            dayView.setTypeface(null, android.graphics.Typeface.BOLD);
            
            // Add appointment count indicator
            int appointmentCount = dayAppointments.size();
            if (appointmentCount > 0) {
                dayView.setText(day + "\n(" + appointmentCount + ")");
                dayView.setTextSize(textSize - 2); // Smaller text when showing count
            }

            // Set click listener to show appointments for this date with animation
            dayView.setOnClickListener(v -> {
                // Animate click
                v.animate()
                    .scaleX(0.95f)
                    .scaleY(0.95f)
                    .setDuration(100)
                    .withEndAction(() -> {
                        v.animate()
                            .scaleX(1f)
                            .scaleY(1f)
                            .setDuration(100)
                            .start();
                        showAppointmentsForDate(dateString, dayAppointments);
                    })
                    .start();
            });
        } else {
            // No appointments for this date
            dayView.setTextColor(0xFF333333);
            dayView.setBackground(createEmptyDayBackground());
        }

        return dayView;
    }

    private android.graphics.drawable.GradientDrawable createHeaderBackground() {
        android.graphics.drawable.GradientDrawable background = new android.graphics.drawable.GradientDrawable();
        background.setShape(android.graphics.drawable.GradientDrawable.RECTANGLE);
        background.setCornerRadius(dp(6));
        background.setColor(0xFFF5F5F5);
        background.setStroke(dp(1), 0xFFE0E0E0);
        return background;
    }

    private android.graphics.drawable.GradientDrawable createEmptyDayBackground() {
        android.graphics.drawable.GradientDrawable background = new android.graphics.drawable.GradientDrawable();
        background.setShape(android.graphics.drawable.GradientDrawable.RECTANGLE);
        background.setCornerRadius(dp(6));
        background.setColor(0xFFFFFFFF);
        background.setStroke(dp(1), 0xFFE0E0E0);
        return background;
    }

    private android.graphics.drawable.GradientDrawable createAppointmentDayBackground() {
        android.graphics.drawable.GradientDrawable background = new android.graphics.drawable.GradientDrawable();
        background.setShape(android.graphics.drawable.GradientDrawable.RECTANGLE);
        background.setCornerRadius(dp(6));
        background.setColor(0xFF2196F3); // Blue background for appointments
        background.setStroke(dp(1), 0xFF1976D2);
        return background;
    }

    private void showAppointmentsForDate(String date, List<Appointment> appointments) {
        if (appointments == null || appointments.isEmpty()) {
            Toast.makeText(this, "No appointments for " + date, Toast.LENGTH_SHORT).show();
            return;
        }

        // Create dialog to show appointments
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("📅 " + appointments.size() + " Appointment" + (appointments.size() == 1 ? "" : "s") + " on " + date);

        // Create scrollable content
        LinearLayout contentLayout = new LinearLayout(this);
        contentLayout.setOrientation(LinearLayout.VERTICAL);
        contentLayout.setPadding(dp(16), dp(16), dp(16), dp(16));

        for (int i = 0; i < appointments.size(); i++) {
            Appointment appointment = appointments.get(i);
            
            // Create appointment card with status-based styling
            LinearLayout appointmentCard = new LinearLayout(this);
            appointmentCard.setOrientation(LinearLayout.VERTICAL);
            appointmentCard.setPadding(dp(16), dp(16), dp(16), dp(16));
            
            // Set background color based on appointment status
            String status = appointment.getStatus();
            if (status == null || status.isEmpty()) status = "pending";
            
            int backgroundColor = getStatusBackgroundColor(status);
            appointmentCard.setBackground(createStatusBasedCardBackground(backgroundColor));
            
            LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            );
            cardParams.setMargins(0, 0, 0, dp(12));
            appointmentCard.setLayoutParams(cardParams);

            // Patient name (Enhanced)
            TextView nameText = new TextView(this);
            nameText.setText("🐾 " + appointment.getFullName());
            nameText.setTextSize(18);
            nameText.setTextColor(0xFF000000);
            nameText.setTypeface(null, android.graphics.Typeface.BOLD);
            LinearLayout.LayoutParams nameParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            );
            nameParams.setMargins(0, 0, 0, dp(8));
            nameText.setLayoutParams(nameParams);
            appointmentCard.addView(nameText);

            // Purpose (Enhanced)
            TextView purposeText = new TextView(this);
            purposeText.setText("📋 " + appointment.getPurpose());
            purposeText.setTextSize(16);
            purposeText.setTextColor(0xFF333333);
            LinearLayout.LayoutParams purposeParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            );
            purposeParams.setMargins(0, 0, 0, dp(6));
            purposeText.setLayoutParams(purposeParams);
            appointmentCard.addView(purposeText);

            // Status (Enhanced)
            TextView statusText = new TextView(this);
            // Reuse the status variable already declared above
            
            String statusIcon = "";
            switch (status.toLowerCase()) {
                case "confirmed":
                case "accepted":
                    statusIcon = "✅ ";
                    statusText.setTextColor(0xFF2E7D32);
                    break;
                case "pending":
                    statusIcon = "⏳ ";
                    statusText.setTextColor(0xFFFFA000);
                    break;
                case "declined":
                    statusIcon = "❌ ";
                    statusText.setTextColor(0xFFD32F2F);
                    break;
                default:
                    statusIcon = "📝 ";
                    statusText.setTextColor(0xFF666666);
                    break;
            }
            
            statusText.setText(statusIcon + "Status: " + status.substring(0, 1).toUpperCase() + status.substring(1));
            statusText.setTextSize(15);
            statusText.setTypeface(null, android.graphics.Typeface.BOLD);
            LinearLayout.LayoutParams statusParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            );
            statusParams.setMargins(0, 0, 0, dp(6));
            statusText.setLayoutParams(statusParams);
            appointmentCard.addView(statusText);

            // Contact info (Enhanced)
            TextView contactText = new TextView(this);
            contactText.setText("📞 " + appointment.getPhone() + "\n📧 " + appointment.getEmail());
            contactText.setTextSize(14);
            contactText.setTextColor(0xFF666666);
            LinearLayout.LayoutParams contactParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            );
            contactParams.setMargins(0, 0, 0, dp(4));
            contactText.setLayoutParams(contactParams);
            appointmentCard.addView(contactText);

            contentLayout.addView(appointmentCard);
        }

        // Create scroll view for content
        android.widget.ScrollView scrollView = new android.widget.ScrollView(this);
        scrollView.addView(contentLayout);
        
        builder.setView(scrollView);
        builder.setPositiveButton("Close", null);
        builder.setNegativeButton("Refresh", (dialog, which) -> {
            loadAppointments(); // Refresh appointments
        });
        
        AlertDialog dialog = builder.create();
        dialog.show();
        
        // Add subtle animation to dialog
        dialog.getWindow().getDecorView().setAlpha(0f);
        dialog.getWindow().getDecorView().animate()
            .alpha(1f)
            .setDuration(200)
            .start();
    }

    private int getStatusBackgroundColor(String status) {
        switch (status.toLowerCase()) {
            case "confirmed":
            case "accepted":
                return 0xFFE8F5E8; // Light green
            case "pending":
                return 0xFFFFF3E0; // Light orange
            case "declined":
                return 0xFFFFEBEE; // Light red
            default:
                return 0xFFF8F9FA; // Light grey
        }
    }

    private android.graphics.drawable.GradientDrawable createStatusBasedCardBackground(int backgroundColor) {
        android.graphics.drawable.GradientDrawable background = new android.graphics.drawable.GradientDrawable();
        background.setShape(android.graphics.drawable.GradientDrawable.RECTANGLE);
        background.setCornerRadius(dp(12));
        background.setColor(backgroundColor);
        background.setStroke(dp(2), 0xFFE0E0E0);
        return background;
    }

    private android.graphics.drawable.GradientDrawable createAppointmentCardBackground() {
        android.graphics.drawable.GradientDrawable background = new android.graphics.drawable.GradientDrawable();
        background.setShape(android.graphics.drawable.GradientDrawable.RECTANGLE);
        background.setCornerRadius(dp(12));
        background.setColor(0xFFF8F9FA);
        background.setStroke(dp(2), 0xFFE9ECEF);
        return background;
    }

    private String normalizeDateFormat(String dateString) {
        if (dateString == null || dateString.isEmpty()) {
            return "";
        }
        
        try {
            // Try to parse different date formats and convert to DD/MM/YYYY
            String[] possibleFormats = {
                "dd/MM/yyyy", "MM/dd/yyyy", "yyyy-MM-dd", "dd-MM-yyyy", "MM-dd-yyyy"
            };
            
            for (String format : possibleFormats) {
                try {
                    SimpleDateFormat inputFormat = new SimpleDateFormat(format, Locale.getDefault());
                    Date date = inputFormat.parse(dateString);
                    if (date != null) {
                        SimpleDateFormat outputFormat = new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault());
                        return outputFormat.format(date);
                    }
                } catch (Exception e) {
                    // Try next format
                }
            }
            
            // If no format worked, try to extract numbers and assume DD/MM/YYYY
            String cleanDate = dateString.replaceAll("[^0-9/]", "");
            if (cleanDate.matches("\\d{1,2}/\\d{1,2}/\\d{4}")) {
                String[] parts = cleanDate.split("/");
                if (parts.length == 3) {
                    int day = Integer.parseInt(parts[0]);
                    int month = Integer.parseInt(parts[1]);
                    int year = Integer.parseInt(parts[2]);
                    
                    // If month > 12, it might be MM/DD/YYYY format
                    if (month > 12 && day <= 12) {
                        // Swap day and month
                        int temp = day;
                        day = month;
                        month = temp;
                    }
                    
                    return String.format(Locale.getDefault(), "%02d/%02d/%04d", day, month, year);
                }
            }
            
            Log.w(TAG, "Could not normalize date format: " + dateString);
            return dateString; // Return original if we can't normalize
            
        } catch (Exception e) {
            Log.e(TAG, "Error normalizing date: " + dateString, e);
            return dateString;
        }
    }

    private void showNoAppointmentsMessage() {
        Toast.makeText(this, "No appointments found", Toast.LENGTH_SHORT).show();
    }

    private int dp(int value) {
        return Math.round(getResources().getDisplayMetrics().density * value);
    }

    private int calculateCellSize() {
        // Get screen width and calculate appropriate cell size
        android.util.DisplayMetrics displayMetrics = getResources().getDisplayMetrics();
        int screenWidth = displayMetrics.widthPixels;
        
        // Calculate cell size: (screen width - margins - padding) / 7 columns
        int availableWidth = screenWidth - dp(20); // Account for margins
        int cellSize = availableWidth / 7;
        
        // Set reasonable bounds
        if (cellSize < dp(45)) cellSize = dp(45); // Minimum size
        if (cellSize > dp(70)) cellSize = dp(70); // Maximum size
        
        return cellSize;
    }

    private int calculateTextSize() {
        int cellSize = calculateCellSize();
        
        // Calculate text size based on cell size
        if (cellSize >= dp(65)) return 16; // Large cells
        if (cellSize >= dp(55)) return 14; // Medium cells
        return 12; // Small cells
    }

    private void updateSummary() {
        if (allAppointments == null) return;
        
        int totalAppointments = allAppointments.size();
        int pendingCount = 0;
        int confirmedCount = 0;
        
        for (Appointment appointment : allAppointments) {
            String status = appointment.getStatus();
            if (status == null || status.isEmpty() || "pending".equalsIgnoreCase(status)) {
                pendingCount++;
            } else if ("confirmed".equalsIgnoreCase(status) || "accepted".equalsIgnoreCase(status)) {
                confirmedCount++;
            }
        }
        
        // Update summary text with animation
        animateTextChange(totalAppointmentsText, "Total: " + totalAppointments + " appointments");
        animateTextChange(pendingAppointmentsText, "Pending: " + pendingCount);
        animateTextChange(confirmedAppointmentsText, "Confirmed: " + confirmedCount);
        
        // Log appointment distribution for debugging
        Log.d(TAG, "Appointment Summary - Total: " + totalAppointments + 
              ", Pending: " + pendingCount + ", Confirmed: " + confirmedCount);
    }

    private void animateTextChange(TextView textView, String newText) {
        if (!textView.getText().toString().equals(newText)) {
            textView.animate()
                .alpha(0.7f)
                .setDuration(100)
                .withEndAction(() -> {
                    textView.setText(newText);
                    textView.animate()
                        .alpha(1f)
                        .setDuration(100)
                        .start();
                })
                .start();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Reload appointments when returning to this screen
        loadAppointments();
    }
}
