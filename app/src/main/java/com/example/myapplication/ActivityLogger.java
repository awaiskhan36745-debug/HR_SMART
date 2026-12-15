package com.example.myapplication;

import android.util.Log;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.HashMap;
import java.util.Map;

public class ActivityLogger {

    public static void log(
            FirebaseAuth auth,
            FirebaseFirestore db,
            String action,
            String details
    ) {
        if (auth.getCurrentUser() == null) {
            return;
        }

        String uid = auth.getCurrentUser().getUid();

        db.collection("users")
                .document(uid)
                .get()
                .addOnSuccessListener(profile -> {
                    Map<String, Object> log = new HashMap<>();
                    log.put("action", action);
                    log.put("details", details);
                    log.put("actorUid", uid);
                    log.put("actorName", profile.getString("name"));
                    log.put("actorRole", profile.getString("role"));
                    log.put("createdAt", FieldValue.serverTimestamp());

                    db.collection("activity_logs")
                            .add(log)
                            .addOnFailureListener(error ->
                                    Log.e("ACTIVITY_LOG",
                                            "Could not save activity", error));
                })
                .addOnFailureListener(error ->
                        Log.e("ACTIVITY_LOG",
                                "Could not load user profile", error));
    }
}