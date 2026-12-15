package com.example.myapplication;

import android.os.Bundle;
import android.util.Log;
import android.widget.ArrayAdapter;
import android.widget.ListView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class SystemActivity extends AppCompatActivity {

    private FirebaseAuth auth;
    private FirebaseFirestore db;

    private ListView listActivity;
    private final List<String> activityItems = new ArrayList<>();
    private ArrayAdapter<String> adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_system_activity);

        auth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        listActivity = findViewById(R.id.listActivity);
        adapter = new ArrayAdapter<>(
                this,
                android.R.layout.simple_list_item_1,
                activityItems
        );
        listActivity.setAdapter(adapter);

        checkAdminAndLoadActivity();
    }

    private void checkAdminAndLoadActivity() {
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
                                "Only Admins can view system activity",
                                Toast.LENGTH_LONG).show();
                        finish();
                        return;
                    }

                    loadActivity();
                })
                .addOnFailureListener(error -> {
                    Log.e("SYSTEM_ACTIVITY", "Could not verify Admin", error);
                    Toast.makeText(this,
                            "Could not verify Admin: " + error.getMessage(),
                            Toast.LENGTH_LONG).show();
                    finish();
                });
    }

    private void loadActivity() {
        db.collection("activity_logs")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(100)
                .get()
                .addOnSuccessListener(query -> {
                    activityItems.clear();

                    for (DocumentSnapshot document : query.getDocuments()) {
                        String action = document.getString("action");
                        String details = document.getString("details");
                        String name = document.getString("actorName");
                        String role = document.getString("actorRole");

                        Date date = null;
                        if (document.getTimestamp("createdAt") != null) {
                            date = document.getTimestamp("createdAt").toDate();
                        }

                        String time = date == null
                                ? "Time unavailable"
                                : new SimpleDateFormat(
                                "MMM d, yyyy  h:mm a",
                                Locale.getDefault()
                        ).format(date);

                        activityItems.add(
                                (action == null ? "Activity" : action)
                                        + "\n"
                                        + (details == null ? "" : details)
                                        + "\nBy "
                                        + (name == null ? "Unknown user" : name)
                                        + " (" + (role == null ? "unknown" : role) + ")"
                                        + "\n" + time
                        );
                    }

                    adapter.notifyDataSetChanged();

                    if (activityItems.isEmpty()) {
                        activityItems.add("No activity has been recorded yet.");
                        adapter.notifyDataSetChanged();
                    }
                })
                .addOnFailureListener(error -> {
                    Log.e("SYSTEM_ACTIVITY", "Could not load activity", error);
                    Toast.makeText(this,
                            "Could not load system activity: "
                                    + error.getMessage(),
                            Toast.LENGTH_LONG).show();
                });
    }
}