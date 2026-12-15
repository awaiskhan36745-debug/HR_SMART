package com.example.myapplication;

import android.os.Bundle;
import android.util.Log;
import android.widget.ArrayAdapter;
import android.widget.ListView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.ArrayList;
import java.util.List;

public class ManageRolesActivity extends AppCompatActivity {

    private final String[] roleLabels = {
            "Employee",
            "HR Manager",
            "Admin"
    };

    private final String[] roleValues = {
            "employee",
            "hr_manager",
            "admin"
    };

    private FirebaseAuth auth;
    private FirebaseFirestore db;

    private ListView listUsers;
    private ArrayAdapter<UserItem> adapter;
    private final List<UserItem> users = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_manage_roles);

        auth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        listUsers = findViewById(R.id.listUsers);
        adapter = new ArrayAdapter<>(
                this,
                android.R.layout.simple_list_item_1,
                users
        );
        listUsers.setAdapter(adapter);

        listUsers.setOnItemClickListener((parent, view, position, id) ->
                showRoleDialog(users.get(position)));

        verifyAdminAndLoadUsers();
    }

    private void verifyAdminAndLoadUsers() {
        if (auth.getCurrentUser() == null) {
            finish();
            return;
        }

        String adminUid = auth.getCurrentUser().getUid();

        db.collection("users")
                .document(adminUid)
                .get()
                .addOnSuccessListener(document -> {
                    if (!"admin".equals(document.getString("role"))) {
                        Toast.makeText(this,
                                "Only Admins can manage user roles",
                                Toast.LENGTH_LONG).show();
                        finish();
                        return;
                    }

                    loadUsers();
                })
                .addOnFailureListener(error -> {
                    Log.e("MANAGE_ROLES", "Could not verify Admin", error);
                    Toast.makeText(this,
                            "Could not verify Admin: " + error.getMessage(),
                            Toast.LENGTH_LONG).show();
                    finish();
                });
    }

    private void loadUsers() {
        db.collection("users")
                .get()
                .addOnSuccessListener(query -> {
                    users.clear();

                    for (var document : query.getDocuments()) {
                        String name = document.getString("name");
                        String email = document.getString("email");
                        String role = document.getString("role");

                        users.add(new UserItem(
                                document.getId(),
                                name == null ? "Unnamed user" : name,
                                email == null ? "" : email,
                                role == null ? "employee" : role
                        ));
                    }

                    adapter.notifyDataSetChanged();

                    if (users.isEmpty()) {
                        Toast.makeText(this, "No user profiles found",
                                Toast.LENGTH_SHORT).show();
                    }
                })
                .addOnFailureListener(error -> {
                    Log.e("MANAGE_ROLES", "Could not load users", error);
                    Toast.makeText(this,
                            "Could not load users: " + error.getMessage(),
                            Toast.LENGTH_LONG).show();
                });
    }

    private void showRoleDialog(UserItem user) {
        String currentUid = auth.getCurrentUser().getUid();

        if (currentUid.equals(user.uid)) {
            Toast.makeText(this,
                    "You cannot change your own Admin role here",
                    Toast.LENGTH_LONG).show();
            return;
        }

        int currentIndex = getRoleIndex(user.role);
        int[] selectedIndex = {currentIndex};

        new AlertDialog.Builder(this)
                .setTitle("Change role for " + user.name)
                .setSingleChoiceItems(
                        roleLabels,
                        currentIndex,
                        (dialog, which) -> selectedIndex[0] = which
                )
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Save", (dialog, which) ->
                        updateRole(user, roleValues[selectedIndex[0]]))
                .show();
    }

    private int getRoleIndex(String role) {
        for (int i = 0; i < roleValues.length; i++) {
            if (roleValues[i].equals(role)) {
                return i;
            }
        }
        return 0;
    }

    private void updateRole(UserItem user, String newRole) {
        db.collection("users")
                .document(user.uid)
                .update("role", newRole)
                .addOnSuccessListener(unused -> {
                    user.role = newRole;
                    adapter.notifyDataSetChanged();

                    ActivityLogger.log(
                            auth,
                            db,
                            "User role changed",
                            user.email + " to " + newRole
                    );

                    Toast.makeText(this,
                            "Role updated to " + newRole,
                            Toast.LENGTH_SHORT).show();
                })
                .addOnFailureListener(error -> {
                    Log.e("MANAGE_ROLES", "Could not update role", error);
                    Toast.makeText(this,
                            "Could not update role: " + error.getMessage(),
                            Toast.LENGTH_LONG).show();
                });
    }

    private static class UserItem {
        final String uid;
        final String name;
        final String email;
        String role;

        UserItem(String uid, String name, String email, String role) {
            this.uid = uid;
            this.name = name;
            this.email = email;
            this.role = role;
        }

        @Override
        public String toString() {
            return name + "\n" + email + "\nRole: " + role;
        }
    }
}