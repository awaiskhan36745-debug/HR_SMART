package com.example.myapplication;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.Locale;

public class DashboardActivity extends AppCompatActivity {

    private FirebaseAuth auth;
    private FirebaseFirestore db;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        auth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        if (auth.getCurrentUser() == null) {
            openLogin();
            return;
        }

        loadUserAndOpenDashboard();
    }

    private void loadUserAndOpenDashboard() {
        String uid = auth.getCurrentUser().getUid();

        db.collection("users")
                .document(uid)
                .get()
                .addOnSuccessListener(document -> {
                    if (!document.exists()) {
                        Toast.makeText(this, "User profile not found",
                                Toast.LENGTH_LONG).show();
                        return;
                    }

                    String name = document.getString("name");
                    String role = document.getString("role");

                    if (role == null) {
                        Toast.makeText(this, "User role is missing",
                                Toast.LENGTH_LONG).show();
                        return;
                    }

                    role = role.trim().toLowerCase(Locale.ROOT);

                    if ("hrmanager".equals(role) || "hr manager".equals(role)) {
                        role = "hr_manager";
                    }

                    int layoutId;

                    if ("employee".equals(role)) {
                        layoutId = R.layout.dashboard_employee;
                    } else if ("hr_manager".equals(role)) {
                        layoutId = R.layout.dashboard_hr_manager;
                    } else if ("admin".equals(role)) {
                        layoutId = R.layout.dashboard_admin;
                    } else {
                        Toast.makeText(this, "Unknown role: " + role,
                                Toast.LENGTH_LONG).show();
                        return;
                    }

                    setContentView(layoutId);
                    setupDashboard(name, role);
                })
                .addOnFailureListener(error -> {
                    Log.e("DASHBOARD_ERROR", "Could not load user", error);
                    Toast.makeText(this,
                            "Could not load dashboard: " + error.getMessage(),
                            Toast.LENGTH_LONG).show();
                });
    }

    private void setupDashboard(String name, String role) {
        TextView tvWelcome = findViewById(R.id.tvWelcome);
        TextView tvRole = findViewById(R.id.tvRole);
        Button btnLogout = findViewById(R.id.btnLogout);
        Button btnBrowseJobs = findViewById(R.id.btnBrowseJobs);

        if (btnBrowseJobs != null) {
            btnBrowseJobs.setOnClickListener(view ->
                    startActivity(new Intent(
                            DashboardActivity.this,
                            JobBrowseActivity.class
                    ))
            );
        }

        if (tvWelcome != null) {
            tvWelcome.setText("Welcome, "
                    + (name == null || name.trim().isEmpty() ? "User" : name)
                    + "!");
        }

        if (tvRole != null) {
            if ("employee".equals(role)) {
                tvRole.setText("Employee Dashboard");
            } else if ("hr_manager".equals(role)) {
                tvRole.setText("HR Manager Dashboard");
            } else {
                tvRole.setText("Admin Dashboard");
            }
        }

        if (btnLogout != null) {
            btnLogout.setOnClickListener(view -> {
                auth.signOut();
                openLogin();
            });
        }

        // Employee management opens your existing employee form.
        Button btnEmployees = findViewById(R.id.btnEmployees);
        if (btnEmployees != null) {
            btnEmployees.setOnClickListener(view ->
                    startActivity(new Intent(this, EmployeeActivity.class)));
        }

        // Other feature screens can be connected as you build them.
        Button btnMyProfile = findViewById(R.id.btnMyProfile);

        if (btnMyProfile != null) {
            btnMyProfile.setOnClickListener(v ->
                    startActivity(new Intent(
                            DashboardActivity.this,
                            MyProfileActivity.class
                    ))
            );
        }

        Button btnAttendance = findViewById(R.id.btnAttendance);

        if (btnAttendance != null) {
            if ("admin".equals(role) || "hr_manager".equals(role)) {
                btnAttendance.setOnClickListener(view ->
                        startActivity(new Intent(
                                DashboardActivity.this,
                                ManageAttendanceActivity.class
                        ))
                );
            } else {
                btnAttendance.setOnClickListener(view ->
                        startActivity(new Intent(
                                DashboardActivity.this,
                                CheckInOutActivity.class
                        ))
                );
            }
        }

        Button btnLeave = findViewById(R.id.btnLeave);

        if (btnLeave != null) {
            if ("admin".equals(role) || "hr_manager".equals(role)) {
                btnLeave.setOnClickListener(view ->
                        startActivity(new Intent(
                                DashboardActivity.this,
                                ManageLeaveActivity.class
                        ))
                );
            } else {
                btnLeave.setOnClickListener(view ->
                        startActivity(new Intent(
                                DashboardActivity.this,
                                ApplyLeaveActivity.class
                        ))
                );
            }
        }

        Button btnPayroll = findViewById(R.id.btnPayroll);

        if (btnPayroll != null) {
            if ("admin".equals(role) || "hr_manager".equals(role)) {
                btnPayroll.setOnClickListener(view ->
                        startActivity(new Intent(
                                DashboardActivity.this,
                                ManagePayrollActivity.class
                        ))
                );
            } else {
                btnPayroll.setOnClickListener(view ->
                        startActivity(new Intent(
                                DashboardActivity.this,
                                MySalarySlipsActivity.class
                        ))
                );
            }
        }

        Button btnAnnouncements = findViewById(R.id.btnAnnouncements);

        if (btnAnnouncements != null) {
            btnAnnouncements.setOnClickListener(v ->
                    startActivity(new Intent(
                            DashboardActivity.this,
                            AnnouncementActivity.class
                    ))
            );
        }

        Button btnRecruitment = findViewById(R.id.btnRecruitment);

        if (btnRecruitment != null) {
            if ("admin".equals(role) || "hr_manager".equals(role)) {
                btnRecruitment.setOnClickListener(view ->
                        startActivity(new Intent(
                                DashboardActivity.this,
                                ManageRecruitmentActivity.class
                        ))
                );
            } else {
                btnRecruitment.setOnClickListener(view ->
                        Toast.makeText(this,
                                "Recruitment is an HR feature",
                                Toast.LENGTH_SHORT).show());
            }
        }

        Button btnPerformance = findViewById(R.id.btnPerformance);

        if (btnPerformance != null) {
            btnPerformance.setOnClickListener(view ->
                    startActivity(new Intent(
                            DashboardActivity.this,
                            PerformanceReviewActivity.class
                    ))
            );
        }

        Button btnCreateHrManager = findViewById(R.id.btnCreateHrManager);

        if (btnCreateHrManager != null) {
            btnCreateHrManager.setOnClickListener(view ->
                    startActivity(new Intent(
                            DashboardActivity.this,
                            CreateHrManagerActivity.class
                    ))
            );
        }

        Button btnDepartments = findViewById(R.id.btnDepartments);

        if (btnDepartments != null) {
            btnDepartments.setOnClickListener(view ->
                    startActivity(new Intent(
                            DashboardActivity.this,
                            ManageDepartmentsActivity.class
                    ))
            );
        }

        Button btnReports = findViewById(R.id.btnReports);

        if (btnReports != null) {
            btnReports.setOnClickListener(view ->
                    startActivity(new Intent(
                            DashboardActivity.this,
                            AdminReportsActivity.class
                    ))
            );
        }

        Button btnActivity = findViewById(R.id.btnActivity);

        if (btnActivity != null) {
            btnActivity.setOnClickListener(view ->
                    startActivity(new Intent(
                            DashboardActivity.this,
                            SystemActivity.class
                    ))
            );
        }

        Button btnManageRoles = findViewById(R.id.btnManageRoles);

        if (btnManageRoles != null) {
            btnManageRoles.setOnClickListener(view ->
                    startActivity(new Intent(
                            DashboardActivity.this,
                            ManageRolesActivity.class
                    ))
            );
        }
    }

    private void setPlaceholder(int buttonId, String featureName) {
        View view = findViewById(buttonId);

        if (view instanceof Button) {
            view.setOnClickListener(button ->
                    Toast.makeText(this,
                            featureName + " screen will be added next",
                            Toast.LENGTH_SHORT).show());
        }
    }

    private void openLogin() {
        startActivity(new Intent(this, MainActivity.class));
        finish();
    }
}