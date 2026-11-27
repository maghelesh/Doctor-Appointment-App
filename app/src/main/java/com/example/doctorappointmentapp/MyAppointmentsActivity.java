package com.example.doctorappointmentapp;

import android.os.Bundle;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.List;

// AI-assisted (Claude). AlertDialog pattern from Lab Worksheet 7, Activity 4
public class MyAppointmentsActivity extends AppCompatActivity {

    private int currentUserId = 1;

    private DatabaseHelper db;
    private RecyclerView rvAppointments;
    private TextView tvEmpty;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_my_appointments);

        db = new DatabaseHelper(this);
        rvAppointments = findViewById(R.id.rvAppointments);
        tvEmpty = findViewById(R.id.tvEmpty);
        rvAppointments.setLayoutManager(new LinearLayoutManager(this));

        currentUserId = getIntent().getIntExtra("userId", 1);
        String email = getIntent().getStringExtra("email");
        if (email != null && !email.isEmpty() && currentUserId == 1) {
            android.database.Cursor cursor = db.getUser(email);
            if (cursor != null && cursor.moveToFirst()) {
                currentUserId = cursor.getInt(cursor.getColumnIndexOrThrow("id"));
            }
            if (cursor != null) cursor.close();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadAppointments();      // reload every time the screen comes into view
    }

    private void loadAppointments() {
        List<Appointment> list = db.getAppointmentsForUser(currentUserId);
        tvEmpty.setVisibility(list.isEmpty() ? android.view.View.VISIBLE
                : android.view.View.GONE);
        rvAppointments.setAdapter(new AppointmentAdapter(list, this::confirmCancel));
    }

    private void confirmCancel(Appointment a) {
        new AlertDialog.Builder(this)
                .setMessage("Cancel your appointment with " + a.getDoctorName()
                        + " on " + a.getDate() + " at " + a.getTime() + "?")
                .setPositiveButton("Yes, cancel", (dialog, which) -> {
                    db.cancelAppointment(a.getId());
                    Toast.makeText(this, "Appointment cancelled", Toast.LENGTH_SHORT).show();
                    loadAppointments();
                })
                .setNegativeButton("No", null)
                .show();
    }
}