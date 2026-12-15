package com.example.myapplication;

import android.os.Bundle;
import android.util.Log;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;

public class AdminReportsActivity extends AppCompatActivity {

    private FirebaseAuth auth;
    private FirebaseFirestore db;

    private TextView tvEmployeeCount;
    private TextView tvDepartmentCount;
    private TextView tvAttendanceCount;
    private TextView tvLeaveCount;
    private TextView tvPayrollCount;
    private Button btnRefreshReports;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_admin_reports);

        auth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        tvEmployeeCount = findViewById(R.id.tvEmployeeCount);
        tvDepartmentCount = findViewById(R.id.tvDepartmentCount);
        tvAttendanceCount = findViewById(R.id.tvAttendanceCount);
        tvLeaveCount = findViewById(R.id.tvLeaveCount);
        tvPayrollCount = findViewById(R.id.tvPayrollCount);
        btnRefreshReports = findViewById(R.id.btnRefreshReports);

        btnRefreshReports.setOnClickListener(view -> loadReports());

        checkAdminRole();
    }

    private void checkAdminRole() {
        if (auth.getCurrentUser() == null) {
            finish();
            return;
        }

        String uid = auth.getCurrentUser().getUid();

        db.collection("users")
                .document(uid)
                .get()
                .addOnSuccessListener(document -> {
                    if (!"admin".equals(document.getString("role"))) {
                        Toast.makeText(this,
                                "Only Admins can view reports",
                                Toast.LENGTH_LONG).show();
                        finish();
                        return;
                    }

                    loadReports();
                })
                .addOnFailureListener(error -> {
                    Log.e("ADMIN_REPORTS", "Could not verify Admin", error);
                    Toast.makeText(this,
                            "Could not verify Admin: " + error.getMessage(),
                            Toast.LENGTH_LONG).show();
                    finish();
                });
    }

    private void loadReports() {
        btnRefreshReports.setEnabled(false);

        tvEmployeeCount.setText("👥   Employees: Loading...");
        tvDepartmentCount.setText("🏢   Departments: Loading...");
        tvAttendanceCount.setText("🕒   Attendance records: Loading...");
        tvLeaveCount.setText("📅   Leave requests: Loading...");
        tvPayrollCount.setText("💰   Payroll records: Loading...");

        loadCount("employees", tvEmployeeCount, "👥   Employees: ");
        loadCount("departments", tvDepartmentCount, "🏢   Departments: ");
        loadCount("attendance", tvAttendanceCount,
                "🕒   Attendance records: ");
        loadCount("leaves", tvLeaveCount, "📅   Leave requests: ");
        loadCount("payroll", tvPayrollCount, "💰   Payroll records: ");

        btnRefreshReports.setEnabled(true);
    }

    private void loadCount(
            String collectionName,
            TextView resultView,
            String label
    ) {
        db.collection(collectionName)
                .get()
                .addOnSuccessListener(snapshot ->
                        resultView.setText(label + snapshot.size()))
                .addOnFailureListener(error -> {
                    resultView.setText(label + "--");
                    Log.e("ADMIN_REPORTS",
                            "Could not load " + collectionName, error);

                    Toast.makeText(this,
                            "Could not load " + collectionName
                                    + ": " + error.getMessage(),
                            Toast.LENGTH_LONG).show();
                });
    }
}