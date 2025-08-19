package com.ppgapp.hypertension.activities;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AlertDialog;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.TextView;
import android.widget.ProgressBar;
import android.widget.Toast;

import com.ppgapp.hypertension.R;
import com.ppgapp.hypertension.database.DatabaseHelper;
import com.ppgapp.hypertension.database.MeasurementRecord;

import java.util.ArrayList;
import java.util.List;
import com.ppgapp.hypertension.adapters.MeasurementAdapter;
import android.widget.LinearLayout;

public class HistoryActivity extends AppCompatActivity implements MeasurementAdapter.OnMeasurementDeleteListener {
    private static final String TAG = "HistoryActivity";

    private RecyclerView recyclerViewHistory;
    private LinearLayout tvNoHistory;              // container layout
    private TextView tvNoHistoryMessage;
    private TextView tvUserName;      // message inside the container
    private TextView tvHistoryCount;
    private ProgressBar progressBar;

    private DatabaseHelper databaseHelper;
    private MeasurementAdapter adapter;
    private List<MeasurementRecord> measurements;
    private SharedPreferences sharedPreferences;
    private long userId; // Changed to long to match database

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_history);

        initViews();
        setupRecyclerView();
        loadUserHistory();
    }

    private void initViews() {
        try {
            recyclerViewHistory = findViewById(R.id.recyclerViewHistory);
            tvNoHistory = findViewById(R.id.tvNoHistory);
            tvNoHistoryMessage = findViewById(R.id.tvNoHistoryMessage);
            tvHistoryCount = findViewById(R.id.tvHistoryCount);
            tvUserName = findViewById(R.id.tvUserName);
            progressBar = findViewById(R.id.progressBar);

            databaseHelper = new DatabaseHelper(this);
            sharedPreferences = getSharedPreferences("PPGAppPrefs", MODE_PRIVATE);

            // ✅ Get userId as long (matches database schema)
            userId = sharedPreferences.getLong("userId", -1L);
            String userName = sharedPreferences.getString("userName", "User");

            Log.d(TAG, "=== HistoryActivity Init ===");
            Log.d(TAG, "User ID from SharedPreferences: " + userId);
            Log.d(TAG, "User Name: " + userName);

            // ✅ Validate userId
            if (userId == -1L) {
                Log.e(TAG, "Invalid userId found in SharedPreferences!");
                // Try to debug what's actually stored
                debugSharedPreferences();
            }

            // Fixed: Use tvUserName instead of tvNoHistoryMessage for title
            if (tvUserName != null) {
                tvUserName.setText(userName + "'s Measurement History");
            }

            // Setup toolbar
            if (getSupportActionBar() != null) {
                getSupportActionBar().setDisplayHomeAsUpEnabled(true);
                getSupportActionBar().setTitle("Measurement History");
            }
        } catch (Exception e) {
            Log.e(TAG, "Error in initViews", e);
            // Handle gracefully - show error message
            if (tvNoHistoryMessage != null) {
                tvNoHistoryMessage.setText("Error initializing view");
            }
        }
    }

    private void debugSharedPreferences() {
        try {
            Log.d(TAG, "=== SharedPreferences Debug ===");
            // Check if userId exists as int instead
            int userIdInt = sharedPreferences.getInt("userId", -1);
            Log.d(TAG, "UserId as int: " + userIdInt);

            // Check all keys in SharedPreferences
            Log.d(TAG, "All SharedPreferences keys:");
            for (String key : sharedPreferences.getAll().keySet()) {
                Object value = sharedPreferences.getAll().get(key);
                Log.d(TAG, "Key: " + key + ", Value: " + value + ", Type: " + (value != null ? value.getClass().getSimpleName() : "null"));
            }

            // If userId was stored as int, convert it
            if (userIdInt != -1 && userId == -1L) {
                userId = (long) userIdInt;
                Log.d(TAG, "Converted int userId to long: " + userId);

                // Optionally, update SharedPreferences to store as long
                SharedPreferences.Editor editor = sharedPreferences.edit();
                editor.putLong("userId", userId);
                editor.apply();
                Log.d(TAG, "Updated SharedPreferences to store userId as long");
            }
        } catch (Exception e) {
            Log.e(TAG, "Error in debugSharedPreferences", e);
        }
    }

    private void setupRecyclerView() {
        try {
            measurements = new ArrayList<>();
            // ✅ Use the original constructor for now to avoid compilation errors
            adapter = new MeasurementAdapter(measurements, this);

            if (recyclerViewHistory != null) {
                recyclerViewHistory.setLayoutManager(new LinearLayoutManager(this));
                recyclerViewHistory.setAdapter(adapter);
                Log.d(TAG, "RecyclerView setup completed");
            } else {
                Log.e(TAG, "recyclerViewHistory is null!");
            }
        } catch (Exception e) {
            Log.e(TAG, "Error setting up RecyclerView", e);
        }
    }

    private void loadUserHistory() {
        Log.d(TAG, "=== loadUserHistory() called ===");

        if (userId == -1L) {
            Log.w(TAG, "Invalid user ID, cannot load history");
            showNoHistory();
            return;
        }

        Log.d(TAG, "Loading history for userId: " + userId);
        showLoading(true);

        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    Log.d(TAG, "Background thread: Loading measurements for user ID: " + userId);

                    List<MeasurementRecord> userMeasurements = databaseHelper.getUserMeasurements(userId);
                    Log.d(TAG, "Background thread: Found " + (userMeasurements != null ? userMeasurements.size() : "null") + " measurements");

                    if (userMeasurements != null) {
                        for (int i = 0; i < Math.min(userMeasurements.size(), 3); i++) {
                            MeasurementRecord record = userMeasurements.get(i);
                            Log.d(TAG, "Measurement " + i + ": " + record.getBloodPressureString() +
                                    " - " + record.getClassification() + " (userId: " + record.getUserId() + ")");
                        }
                    }

                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            showLoading(false);

                            if (userMeasurements == null || userMeasurements.isEmpty()) {
                                Log.d(TAG, "UI thread: No measurements found, showing no history");
                                showNoHistory();
                            } else {
                                Log.d(TAG, "UI thread: Showing " + userMeasurements.size() + " measurements");
                                showHistory(userMeasurements);
                            }
                        }
                    });

                } catch (Exception e) {
                    Log.e(TAG, "Error loading user history", e);
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            showLoading(false);
                            showError();
                        }
                    });
                }
            }
        }).start();
    }

    private void showLoading(boolean show) {
        try {
            Log.d(TAG, "showLoading: " + show);
            if (progressBar != null) {
                progressBar.setVisibility(show ? View.VISIBLE : View.GONE);
            }
            if (recyclerViewHistory != null) {
                recyclerViewHistory.setVisibility(show ? View.GONE : View.VISIBLE);
            }
            if (tvNoHistory != null) {
                tvNoHistory.setVisibility(View.GONE);
            }
        } catch (Exception e) {
            Log.e(TAG, "Error in showLoading", e);
        }
    }

    private void showHistory(List<MeasurementRecord> userMeasurements) {
        try {
            Log.d(TAG, "showHistory: Displaying " + userMeasurements.size() + " measurements");

            measurements.clear();
            measurements.addAll(userMeasurements);

            if (adapter != null) {
                adapter.notifyDataSetChanged();
                Log.d(TAG, "Adapter notified of data change");
            } else {
                Log.e(TAG, "Adapter is null!");
            }

            if (recyclerViewHistory != null) {
                recyclerViewHistory.setVisibility(View.VISIBLE);
            }
            if (tvNoHistory != null) {
                tvNoHistory.setVisibility(View.GONE);
            }

            // Update count
            if (tvHistoryCount != null) {
                tvHistoryCount.setText(String.format("%d measurements", measurements.size()));
                tvHistoryCount.setVisibility(View.VISIBLE);
            }

            Log.d(TAG, "Successfully displayed " + measurements.size() + " measurements");
        } catch (Exception e) {
            Log.e(TAG, "Error in showHistory", e);
            showError();
        }
    }

    private void showNoHistory() {
        try {
            Log.d(TAG, "showNoHistory: Displaying no history message");
            if (recyclerViewHistory != null) {
                recyclerViewHistory.setVisibility(View.GONE);
            }
            if (tvNoHistory != null) {
                tvNoHistory.setVisibility(View.VISIBLE);
            }
            if (tvHistoryCount != null) {
                tvHistoryCount.setVisibility(View.GONE);
            }
            Log.d(TAG, "Showing no history message");
        } catch (Exception e) {
            Log.e(TAG, "Error in showNoHistory", e);
        }
    }

    private void showError() {
        try {
            Log.d(TAG, "showError: Displaying error message");
            if (recyclerViewHistory != null) {
                recyclerViewHistory.setVisibility(View.GONE);
            }
            if (tvNoHistoryMessage != null) {
                tvNoHistoryMessage.setText("Error loading measurement history");
            }
            if (tvNoHistory != null) {
                tvNoHistory.setVisibility(View.VISIBLE);
            }
            if (tvHistoryCount != null) {
                tvHistoryCount.setVisibility(View.GONE);
            }
            Log.e(TAG, "Showing error message");
        } catch (Exception e) {
            Log.e(TAG, "Error in showError", e);
        }
    }

    // ✅ Implementation of delete listener interface
    @Override
    public void onDeleteMeasurement(MeasurementRecord measurement, int position) {
        new AlertDialog.Builder(this)
                .setTitle("Delete Measurement")
                .setMessage("Are you sure you want to delete this measurement?\n\n" +
                        "Blood Pressure: " + measurement.getBloodPressureString() + "\n" +
                        "Date: " + measurement.getMeasurementDateString())
                .setPositiveButton("Delete", (dialog, which) -> {
                    deleteMeasurement(measurement, position);
                })
                .setNegativeButton("Cancel", null)
                .setIcon(android.R.drawable.ic_dialog_alert)
                .show();
    }

    private void deleteMeasurement(MeasurementRecord measurement, int position) {
        new Thread(() -> {
            try {
                boolean deleted = databaseHelper.deleteMeasurement(measurement.getId());

                runOnUiThread(() -> {
                    if (deleted) {
                        // Remove from list and update adapter
                        measurements.remove(position);
                        adapter.notifyItemRemoved(position);

                        // Update count
                        if (tvHistoryCount != null) {
                            tvHistoryCount.setText(String.format("%d measurements", measurements.size()));
                        }

                        // Show no history if list is empty
                        if (measurements.isEmpty()) {
                            showNoHistory();
                        }

                        Toast.makeText(this, "Measurement deleted successfully", Toast.LENGTH_SHORT).show();
                        Log.d(TAG, "Measurement deleted successfully");
                    } else {
                        Toast.makeText(this, "Failed to delete measurement", Toast.LENGTH_SHORT).show();
                        Log.e(TAG, "Failed to delete measurement");
                    }
                });
            } catch (Exception e) {
                Log.e(TAG, "Error deleting measurement", e);
                runOnUiThread(() -> {
                    Toast.makeText(this, "Error deleting measurement", Toast.LENGTH_SHORT).show();
                });
            }
        }).start();
    }

    @Override
    public boolean onSupportNavigateUp() {
        onBackPressed();
        return true;
    }

    @Override
    protected void onResume() {
        super.onResume();
        Log.d(TAG, "onResume: Refreshing data");
        // Refresh data when returning to this activity
        loadUserHistory();
    }
}