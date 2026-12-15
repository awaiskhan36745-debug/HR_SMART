package com.example.myapplication;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.util.Patterns;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.HashMap;
import java.util.Map;

public class SignupActivity extends AppCompatActivity {

    private EditText etName;
    private EditText etEmail;
    private EditText etPassword;
    private Button btnSignup;

    private FirebaseAuth auth;
    private FirebaseFirestore db;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_signup);

        etName = findViewById(R.id.etName);
        etEmail = findViewById(R.id.etEmail);
        etPassword = findViewById(R.id.etPassword);
        btnSignup = findViewById(R.id.btnSignup);

        auth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        btnSignup.setOnClickListener(view -> createEmployeeAccount());
    }

    private void createEmployeeAccount() {
        String name = etName.getText().toString().trim();
        String email = etEmail.getText().toString().trim();
        String password = etPassword.getText().toString().trim();

        if (name.isEmpty() || email.isEmpty() || password.isEmpty()) {
            Toast.makeText(this, "Please fill in all fields", Toast.LENGTH_SHORT).show();
            return;
        }

        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            etEmail.setError("Enter a valid email address");
            etEmail.requestFocus();
            return;
        }

        if (password.length() < 6) {
            etPassword.setError("Password must be at least 6 characters");
            etPassword.requestFocus();
            return;
        }

        btnSignup.setEnabled(false);

        auth.createUserWithEmailAndPassword(email, password)
                .addOnCompleteListener(this, task -> {
                    if (!task.isSuccessful()) {
                        btnSignup.setEnabled(true);

                        Exception error = task.getException();
                        Log.e("SIGNUP_ERROR", "Account creation failed", error);

                        String message = error != null
                                ? error.getMessage()
                                : "Unknown error";

                        Toast.makeText(
                                this,
                                "Signup failed: " + message,
                                Toast.LENGTH_LONG
                        ).show();
                        return;
                    }

                    FirebaseUser firebaseUser = auth.getCurrentUser();

                    if (firebaseUser == null) {
                        btnSignup.setEnabled(true);
                        Toast.makeText(
                                this,
                                "Account created, but user details could not be loaded",
                                Toast.LENGTH_LONG
                        ).show();
                        return;
                    }

                    saveUserProfile(firebaseUser, name, email);
                });
    }

    private void saveUserProfile(FirebaseUser firebaseUser, String name, String email) {
        String uid = firebaseUser.getUid();

        Map<String, Object> userProfile = new HashMap<>();
        userProfile.put("name", name);
        userProfile.put("email", email);
        userProfile.put("role", "employee");
        userProfile.put("status", "active");

        db.collection("users")
                .document(uid)
                .set(userProfile)
                .addOnSuccessListener(unused -> {
                    Toast.makeText(
                            this,
                            "Account created successfully",
                            Toast.LENGTH_SHORT
                    ).show();

                    Intent intent = new Intent(
                            SignupActivity.this,
                            DashboardActivity.class
                    );
                    startActivity(intent);
                    finish();
                })
                .addOnFailureListener(error -> {
                    btnSignup.setEnabled(true);
                    Log.e("SIGNUP_ERROR", "Profile saving failed", error);

                    Toast.makeText(
                            this,
                            "Account created, but profile saving failed: "
                                    + error.getMessage(),
                            Toast.LENGTH_LONG
                    ).show();
                });
    }
}