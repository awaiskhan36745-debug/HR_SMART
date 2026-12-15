package com.example.myapplication;

import android.os.Bundle;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;

public class MyProfileActivity extends AppCompatActivity {

    private TextView tvName;
    private TextView tvEmail;
    private TextView tvRole;
    private TextView tvStatus;

    private FirebaseAuth auth;
    private FirebaseFirestore db;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_my_profile);

        tvName = findViewById(R.id.tvProfileName);
        tvEmail = findViewById(R.id.tvProfileEmail);
        tvRole = findViewById(R.id.tvProfileRole);
        tvStatus = findViewById(R.id.tvProfileStatus);

        auth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        loadProfile();
    }

    private void loadProfile() {
        FirebaseUser currentUser = auth.getCurrentUser();

        if (currentUser == null) {
            Toast.makeText(this, "Please sign in again.", Toast.LENGTH_LONG).show();
            finish();
            return;
        }

        String uid = currentUser.getUid();

        db.collection("users")
                .document(uid)
                .get()
                .addOnSuccessListener(document -> {
                    if (!document.exists()) {
                        Toast.makeText(this, "User profile not found.", Toast.LENGTH_LONG).show();
                        return;
                    }

                    String name = document.getString("name");
                    String email = document.getString("email");
                    String role = document.getString("role");
                    String status = document.getString("status");

                    tvName.setText("Name: " + valueOrUnknown(name));
                    tvEmail.setText("Email: " + valueOrUnknown(email));
                    tvRole.setText("Role: " + valueOrUnknown(role));
                    tvStatus.setText("Status: " + valueOrUnknown(status));
                })
                .addOnFailureListener(error ->
                        Toast.makeText(
                                this,
                                "Could not load profile: " + error.getMessage(),
                                Toast.LENGTH_LONG
                        ).show()
                );
    }

    private String valueOrUnknown(String value) {
        return value == null || value.trim().isEmpty() ? "Not set" : value;
    }
}