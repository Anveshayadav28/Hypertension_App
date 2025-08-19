package com.ppgapp.hypertension.adapters;

import android.content.Context;
import android.graphics.Color;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.ImageButton;
import androidx.annotation.NonNull;
import androidx.cardview.widget.CardView;
import androidx.recyclerview.widget.RecyclerView;

import com.ppgapp.hypertension.R;
import com.ppgapp.hypertension.database.MeasurementRecord;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class MeasurementAdapter extends RecyclerView.Adapter<MeasurementAdapter.MeasurementViewHolder> {
    private static final String TAG = "MeasurementAdapter";

    private List<MeasurementRecord> measurements;
    private Context context;
    private SimpleDateFormat dateFormat;
    private SimpleDateFormat timeFormat;
    private OnMeasurementDeleteListener deleteListener; // ✅ Added delete listener

    // ✅ Interface for delete callback
    public interface OnMeasurementDeleteListener {
        void onDeleteMeasurement(MeasurementRecord measurement, int position);
    }

    // ✅ Updated constructor to include delete listener
    public MeasurementAdapter(List<MeasurementRecord> measurements, Context context, OnMeasurementDeleteListener deleteListener) {
        this.measurements = measurements;
        this.context = context;
        this.deleteListener = deleteListener;
        this.dateFormat = new SimpleDateFormat("MMM dd, yyyy", Locale.getDefault());
        this.timeFormat = new SimpleDateFormat("HH:mm", Locale.getDefault());
    }

    // ✅ Backward compatibility constructor
    public MeasurementAdapter(List<MeasurementRecord> measurements, Context context) {
        this(measurements, context, null);
    }

    @NonNull
    @Override
    public MeasurementViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(context).inflate(R.layout.item_measurement, parent, false);
        return new MeasurementViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull MeasurementViewHolder holder, int position) {
        try {
            MeasurementRecord measurement = measurements.get(position);
            holder.bind(measurement, position);
        } catch (Exception e) {
            Log.e(TAG, "Error binding measurement at position " + position, e);
        }
    }

    @Override
    public int getItemCount() {
        return measurements != null ? measurements.size() : 0;
    }

    public class MeasurementViewHolder extends RecyclerView.ViewHolder {
        private CardView cardMeasurement;
        private TextView tvBloodPressure, tvHeartRate, tvClassification;
        private TextView tvDate, tvTime, tvConfidence;
        private View indicatorView;
        private ImageButton btnDelete; // ✅ Added delete button

        public MeasurementViewHolder(@NonNull View itemView) {
            super(itemView);
            try {
                cardMeasurement = itemView.findViewById(R.id.cardMeasurement);
                tvBloodPressure = itemView.findViewById(R.id.tvBloodPressure);
                tvHeartRate = itemView.findViewById(R.id.tvHeartRate);
                tvClassification = itemView.findViewById(R.id.tvClassification);
                tvDate = itemView.findViewById(R.id.tvDate);
                tvTime = itemView.findViewById(R.id.tvTime);
                tvConfidence = itemView.findViewById(R.id.tvConfidence);
                indicatorView = itemView.findViewById(R.id.indicatorView);
                btnDelete = itemView.findViewById(R.id.btnDelete); // ✅ Added delete button
            } catch (Exception e) {
                Log.e(TAG, "Error initializing ViewHolder", e);
            }
        }

        public void bind(MeasurementRecord measurement, int position) {
            if (measurement == null) {
                Log.w(TAG, "Measurement is null");
                return;
            }

            try {
                // Blood pressure
                if (tvBloodPressure != null) {
                    tvBloodPressure.setText(measurement.getBloodPressureString());
                }

                // Heart rate
                if (tvHeartRate != null) {
                    if (measurement.getHeartRate() > 0) {
                        tvHeartRate.setText(String.format("%.0f bpm", measurement.getHeartRate()));
                        tvHeartRate.setVisibility(View.VISIBLE);
                    } else {
                        tvHeartRate.setVisibility(View.GONE);
                    }
                }

                // Classification
                if (tvClassification != null) {
                    String classification = measurement.getClassification();
                    if (classification != null && !classification.isEmpty()) {
                        tvClassification.setText(classification);

                        try {
                            int classificationColor = Color.parseColor(measurement.getClassificationColor());
                            tvClassification.setTextColor(classificationColor);

                            // Set indicator color
                            if (indicatorView != null) {
                                indicatorView.setBackgroundColor(classificationColor);
                            }

                            // Set card appearance
                            setCardAppearance(classificationColor);
                        } catch (Exception e) {
                            Log.w(TAG, "Error parsing classification color", e);
                            // Use default color
                            tvClassification.setTextColor(Color.BLACK);
                            if (indicatorView != null) {
                                indicatorView.setBackgroundColor(Color.GRAY);
                            }
                        }
                    }
                }

                // Date and time - Fixed to use measurementDate as timestamp
                try {
                    long measurementTime = measurement.getMeasurementDate();
                    Date measurementDate = new Date(measurementTime);

                    if (tvDate != null) {
                        tvDate.setText(dateFormat.format(measurementDate));
                    }
                    if (tvTime != null) {
                        tvTime.setText(timeFormat.format(measurementDate));
                    }
                } catch (Exception e) {
                    Log.w(TAG, "Error formatting date", e);
                    if (tvDate != null) {
                        tvDate.setText("Unknown date");
                    }
                    if (tvTime != null) {
                        tvTime.setText("");
                    }
                }

                // Confidence
                if (tvConfidence != null) {
                    if (measurement.getConfidence() > 0) {
                        tvConfidence.setText(String.format("%.0f%% confidence", measurement.getConfidence() * 100));
                        tvConfidence.setVisibility(View.VISIBLE);
                    } else {
                        tvConfidence.setVisibility(View.GONE);
                    }
                }

                // ✅ Delete button functionality
                if (btnDelete != null) {
                    if (deleteListener != null) {
                        btnDelete.setVisibility(View.VISIBLE);
                        btnDelete.setOnClickListener(v -> {
                            deleteListener.onDeleteMeasurement(measurement, position);
                        });
                    } else {
                        btnDelete.setVisibility(View.GONE);
                    }
                }

                // Add click listener for detailed view
                if (cardMeasurement != null) {
                    cardMeasurement.setOnClickListener(v -> {
                        showMeasurementDetails(measurement);
                    });
                }

            } catch (Exception e) {
                Log.e(TAG, "Error binding measurement data", e);
            }
        }

        private void setCardAppearance(int color) {
            try {
                if (cardMeasurement != null) {
                    // Set a very subtle background tint
                    int alpha = 15; // Very low alpha for subtle effect
                    int backgroundColor = Color.argb(alpha,
                            Color.red(color),
                            Color.green(color),
                            Color.blue(color));
                    cardMeasurement.setCardBackgroundColor(backgroundColor);
                }
            } catch (Exception e) {
                Log.w(TAG, "Error setting card appearance", e);
            }
        }

        private void showMeasurementDetails(MeasurementRecord measurement) {
            try {
                // Create a detailed dialog
                String details = String.format(
                        "Blood Pressure: %s\n" +
                                "Heart Rate: %.0f bpm\n" +
                                "Classification: %s\n" +
                                "Risk Level: %s\n" +
                                "Confidence: %.0f%%\n" +
                                "Date: %s",
                        measurement.getBloodPressureString(),
                        measurement.getHeartRate(),
                        measurement.getClassification(),
                        measurement.getRiskLevel(),
                        measurement.getConfidence() * 100,
                        measurement.getMeasurementDateString()
                );

                new androidx.appcompat.app.AlertDialog.Builder(context)
                        .setTitle("Measurement Details")
                        .setMessage(details)
                        .setPositiveButton("OK", null)
                        .setNeutralButton("Share", (dialog, which) -> {
                            // TODO: Implement sharing functionality
                            android.widget.Toast.makeText(context, "Share functionality coming soon!", android.widget.Toast.LENGTH_SHORT).show();
                        })
                        .show();
            } catch (Exception e) {
                Log.e(TAG, "Error showing measurement details", e);
                android.widget.Toast.makeText(context, "Error displaying details", android.widget.Toast.LENGTH_SHORT).show();
            }
        }
    }

    public void updateMeasurements(List<MeasurementRecord> newMeasurements) {
        try {
            if (this.measurements != null) {
                this.measurements.clear();
                if (newMeasurements != null) {
                    this.measurements.addAll(newMeasurements);
                }
                notifyDataSetChanged();
            }
        } catch (Exception e) {
            Log.e(TAG, "Error updating measurements", e);
        }
    }

    public void addMeasurement(MeasurementRecord measurement) {
        try {
            if (measurements != null && measurement != null) {
                measurements.add(0, measurement); // Add at the beginning (most recent first)
                notifyItemInserted(0);
            }
        } catch (Exception e) {
            Log.e(TAG, "Error adding measurement", e);
        }
    }

    public void removeMeasurement(int position) {
        try {
            if (measurements != null && position >= 0 && position < measurements.size()) {
                measurements.remove(position);
                notifyItemRemoved(position);
            }
        } catch (Exception e) {
            Log.e(TAG, "Error removing measurement", e);
        }
    }
}