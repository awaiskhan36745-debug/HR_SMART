package com.example.myapplication;

import android.os.Bundle;
import android.util.Log;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.FirebaseApp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.HashMap;
import java.util.Map;

public class CreateHrManagerActivity extends AppCompatActivity {

    private EditText etName;
    private EditText etEmail;
    private EditText etPassword;
    private Button btnCreate;
    private Button btnCancel;

    private FirebaseAuth adminAuth;
    private FirebaseAuth newUserAuth;
    private FirebaseFirestore db;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_create_hr_manager);

        etName = findViewById(R.id.etHrName);
        etEmail = findViewById(R.id.etHrEmail);
        etPassword = findViewById(R.id.etHrPassword);
        btnCreate = findViewById(R.id.btnCreateHr);
        btnCancel = findViewById(R.id.btnCancel);

        adminAuth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();
        newUserAuth = getSecondaryAuth();

        btnCreate.setEnabled(false);
        checkAdminRole();

        btnCancel.setOnClickListener(view -> finish());
    }

    private FirebaseAuth getSecondaryAuth() {
        FirebaseApp secondaryApp;

        try {
            secondaryApp = FirebaseApp.getInstance("HrAccountCreator");
        } catch (IllegalStateException error) {
            secondaryApp = FirebaseApp.initializeApp(
                    getApplicationContext(),
                    FirebaseApp.getInstance().getOptions(),
                    "HrAccountCreator"
            );
        }

        return FirebaseAuth.getInstance(secondaryApp);
    }

    private void checkAdminRole() {
        if (adminAuth.getCurrentUser() == null) {
            finish();
            return;
        }

        String adminUid = adminAuth.getCurrentUser().getUid();

        db.collection("users")
                .document(adminUid)
                .get()
                .addOnSuccessListener(document -> {
                    String role = document.getString("role");

                    if (!"admin".equals(role)) {
                        Toast.makeText(this,
                                "Only an Admin can create HR Manager accounts",
                                Toast.LENGTH_LONG).show();
                        finish();
                        return;
                    }

                    btnCreate.setEnabled(true);
                    btnCreate.setOnClickListener(view -> createAccount());
                })
                .addOnFailureListener(error -> {
                    Log.e("CREATE_HR", "Could not check Admin role", error);
                    Toast.makeText(this,
                            "Could not verify Admin role: " + error.getMessage(),
                            Toast.LENGTH_LONG).show();
                    finish();
                });
    }

    private void createAccount() {
        String name = etName.getText().toString().trim();
        String email = etEmail.getText().toString().trim();
        String password = etPassword.getText().toString().trim();

        if (name.isEmpty() || email.isEmpty() || password.isEmpty()) {
            Toast.makeText(this, "Fill in all fields",
                    Toast.LENGTH_SHORT).show();
            return;
        }

        if (password.length() < 6) {
            etPassword.setError("Use at least 6 characters");
            return;
        }

        btnCreate.setEnabled(false);

        newUserAuth.createUserWithEmailAndPassword(email, password)
                .addOnCompleteListener(this, task -> {
                    if (!task.isSuccessful()) {
                        newUserAuth.signOut();
                        btnCreate.setEnabled(true);

                        Exception error = task.getException();
                        Log.e("CREATE_HR", "Account creation failed", error);

                        Toast.makeText(this,
                                "Could not create account: "
                                        + (error == null ? "Unknown error"
                                        : error.getMessage()),
                                Toast.LENGTH_LONG).show();
                        return;
                    }

                    FirebaseUser newUser = newUserAuth.getCurrentUser();

                    if (newUser == null) {
                        newUserAuth.signOut();
                        btnCreate.setEnabled(true);
                        Toast.makeText(this, "Could not get new account details",
                                Toast.LENGTH_LONG).show();
                        return;
                    }

                    saveHrProfile(newUser, name, email);
                });
    }

    private void saveHrProfile(FirebaseUser newUser, String name, String email) {
        Map<String, Object> profile = new HashMap<>();
        profile.put("name", name);
        profile.put("email", email);
        profile.put("role", "hr_manager");
        profile.put("status", "active");

        db.collection("users")
                .document(newUser.getUid())
                .set(profile)
                .addOnSuccessListener(unused -> {
                    ActivityLogger.log(
                            adminAuth,
                            db,
                            "HR Manager account created",
                            email
                    );

                    newUserAuth.signOut();

                    Toast.makeText(this,
                            "HR Manager account created",
                            Toast.LENGTH_LONG).show();
                    finish();
                })
                .addOnFailureListener(error -> {
                    Log.e("CREATE_HR", "Could not save HR profile", error);

                    newUser.delete().addOnCompleteListener(deleteTask -> {
                        newUserAuth.signOut();
                        btnCreate.setEnabled(true);

                        Toast.makeText(this,
                                "Could not save the HR profile: "
                                        + error.getMessage(),
                                Toast.LENGTH_LONG).show();
                    });
                });
    }
}