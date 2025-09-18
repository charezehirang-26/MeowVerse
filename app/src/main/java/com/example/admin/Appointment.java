package com.example.admin;

import java.util.Date;

public class Appointment {
    private String id;
    private String firstName;
    private String lastName;
    private String email;
    private String phone;
    private String purpose;
    private String selectedDate;
    private String status; // "pending", "accepted", "declined"
    private Date createdAt;
    private String vetId; // ID of the veterinarian
    private String requesterUid; // fur parent auth uid
    private String requesterEmail; // fur parent auth email
    private String clinicName; // chosen clinic name
    private String veterinarianName; // chosen veterinarian name

    // Default constructor
    public Appointment() {
        this.createdAt = new Date();
        this.status = "pending";
    }

    // Constructor with parameters
    public Appointment(String firstName, String lastName, String email, String phone,
                       String purpose, String selectedDate, String vetId) {
        this.firstName = firstName;
        this.lastName = lastName;
        this.email = email;
        this.phone = phone;
        this.purpose = purpose;
        this.selectedDate = selectedDate;
        this.vetId = vetId;
        this.createdAt = new Date();
        this.status = "pending";
    }

    // Getters and Setters
    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getFirstName() { return firstName; }
    public void setFirstName(String firstName) { this.firstName = firstName; }
    public String getLastName() { return lastName; }
    public void setLastName(String lastName) { this.lastName = lastName; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }
    public String getPurpose() { return purpose; }
    public void setPurpose(String purpose) { this.purpose = purpose; }
    public String getSelectedDate() { return selectedDate; }
    public void setSelectedDate(String selectedDate) { this.selectedDate = selectedDate; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Date getCreatedAt() { return createdAt; }
    public void setCreatedAt(Date createdAt) { this.createdAt = createdAt; }
    public String getVetId() { return vetId; }
    public void setVetId(String vetId) { this.vetId = vetId; }

    public String getRequesterUid() { return requesterUid; }
    public void setRequesterUid(String requesterUid) { this.requesterUid = requesterUid; }
    public String getRequesterEmail() { return requesterEmail; }
    public void setRequesterEmail(String requesterEmail) { this.requesterEmail = requesterEmail; }

    public String getClinicName() { return clinicName; }
    public void setClinicName(String clinicName) { this.clinicName = clinicName; }
    public String getVeterinarianName() { return veterinarianName; }
    public void setVeterinarianName(String veterinarianName) { this.veterinarianName = veterinarianName; }

    // Helper method to get full name
    public String getFullName() {
        return firstName + " " + lastName;
    }

    // Helper method to get display text for appointment
    public String getDisplayText() {
        String clinic = clinicName != null ? (" @ " + clinicName) : "";
        return "Appointment: " + getFullName() + " - " + selectedDate + clinic;
    }
}
