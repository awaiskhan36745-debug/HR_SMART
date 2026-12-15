package com.example.myapplication;

import android.os.Bundle;
import android.util.Log;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ManageRecruitmentActivity extends AppCompatActivity {

    private FirebaseAuth auth;
    private FirebaseFirestore db;

    private EditText etJobTitle;
    private EditText etJobDepartment;
    private EditText etJobDescription;
    private Button btnPostJob;
    private ListView listJobs;

    private final List<JobItem> jobs = new ArrayList<>();
    private ArrayAdapter<JobItem> jobAdapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_manage_recruitment);

        auth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        etJobTitle = findViewById(R.id.etJobTitle);
        etJobDepartment = findViewById(R.id.etJobDepartment);
        etJobDescription = findViewById(R.id.etJobDescription);
        btnPostJob = findViewById(R.id.btnPostJob);
        listJobs = findViewById(R.id.listJobs);

        jobAdapter = new ArrayAdapter<>(
                this,
                android.R.layout.simple_list_item_1,
                jobs
        );
        listJobs.setAdapter(jobAdapter);

        listJobs.setOnItemClickListener((parent, view, position, id) ->
                showJobOptions(jobs.get(position)));

        btnPostJob.setEnabled(false);
        checkRole();

        btnPostJob.setOnClickListener(view -> postJob());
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
                                "Only HR Managers and Admins can manage recruitment",
                                Toast.LENGTH_LONG).show();
                        finish();
                        return;
                    }

                    btnPostJob.setEnabled(true);
                    loadJobs();
                })
                .addOnFailureListener(error -> {
                    Log.e("RECRUITMENT", "Could not verify user role", error);
                    Toast.makeText(this,
                            "Could not verify your role: " + error.getMessage(),
                            Toast.LENGTH_LONG).show();
                    finish();
                });
    }

    private void postJob() {
        String title = etJobTitle.getText().toString().trim();
        String department = etJobDepartment.getText().toString().trim();
        String description = etJobDescription.getText().toString().trim();

        if (title.isEmpty() || department.isEmpty() || description.isEmpty()) {
            Toast.makeText(this, "Fill in all job fields",
                    Toast.LENGTH_SHORT).show();
            return;
        }

        Map<String, Object> job = new HashMap<>();
        job.put("title", title);
        job.put("department", department);
        job.put("description", description);
        job.put("status", "active");
        job.put("postedBy", auth.getCurrentUser().getUid());
        job.put("createdAt", FieldValue.serverTimestamp());

        btnPostJob.setEnabled(false);

        db.collection("jobs")
                .add(job)
                .addOnSuccessListener(document -> {
                    ActivityLogger.log(
                            auth,
                            db,
                            "Job posted",
                            title + " - " + department
                    );

                    etJobTitle.setText("");
                    etJobDepartment.setText("");
                    etJobDescription.setText("");
                    btnPostJob.setEnabled(true);

                    Toast.makeText(this, "Job posted",
                            Toast.LENGTH_SHORT).show();
                    loadJobs();
                })
                .addOnFailureListener(error -> {
                    btnPostJob.setEnabled(true);
                    Log.e("RECRUITMENT", "Could not post job", error);
                    Toast.makeText(this,
                            "Could not post job: " + error.getMessage(),
                            Toast.LENGTH_LONG).show();
                });
    }

    private void loadJobs() {
        db.collection("jobs")
                .get()
                .addOnSuccessListener(query -> {
                    jobs.clear();

                    for (DocumentSnapshot document : query.getDocuments()) {
                        jobs.add(new JobItem(
                                document.getId(),
                                document.getString("title"),
                                document.getString("department"),
                                document.getString("status")
                        ));
                    }

                    jobAdapter.notifyDataSetChanged();

                    if (jobs.isEmpty()) {
                        Toast.makeText(this, "No job postings yet",
                                Toast.LENGTH_SHORT).show();
                    }
                })
                .addOnFailureListener(error -> {
                    Log.e("RECRUITMENT", "Could not load jobs", error);
                    Toast.makeText(this,
                            "Could not load jobs: " + error.getMessage(),
                            Toast.LENGTH_LONG).show();
                });
    }

    private void showJobOptions(JobItem job) {
        String newStatus = "active".equalsIgnoreCase(job.status)
                ? "closed"
                : "active";

        String[] options = {
                "View Applications",
                "Change status to " + newStatus
        };

        new AlertDialog.Builder(this)
                .setTitle(job.title)
                .setItems(options, (dialog, which) -> {
                    if (which == 0) {
                        loadApplications(job);
                    } else {
                        updateJobStatus(job, newStatus);
                    }
                })
                .setNegativeButton("Close", null)
                .show();
    }

    private void updateJobStatus(JobItem job, String newStatus) {
        db.collection("jobs")
                .document(job.id)
                .update("status", newStatus)
                .addOnSuccessListener(unused -> {
                    ActivityLogger.log(
                            auth,
                            db,
                            "Job status changed",
                            job.title + " to " + newStatus
                    );
                    Toast.makeText(this, "Job is now " + newStatus,
                            Toast.LENGTH_SHORT).show();
                    loadJobs();
                })
                .addOnFailureListener(error -> {
                    Log.e("RECRUITMENT", "Could not update job", error);
                    Toast.makeText(this,
                            "Could not update job: " + error.getMessage(),
                            Toast.LENGTH_LONG).show();
                });
    }

    private void loadApplications(JobItem job) {
        db.collection("applications")
                .whereEqualTo("jobId", job.id)
                .get()
                .addOnSuccessListener(query -> {
                    List<ApplicationItem> applications = new ArrayList<>();
                    List<String> labels = new ArrayList<>();

                    for (DocumentSnapshot document : query.getDocuments()) {
                        ApplicationItem application = new ApplicationItem(
                                document.getId(),
                                document.getString("candidateName"),
                                document.getString("candidateEmail"),
                                document.getString("status")
                        );

                        applications.add(application);
                        labels.add(application.toString());
                    }

                    if (applications.isEmpty()) {
                        new AlertDialog.Builder(this)
                                .setTitle("Applications for " + job.title)
                                .setMessage("No applications received yet.")
                                .setPositiveButton("OK", null)
                                .show();
                        return;
                    }

                    new AlertDialog.Builder(this)
                            .setTitle("Applications for " + job.title)
                            .setItems(labels.toArray(new String[0]),
                                    (dialog, index) ->
                                            showApplicationStatuses(
                                                    job,
                                                    applications.get(index)
                                            ))
                            .setNegativeButton("Close", null)
                            .show();
                })
                .addOnFailureListener(error -> {
                    Log.e("RECRUITMENT", "Could not load applications", error);
                    Toast.makeText(this,
                            "Could not load applications: "
                                    + error.getMessage(),
                            Toast.LENGTH_LONG).show();
                });
    }

    private void showApplicationStatuses(
            JobItem job,
            ApplicationItem application
    ) {
        String[] labels = {
                "In review",
                "Interview",
                "Hired",
                "Rejected"
        };

        String[] values = {
                "in_review",
                "interview",
                "hired",
                "rejected"
        };

        new AlertDialog.Builder(this)
                .setTitle(application.name)
                .setMessage(application.email + "\nCurrent status: "
                        + application.status)
                .setItems(labels, (dialog, index) ->
                        updateApplicationStatus(
                                job,
                                application,
                                values[index]
                        ))
                .setNegativeButton("Close", null)
                .show();
    }

    private void updateApplicationStatus(
            JobItem job,
            ApplicationItem application,
            String newStatus
    ) {
        db.collection("applications")
                .document(application.id)
                .update(
                        "status", newStatus,
                        "reviewedBy", auth.getCurrentUser().getUid(),
                        "reviewedAt", FieldValue.serverTimestamp()
                )
                .addOnSuccessListener(unused -> {
                    ActivityLogger.log(
                            auth,
                            db,
                            "Candidate status changed",
                            application.email + " to " + newStatus
                                    + " for " + job.title
                    );

                    Toast.makeText(this, "Candidate status updated",
                            Toast.LENGTH_SHORT).show();
                })
                .addOnFailureListener(error -> {
                    Log.e("RECRUITMENT",
                            "Could not update candidate status", error);
                    Toast.makeText(this,
                            "Could not update application: "
                                    + error.getMessage(),
                            Toast.LENGTH_LONG).show();
                });
    }

    private static class JobItem {
        final String id;
        final String title;
        final String department;
        final String status;

        JobItem(String id, String title, String department, String status) {
            this.id = id;
            this.title = title == null ? "Untitled job" : title;
            this.department = department == null ? "" : department;
            this.status = status == null ? "active" : status;
        }

        @Override
        public String toString() {
            return title + "\n" + department + " • " + status;
        }
    }

    private static class ApplicationItem {
        final String id;
        final String name;
        final String email;
        final String status;

        ApplicationItem(String id, String name, String email, String status) {
            this.id = id;
            this.name = name == null ? "Candidate" : name;
            this.email = email == null ? "" : email;
            this.status = status == null ? "new" : status;
        }

        @Override
        public String toString() {
            return name + " • " + status + "\n" + email;
        }
    }
}