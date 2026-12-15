package com.example.myapplication;

import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

public class AnnouncementActivity extends AppCompatActivity {

    private EditText etTitle;
    private EditText etMessage;
    private Button btnPost;
    private LinearLayout announcementList;

    private FirebaseAuth auth;
    private FirebaseFirestore db;

    private String userRole = "";
    private String userName = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_announcement);

        etTitle = findViewById(R.id.etAnnouncementTitle);
        etMessage = findViewById(R.id.etAnnouncementMessage);
        btnPost = findViewById(R.id.btnPostAnnouncement);
        announcementList = findViewById(R.id.announcementList);

        auth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        FirebaseUser currentUser = auth.getCurrentUser();
        if (currentUser == null) {
            Toast.makeText(this, "Please sign in again.", Toast.LENGTH_LONG).show();
            finish();
            return;
        }

        btnPost.setVisibility(View.GONE);
        etTitle.setVisibility(View.GONE);
        etMessage.setVisibility(View.GONE);

        loadUserRole(currentUser.getUid());

        btnPost.setOnClickListener(v -> postAnnouncement());
    }

    private void loadUserRole(String uid) {
        db.collection("users")
                .document(uid)
                .get()
                .addOnSuccessListener(document -> {
                    if (!document.exists()) {
                        Toast.makeText(this, "User profile not found.", Toast.LENGTH_LONG).show();
                        finish();
                        return;
                    }

                    userRole = document.getString("role");
                    userName = document.getString("name");

                    if (userRole == null) userRole = "";
                    if (userName == null) userName = "User";

                    boolean canPost =
                            "admin".equals(userRole) ||
                                    "hr_manager".equals(userRole);

                    if (canPost) {
                        btnPost.setVisibility(View.VISIBLE);
                        etTitle.setVisibility(View.VISIBLE);
                        etMessage.setVisibility(View.VISIBLE);
                    }

                    loadAnnouncements();
                })
                .addOnFailureListener(error ->
                        Toast.makeText(
                                this,
                                "Could not load profile: " + error.getMessage(),
                                Toast.LENGTH_LONG
                        ).show()
                );
    }

    private void postAnnouncement() {
        String title = etTitle.getText().toString().trim();
        String message = etMessage.getText().toString().trim();

        if (title.isEmpty() || message.isEmpty()) {
            Toast.makeText(this, "Enter a title and message.", Toast.LENGTH_SHORT).show();
            return;
        }

        FirebaseUser currentUser = auth.getCurrentUser();
        if (currentUser == null) return;

        btnPost.setEnabled(false);

        Map<String, Object> announcement = new HashMap<>();
        announcement.put("title", title);
        announcement.put("message", message);
        announcement.put("createdBy", currentUser.getUid());
        announcement.put("createdByName", userName);
        announcement.put("createdByRole", userRole);
        announcement.put("createdAt", FieldValue.serverTimestamp());

        db.collection("announcements")
                .add(announcement)
                .addOnSuccessListener(documentReference -> {
                    btnPost.setEnabled(true);
                    etTitle.setText("");
                    etMessage.setText("");

                    Toast.makeText(this, "Announcement posted.", Toast.LENGTH_SHORT).show();

                    ActivityLogger.log(
                            auth,
                            db,
                            "Announcement posted",
                            title
                    );

                    loadAnnouncements();
                })
                .addOnFailureListener(error -> {
                    btnPost.setEnabled(true);
                    Toast.makeText(
                            this,
                            "Could not post announcement: " + error.getMessage(),
                            Toast.LENGTH_LONG
                    ).show();
                });
    }

    private void loadAnnouncements() {
        db.collection("announcements")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .get()
                .addOnSuccessListener(result -> {
                    announcementList.removeAllViews();

                    if (result.isEmpty()) {
                        TextView emptyMessage = new TextView(this);
                        emptyMessage.setText("No announcements yet.");
                        emptyMessage.setTextSize(16);
                        emptyMessage.setPadding(8, 16, 8, 16);
                        announcementList.addView(emptyMessage);
                        return;
                    }

                    for (DocumentSnapshot document : result.getDocuments()) {
                        addAnnouncementCard(document);
                    }
                })
                .addOnFailureListener(error ->
                        Toast.makeText(
                                this,
                                "Could not load announcements: " + error.getMessage(),
                                Toast.LENGTH_LONG
                        ).show()
                );
    }

    private void addAnnouncementCard(DocumentSnapshot document) {
        String title = document.getString("title");
        String message = document.getString("message");
        String author = document.getString("createdByName");

        if (title == null) title = "Announcement";
        if (message == null) message = "";
        if (author == null) author = "HR Team";

        TextView card = new TextView(this);
        card.setText("📢  " + title + "\n" + author + "\n\n" + message);
        card.setTextSize(16);
        card.setTextColor(0xFF263247);
        card.setPadding(18, 16, 18, 16);
        card.setBackgroundColor(0xFFFFFFFF);

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        params.setMargins(0, 0, 0, 12);
        card.setLayoutParams(params);

        String finalTitle = title;
        String finalMessage = message;
        String finalAuthor = author;

        card.setOnClickListener(v -> {
            Date date = null;
            if (document.getTimestamp("createdAt") != null) {
                date = document.getTimestamp("createdAt").toDate();
            }

            String dateText = date == null
                    ? ""
                    : new SimpleDateFormat("MMM d, yyyy  h:mm a", Locale.getDefault())
                    .format(date);

            new AlertDialog.Builder(this)
                    .setTitle(finalTitle)
                    .setMessage(finalMessage + "\n\nPosted by " + finalAuthor +
                            (dateText.isEmpty() ? "" : "\n" + dateText))
                    .setPositiveButton("Close", null)
                    .show();
        });

        announcementList.addView(card);
    }
}