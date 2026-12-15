package com.example.myapplication;

import android.os.Bundle;
import android.util.Log;
import android.util.Patterns;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.Spinner;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class ManageAttendanceActivity extends AppCompatActivity {

    private FirebaseAuth auth;
    private FirebaseFirestore db;

    private EditText etEmployeeEmail;
    private EditText etAttendanceDate;
    private EditText etCheckIn;
    private EditText etCheckOut;
    private Spinner spinnerStatus;
    private Button btnSaveAttendance;
    private ListView listAttendance;

    private final List<AttendanceRecord> records = new ArrayList<>();
    private ArrayAdapter<AttendanceRecord> adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_manage_attendance);

        auth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        etEmployeeEmail = findViewById(R.id.etEmployeeEmail);
        etAttendanceDate = findViewById(R.id.etAttendanceDate);
        etCheckIn = findViewById(R.id.etCheckIn);
        etCheckOut = findViewById(R.id.etCheckOut);
        spinnerStatus = findViewById(R.id.spinnerStatus);
        btnSaveAttendance = findViewById(R.id.btnSaveAttendance);
        listAttendance = findViewById(R.id.listAttendance);

        String[] statuses = {"Present", "Late", "Absent", "On Leave"};
        ArrayAdapter<String> statusAdapter = new ArrayAdapter<>(
                this,
                android.R.layout.simple_spinner_item,
                statuses
        );
        statusAdapter.setDropDownViewResource(
                android.R.layout.simple_spinner_dropdown_item
        );
        spinnerStatus.setAdapter(statusAdapter);

        adapter = new ArrayAdapter<>(
                this,
                android.R.layout.simple_list_item_1,
                records
        );
        listAttendance.setAdapter(adapter);

        etAttendanceDate.setText(
                new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
                        .format(new Date())
        );

        btnSaveAttendance.setEnabled(false);
        checkRole();

        btnSaveAttendance.setOnClickListener(view -> saveAttendance());
    }

    private void checkRole() {
        if (auth.getCurrentUser() == null) {
            finish();
            return;
        }

        String uid = auth.getCurrentUser().getUid();

        db.collection("users")
                .document(uid)
                .get()
                .addOnSuccessListener(document -> {
                    String role = document.getString("role");

                    if (!"admin".equals(role)
                            && !"hr_manager".equals(role)) {
                        Toast.makeText(this,
                                "Only HR Managers and Admins can manage attendance",
                                Toast.LENGTH_LONG).show();
                        finish();
                        return;
                    }

                    btnSaveAttendance.setEnabled(true);
                    loadAttendance();
                })
                .addOnFailureListener(error -> {
                    Log.e("ATTENDANCE", "Could not verify user role", error);
                    Toast.makeText(this,
                            "Could not verify your role: "
                                    + error.getMessage(),
                            Toast.LENGTH_LONG).show();
                    finish();
                });
    }

    private void saveAttendance() {
        String email = etEmployeeEmail.getText().toString().trim();
        String date = etAttendanceDate.getText().toString().trim();
        String checkIn = etCheckIn.getText().toString().trim();
        String checkOut = etCheckOut.getText().toString().trim();

        String status = spinnerStatus.getSelectedItem()
                .toString()
                .toLowerCase(Locale.ROOT)
                .replace(" ", "_");

        if (email.isEmpty() || date.isEmpty()) {
            Toast.makeText(this,
                    "Enter the employee email and date",
                    Toast.LENGTH_SHORT).show();
            return;
        }

        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            etEmployeeEmail.setError("Enter a valid email address");
            return;
        }

        if (!date.matches("\\d{4}-\\d{2}-\\d{2}")) {
            etAttendanceDate.setError("Use YYYY-MM-DD format");
            return;
        }

        if (("present".equals(status) || "late".equals(status))
                && checkIn.isEmpty()) {
            etCheckIn.setError("Enter the check-in time");
            return;
        }

        Map<String, Object> attendance = new HashMap<>();
        attendance.put("employeeEmail", email);
        attendance.put("date", date);
        attendance.put("checkIn", checkIn);
        attendance.put("checkOut", checkOut);
        attendance.put("status", status);
        attendance.put("recordedBy", auth.getCurrentUser().getUid());
        attendance.put("createdAt", FieldValue.serverTimestamp());

        btnSaveAttendance.setEnabled(false);

        db.collection("attendance")
                .add(attendance)
                .addOnSuccessListener(document -> {
                    ActivityLogger.log(
                            auth,
                            db,
                            "Attendance recorded",
                            email + " - " + date + " - " + status
                    );

                    etEmployeeEmail.setText("");
                    etCheckIn.setText("");
                    etCheckOut.setText("");
                    btnSaveAttendance.setEnabled(true);

                    Toast.makeText(this,
                            "Attendance recorded",
                            Toast.LENGTH_SHORT).show();

                    loadAttendance();
                })
                .addOnFailureListener(error -> {
                    btnSaveAttendance.setEnabled(true);
                    Log.e("ATTENDANCE", "Could not save attendance", error);
                    Toast.makeText(this,
                            "Could not save attendance: "
                                    + error.getMessage(),
                            Toast.LENGTH_LONG).show();
                });
    }

    private void loadAttendance() {
        db.collection("attendance")
                .orderBy("date", Query.Direction.DESCENDING)
                .limit(100)
                .get()
                .addOnSuccessListener(query -> {
                    records.clear();

                    for (DocumentSnapshot document : query.getDocuments()) {
                        String employee = readAttendanceValue(document, "employeeEmail");

                        // Employee check-in records may save a name instead of an email.
                        if (employee.isEmpty()) {
                            employee = readAttendanceValue(document, "employeeName");
                        }

                        String date = readAttendanceValue(document, "date");
                        String checkIn = readAttendanceValue(document, "checkIn");
                        String checkOut = readAttendanceValue(document, "checkOut");
                        String status = readAttendanceValue(document, "status");

                        if (status.isEmpty()) {
                            status = checkOut.isEmpty() ? "Checked in" : "Complete";
                        }

                        records.add(new AttendanceRecord(
                                employee,
                                date,
                                checkIn,
                                checkOut,
                                status
                        ));
                    }

                    adapter.notifyDataSetChanged();
                })
                .addOnFailureListener(error -> {
                    Log.e("ATTENDANCE", "Could not load attendance", error);
                    Toast.makeText(
                            this,
                            "Could not load attendance: " + error.getMessage(),
                            Toast.LENGTH_LONG
                    ).show();
                });
    }

    private String readAttendanceValue(DocumentSnapshot document, String field) {
        Object value = document.get(field);

        if (value == null) {
            return "";
        }

        if (value instanceof com.google.firebase.Timestamp) {
            Date date = ((com.google.firebase.Timestamp) value).toDate();
            return new SimpleDateFormat("h:mm a", Locale.getDefault()).format(date);
        }

        if (value instanceof Date) {
            return new SimpleDateFormat("h:mm a", Locale.getDefault())
                    .format((Date) value);
        }

        return String.valueOf(value);
    }

    private static class AttendanceRecord {
        final String email;
        final String date;
        final String checkIn;
        final String checkOut;
        final String status;

        AttendanceRecord(
                String email,
                String date,
                String checkIn,
                String checkOut,
                String status
        ) {
            this.email = email == null ? "" : email;
            this.date = date == null ? "" : date;
            this.checkIn = checkIn == null ? "" : checkIn;
            this.checkOut = checkOut == null ? "" : checkOut;
            this.status = status == null ? "" : status;
        }

        @Override
        public String toString() {
            return email + "\n"
                    + date + "  •  " + status + "\n"
                    + "In: " + (checkIn.isEmpty() ? "--" : checkIn)
                    + "   Out: " + (checkOut.isEmpty() ? "--" : checkOut);
        }
    }
}