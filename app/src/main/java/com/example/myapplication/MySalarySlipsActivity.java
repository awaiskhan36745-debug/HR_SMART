package com.example.myapplication;

import android.os.Bundle;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QuerySnapshot;
import com.google.firebase.Timestamp;

import java.text.NumberFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class MySalarySlipsActivity extends AppCompatActivity {

    private FirebaseAuth auth;
    private FirebaseFirestore db;
    private LinearLayout salarySlipList;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_my_salary_slips);

        salarySlipList = findViewById(R.id.salarySlipList);
        auth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        loadSalarySlips();
    }

    private void loadSalarySlips() {
        FirebaseUser user = auth.getCurrentUser();

        if (user == null) {
            Toast.makeText(this, "Please sign in again.", Toast.LENGTH_LONG).show();
            finish();
            return;
        }

        db.collection("payroll")
                .whereEqualTo("employeeUid", user.getUid())
                .get()
                .addOnSuccessListener(this::showSalarySlips)
                .addOnFailureListener(error ->
                        Toast.makeText(
                                this,
                                "Could not load salary slips: " + error.getMessage(),
                                Toast.LENGTH_LONG
                        ).show()
                );
    }

    private void showSalarySlips(QuerySnapshot result) {
        salarySlipList.removeAllViews();

        if (result.isEmpty()) {
            addMessage("No salary slips found.");
            return;
        }

        List<DocumentSnapshot> slips =
                new ArrayList<>(result.getDocuments());

        Collections.sort(slips, (first, second) ->
                getCreatedTime(second).compareTo(getCreatedTime(first)));

        for (DocumentSnapshot slip : slips) {
            addSalarySlipCard(slip);
        }
    }

    private void addSalarySlipCard(DocumentSnapshot slip) {
        String period = getText(slip, "payPeriod");

        if (period.isEmpty()) {
            String month = getText(slip, "month");
            String year = getText(slip, "year");
            period = (month + " " + year).trim();

            if (period.isEmpty()) {
                period = "Salary Slip";
            }
        }

        String details =
                "Basic salary: " + formatAmount(slip.get("basicSalary"))
                        + "\nAllowances: " + formatAmount(slip.get("allowances"))
                        + "\nDeductions: " + formatAmount(slip.get("deductions"))
                        + "\nNet salary: " + formatAmount(slip.get("netSalary"))
                        + "\nStatus: " + getTextOrDefault(slip, "status", "Not specified")
                        + "\nCreated: " + formatDate(slip.get("createdAt"));

        TextView card = new TextView(this);
        card.setText(period + "\n\n" + details);
        card.setTextColor(0xFF263247);
        card.setTextSize(16);
        card.setPadding(18, 16, 18, 16);
        card.setBackgroundColor(0xFFFFFFFF);

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        params.setMargins(0, 0, 0, 14);
        card.setLayoutParams(params);

        salarySlipList.addView(card);
    }

    private void addMessage(String message) {
        TextView textView = new TextView(this);
        textView.setText(message);
        textView.setTextColor(0xFF64748B);
        textView.setTextSize(16);
        textView.setPadding(8, 18, 8, 18);
        salarySlipList.addView(textView);
    }

    private String getText(DocumentSnapshot document, String field) {
        Object value = document.get(field);
        return value == null ? "" : String.valueOf(value);
    }

    private String getTextOrDefault(
            DocumentSnapshot document,
            String field,
            String fallback
    ) {
        String value = getText(document, field);
        return value.trim().isEmpty() ? fallback : value;
    }

    private String formatAmount(Object value) {
        if (value == null) {
            return "Not provided";
        }

        if (value instanceof Number) {
            return NumberFormat.getNumberInstance(Locale.getDefault())
                    .format(((Number) value).doubleValue());
        }

        return String.valueOf(value);
    }

    private String formatDate(Object value) {
        if (value instanceof Timestamp) {
            Date date = ((Timestamp) value).toDate();
            return new SimpleDateFormat(
                    "MMM d, yyyy",
                    Locale.getDefault()
            ).format(date);
        }

        if (value instanceof Date) {
            return new SimpleDateFormat(
                    "MMM d, yyyy",
                    Locale.getDefault()
            ).format((Date) value);
        }

        return value == null ? "Not provided" : String.valueOf(value);
    }

    private Date getCreatedTime(DocumentSnapshot document) {
        Object value = document.get("createdAt");

        if (value instanceof Timestamp) {
            return ((Timestamp) value).toDate();
        }

        if (value instanceof Date) {
            return (Date) value;
        }

        return new Date(0);
    }
}