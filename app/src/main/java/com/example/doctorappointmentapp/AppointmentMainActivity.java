package com.example.doctorappointmentapp;

import android.app.DatePickerDialog;
import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.android.volley.Request;
import com.android.volley.RequestQueue;
import com.android.volley.toolbox.JsonObjectRequest;
import com.android.volley.toolbox.Volley;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

// AI-assisted (Claude). Spinner cascade pattern from developer.android.com Spinners guide;
// DatePickerDialog pattern from developer.android.com
public class AppointmentMainActivity extends AppCompatActivity {

    private static final int SLOT_MINUTES = 30;
    private int currentUserId = 1;
    private String userEmail = null;

    private DatabaseHelper db;                   // NEW
    private Spinner spHospital, spSpecialization, spDoctor, spTime;
    private Button btnDate, btnConfirm;
    private String selectedDate = null;          // "YYYY-MM-DD", null until chosen

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main_appointments);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        db = new DatabaseHelper(this);
        loadHolidays();

        userEmail = getIntent().getStringExtra("email");
        loadUserDetails();

        spHospital = findViewById(R.id.spHospital);
        spSpecialization = findViewById(R.id.spSpecialization);
        spDoctor = findViewById(R.id.spDoctor);
        spTime = findViewById(R.id.spTime);
        btnDate = findViewById(R.id.btnDate);
        btnConfirm = findViewById(R.id.btnConfirm);

        // Start state: only the hospital dropdown is usable
        loadSpinner(spHospital, "Select hospital",
                db.getHospitalNames().toArray(new String[0]));   // NEW: from SQLite
        resetSpinner(spSpecialization, "Select specialization");
        resetSpinner(spDoctor, "Select doctor");
        resetSpinner(spTime, "Select time");
        updateConfirmButton();

        btnDate.setOnClickListener(v -> showDatePicker());
        btnConfirm.setOnClickListener(v -> showConfirmDialog());    // NEW

        spHospital.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (position == 0) {
                    resetSpinner(spSpecialization, "Select specialization");
                } else {
                    String hospital = parent.getItemAtPosition(position).toString();
                    loadSpinner(spSpecialization, "Select specialization",
                            db.getSpecializations(hospital).toArray(new String[0]));  // NEW
                }
                resetSpinner(spDoctor, "Select doctor");
                resetSpinner(spTime, "Select time");
                updateConfirmButton();
            }
            @Override
            public void onNothingSelected(AdapterView<?> parent) { }
        });

        spSpecialization.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (position == 0) {
                    resetSpinner(spDoctor, "Select doctor");
                } else {
                    String hospital = spHospital.getSelectedItem().toString();
                    String specialization = parent.getItemAtPosition(position).toString();
                    loadSpinner(spDoctor, "Select doctor",
                            db.getDoctorNames(hospital, specialization)
                                    .toArray(new String[0]));                         // NEW
                }
                resetSpinner(spTime, "Select time");
                updateConfirmButton();
            }
            @Override
            public void onNothingSelected(AdapterView<?> parent) { }
        });

        spDoctor.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                refreshTimes();
                updateConfirmButton();
            }
            @Override
            public void onNothingSelected(AdapterView<?> parent) { }
        });

        spTime.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                updateConfirmButton();
            }
            @Override
            public void onNothingSelected(AdapterView<?> parent) { }
        });

        findViewById(R.id.btnMyAppointments).setOnClickListener(v -> {
            Intent intent = new Intent(this, MyAppointmentsActivity.class);
            intent.putExtra("email", userEmail);
            intent.putExtra("userId", currentUserId);
            startActivity(intent);
        });
    }

    private void loadUserDetails() {
        TextView tvName = findViewById(R.id.tvPatientName);
        TextView tvPhone = findViewById(R.id.tvPatientPhone);

        if (userEmail != null && !userEmail.isEmpty()) {
            android.database.Cursor cursor = db.getUser(userEmail);
            if (cursor != null && cursor.moveToFirst()) {
                currentUserId = cursor.getInt(cursor.getColumnIndexOrThrow("id"));
                String name = cursor.getString(cursor.getColumnIndexOrThrow("name"));
                String phone = cursor.getString(cursor.getColumnIndexOrThrow("phone"));
                tvName.setText(name);
                tvPhone.setText(phone);
            }
            if (cursor != null) cursor.close();
        } else {
            tvName.setText("Nimal Perera");
            tvPhone.setText("077 123 4567");
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshTimes();
        updateConfirmButton();
    }

    // ---------- Date picker ----------

    private void showDatePicker() {
        Calendar today = Calendar.getInstance();
        DatePickerDialog dialog = new DatePickerDialog(this,
                (picker, year, month, day) -> {
                    selectedDate = String.format(Locale.US, "%04d-%02d-%02d",
                            year, month + 1, day);   // month is 0-based
                    btnDate.setText(selectedDate);
                    refreshTimes();
                    updateConfirmButton();
                },
                today.get(Calendar.YEAR),
                today.get(Calendar.MONTH),
                today.get(Calendar.DAY_OF_MONTH));
        dialog.getDatePicker().setMinDate(System.currentTimeMillis() - 1000);
        dialog.show();
    }

    // ---------- What the time dropdown shows ----------

    private void refreshTimes() {
        // AI-assisted skeleton (Claude)
        TextView tvHoliday = findViewById(R.id.tvHolidayMessage);
        String holidayName = (selectedDate == null) ? null : holidays.get(selectedDate);
        if (holidayName != null) {
            tvHoliday.setText("Closed on " + selectedDate + " for " + holidayName + ". Please choose another date." );
            tvHoliday.setVisibility(View.VISIBLE);
            resetSpinner(spTime, "Closed");
            return;                          // stops here: no slots, no SQL
        }
        tvHoliday.setVisibility(View.GONE);

        boolean doctorChosen = spDoctor.isEnabled() && spDoctor.getSelectedItemPosition() > 0;
        if (!doctorChosen || selectedDate == null) {
            resetSpinner(spTime, "Select time");
            return;
        }

        String doctorName = spDoctor.getSelectedItem().toString();
        String[] info = db.getDoctorInfo(doctorName);        // NEW: hours from SQLite
        if (info == null) {
            resetSpinner(spTime, "No free times");
            return;
        }

        List<String> booked = db.getBookedTimes(doctorName, selectedDate);   // NEW
        List<String> slots = generateSlots(info[2], info[3], booked);        // info[2], info[3] = start, end

        if (selectedDate.equals(LocalDate.now().toString())) {
            String now = LocalTime.now().toString().substring(0, 5);
            slots.removeIf(time -> time.compareTo(now) <= 0);
        }

        if (slots.isEmpty()) {
            resetSpinner(spTime, "No free times");
        } else {
            loadSpinner(spTime, "Select time", slots.toArray(new String[0]));
        }
    }

    // AI-assisted skeleton (Claude); pattern from Lab Worksheet 9 (Volley, JsonObjectRequest)
    private final Map<String, String> holidays = new HashMap<>();   // "YYYY-MM-DD" -> "Holiday Name"

    private void initSriLankanHolidays() {
        // Sri Lankan Public & Bank Holidays (2025, 2026, and 2027)

        // 2025
        holidays.put("2025-01-13", "Duruthu Full Moon Poya Day");
        holidays.put("2025-01-14", "Tamil Thai Pongal Day");
        holidays.put("2025-02-04", "National Day (Independence Day)");
        holidays.put("2025-02-12", "Nawam Full Moon Poya Day");
        holidays.put("2025-02-26", "Mahasivarathri Day");
        holidays.put("2025-03-13", "Medin Full Moon Poya Day");
        holidays.put("2025-03-31", "Id-Ul-Fitr (Ramazan)");
        holidays.put("2025-04-12", "Bak Full Moon Poya Day");
        holidays.put("2025-04-13", "Day prior to Sinhala & Tamil New Year Day");
        holidays.put("2025-04-14", "Sinhala & Tamil New Year Day");
        holidays.put("2025-04-18", "Good Friday");
        holidays.put("2025-05-01", "May Day");
        holidays.put("2025-05-12", "Vesak Full Moon Poya Day");
        holidays.put("2025-05-13", "Day following Vesak Full Moon Poya Day");
        holidays.put("2025-06-07", "Id-Ul-Alha (Hadji)");
        holidays.put("2025-06-10", "Poson Full Moon Poya Day");
        holidays.put("2025-07-10", "Esala Full Moon Poya Day");
        holidays.put("2025-08-08", "Nikini Full Moon Poya Day");
        holidays.put("2025-09-05", "Milad-Un-Nabi (Prophet's Birthday)");
        holidays.put("2025-09-07", "Binara Full Moon Poya Day");
        holidays.put("2025-10-06", "Vap Full Moon Poya Day");
        holidays.put("2025-10-20", "Deepavali Festival Day");
        holidays.put("2025-11-05", "Il Full Moon Poya Day");
        holidays.put("2025-12-04", "Unduvap Full Moon Poya Day");
        holidays.put("2025-12-25", "Christmas Day");

        // 2026
        holidays.put("2026-01-03", "Duruthu Full Moon Poya Day");
        holidays.put("2026-01-15", "Tamil Thai Pongal Day");
        holidays.put("2026-02-01", "Nawam Full Moon Poya Day");
        holidays.put("2026-02-04", "National Day (Independence Day)");
        holidays.put("2026-02-15", "Maha Sivarathri Day");
        holidays.put("2026-03-02", "Medin Full Moon Poya Day");
        holidays.put("2026-03-21", "Eid-ul-Fitr (Ramazan)");
        holidays.put("2026-04-01", "Bak Full Moon Poya Day");
        holidays.put("2026-04-03", "Good Friday");
        holidays.put("2026-04-13", "Day prior to Sinhala & Tamil New Year Day");
        holidays.put("2026-04-14", "Sinhala & Tamil New Year Day");
        holidays.put("2026-05-01", "May Day / Vesak Full Moon Poya Day");
        holidays.put("2026-05-02", "Day following Vesak Full Moon Poya Day");
        holidays.put("2026-05-28", "Eid-ul-Adha (Hadji)");
        holidays.put("2026-05-30", "Adhi Poson Full Moon Poya Day");
        holidays.put("2026-06-29", "Poson Full Moon Poya Day");
        holidays.put("2026-07-29", "Esala Full Moon Poya Day");
        holidays.put("2026-08-26", "Milad-Un-Nabi (Prophet's Birthday)");
        holidays.put("2026-08-27", "Nikini Full Moon Poya Day");
        holidays.put("2026-09-26", "Binara Full Moon Poya Day");
        holidays.put("2026-10-25", "Vap Full Moon Poya Day");
        holidays.put("2026-11-08", "Deepavali Festival Day");
        holidays.put("2026-11-24", "Il Full Moon Poya Day");
        holidays.put("2026-12-23", "Unduvap Full Moon Poya Day");
        holidays.put("2026-12-25", "Christmas Day");

        // 2027
        holidays.put("2027-01-15", "Tamil Thai Pongal Day");
        holidays.put("2027-01-22", "Duruthu Full Moon Poya Day");
        holidays.put("2027-02-04", "National Day (Independence Day)");
        holidays.put("2027-02-20", "Navam Full Moon Poya Day");
        holidays.put("2027-03-06", "Maha Sivarathri Day");
        holidays.put("2027-03-10", "Id-Ul-Fitr (Ramazan)");
        holidays.put("2027-03-22", "Medin Full Moon Poya Day");
        holidays.put("2027-03-26", "Good Friday");
        holidays.put("2027-04-13", "Day prior to Sinhala & Tamil New Year Day");
        holidays.put("2027-04-14", "Sinhala & Tamil New Year Day");
        holidays.put("2027-04-20", "Bak Full Moon Poya Day");
        holidays.put("2027-05-01", "May Day");
        holidays.put("2027-05-17", "Id-Ul-Alha (Hadji)");
        holidays.put("2027-05-19", "Vesak Full Moon Poya Day");
        holidays.put("2027-05-20", "Day following Vesak Full Moon Poya Day");
        holidays.put("2027-06-18", "Poson Full Moon Poya Day");
        holidays.put("2027-07-18", "Esala Full Moon Poya Day");
        holidays.put("2027-08-15", "Milad-Un-Nabi (Prophet's Birthday)");
        holidays.put("2027-08-16", "Nikini Full Moon Poya Day");
        holidays.put("2027-09-15", "Binara Full Moon Poya Day");
        holidays.put("2027-10-15", "Vap Full Moon Poya Day");
        holidays.put("2027-10-28", "Deepavali Festival Day");
        holidays.put("2027-11-13", "Il Full Moon Poya Day");
        holidays.put("2027-12-13", "Unduvap Full Moon Poya Day");
        holidays.put("2027-12-25", "Christmas Day");
    }

    private void loadHolidays() {
        initSriLankanHolidays();

        final String API_KEY = "TAvaBDVMTnOsed8XwUff0GNj4Qc7XFYC";
        String url = "https://calendarific.com/api/v2/holidays?api_key=" + API_KEY
                + "&country=LK&year=" + LocalDate.now().getYear();
        RequestQueue queue = Volley.newRequestQueue(this);
        JsonObjectRequest request = new JsonObjectRequest(Request.Method.GET, url, null,
                response -> {
                    try {
                        JSONArray list = response.getJSONObject("response")
                                .getJSONArray("holidays");
                        for (int i = 0; i < list.length(); i++) {          // go through each item by position
                            JSONObject holiday = list.getJSONObject(i);          // item I is an object
                            String name = holiday.getString("name");                 // a plain field
                            String date = holiday.getJSONObject("date").getString("iso"); // a field inside a nested object
                            if (date.length() > 10) {
                                date = date.substring(0, 10);
                            }
                            holidays.put(date, name);                          // store it in the Map
                        }
                        refreshTimes();
                        updateConfirmButton();
                    } catch (JSONException e) {
                        Log.d("API", "Holiday response parse error: " + e.getMessage());
                    }
                },
                error -> {
                    Log.d("API", "Holiday request failed: " + error);
                }
        );
        queue.add(request);
    }

    private void saveBooking() {
        String doctorName = spDoctor.getSelectedItem().toString();
        String time = spTime.getSelectedItem().toString();
        String[] info = db.getDoctorInfo(doctorName);
        if (info == null) return;

        int fee = Integer.parseInt(info[1]);
        long result = db.bookAppointment(
                currentUserId,
                Integer.parseInt(info[0]),       // doctor_id
                selectedDate,
                time,
                fee);

        if (result == -1) {
            // The unique index refused it: someone already holds that slot
            Toast.makeText(this, "That time was just taken. Please pick another.",
                    Toast.LENGTH_LONG).show();
        } else {
            Toast.makeText(this, "Appointment booked! Proceeding to payment...",
                    Toast.LENGTH_SHORT).show();

            Intent payIntent = new Intent(this, PaymentActivity.class);
            payIntent.putExtra("doctor_name", doctorName);
            payIntent.putExtra("appointment_date", selectedDate + " " + time);
            payIntent.putExtra("fee", (double) fee);
            startActivity(payIntent);
        }
        refreshTimes();             // reload free times (the booked one disappears)
        updateConfirmButton();
    }

    private void showConfirmDialog() {
        String doctor = spDoctor.getSelectedItem().toString();
        String time = spTime.getSelectedItem().toString();

        new AlertDialog.Builder(this)
                .setMessage("Book " + doctor + " on " + selectedDate + " at " + time + "?")
                .setPositiveButton("Yes", (dialog, which) -> {
                    saveBooking();
                })
                .setNegativeButton("No", null)
                .show();
    }

    // ---------- Confirm is only enabled when everything is chosen ----------

    private void updateConfirmButton() {
        boolean ready = spHospital.getSelectedItemPosition() > 0
                && spSpecialization.isEnabled() && spSpecialization.getSelectedItemPosition() > 0
                && spDoctor.isEnabled() && spDoctor.getSelectedItemPosition() > 0
                && selectedDate != null
                && !holidays.containsKey(selectedDate)
                && spTime.isEnabled() && spTime.getSelectedItemPosition() > 0;
        btnConfirm.setEnabled(ready);
        btnConfirm.setAlpha(ready ? 1f : 0.5f);
    }

    // ---------- Slot generation ----------

    private List<String> generateSlots(String startTime, String endTime,
                                       List<String> bookedTimes) {
        List<String> slots = new ArrayList<>();
        LocalTime current = LocalTime.parse(startTime);
        LocalTime end = LocalTime.parse(endTime);
        while (!current.plusMinutes(SLOT_MINUTES).isAfter(end)) {
            String time = current.toString();
            if (!bookedTimes.contains(time)) {
                slots.add(time);
            }
            current = current.plusMinutes(SLOT_MINUTES);
        }
        return slots;
    }

    // ---------- Spinner helpers ----------

    private void loadSpinner(Spinner spinner, String placeholder, String[] items) {
        List<String> list = new ArrayList<>();
        list.add(placeholder);
        list.addAll(Arrays.asList(items));
        spinner.setAdapter(new ArrayAdapter<>(
                this, android.R.layout.simple_spinner_dropdown_item, list));
        spinner.setEnabled(true);
        spinner.setAlpha(1f);
    }

    private void resetSpinner(Spinner spinner, String placeholder) {
        spinner.setAdapter(new ArrayAdapter<>(
                this, android.R.layout.simple_spinner_dropdown_item,
                new String[]{placeholder}));
        spinner.setEnabled(false);
        spinner.setAlpha(0.5f);
    }
}