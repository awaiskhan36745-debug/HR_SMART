package com.example.myapplication;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.Blob;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

public class ApplyLeaveActivity extends AppCompatActivity {

    private static final int PICK_PDF_REQUEST = 101;
    private static final int MAX_PDF_SIZE_BYTES = 600 * 1024;

    private EditText etStartDate;
    private EditText etEndDate;
    private EditText etReason;
    private TextView tvSelectedPdf;
    private Button btnChoosePdf;
    private Button btnSubmit;

    private FirebaseAuth auth;
    private FirebaseFirestore db;

    private Uri selectedPdfUri;
    private String selectedPdfName = "medical_report.pdf";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_apply_leave);

        etStartDate = findViewById(R.id.etLeaveStartDate);
        etEndDate = findViewById(R.id.etLeaveEndDate);
        etReason = findViewById(R.id.etLeaveReason);
        tvSelectedPdf = findViewById(R.id.tvSelectedPdf);
        btnChoosePdf = findViewById(R.id.btnChooseMedicalPdf);
        btnSubmit = findViewById(R.id.btnSubmitLeave);

        auth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        btnChoosePdf.setOnClickListener(v -> choosePdf());
        btnSubmit.setOnClickListener(v -> submitLeaveRequest());
    }

    private void choosePdf() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("application/pdf");
        startActivityForResult(intent, PICK_PDF_REQUEST);
    }

    @Override
    protected void onActivityResult(
            int requestCode,
            int resultCode,
            @Nullable Intent data
    ) {
        super.onActivityResult(requestCode, resultCode, data);

        if (requestCode == PICK_PDF_REQUEST
                && resultCode == RESULT_OK
                && data != null
                && data.getData() != null) {

            Uri uri = data.getData();
            String mimeType = getContentResolver().getType(uri);

            if (mimeType == null || !"application/pdf".equalsIgnoreCase(mimeType)) {
                Toast.makeText(this, "Please choose a PDF file.", Toast.LENGTH_LONG).show();
                return;
            }

            selectedPdfUri = uri;
            selectedPdfName = uri.getLastPathSegment();

            if (selectedPdfName == null || selectedPdfName.trim().isEmpty()) {
                selectedPdfName = "medical_report.pdf";
            }

            tvSelectedPdf.setText("Selected PDF: " + selectedPdfName);
        }
    }

    private void submitLeaveRequest() {
        String startDate = etStartDate.getText().toString().trim();
        String endDate = etEndDate.getText().toString().trim();
        String reason = etReason.getText().toString().trim();

        if (startDate.isEmpty() || endDate.isEmpty() || reason.isEmpty()) {
            Toast.makeText(this,
                    "Enter the dates and reason for leave.",
                    Toast.LENGTH_SHORT).show();
            return;
        }

        if (!startDate.matches("\\d{4}-\\d{2}-\\d{2}")
                || !endDate.matches("\\d{4}-\\d{2}-\\d{2}")) {
            Toast.makeText(this,
                    "Enter dates using YYYY-MM-DD format.",
                    Toast.LENGTH_LONG).show();
            return;
        }

        if (selectedPdfUri == null) {
            Toast.makeText(this,
                    "Choose the medical report PDF first.",
                    Toast.LENGTH_LONG).show();
            return;
        }

        FirebaseUser user = auth.getCurrentUser();
        if (user == null) {
            Toast.makeText(this, "Please sign in again.", Toast.LENGTH_LONG).show();
            finish();
            return;
        }

        byte[] pdfBytes;

        try {
            pdfBytes = readPdfBytes(selectedPdfUri);
        } catch (IOException error) {
            Toast.makeText(this, error.getMessage(), Toast.LENGTH_LONG).show();
            return;
        }

        btnSubmit.setEnabled(false);
        btnChoosePdf.setEnabled(false);

        String uid = user.getUid();
        DocumentReference leaveDocument = db.collection("leaves").document();

        db.collection("users")
                .document(uid)
                .get()
                .addOnSuccessListener(profile -> {
                    String name = profile.getString("name");
                    if (name == null || name.trim().isEmpty()) {
                        name = "Employee";
                    }

                    Map<String, Object> request = new HashMap<>();
                    request.put("employeeUid", uid);
                    request.put("employeeName", name);
                    request.put("employeeEmail",
                            user.getEmail() == null ? "" : user.getEmail());
                    request.put("startDate", startDate);
                    request.put("endDate", endDate);
                    request.put("reason", reason);
                    request.put("attachmentPdf", Blob.fromBytes(pdfBytes));
                    request.put("status", "pending");
                    request.put("createdAt", FieldValue.serverTimestamp());

                    leaveDocument.set(request)
                            .addOnSuccessListener(unused -> {
                                Toast.makeText(this,
                                        "Leave request submitted.",
                                        Toast.LENGTH_LONG).show();
                                finish();
                            })
                            .addOnFailureListener(error -> {
                                enableButtons();
                                Toast.makeText(this,
                                        "Could not submit request: "
                                                + error.getMessage(),
                                        Toast.LENGTH_LONG).show();
                            });
                })
                .addOnFailureListener(error -> {
                    enableButtons();
                    Toast.makeText(this,
                            "Could not load your profile: " + error.getMessage(),
                            Toast.LENGTH_LONG).show();
                });
    }

    private byte[] readPdfBytes(Uri uri) throws IOException {
        try (InputStream input = getContentResolver().openInputStream(uri);
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {

            if (input == null) {
                throw new IOException("Could not open the selected PDF.");
            }

            byte[] buffer = new byte[8192];
            int count;
            int totalBytes = 0;

            while ((count = input.read(buffer)) != -1) {
                totalBytes += count;

                if (totalBytes > MAX_PDF_SIZE_BYTES) {
                    throw new IOException(
                            "PDF is too large. Choose a PDF smaller than 600 KB."
                    );
                }

                output.write(buffer, 0, count);
            }

            return output.toByteArray();
        }
    }

    private void enableButtons() {
        btnSubmit.setEnabled(true);
        btnChoosePdf.setEnabled(true);
    }
}