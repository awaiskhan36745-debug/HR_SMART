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
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ManageDepartmentsActivity extends AppCompatActivity {

    private FirebaseAuth auth;
    private FirebaseFirestore db;

    private EditText etDepartmentName;
    private Button btnAddDepartment;
    private ListView listDepartments;

    private final List<DepartmentItem> departments = new ArrayList<>();
    private ArrayAdapter<DepartmentItem> adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_manage_departments);

        etDepartmentName = findViewById(R.id.etDepartmentName);
        btnAddDepartment = findViewById(R.id.btnAddDepartment);
        listDepartments = findViewById(R.id.listDepartments);

        auth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        adapter = new ArrayAdapter<>(
                this,
                android.R.layout.simple_list_item_1,
                departments
        );
        listDepartments.setAdapter(adapter);

        btnAddDepartment.setEnabled(false);
        checkAdminRole();

        btnAddDepartment.setOnClickListener(view -> addDepartment());

        listDepartments.setOnItemClickListener((parent, view, position, id) ->
                editDepartment(departments.get(position)));

        listDepartments.setOnItemLongClickListener((parent, view, position, id) -> {
            confirmDelete(departments.get(position));
            return true;
        });
    }

    private void checkAdminRole() {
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
                                "Only Admins can manage departments",
                                Toast.LENGTH_LONG).show();
                        finish();
                        return;
                    }

                    btnAddDepartment.setEnabled(true);
                    loadDepartments();
                })
                .addOnFailureListener(error -> {
                    Log.e("DEPARTMENTS", "Could not verify Admin", error);
                    Toast.makeText(this,
                            "Could not verify Admin: " + error.getMessage(),
                            Toast.LENGTH_LONG).show();
                    finish();
                });
    }

    private void loadDepartments() {
        db.collection("departments")
                .orderBy("name")
                .get()
                .addOnSuccessListener(query -> {
                    departments.clear();

                    for (var document : query.getDocuments()) {
                        String name = document.getString("name");

                        if (name != null) {
                            departments.add(
                                    new DepartmentItem(document.getId(), name)
                            );
                        }
                    }

                    adapter.notifyDataSetChanged();
                })
                .addOnFailureListener(error -> {
                    Log.e("DEPARTMENTS", "Could not load departments", error);
                    Toast.makeText(this,
                            "Could not load departments: " + error.getMessage(),
                            Toast.LENGTH_LONG).show();
                });
    }

    private void addDepartment() {
        String name = etDepartmentName.getText().toString().trim();

        if (name.isEmpty()) {
            etDepartmentName.setError("Enter a department name");
            return;
        }

        btnAddDepartment.setEnabled(false);

        Map<String, Object> department = new HashMap<>();
        department.put("name", name);
        department.put("createdBy", auth.getCurrentUser().getUid());
        department.put("createdAt", FieldValue.serverTimestamp());

        db.collection("departments")
                .add(department)
                .addOnSuccessListener(document -> {
                    ActivityLogger.log(
                            auth,
                            db,
                            "Department added",
                            name
                    );

                    etDepartmentName.setText("");
                    btnAddDepartment.setEnabled(true);
                    Toast.makeText(this, "Department added",
                            Toast.LENGTH_SHORT).show();
                    loadDepartments();
                })
                .addOnFailureListener(error -> {
                    btnAddDepartment.setEnabled(true);
                    Log.e("DEPARTMENTS", "Could not add department", error);
                    Toast.makeText(this,
                            "Could not add department: " + error.getMessage(),
                            Toast.LENGTH_LONG).show();
                });
    }

    private void editDepartment(DepartmentItem department) {
        EditText input = new EditText(this);
        input.setText(department.name);
        input.setSelection(input.getText().length());
        input.setSingleLine(true);
        input.setHint("Department name");

        new AlertDialog.Builder(this)
                .setTitle("Rename Department")
                .setView(input)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Save", (dialog, which) -> {
                    String newName = input.getText().toString().trim();

                    if (newName.isEmpty()) {
                        Toast.makeText(this, "Name cannot be empty",
                                Toast.LENGTH_SHORT).show();
                        return;
                    }

                    db.collection("departments")
                            .document(department.id)
                            .update(
                                    "name", newName,
                                    "updatedAt", FieldValue.serverTimestamp()
                            )
                            .addOnSuccessListener(unused -> {
                                ActivityLogger.log(
                                        auth,
                                        db,
                                        "Department renamed",
                                        department.name + " to " + newName
                                );

                                Toast.makeText(this, "Department renamed",
                                        Toast.LENGTH_SHORT).show();
                                loadDepartments();
                            })
                            .addOnFailureListener(error ->
                                    Toast.makeText(this,
                                            "Could not rename department: "
                                                    + error.getMessage(),
                                            Toast.LENGTH_LONG).show());
                })
                .show();
    }

    private void confirmDelete(DepartmentItem department) {
        new AlertDialog.Builder(this)
                .setTitle("Delete Department")
                .setMessage("Delete " + department.name + "?")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Delete", (dialog, which) ->
                        db.collection("departments")
                                .document(department.id)
                                .delete()
                                .addOnSuccessListener(unused -> {
                                    ActivityLogger.log(
                                            auth,
                                            db,
                                            "Department deleted",
                                            department.name
                                    );

                                    Toast.makeText(this,
                                            "Department deleted",
                                            Toast.LENGTH_SHORT).show();
                                    loadDepartments();
                                })
                                .addOnFailureListener(error ->
                                        Toast.makeText(this,
                                                "Could not delete department: "
                                                        + error.getMessage(),
                                                Toast.LENGTH_LONG).show()))
                .show();
    }

    private static class DepartmentItem {
        final String id;
        final String name;

        DepartmentItem(String id, String name) {
            this.id = id;
            this.name = name;
        }

        @Override
        public String toString() {
            return name;
        }
    }
}