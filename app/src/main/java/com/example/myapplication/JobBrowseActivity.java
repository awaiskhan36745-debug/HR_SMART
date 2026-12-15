package com.example.myapplication;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Log;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class JobBrowseActivity extends AppCompatActivity {

    private FirebaseAuth auth;
    private FirebaseFirestore db;

    private EditText etSearchJobs;
    private TextView tvJobCount;
    private ListView listJobs;
    private Button btnRefreshJobs;

    private final List<JobPosting> allJobs = new ArrayList<>();
    private final List<JobPosting> displayedJobs = new ArrayList<>();
    private final List<String> jobLabels = new ArrayList<>();

    private ArrayAdapter<String> adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_job_browse);

        auth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        etSearchJobs = findViewById(R.id.etSearchJobs);
        tvJobCount = findViewById(R.id.tvJobCount);
        listJobs = findViewById(R.id.listJobs);
        btnRefreshJobs = findViewById(R.id.btnRefreshJobs);

        adapter = new ArrayAdapter<>(
                this,
                android.R.layout.simple_list_item_1,
                jobLabels
        );
        listJobs.setAdapter(adapter);

        listJobs.setOnItemClickListener((parent, view, position, id) ->
                showJobDetails(displayedJobs.get(position)));

        etSearchJobs.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(
                    CharSequence text, int start, int count, int after
            ) { }

            @Override
            public void onTextChanged(
                    CharSequence text, int start, int before, int count
            ) {
                filterJobs(text.toString());
            }

            @Override
            public void afterTextChanged(Editable text) { }
        });

        btnRefreshJobs.setOnClickListener(view -> loadActiveJobs());

        if (auth.getCurrentUser() == null) {
            finish();
            return;
        }

        loadActiveJobs();
    }

    private void loadActiveJobs() {
        btnRefreshJobs.setEnabled(false);
        tvJobCount.setText("Loading open jobs...");

        db.collection("jobs")
                .whereEqualTo("status", "active")
                .get()
                .addOnSuccessListener(query -> {
                    allJobs.clear();

                    for (DocumentSnapshot document : query.getDocuments()) {
                        allJobs.add(new JobPosting(
                                document.getString("title"),
                                document.getString("department"),
                                document.getString("description")
                        ));
                    }

                    filterJobs(etSearchJobs.getText().toString());
                    btnRefreshJobs.setEnabled(true);
                })
                .addOnFailureListener(error -> {
                    btnRefreshJobs.setEnabled(true);
                    tvJobCount.setText("Could not load jobs");
                    Log.e("JOB_BROWSE", "Could not load open jobs", error);
                    Toast.makeText(this,
                            "Could not load open jobs: " + error.getMessage(),
                            Toast.LENGTH_LONG).show();
                });
    }

    private void filterJobs(String searchText) {
        String query = searchText.trim().toLowerCase(Locale.ROOT);

        displayedJobs.clear();
        jobLabels.clear();

        for (JobPosting job : allJobs) {
            String searchable = (job.title + " " + job.department + " "
                    + job.description).toLowerCase(Locale.ROOT);

            if (query.isEmpty() || searchable.contains(query)) {
                displayedJobs.add(job);
                jobLabels.add(job.title + "\n" + job.department);
            }
        }

        adapter.notifyDataSetChanged();
        tvJobCount.setText(displayedJobs.size() + " open job(s)");
    }

    private void showJobDetails(JobPosting job) {
        new AlertDialog.Builder(this)
                .setTitle(job.title)
                .setMessage("Department: " + job.department
                        + "\n\n" + job.description)
                .setPositiveButton("Close", null)
                .show();
    }

    private static class JobPosting {
        final String title;
        final String department;
        final String description;

        JobPosting(String title, String department, String description) {
            this.title = title == null ? "Untitled job" : title;
            this.department = department == null ? "Department not listed" : department;
            this.description = description == null
                    ? "No description available."
                    : description;
        }
    }
}