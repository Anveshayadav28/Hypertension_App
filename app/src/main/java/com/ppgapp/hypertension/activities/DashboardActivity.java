package com.ppgapp.hypertension.activities;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AlertDialog;
import androidx.cardview.widget.CardView;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.util.Log;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.TextView;
import android.widget.Button;
import android.widget.LinearLayout;
import android.Manifest;
import android.content.pm.PackageManager;

import com.ppgapp.hypertension.R;
import com.ppgapp.hypertension.database.DatabaseHelper;
import com.ppgapp.hypertension.database.MeasurementRecord;

public class DashboardActivity extends AppCompatActivity {
    private static final String TAG = "DashboardActivity";

    private TextView tvWelcome, tvLastMeasurement, tvLastBP, tvLastClassification, tvLastDate;
    private Button btnStartMeasurement, btnViewHistory;
    private CardView cardLastMeasurement;
    private LinearLayout layoutNoMeasurements;

    private SharedPreferences sharedPreferences;
    private DatabaseHelper databaseHelper;
    private long userId; // Changed to long to match database
    private String userName;

    private static final int CAMERA_PERMISSION_REQUEST_CODE = 100;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_dashboard);

        initViews();
        setupUserSession();
        setupClickListeners();
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadLastMeasurement(); // Refresh data when returning to dashboard
    }

    private void initViews() {
        tvWelcome = findViewById(R.id.tvWelcome);
        tvLastMeasurement = findViewById(R.id.tvLastMeasurement);
        tvLastBP = findViewById(R.id.tvLastBP);
        tvLastClassification = findViewById(R.id.tvLastClassification);
        tvLastDate = findViewById(R.id.tvLastDate);
        btnStartMeasurement = findViewById(R.id.btnStartMeasurement);
        btnViewHistory = findViewById(R.id.btnViewHistory);
        cardLastMeasurement = findViewById(R.id.cardLastMeasurement);
        layoutNoMeasurements = findViewById(R.id.layoutNoMeasurements);

        databaseHelper = new DatabaseHelper(this);
        sharedPreferences = getSharedPreferences("PPGAppPrefs", MODE_PRIVATE);
    }

    private void setupUserSession() {
        // Fixed: Get userId as long directly
        userId = sharedPreferences.getLong("userId", -1L);
        userName = sharedPreferences.getString("userName", "User");

        Log.d(TAG, "User ID: " + userId + ", User Name: " + userName);

        if (userId == -1L) {
            // Session expired or invalid, redirect to login
            Log.w(TAG, "Invalid user session, redirecting to login");
            redirectToLogin();
            return;
        }

        tvWelcome.setText("Welcome back, " + userName + "!");
        loadLastMeasurement();
    }

    private void setupClickListeners() {
        btnStartMeasurement.setOnClickListener(v -> startMeasurement());

        btnViewHistory.setOnClickListener(v -> {
            Log.d(TAG, "View History clicked for user ID: " + userId);
            Intent intent = new Intent(DashboardActivity.this, HistoryActivity.class);
            startActivity(intent);
        });

        cardLastMeasurement.setOnClickListener(v -> {
            // Show detailed view of last measurement
            Intent intent = new Intent(DashboardActivity.this, HistoryActivity.class);
            startActivity(intent);
        });
    }

    private void loadLastMeasurement() {
        new Thread(() -> {
            try {
                Log.d(TAG, "Loading last measurement for user ID: " + userId);
                MeasurementRecord lastMeasurement = databaseHelper.getLatestMeasurement(userId);

                runOnUiThread(() -> {
                    if (lastMeasurement != null) {
                        Log.d(TAG, "Found last measurement: " + lastMeasurement.getBloodPressureString());
                        displayLastMeasurement(lastMeasurement);
                    } else {
                        Log.d(TAG, "No measurements found for user");
                        showNoMeasurements();
                    }
                });
            } catch (Exception e) {
                Log.e(TAG, "Error loading last measurement", e);
                runOnUiThread(() -> showNoMeasurements());
            }
        }).start();
    }

    private void displayLastMeasurement(MeasurementRecord measurement) {
        try {
            cardLastMeasurement.setVisibility(View.VISIBLE);
            layoutNoMeasurements.setVisibility(View.GONE);

            tvLastBP.setText(measurement.getBloodPressureString());
            tvLastClassification.setText(measurement.getClassification());
            tvLastDate.setText(formatDate(measurement.getMeasurementDate()));

            // Set classification color
            try {
                int color = android.graphics.Color.parseColor(measurement.getClassificationColor());
                tvLastClassification.setTextColor(color);
            } catch (Exception e) {
                Log.w(TAG, "Error parsing color, using default", e);
                tvLastClassification.setTextColor(getResources().getColor(android.R.color.black));
            }

            // Update heart rate if available
            if (measurement.getHeartRate() > 0) {
                tvLastMeasurement.setText("Last Measurement • HR: " + (int)measurement.getHeartRate() + " bpm");
            }
        } catch (Exception e) {
            Log.e(TAG, "Error displaying last measurement", e);
            showNoMeasurements();
        }
    }

    private void showNoMeasurements() {
        cardLastMeasurement.setVisibility(View.GONE);
        layoutNoMeasurements.setVisibility(View.VISIBLE);
    }

    private void startMeasurement() {
        if (checkCameraPermission()) {
            Intent intent = new Intent(DashboardActivity.this, PPGMeasurementActivity.class);
            startActivity(intent);
        } else {
            requestCameraPermission();
        }
    }

    private boolean checkCameraPermission() {
        return ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED;
    }

    private void requestCameraPermission() {
        if (ActivityCompat.shouldShowRequestPermissionRationale(this, Manifest.permission.CAMERA)) {
            new AlertDialog.Builder(this)
                    .setTitle("Camera Permission Required")
                    .setMessage("This app needs camera access to measure your blood pressure using PPG signals from your fingertip.")
                    .setPositiveButton("Grant Permission", (dialog, which) -> {
                        ActivityCompat.requestPermissions(this,
                                new String[]{Manifest.permission.CAMERA}, CAMERA_PERMISSION_REQUEST_CODE);
                    })
                    .setNegativeButton("Cancel", null)
                    .show();
        } else {
            ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.CAMERA}, CAMERA_PERMISSION_REQUEST_CODE);
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == CAMERA_PERMISSION_REQUEST_CODE) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                startMeasurement();
            } else {
                new AlertDialog.Builder(this)
                        .setTitle("Permission Denied")
                        .setMessage("Camera permission is required to measure blood pressure. Please grant permission in app settings.")
                        .setPositiveButton("OK", null)
                        .show();
            }
        }
    }

    private String formatDate(long dateTimeMillis) {
        try {
            java.text.SimpleDateFormat sdf = new java.text.SimpleDateFormat("MMM dd, yyyy", java.util.Locale.getDefault());
            return sdf.format(new java.util.Date(dateTimeMillis));
        } catch (Exception e) {
            Log.w(TAG, "Error formatting date", e);
            return "Unknown date";
        }
    }

    private void redirectToLogin() {
        SharedPreferences.Editor editor = sharedPreferences.edit();
        editor.clear();
        editor.apply();

        Intent intent = new Intent(DashboardActivity.this, LoginActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.dashboard_menu, menu);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        int id = item.getItemId();

        if (id == R.id.action_profile) {
            showUserProfile();
            return true;
        } else if (id == R.id.action_settings) {
            // TODO: Open settings activity
            return true;
        } else if (id == R.id.action_logout) {
            showLogoutDialog();
            return true;
        }

        return super.onOptionsItemSelected(item);
    }

    private void showUserProfile() {
        String userEmail = sharedPreferences.getString("userEmail", "");
        long userAge = sharedPreferences.getLong("userAge", 0L);
        String userGender = sharedPreferences.getString("userGender", "");

        String profileMessage = "Name: " + userName + "\n" +
                "Email: " + userEmail + "\n" +
                "Age: " + userAge + "\n" +
                "Gender: " + userGender;

        new AlertDialog.Builder(this)
                .setTitle("User Profile")
                .setMessage(profileMessage)
                .setPositiveButton("OK", null)
                .show();
    }

    private void showLogoutDialog() {
        new AlertDialog.Builder(this)
                .setTitle("Logout")
                .setMessage("Are you sure you want to logout?")
                .setPositiveButton("Logout", (dialog, which) -> logout())
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void logout() {
        SharedPreferences.Editor editor = sharedPreferences.edit();
        editor.clear();
        editor.apply();

        Intent intent = new Intent(DashboardActivity.this, LoginActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();

    }

    @Override
    public void onBackPressed() {
        super.onBackPressed();
        if (!isFinishing()) {  // prevent leaks
            new AlertDialog.Builder(this)
                    .setTitle("Exit App")
                    .setMessage("Are you sure you want to exit?")
                    .setPositiveButton("Exit", (dialog, which) -> finishAffinity())
                    .setNegativeButton("Cancel", null)
                    .show();
        }
    }
}