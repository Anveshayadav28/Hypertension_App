package com.ppgapp.hypertension.activities;

import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;
import androidx.cardview.widget.CardView;

import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.view.View;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import com.ppgapp.hypertension.R;
import com.ppgapp.hypertension.database.DatabaseHelper;
import com.ppgapp.hypertension.database.MeasurementRecord;
import com.ppgapp.hypertension.models.ClassificationResult;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class ResultsActivity extends AppCompatActivity {
    private TextView tvBloodPressure, tvHeartRate, tvClassification, tvConfidence;
    private TextView tvRiskLevel, tvRecommendation, tvTimestamp;
    private CardView cardResults;
    private ProgressBar progressBarConfidence;
    private Button btnSaveResult, btnNewMeasurement, btnViewHistory;

    private ClassificationResult result;
    private DatabaseHelper databaseHelper;
    private long userId; // ✅ Changed to long to match other activities
    private boolean resultSaved = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_results);

        initViews();
        loadResultData();
        setupClickListeners();
        setupBackPressHandler();
        styleButtons(); // ✅ Added button styling
    }

    private void initViews() {
        tvBloodPressure = findViewById(R.id.tvBloodPressure);
        tvHeartRate = findViewById(R.id.tvHeartRate);
        tvClassification = findViewById(R.id.tvClassification);
        tvConfidence = findViewById(R.id.tvConfidence);
        tvRiskLevel = findViewById(R.id.tvRiskLevel);
        tvRecommendation = findViewById(R.id.tvRecommendation);
        tvTimestamp = findViewById(R.id.tvTimestamp);
        cardResults = findViewById(R.id.cardResults);
        progressBarConfidence = findViewById(R.id.progressBarConfidence);
        btnSaveResult = findViewById(R.id.btnSaveResult);
        btnNewMeasurement = findViewById(R.id.btnNewMeasurement);
        btnViewHistory = findViewById(R.id.btnViewHistory);

        databaseHelper = new DatabaseHelper(this);
    }

    // ✅ Added method to style buttons with better padding and appearance
    private void styleButtons() {
        try {
            // Style New Measurement button with better padding
            if (btnNewMeasurement != null) {
                btnNewMeasurement.setPadding(32, 24, 32, 24); // left, top, right, bottom in dp
                btnNewMeasurement.setMinHeight(120); // Minimum height in pixels
                btnNewMeasurement.setTextSize(16); // Text size
            }

            // Style other buttons consistently
            if (btnSaveResult != null) {
                btnSaveResult.setPadding(32, 24, 32, 24);
                btnSaveResult.setMinHeight(120);
                btnSaveResult.setTextSize(16);
            }

            if (btnViewHistory != null) {
                btnViewHistory.setPadding(32, 24, 32, 24);
                btnViewHistory.setMinHeight(120);
                btnViewHistory.setTextSize(16);
            }
        } catch (Exception e) {
            android.util.Log.e("ResultsActivity", "Error styling buttons", e);
        }
    }

    private void loadResultData() {
        Intent intent = getIntent();

        float systolic = intent.getFloatExtra("systolic", 0);
        float diastolic = intent.getFloatExtra("diastolic", 0);
        float heartRate = intent.getFloatExtra("heartRate", 0);
        String classification = intent.getStringExtra("classification");
        float confidence = intent.getFloatExtra("confidence", 0);

        // ✅ Fixed: Get userId as long, with fallback to int for backward compatibility
        userId = intent.getLongExtra("userId", -1L);
        if (userId == -1L) {
            // Fallback to int if passed as int
            int userIdInt = intent.getIntExtra("userId", -1);
            userId = userIdInt == -1 ? -1L : (long) userIdInt;
        }

        if (systolic == 0 || diastolic == 0 || classification == null) {
            Toast.makeText(this, "Error loading results", Toast.LENGTH_LONG).show();
            finish();
            return;
        }

        result = new ClassificationResult(systolic, diastolic, heartRate, classification, confidence);
        displayResults();
    }

    private void displayResults() {
        tvBloodPressure.setText(result.getBloodPressureString());
        tvHeartRate.setText(String.format("%.0f bpm", result.getHeartRate()));

        tvClassification.setText(result.getClassification());
        int classificationColor = Color.parseColor(result.getClassificationColor());
        tvClassification.setTextColor(classificationColor);

        int confidencePercent = (int) (result.getConfidence() * 100);
        tvConfidence.setText(String.format("%d%% Confidence", confidencePercent));
        progressBarConfidence.setProgress(confidencePercent);

        tvRiskLevel.setText(result.getRiskLevel());
        tvRiskLevel.setTextColor(classificationColor);

        tvRecommendation.setText(result.getRecommendation());

        SimpleDateFormat sdf = new SimpleDateFormat("MMM dd, yyyy 'at' HH:mm", Locale.getDefault());
        tvTimestamp.setText("Measured on " + sdf.format(new Date(result.getTimestamp())));

        setCardAppearance(classificationColor);

        if (result.isHighRisk()) {
            showHighRiskAlert();
        }
    }

    private void setCardAppearance(int color) {
        int alpha = 30;
        int backgroundColor = Color.argb(alpha,
                Color.red(color),
                Color.green(color),
                Color.blue(color));
        cardResults.setCardBackgroundColor(backgroundColor);
    }

    private void showHighRiskAlert() {
        new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle("⚠️ High Blood Pressure Detected")
                .setMessage("Your measurement indicates high blood pressure. This app is for informational purposes only and should not replace professional medical advice. Please consult with a healthcare provider.")
                .setPositiveButton("I Understand", null)
                .setIcon(android.R.drawable.ic_dialog_alert)
                .show();
    }

    private void setupClickListeners() {
        btnSaveResult.setOnClickListener(v -> saveResult());
        btnNewMeasurement.setOnClickListener(v -> startNewMeasurement());
        btnViewHistory.setOnClickListener(v -> viewHistory());
    }

    private void saveResult() {
        if (resultSaved) {
            Toast.makeText(this, "Result already saved", Toast.LENGTH_SHORT).show();
            return;
        }

        // ✅ Fixed: Get userId as long from SharedPreferences
        if (userId == -1L) {
            SharedPreferences prefs = getSharedPreferences("PPGAppPrefs", MODE_PRIVATE);
            userId = prefs.getLong("userId", -1L);
        }

        if (userId == -1L) {
            Toast.makeText(this, "Error: User not found", Toast.LENGTH_LONG).show();
            return;
        }

        btnSaveResult.setEnabled(false);
        btnSaveResult.setText("Saving...");

        new Thread(() -> {
            try {
                MeasurementRecord record = new MeasurementRecord(
                        userId,
                        result.getSystolic(),
                        result.getDiastolic(),
                        result.getHeartRate(),
                        result.getClassification(),
                        result.getConfidence(),
                        "" // keep features JSON empty if not available
                );

                long recordId = databaseHelper.addMeasurement(record);

                runOnUiThread(() -> {
                    if (recordId > 0) {
                        resultSaved = true;
                        btnSaveResult.setText("✓ Saved");
                        btnSaveResult.setEnabled(false);
                        Toast.makeText(ResultsActivity.this, "Result saved successfully!", Toast.LENGTH_SHORT).show();

                        // ✅ Navigate to Dashboard after save
                        navigateToDashboard();
                    } else {
                        btnSaveResult.setText("Save Result");
                        btnSaveResult.setEnabled(true);
                        Toast.makeText(ResultsActivity.this, "Failed to save result", Toast.LENGTH_LONG).show();
                    }
                });

            } catch (Exception e) {
                runOnUiThread(() -> {
                    btnSaveResult.setText("Save Result");
                    btnSaveResult.setEnabled(true);
                    Toast.makeText(ResultsActivity.this, "Error saving result: " + e.getMessage(), Toast.LENGTH_LONG).show();
                });
            }
        }).start();
    }

    private void startNewMeasurement() {
        Intent intent = new Intent(this, PPGMeasurementActivity.class);
        startActivity(intent);
        finish();
    }

    private void viewHistory() {
        Intent intent = new Intent(this, HistoryActivity.class);
        startActivity(intent);
    }

    private void setupBackPressHandler() {
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (!resultSaved) {
                    new androidx.appcompat.app.AlertDialog.Builder(ResultsActivity.this)
                            .setTitle("Save Result?")
                            .setMessage("Do you want to save this measurement result before leaving?")
                            .setPositiveButton("Save & Exit", (dialog, which) -> {
                                saveResult();
                                new Handler().postDelayed(() -> {
                                    if (isEnabled()) {
                                        setEnabled(false);
                                        ResultsActivity.super.onBackPressed();
                                    }
                                }, 1000);
                            })
                            .setNegativeButton("Exit Without Saving", (dialog, which) -> {
                                if (isEnabled()) {
                                    setEnabled(false);
                                    ResultsActivity.super.onBackPressed();
                                }
                            })
                            .setNeutralButton("Cancel", null)
                            .show();
                } else {
                    if (isEnabled()) {
                        setEnabled(false);
                        ResultsActivity.super.onBackPressed();
                    }
                }
            }
        });
    }

    private void navigateToDashboard() {
        Intent intent = new Intent(this, DashboardActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        startActivity(intent);
        finish();
    }
}