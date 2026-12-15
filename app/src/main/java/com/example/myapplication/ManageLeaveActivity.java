package com.example.myapplication;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.FileProvider;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.Blob;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;

import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class ManageLeaveActivity extends AppCompatActivity {

    private FirebaseAuth auth;
    private FirebaseFirestore db;

    private ListView listLeaveRequests;
    private ArrayAdapter<LeaveRequest> adapter;
    private final List<LeaveRequest> requests = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_manage_leave);

        auth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        listLeaveRequests = findViewById(R.id.listLeaveRequests);
        adapter = new ArrayAdapter<>(
                this,
                android.R.layout.simple_list_item_1,
                requests
        );
        listLeaveRequests.setAdapter(adapter);

        listLeaveRequests.setOnItemClickListener((parent, view, position, id) ->
                reviewRequest(requests.get(position)));

        checkRole();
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
                                "Only HR Managers and Admins can manage leave",
                                Toast.LENGTH_LONG).show();
                        finish();
                        return;
                    }

                    loadRequests();
                })
                .addOnFailureListener(error -> {
                    Log.e("LEAVE", "Could not verify user role", error);
                    Toast.makeText(this,
                            "Could not verify your role: "
                                    + error.getMessage(),
                            Toast.LENGTH_LONG).show();
                    finish();
                });
    }

    private void loadRequests() {
        db.collection("leaves")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(100)
                .get()
                .addOnSuccessListener(query -> {
                    requests.clear();

                    for (DocumentSnapshot document : query.getDocuments()) {
                        requests.add(new LeaveRequest(
                                document.getId(),
                                document.getString("employeeEmail"),
                                document.getString("leaveType"),
                                document.getString("startDate"),
                                document.getString("endDate"),
                                document.getString("reason"),
                                document.getString("status")
                        ));
                    }

                    adapter.notifyDataSetChanged();

                    if (requests.isEmpty()) {
                        Toast.makeText(this, "No leave requests found",
                                Toast.LENGTH_SHORT).show();
                    }
                })
                .addOnFailureListener(error -> {
                    Log.e("LEAVE", "Could not load requests", error);
                    Toast.makeText(this,
                            "Could not load leave requests: "
                                    + error.getMessage(),
                            Toast.LENGTH_LONG).show();
                });
    }

    private void reviewRequest(LeaveRequest request) {
        LinearLayout dialogContent = new LinearLayout(this);
        dialogContent.setOrientation(LinearLayout.VERTICAL);

        int padding = (int) (16 * getResources().getDisplayMetrics().density);
        dialogContent.setPadding(padding, padding, padding, padding);

        TextView details = new TextView(this);
        details.setText(request.toString());
        dialogContent.addView(details);

        Button btnViewPdf = new Button(this);
        btnViewPdf.setText("View medical PDF");
        btnViewPdf.setAllCaps(false);
        dialogContent.addView(btnViewPdf);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Review Leave Request")
                .setView(dialogContent)
                .setPositiveButton("Approve", (whichDialog, which) ->
                        updateStatus(request, "approved"))
                .setNegativeButton("Reject", (whichDialog, which) ->
                        updateStatus(request, "rejected"))
                .setNeutralButton("Close", null)
                .create();

        btnViewPdf.setOnClickListener(view -> openLeavePdf(request.id));

        if (!"pending".equals(request.status.toLowerCase(Locale.ROOT))) {
            dialog.setButton(AlertDialog.BUTTON_POSITIVE, "Approve", null, null);
            dialog.setButton(AlertDialog.BUTTON_NEGATIVE, "Reject", null, null);
            dialog.setOnShowListener(dialogInterface -> {
                dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(false);
                dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setEnabled(false);
            });
        }

        dialog.show();

        if (!"pending".equals(request.status.toLowerCase(Locale.ROOT))) {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(false);
            dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setEnabled(false);
        }
    }

    private void openLeavePdf(String leaveId) {
        db.collection("leaves")
                .document(leaveId)
                .get()
                .addOnSuccessListener(document -> {
                    Blob pdf = document.getBlob("attachmentPdf");

                    if (pdf == null) {
                        Toast.makeText(this,
                                "This request has no Firestore PDF attachment.",
                                Toast.LENGTH_LONG).show();
                        return;
                    }

                    try {
                        File folder = new File(getCacheDir(), "leave_pdfs");

                        if (!folder.exists() && !folder.mkdirs()) {
                            throw new Exception("Could not create PDF folder.");
                        }

                        File file = new File(folder, "leave_" + leaveId + ".pdf");

                        try (FileOutputStream output = new FileOutputStream(file)) {
                            output.write(pdf.toBytes());
                        }

                        Uri uri = FileProvider.getUriForFile(
                                this,
                                getPackageName() + ".fileprovider",
                                file
                        );

                        Intent intent = new Intent(Intent.ACTION_VIEW);
                        intent.setDataAndType(uri, "application/pdf");
                        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);

                        startActivity(Intent.createChooser(
                                intent,
                                "Open medical report"
                        ));

                    } catch (ActivityNotFoundException error) {
                        Toast.makeText(this,
                                "Install a PDF viewer app to open this report.",
                                Toast.LENGTH_LONG).show();
                    } catch (Exception error) {
                        Log.e("LEAVE", "Could not open attached PDF", error);
                        Toast.makeText(this,
                                "Could not open PDF: " + error.getMessage(),
                                Toast.LENGTH_LONG).show();
                    }
                })
                .addOnFailureListener(error ->
                        Toast.makeText(this,
                                "Could not load PDF: " + error.getMessage(),
                                Toast.LENGTH_LONG).show()
                );
    }

    private void updateStatus(LeaveRequest request, String newStatus) {
        if (auth.getCurrentUser() == null) {
            Toast.makeText(this, "Please sign in again.", Toast.LENGTH_LONG).show();
            return;
        }

        String reviewerUid = auth.getCurrentUser().getUid();

        db.collection("leaves")
                .document(request.id)
                .update(
                        "status", newStatus,
                        "reviewedBy", reviewerUid,
                        "reviewedAt", FieldValue.serverTimestamp()
                )
                .addOnSuccessListener(unused -> {
                    ActivityLogger.log(
                            auth,
                            db,
                            "Leave request " + newStatus,
                            request.employeeEmail + " - "
                                    + request.startDate + " to "
                                    + request.endDate
                    );

                    Toast.makeText(this,
                            "Leave request " + newStatus,
                            Toast.LENGTH_SHORT).show();
                    loadRequests();
                })
                .addOnFailureListener(error -> {
                    Log.e("LEAVE", "Could not update leave request", error);
                    Toast.makeText(this,
                            "Could not update request: "
                                    + error.getMessage(),
                            Toast.LENGTH_LONG).show();
                });
    }

    private static class LeaveRequest {
        final String id;
        final String employeeEmail;
        final String leaveType;
        final String startDate;
        final String endDate;
        final String reason;
        final String status;

        LeaveRequest(
                String id,
                String employeeEmail,
                String leaveType,
                String startDate,
                String endDate,
                String reason,
                String status
        ) {
            this.id = id;
            this.employeeEmail = valueOrDefault(employeeEmail, "Unknown employee");
            this.leaveType = valueOrDefault(leaveType, "Leave");
            this.startDate = valueOrDefault(startDate, "--");
            this.endDate = valueOrDefault(endDate, "--");
            this.reason = valueOrDefault(reason, "No reason provided");
            this.status = valueOrDefault(status, "pending");
        }

        private static String valueOrDefault(String value, String fallback) {
            return value == null || value.trim().isEmpty() ? fallback : value;
        }

        @Override
        public String toString() {
            return employeeEmail
                    + "\n" + leaveType + " • " + status
                    + "\n" + startDate + " to " + endDate
                    + "\n" + reason;
        }
    }
}