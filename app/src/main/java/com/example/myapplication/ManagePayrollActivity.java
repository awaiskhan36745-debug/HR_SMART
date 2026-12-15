package com.example.myapplication;

import android.os.Bundle;
import android.util.Log;
import android.util.Patterns;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.WriteBatch;

import java.text.NumberFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class ManagePayrollActivity extends AppCompatActivity {

    private FirebaseAuth auth;
    private FirebaseFirestore db;

    private EditText etEmployeeEmail;
    private EditText etPayrollMonth;
    private EditText etBaseSalary;
    private EditText etBonus;
    private EditText etDeductions;
    private Button btnSavePayroll;
    private ListView listPayroll;

    private final List<PayrollRecord> payrollRecords = new ArrayList<>();
    private ArrayAdapter<PayrollRecord> adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_manage_payroll);

        auth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        etEmployeeEmail = findViewById(R.id.etEmployeeEmail);
        etPayrollMonth = findViewById(R.id.etPayrollMonth);
        etBaseSalary = findViewById(R.id.etBaseSalary);
        etBonus = findViewById(R.id.etBonus);
        etDeductions = findViewById(R.id.etDeductions);
        btnSavePayroll = findViewById(R.id.btnSavePayroll);
        listPayroll = findViewById(R.id.listPayroll);

        etPayrollMonth.setText(
                new SimpleDateFormat("yyyy-MM", Locale.getDefault())
                        .format(new Date())
        );

        adapter = new ArrayAdapter<>(
                this,
                android.R.layout.simple_list_item_1,
                payrollRecords
        );
        listPayroll.setAdapter(adapter);

        listPayroll.setOnItemClickListener((parent, view, position, id) ->
                showPayrollOptions(payrollRecords.get(position)));

        btnSavePayroll.setEnabled(false);
        checkRole();

        btnSavePayroll.setOnClickListener(view -> savePayroll());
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

                    if (!"admin".equals(role) && !"hr_manager".equals(role)) {
                        Toast.makeText(this,
                                "Only HR Managers and Admins can manage payroll",
                                Toast.LENGTH_LONG).show();
                        finish();
                        return;
                    }

                    btnSavePayroll.setEnabled(true);
                    loadPayroll();
                })
                .addOnFailureListener(error -> {
                    Log.e("PAYROLL", "Could not verify user role", error);
                    Toast.makeText(this,
                            "Could not verify your role: " + error.getMessage(),
                            Toast.LENGTH_LONG).show();
                    finish();
                });
    }

    private void savePayroll() {
        String email = etEmployeeEmail.getText().toString().trim();
        String month = etPayrollMonth.getText().toString().trim();

        if (email.isEmpty() || !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            etEmployeeEmail.setError("Enter a valid employee email");
            return;
        }

        if (!month.matches("\\d{4}-(0[1-9]|1[0-2])")) {
            etPayrollMonth.setError("Use YYYY-MM format");
            return;
        }

        Double baseSalary = readAmount(etBaseSalary, true);
        Double bonus = readAmount(etBonus, false);
        Double deductions = readAmount(etDeductions, false);

        if (baseSalary == null || bonus == null || deductions == null) {
            return;
        }

        double netSalary = baseSalary + bonus - deductions;

        if (netSalary < 0) {
            etDeductions.setError(
                    "Deductions cannot exceed salary plus bonus"
            );
            return;
        }

        if (auth.getCurrentUser() == null) {
            Toast.makeText(this,
                    "Please sign in again.",
                    Toast.LENGTH_LONG).show();
            finish();
            return;
        }

        btnSavePayroll.setEnabled(false);

        db.collection("users")
                .whereEqualTo("email", email)
                .limit(1)
                .get()
                .addOnSuccessListener(userResults -> {
                    if (userResults.isEmpty()) {
                        btnSavePayroll.setEnabled(true);
                        etEmployeeEmail.setError(
                                "No user account found with this email"
                        );
                        return;
                    }

                    DocumentSnapshot employee =
                            userResults.getDocuments().get(0);

                    String employeeRole = employee.getString("role");

                    if (!"employee".equals(employeeRole)) {
                        btnSavePayroll.setEnabled(true);
                        etEmployeeEmail.setError(
                                "This email does not belong to an employee account"
                        );
                        return;
                    }

                    String employeeUid = employee.getId();

                    savePayrollWithEmployeeUid(
                            email,
                            employeeUid,
                            month,
                            baseSalary,
                            bonus,
                            deductions,
                            netSalary
                    );
                })
                .addOnFailureListener(error -> {
                    btnSavePayroll.setEnabled(true);
                    Log.e("PAYROLL", "Could not find employee account", error);
                    Toast.makeText(this,
                            "Could not find employee account: "
                                    + error.getMessage(),
                            Toast.LENGTH_LONG).show();
                });
    }

    private void savePayrollWithEmployeeUid(
            String email,
            String employeeUid,
            String month,
            double baseSalary,
            double bonus,
            double deductions,
            double netSalary
    ) {
        Map<String, Object> payroll = new HashMap<>();
        payroll.put("employeeUid", employeeUid);
        payroll.put("employeeEmail", email);
        payroll.put("month", month);

        // Keep these field names for the existing payroll screen.
        payroll.put("baseSalary", baseSalary);
        payroll.put("bonus", bonus);

        // These aliases are also used by MySalarySlipsActivity.
        payroll.put("basicSalary", baseSalary);
        payroll.put("allowances", bonus);

        payroll.put("deductions", deductions);
        payroll.put("netSalary", netSalary);
        payroll.put("status", "unpaid");
        payroll.put("createdBy", auth.getCurrentUser().getUid());
        payroll.put("createdAt", FieldValue.serverTimestamp());

        db.collection("payroll")
                .whereEqualTo("employeeEmail", email)
                .get()
                .addOnSuccessListener(existingRecords -> {
                    WriteBatch batch = db.batch();

                    // Add the UID to this employee's existing payroll records.
                    for (DocumentSnapshot oldRecord
                            : existingRecords.getDocuments()) {
                        Map<String, Object> updates = new HashMap<>();
                        updates.put("employeeUid", employeeUid);

                        Object oldBaseSalary = oldRecord.get("baseSalary");
                        if (oldBaseSalary != null) {
                            updates.put("basicSalary", oldBaseSalary);
                        }

                        Object oldBonus = oldRecord.get("bonus");
                        if (oldBonus != null) {
                            updates.put("allowances", oldBonus);
                        }

                        batch.update(oldRecord.getReference(), updates);
                    }

                    batch.set(
                            db.collection("payroll").document(),
                            payroll
                    );

                    batch.commit()
                            .addOnSuccessListener(unused -> {
                                ActivityLogger.log(
                                        auth,
                                        db,
                                        "Payroll record created",
                                        email + " - " + month
                                );

                                etEmployeeEmail.setText("");
                                etBaseSalary.setText("");
                                etBonus.setText("");
                                etDeductions.setText("");
                                btnSavePayroll.setEnabled(true);

                                Toast.makeText(this,
                                        "Payroll saved for " + email,
                                        Toast.LENGTH_SHORT).show();

                                loadPayroll();
                            })
                            .addOnFailureListener(error -> {
                                btnSavePayroll.setEnabled(true);
                                Log.e("PAYROLL",
                                        "Could not save payroll", error);
                                Toast.makeText(this,
                                        "Could not save payroll: "
                                                + error.getMessage(),
                                        Toast.LENGTH_LONG).show();
                            });
                })
                .addOnFailureListener(error -> {
                    btnSavePayroll.setEnabled(true);
                    Log.e("PAYROLL",
                            "Could not update existing payroll records",
                            error);
                    Toast.makeText(this,
                            "Could not update existing payroll records: "
                                    + error.getMessage(),
                            Toast.LENGTH_LONG).show();
                });
    }

    private Double readAmount(EditText field, boolean required) {
        String value = field.getText().toString().trim();

        if (value.isEmpty()) {
            if (required) {
                field.setError("Enter an amount");
                return null;
            }
            return 0.0;
        }

        try {
            double amount = Double.parseDouble(value);

            if (amount < 0) {
                field.setError("Amount cannot be negative");
                return null;
            }

            return amount;
        } catch (NumberFormatException error) {
            field.setError("Enter a valid number");
            return null;
        }
    }

    private void loadPayroll() {
        db.collection("payroll")
                .orderBy("month", Query.Direction.DESCENDING)
                .limit(100)
                .get()
                .addOnSuccessListener(query -> {
                    payrollRecords.clear();

                    for (DocumentSnapshot document : query.getDocuments()) {
                        Double netSalary = document.getDouble("netSalary");

                        payrollRecords.add(new PayrollRecord(
                                document.getId(),
                                document.getString("employeeEmail"),
                                document.getString("month"),
                                netSalary == null ? 0.0 : netSalary,
                                document.getString("status")
                        ));
                    }

                    adapter.notifyDataSetChanged();
                })
                .addOnFailureListener(error -> {
                    Log.e("PAYROLL", "Could not load payroll", error);
                    Toast.makeText(this,
                            "Could not load payroll: " + error.getMessage(),
                            Toast.LENGTH_LONG).show();
                });
    }

    private void showPayrollOptions(PayrollRecord record) {
        if ("paid".equalsIgnoreCase(record.status)) {
            Toast.makeText(this,
                    "This payroll record is already paid",
                    Toast.LENGTH_SHORT).show();
            return;
        }

        new AlertDialog.Builder(this)
                .setTitle("Mark payroll as paid?")
                .setMessage(record.toString())
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Mark Paid", (dialog, which) ->
                        markAsPaid(record))
                .show();
    }

    private void markAsPaid(PayrollRecord record) {
        if (auth.getCurrentUser() == null) {
            Toast.makeText(this,
                    "Please sign in again.",
                    Toast.LENGTH_LONG).show();
            return;
        }

        db.collection("payroll")
                .document(record.id)
                .update(
                        "status", "paid",
                        "paidBy", auth.getCurrentUser().getUid(),
                        "paidAt", FieldValue.serverTimestamp()
                )
                .addOnSuccessListener(unused -> {
                    ActivityLogger.log(
                            auth,
                            db,
                            "Payroll marked paid",
                            record.employeeEmail + " - " + record.month
                    );

                    Toast.makeText(this,
                            "Payroll marked paid",
                            Toast.LENGTH_SHORT).show();
                    loadPayroll();
                })
                .addOnFailureListener(error -> {
                    Log.e("PAYROLL",
                            "Could not update payroll status", error);
                    Toast.makeText(this,
                            "Could not update payroll: "
                                    + error.getMessage(),
                            Toast.LENGTH_LONG).show();
                });
    }

    private static class PayrollRecord {
        final String id;
        final String employeeEmail;
        final String month;
        final double netSalary;
        final String status;

        PayrollRecord(
                String id,
                String employeeEmail,
                String month,
                double netSalary,
                String status
        ) {
            this.id = id;
            this.employeeEmail =
                    employeeEmail == null ? "" : employeeEmail;
            this.month = month == null ? "" : month;
            this.netSalary = netSalary;
            this.status = status == null ? "unpaid" : status;
        }

        @Override
        public String toString() {
            String amount = NumberFormat.getNumberInstance()
                    .format(netSalary);

            return employeeEmail
                    + "\n" + month + " • " + status
                    + "\nNet salary: " + amount;
        }
    }
}