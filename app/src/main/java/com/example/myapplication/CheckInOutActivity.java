package com.example.myapplication;

import android.os.Bundle;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

public class CheckInOutActivity extends AppCompatActivity {

    private TextView tvDate;
    private TextView tvStatus;
    private Button btnCheckIn;
    private Button btnCheckOut;

    private FirebaseAuth auth;
    private FirebaseFirestore db;

    private String uid;
    private String employeeName;
    private String attendanceId;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_check_in_out);

        tvDate = findViewById(R.id.tvAttendanceDate);
        tvStatus = findViewById(R.id.tvAttendanceStatus);
        btnCheckIn = findViewById(R.id.btnCheckIn);
        btnCheckOut = findViewById(R.id.btnCheckOut);

        auth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        FirebaseUser currentUser = auth.getCurrentUser();
        if (currentUser == null) {
            Toast.makeText(this, "Please sign in again.", Toast.LENGTH_LONG).show();
            finish();
            return;
        }

        uid = currentUser.getUid();

        String today = new SimpleDateFormat("yyyy-MM-dd", Locale.US)
                .format(new Date());

        attendanceId = uid + "_" + today;

        tvDate.setText("Today: " + today);
        btnCheckIn.setEnabled(false);
        btnCheckOut.setEnabled(false);

        loadProfileAndAttendance();

        btnCheckIn.setOnClickListener(v -> checkIn());
        btnCheckOut.setOnClickListener(v -> checkOut());
    }

    private void loadProfileAndAttendance() {
        db.collection("users")
                .document(uid)
                .get()
                .addOnSuccessListener(profile -> {
                    if (!profile.exists()) {
                        tvStatus.setText("Your user profile was not found.");
                        return;
                    }

                    employeeName = profile.getString("name");
                    if (employeeName == null || employeeName.trim().isEmpty()) {
                        employeeName = "User";
                    }

                    loadTodayAttendance();
                })
                .addOnFailureListener(error ->
                        showError("Could not load your profile: " + error.getMessage())
                );
    }

    private void loadTodayAttendance() {
        db.collection("attendance")
                .document(attendanceId)
                .get()
                .addOnSuccessListener(document -> showAttendance(document))
                .addOnFailureListener(error ->
                        showError("Could not load attendance: " + error.getMessage())
                );
    }

    private void showAttendance(DocumentSnapshot document) {
        if (!document.exists()) {
            tvStatus.setText("You have not checked in today.");
            btnCheckIn.setEnabled(true);
            btnCheckOut.setEnabled(false);
            return;
        }

        Object checkInValue = document.get("checkIn");
        Object checkOutValue = document.get("checkOut");

        String checkInTime = formatTime(checkInValue);

        if (checkOutValue == null) {
            tvStatus.setText("Checked in at " + checkInTime
                    + "\nRemember to check out before you leave.");
            btnCheckIn.setEnabled(false);
            btnCheckOut.setEnabled(true);
        } else {
            tvStatus.setText("Attendance complete"
                    + "\nCheck-in: " + checkInTime
                    + "\nCheck-out: " + formatTime(checkOutValue));
            btnCheckIn.setEnabled(false);
            btnCheckOut.setEnabled(false);
        }
    }

    private void checkIn() {
        btnCheckIn.setEnabled(false);

        Map<String, Object> attendance = new HashMap<>();
        attendance.put("uid", uid);
        attendance.put("employeeName", employeeName);
        attendance.put("date", new SimpleDateFormat("yyyy-MM-dd", Locale.US)
                .format(new Date()));
        attendance.put("checkIn", FieldValue.serverTimestamp());
        attendance.put("checkOut", null);

        db.collection("attendance")
                .document(attendanceId)
                .set(attendance)
                .addOnSuccessListener(unused -> {
                    Toast.makeText(this, "Checked in successfully.", Toast.LENGTH_SHORT).show();
                    loadTodayAttendance();
                })
                .addOnFailureListener(error -> {
                    btnCheckIn.setEnabled(true);
                    showError("Check-in failed: " + error.getMessage());
                });
    }

    private void checkOut() {
        btnCheckOut.setEnabled(false);

        db.collection("attendance")
                .document(attendanceId)
                .update("checkOut", FieldValue.serverTimestamp())
                .addOnSuccessListener(unused -> {
                    Toast.makeText(this, "Checked out successfully.", Toast.LENGTH_SHORT).show();
                    loadTodayAttendance();
                })
                .addOnFailureListener(error -> {
                    btnCheckOut.setEnabled(true);
                    showError("Check-out failed: " + error.getMessage());
                });
    }

    private String formatTime(Object value) {
        if (value instanceof com.google.firebase.Timestamp) {
            Date date = ((com.google.firebase.Timestamp) value).toDate();
            return new SimpleDateFormat("h:mm a", Locale.getDefault()).format(date);
        }
        return "Saving...";
    }

    private void showError(String message) {
        tvStatus.setText(message);
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }
}