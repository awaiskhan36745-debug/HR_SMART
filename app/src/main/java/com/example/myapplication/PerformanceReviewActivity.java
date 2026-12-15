package com.example.myapplication;

import android.os.Bundle;
import android.util.Log;
import android.util.Patterns;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.RatingBar;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class PerformanceReviewActivity extends AppCompatActivity {

    private FirebaseAuth auth;
    private FirebaseFirestore db;

    private EditText etEmployeeEmail;
    private EditText etReviewPeriod;
    private EditText etFeedback;
    private RatingBar ratingBar;
    private Button btnSaveReview;
    private ListView listReviews;

    private final List<PerformanceReview> reviews = new ArrayList<>();
    private ArrayAdapter<PerformanceReview> adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_performance_review);

        auth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        etEmployeeEmail = findViewById(R.id.etEmployeeEmail);
        etReviewPeriod = findViewById(R.id.etReviewPeriod);
        etFeedback = findViewById(R.id.etFeedback);
        ratingBar = findViewById(R.id.ratingBar);
        btnSaveReview = findViewById(R.id.btnSaveReview);
        listReviews = findViewById(R.id.listReviews);

        adapter = new ArrayAdapter<>(
                this,
                android.R.layout.simple_list_item_1,
                reviews
        );
        listReviews.setAdapter(adapter);

        btnSaveReview.setEnabled(false);
        checkRole();

        btnSaveReview.setOnClickListener(view -> saveReview());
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
                                "Only HR Managers and Admins can review performance",
                                Toast.LENGTH_LONG).show();
                        finish();
                        return;
                    }

                    btnSaveReview.setEnabled(true);
                    loadReviews();
                })
                .addOnFailureListener(error -> {
                    Log.e("PERFORMANCE", "Could not verify user role", error);
                    Toast.makeText(this,
                            "Could not verify your role: " + error.getMessage(),
                            Toast.LENGTH_LONG).show();
                    finish();
                });
    }

    private void saveReview() {
        String email = etEmployeeEmail.getText().toString().trim();
        String period = etReviewPeriod.getText().toString().trim();
        String feedback = etFeedback.getText().toString().trim();
        int rating = Math.round(ratingBar.getRating());

        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            etEmployeeEmail.setError("Enter a valid employee email");
            return;
        }

        if (!period.matches("\\d{4}-(0[1-9]|1[0-2])")) {
            etReviewPeriod.setError("Use YYYY-MM format");
            return;
        }

        if (feedback.isEmpty()) {
            etFeedback.setError("Enter review feedback");
            return;
        }

        Map<String, Object> review = new HashMap<>();
        review.put("employeeEmail", email);
        review.put("period", period);
        review.put("rating", rating);
        review.put("feedback", feedback);
        review.put("reviewerUid", auth.getCurrentUser().getUid());
        review.put("createdAt", FieldValue.serverTimestamp());

        btnSaveReview.setEnabled(false);

        db.collection("performance")
                .add(review)
                .addOnSuccessListener(document -> {
                    ActivityLogger.log(
                            auth,
                            db,
                            "Performance review created",
                            email + " - " + period
                    );

                    etEmployeeEmail.setText("");
                    etFeedback.setText("");
                    ratingBar.setRating(3);
                    btnSaveReview.setEnabled(true);

                    Toast.makeText(this, "Review saved",
                            Toast.LENGTH_SHORT).show();
                    loadReviews();
                })
                .addOnFailureListener(error -> {
                    btnSaveReview.setEnabled(true);
                    Log.e("PERFORMANCE", "Could not save review", error);
                    Toast.makeText(this,
                            "Could not save review: " + error.getMessage(),
                            Toast.LENGTH_LONG).show();
                });
    }

    private void loadReviews() {
        db.collection("performance")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(100)
                .get()
                .addOnSuccessListener(query -> {
                    reviews.clear();

                    for (DocumentSnapshot document : query.getDocuments()) {
                        Long rating = document.getLong("rating");

                        reviews.add(new PerformanceReview(
                                document.getString("employeeEmail"),
                                document.getString("period"),
                                rating == null ? 0 : rating.intValue(),
                                document.getString("feedback")
                        ));
                    }

                    adapter.notifyDataSetChanged();
                })
                .addOnFailureListener(error -> {
                    Log.e("PERFORMANCE", "Could not load reviews", error);
                    Toast.makeText(this,
                            "Could not load reviews: " + error.getMessage(),
                            Toast.LENGTH_LONG).show();
                });
    }

    private static class PerformanceReview {
        final String email;
        final String period;
        final int rating;
        final String feedback;

        PerformanceReview(String email, String period, int rating, String feedback) {
            this.email = email == null ? "Unknown employee" : email;
            this.period = period == null ? "" : period;
            this.rating = rating;
            this.feedback = feedback == null ? "" : feedback;
        }

        @Override
        public String toString() {
            return email + "\n"
                    + period + " • Rating: " + rating + "/5\n"
                    + feedback;
        }
    }
}