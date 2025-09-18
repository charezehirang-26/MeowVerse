package com.example.admin;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.CalendarView;
import android.widget.ImageView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

public class CalendarActivity extends AppCompatActivity {

    CalendarView calendarView;
    Button setAppointment;
    ImageView backArrow;
    String selectedDate;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_calendar);

        calendarView = findViewById(R.id.calendar_view);
        setAppointment = findViewById(R.id.set_appointment_button);
        backArrow = findViewById(R.id.back_arrow);

        // Read incoming clinic/vet extras to forward later
        String clinicName = getIntent().getStringExtra("clinic_name");
        double clinicLatitude = getIntent().getDoubleExtra("clinic_latitude", 0);
        double clinicLongitude = getIntent().getDoubleExtra("clinic_longitude", 0);
        String appointmentType = getIntent().getStringExtra("appointment_type");
        String vetName = getIntent().getStringExtra("vet_name");
        String vetUid = getIntent().getStringExtra("vet_uid");

        // Set default selected date as today's date
        long dateInMillis = calendarView.getDate();
        selectedDate = getFormattedDateFromMillis(dateInMillis);

        // Listen for user date selection
        calendarView.setOnDateChangeListener((view, year, month, dayOfMonth) -> {
            // Note: month is 0-based
            selectedDate = dayOfMonth + "/" + (month + 1) + "/" + year;
            Toast.makeText(getApplicationContext(), "Selected: " + selectedDate, Toast.LENGTH_SHORT).show();
        });

        // Button click - Navigate to AppointmentActivity
        setAppointment.setOnClickListener(v -> {
            Toast.makeText(getApplicationContext(), "Selected Date: " + selectedDate, Toast.LENGTH_SHORT).show();
            
            // Navigate to AppointmentActivity with selected date and forwarded extras
            Intent intent = new Intent(CalendarActivity.this, AppointmentActivity.class);
            intent.putExtra("selected_date", selectedDate);
            intent.putExtra("clinic_name", clinicName);
            intent.putExtra("clinic_latitude", clinicLatitude);
            intent.putExtra("clinic_longitude", clinicLongitude);
            intent.putExtra("appointment_type", appointmentType);
            intent.putExtra("vet_name", vetName);
            intent.putExtra("vet_uid", vetUid);
            startActivity(intent);
        });

        // Back arrow
        backArrow.setOnClickListener(v -> onBackPressed());
    }

    // Optional helper
    private String getFormattedDateFromMillis(long millis) {
        java.text.SimpleDateFormat sdf = new java.text.SimpleDateFormat("dd/MM/yyyy");
        return sdf.format(new java.util.Date(millis));
    }
}
