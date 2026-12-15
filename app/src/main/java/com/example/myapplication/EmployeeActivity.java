package com.example.myapplication;

import android.os.Bundle;
import android.util.Log;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.HashMap;
import java.util.Map;

public class EmployeeActivity extends AppCompatActivity {

    private EditText etName;
    private EditText etEmail;
    private EditText etPhone;
    private EditText etDepartment;
    private EditText etDesignation;
    private Button btnSave;

    private FirebaseAuth auth;
    private FirebaseFirestore db;
    private String currentUid;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_employee);

        etName = findViewById(R.id.etEmpName);
        etEmail = findViewById(R.id.etEmpEmail);
        etPhone = findViewById(R.id.etEmpPhone);
        etDepartment = findViewById(R.id.etEmpDepartment);
        etDesignation = findViewById(R.id.etEmpDesignation);
        btnSave = findViewById(R.id.btnSaveEmployee);

        auth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        btnSave.setEnabled(false);
        checkUserRole();
    }

    private void checkUserRole() {
        if (auth.getCurrentUser() == null) {
            finish();
            return;
        }

        currentUid = auth.getCurrentUser().getUid();

        db.collection("users")
                .document(currentUid)
                .get()
                .addOnSuccessListener(document -> {
                    String role = document.getString("role");

                    if (!"hr_manager".equals(role) && !"admin".equals(role)) {
                        Toast.makeText(this,
                                "Only HR Managers and Admins can add employees",
                                Toast.LENGTH_LONG).show();
                        finish();
                        return;
                    }

                    btnSave.setEnabled(true);
                    btnSave.setOnClickListener(view -> saveEmployee());
                })
                .addOnFailureListener(error -> {
                    Log.e("EMPLOYEE_ERROR", "Could not check role", error);
                    Toast.makeText(this,
                            "Could not verify your role: " + error.getMessage(),
                            Toast.LENGTH_LONG).show();
                    finish();
                });
    }

    private void saveEmployee() {
        String name = etName.getText().toString().trim();
        String email = etEmail.getText().toString().trim();
        String phone = etPhone.getText().toString().trim();
        String department = etDepartment.getText().toString().trim();
        String designation = etDesignation.getText().toString().trim();

        if (name.isEmpty() || email.isEmpty() || phone.isEmpty()
                || department.isEmpty() || designation.isEmpty()) {
            Toast.makeText(this, "Please fill in all fields",
                    Toast.LENGTH_SHORT).show();
            return;
        }

        Map<String, Object> employee = new HashMap<>();
        employee.put("name", name);
        employee.put("email", email);
        employee.put("phone", phone);
        employee.put("department", department);
        employee.put("designation", designation);
        employee.put("status", "active");
        employee.put("createdBy", currentUid);
        employee.put("createdAt", FieldValue.serverTimestamp());

        btnSave.setEnabled(false);

        db.collection("employees")
                .add(employee)
                .addOnSuccessListener(document -> {
                    ActivityLogger.log(
                            auth,
                            db,
                            "Employee added",
                            name + " - " + department
                    );

                    Toast.makeText(this, "Employee added successfully",
                            Toast.LENGTH_SHORT).show();

                    clearForm();
                    btnSave.setEnabled(true);
                })
                .addOnFailureListener(error -> {
                    Log.e("EMPLOYEE_ERROR", "Could not save employee", error);
                    Toast.makeText(this,
                            "Could not save employee: " + error.getMessage(),
                            Toast.LENGTH_LONG).show();
                    btnSave.setEnabled(true);
                });
    }

    private void clearForm() {
        etName.setText("");
        etEmail.setText("");
        etPhone.setText("");
        etDepartment.setText("");
        etDesignation.setText("");
    }

}