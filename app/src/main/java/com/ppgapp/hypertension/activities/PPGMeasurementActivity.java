package com.ppgapp.hypertension.activities;

import androidx.annotation.OptIn;
import androidx.appcompat.app.AppCompatActivity;
import androidx.camera.core.Camera;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.ExperimentalGetImage;
import androidx.camera.core.ImageAnalysis;
import androidx.camera.core.Preview;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.view.PreviewView;
import androidx.core.content.ContextCompat;

import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.ImageFormat;
import android.graphics.Rect;
import android.graphics.YuvImage;
import android.hardware.camera2.CameraAccessException;
import android.hardware.camera2.CameraManager;
import android.media.Image;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.os.Handler;
import android.util.Log;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import com.google.common.util.concurrent.ListenableFuture;
import com.ppgapp.hypertension.R;
import com.ppgapp.hypertension.ml.PPGProcessor;
import com.ppgapp.hypertension.ml.FeatureExtractor;
import com.ppgapp.hypertension.ml.HypertensionClassifier;
import com.ppgapp.hypertension.utils.PPGSignalView;
import com.ppgapp.hypertension.models.ClassificationResult;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class PPGMeasurementActivity extends AppCompatActivity {
    private static final String TAG = "PPGMeasurement";
    private static final int MEASUREMENT_DURATION = 60000; // 60 seconds
    private static final float FINGER_DETECTION_THRESHOLD = 80.0f; // Adjusted threshold
    private static final int MIN_SIGNAL_LENGTH = 600; // Reduced minimum (20 seconds at 30fps)
    private static final int STABLE_FRAMES_REQUIRED = 10; // Reduced stabilization time

    private PreviewView previewView;
    private PPGSignalView ppgSignalView;
    private TextView tvInstructions, tvTimer, tvHeartRate, tvStatus;
    private Button btnStartStop, btnCancel;
    private ProgressBar progressBar;

    private ProcessCameraProvider cameraProvider;
    private Camera camera;
    private ImageAnalysis imageAnalysis;
    private ExecutorService cameraExecutor;
    private CameraManager cameraManager;
    private String cameraId;

    private PPGProcessor ppgProcessor;
    private FeatureExtractor featureExtractor;
    private HypertensionClassifier classifier;

    private List<Float> ppgSignal;
    private List<Float> rawGreenValues; // Store raw values for debugging
    private List<Float> heartRateData;
    private boolean isMeasuring = false;
    private boolean fingerDetected = false;
    private long measurementStartTime;
    private CountDownTimer measurementTimer;
    private Handler uiHandler;

    private SharedPreferences sharedPreferences;
    private long userId;

    // Signal processing variables
    private int frameCount = 0;
    private int stableFrameCount = 0;
    private float lastValidSignal = 0;
    private boolean flashEnabled = false;
    private float baselineGreen = 0; // For baseline subtraction
    private List<Float> baselineBuffer; // For calculating baseline
    private boolean baselineEstablished = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_ppg_measurement);

        initViews();
        initCamera();
        initMLComponents();
        setupClickListeners();

        sharedPreferences = getSharedPreferences("PPGAppPrefs", MODE_PRIVATE);
        try {
            userId = sharedPreferences.getLong("userId", -1L);
        } catch (ClassCastException e) {
            userId = sharedPreferences.getInt("userId", -1);
        }
    }

    private void initViews() {
        previewView = findViewById(R.id.previewView);
        ppgSignalView = findViewById(R.id.ppgSignalView);
        tvInstructions = findViewById(R.id.tvInstructions);
        tvTimer = findViewById(R.id.tvTimer);
        tvHeartRate = findViewById(R.id.tvHeartRate);
        tvStatus = findViewById(R.id.tvStatus);
        btnStartStop = findViewById(R.id.btnStartStop);
        btnCancel = findViewById(R.id.btnCancel);
        progressBar = findViewById(R.id.progressBar);

        uiHandler = new Handler();
        ppgSignal = new ArrayList<>();
        rawGreenValues = new ArrayList<>();
        heartRateData = new ArrayList<>();
        baselineBuffer = new ArrayList<>();

        updateUI(MeasurementState.READY);
    }

    private void initCamera() {
        cameraExecutor = Executors.newSingleThreadExecutor();
        cameraManager = (CameraManager) getSystemService(CAMERA_SERVICE);

        try {
            for (String id : cameraManager.getCameraIdList()) {
                if (cameraManager.getCameraCharacteristics(id)
                        .get(android.hardware.camera2.CameraCharacteristics.LENS_FACING) ==
                        android.hardware.camera2.CameraCharacteristics.LENS_FACING_BACK) {
                    cameraId = id;
                    break;
                }
            }
        } catch (CameraAccessException e) {
            Log.e(TAG, "Camera access exception", e);
        }

        startCamera();
    }

    private void startCamera() {
        ListenableFuture<ProcessCameraProvider> cameraProviderFuture =
                ProcessCameraProvider.getInstance(this);

        cameraProviderFuture.addListener(() -> {
            try {
                cameraProvider = cameraProviderFuture.get();
                bindPreview(cameraProvider);
            } catch (ExecutionException | InterruptedException e) {
                Log.e(TAG, "Camera initialization failed", e);
            }
        }, ContextCompat.getMainExecutor(this));
    }

    private void bindPreview(ProcessCameraProvider cameraProvider) {
        Preview preview = new Preview.Builder().build();
        preview.setSurfaceProvider(previewView.getSurfaceProvider());

        CameraSelector cameraSelector = new CameraSelector.Builder()
                .requireLensFacing(CameraSelector.LENS_FACING_BACK)
                .build();

        imageAnalysis = new ImageAnalysis.Builder()
                .setTargetResolution(new android.util.Size(320, 240)) // Lower resolution for better performance
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build();

        imageAnalysis.setAnalyzer(cameraExecutor, new PPGImageAnalyzer());

        try {
            cameraProvider.unbindAll();
            camera = cameraProvider.bindToLifecycle(this, cameraSelector, preview, imageAnalysis);
        } catch (Exception e) {
            Log.e(TAG, "Camera binding failed", e);
        }
    }

    private void initMLComponents() {
        ppgProcessor = new PPGProcessor();
        featureExtractor = new FeatureExtractor();
        classifier = new HypertensionClassifier(this);
    }

    private void setupClickListeners() {
        btnStartStop.setOnClickListener(v -> {
            if (!isMeasuring) {
                startMeasurement();
            } else {
                stopMeasurement();
            }
        });

        btnCancel.setOnClickListener(v -> {
            if (isMeasuring) {
                stopMeasurement();
            }
            finish();
        });
    }

    private void startMeasurement() {
        Log.d(TAG, "Starting measurement process...");

        // Reset all variables
        isMeasuring = false; // Don't start measuring until flash is ready
        measurementStartTime = System.currentTimeMillis();
        ppgSignal.clear();
        rawGreenValues.clear();
        heartRateData.clear();
        baselineBuffer.clear();
        frameCount = 0;
        stableFrameCount = 0;
        baselineGreen = 0;
        baselineEstablished = false;

        // Clear the signal view
        if (ppgSignalView != null) {
            ppgSignalView.clearSignal();
        }

        // Turn on flash first
        if (!turnOnFlash()) {
            Toast.makeText(this, "Failed to turn on flash", Toast.LENGTH_SHORT).show();
            return;
        }

        updateUI(MeasurementState.MEASURING);

        // Wait for flash to stabilize, then start measuring
        new Handler().postDelayed(() -> {
            isMeasuring = true; // Now start measuring
            Log.d(TAG, "Flash stabilized, starting measurement");
            startMeasurementTimer();
        }, 1500); // 1.5 second delay for flash stabilization
    }

    private void stopMeasurement() {
        Log.d(TAG, "Stopping measurement...");
        isMeasuring = false;
        turnOffFlash();

        if (measurementTimer != null) {
            measurementTimer.cancel();
        }

        Log.d(TAG, "Stopping measurement - signal size: " + ppgSignal.size());
        Log.d(TAG, "Raw green values collected: " + rawGreenValues.size());

        if (ppgSignal.size() >= MIN_SIGNAL_LENGTH) {
            processMeasurement();
        } else {
            updateUI(MeasurementState.READY);
            String message = "Measurement too short (" + ppgSignal.size() + " samples). Need at least " + MIN_SIGNAL_LENGTH + " samples.\n\n";
            message += "Tips:\n• Keep your finger completely over the camera\n• Don't press too hard\n• Stay very still\n• Ensure good lighting";
            Toast.makeText(this, message, Toast.LENGTH_LONG).show();
        }
    }

    private void startMeasurementTimer() {
        measurementTimer = new CountDownTimer(MEASUREMENT_DURATION, 100) {
            @Override
            public void onTick(long millisUntilFinished) {
                int secondsRemaining = (int) (millisUntilFinished / 1000);
                tvTimer.setText(String.format("%02d:%02d", secondsRemaining / 60, secondsRemaining % 60));

                int progress = (int) ((MEASUREMENT_DURATION - millisUntilFinished) * 100 / MEASUREMENT_DURATION);
                progressBar.setProgress(progress);
            }

            @Override
            public void onFinish() {
                stopMeasurement();
            }
        };
        measurementTimer.start();
    }

    private void processMeasurement() {
        updateUI(MeasurementState.PROCESSING);

        new Thread(() -> {
            try {
                Log.d(TAG, "Processing signal of size: " + ppgSignal.size());
                List<Float> filteredSignal = ppgProcessor.filterSignal(ppgSignal);
                Log.d(TAG, "Filtered signal size: " + filteredSignal.size());

                float[] features = featureExtractor.extractFeatures(filteredSignal);
                Log.d(TAG, "Extracted features: " + java.util.Arrays.toString(features));

                ClassificationResult result = classifier.classify(features);
                Log.d(TAG, "Classification result: " + result.getClassification());

                runOnUiThread(() -> showResults(result));

            } catch (Exception e) {
                Log.e(TAG, "Error processing measurement", e);
                runOnUiThread(() -> {
                    updateUI(MeasurementState.READY);
                    Toast.makeText(PPGMeasurementActivity.this, "Error processing measurement: " + e.getMessage(), Toast.LENGTH_LONG).show();
                });
            }
        }).start();
    }

    private void showResults(ClassificationResult result) {
        Intent intent = new Intent(this, ResultsActivity.class);
        intent.putExtra("systolic", result.getSystolic());
        intent.putExtra("diastolic", result.getDiastolic());
        intent.putExtra("heartRate", result.getHeartRate());
        intent.putExtra("classification", result.getClassification());
        intent.putExtra("confidence", result.getConfidence());
        intent.putExtra("userId", userId);

        startActivity(intent);
        finish();
    }

    private boolean turnOnFlash() {
        try {
            if (camera != null && camera.getCameraControl() != null) {
                camera.getCameraControl().enableTorch(true);
                flashEnabled = true;
                Log.d(TAG, "Flash turned on successfully");
                return true;
            }
        } catch (Exception e) {
            Log.e(TAG, "Error turning on flash", e);
        }
        flashEnabled = false;
        return false;
    }

    private void turnOffFlash() {
        try {
            if (camera != null && camera.getCameraControl() != null) {
                camera.getCameraControl().enableTorch(false);
                flashEnabled = false;
                Log.d(TAG, "Flash turned off");
            }
        } catch (Exception e) {
            Log.e(TAG, "Error turning off flash", e);
        }
    }

    private void updateUI(MeasurementState state) {
        switch (state) {
            case READY:
                tvInstructions.setText("1. Place your fingertip gently over the back camera\n2. Press Start Measurement\n3. Keep very still during measurement");
                tvStatus.setText("Ready to measure");
                tvTimer.setText("01:00");
                tvHeartRate.setText("HR: -- bpm");
                btnStartStop.setText("Start Measurement");
                btnStartStop.setEnabled(true);
                progressBar.setProgress(0);
                if (ppgSignalView != null) {
                    ppgSignalView.clearSignal();
                }
                break;

            case MEASURING:
                tvInstructions.setText("Keep your finger VERY still on the camera. Flash is ON. Don't move!");
                tvStatus.setText("Preparing to measure...");
                btnStartStop.setText("Stop");
                btnStartStop.setEnabled(true);
                break;

            case PROCESSING:
                tvInstructions.setText("Processing your measurement...");
                tvStatus.setText("Analyzing PPG signal");
                btnStartStop.setEnabled(false);
                break;
        }
    }

    private enum MeasurementState {
        READY, MEASURING, PROCESSING
    }

    private class PPGImageAnalyzer implements ImageAnalysis.Analyzer {
        @Override
        public void analyze(androidx.camera.core.ImageProxy imageProxy) {
            try {
                // Only process if we're actively measuring
                if (!isMeasuring) {
                    imageProxy.close();
                    return;
                }

                frameCount++;

                // Extract green channel value
                float rawGreenValue = extractGreenChannelImproved(imageProxy);

                if (rawGreenValue <= 0) {
                    uiHandler.post(() -> tvStatus.setText("Camera issue - no signal detected"));
                    imageProxy.close();
                    return;
                }

                rawGreenValues.add(rawGreenValue);
                Log.v(TAG, "Frame " + frameCount + ": Raw green = " + rawGreenValue);

                // Establish baseline from first 30 frames
                if (!baselineEstablished) {
                    baselineBuffer.add(rawGreenValue);

                    if (baselineBuffer.size() >= 30) {
                        // Calculate baseline as median of first 30 values for stability
                        List<Float> sortedBaseline = new ArrayList<>(baselineBuffer);
                        java.util.Collections.sort(sortedBaseline);
                        baselineGreen = sortedBaseline.get(sortedBaseline.size() / 2);
                        baselineEstablished = true;
                        Log.d(TAG, "Baseline established: " + baselineGreen);
                    }

                    uiHandler.post(() ->
                            tvStatus.setText("Establishing baseline... (" + baselineBuffer.size() + "/30)")
                    );
                    imageProxy.close();
                    return;
                }

                // Check if finger is properly placed
                fingerDetected = rawGreenValue > FINGER_DETECTION_THRESHOLD;

                if (fingerDetected) {
                    stableFrameCount++;

                    // Start collecting data after stabilization period
                    if (stableFrameCount > STABLE_FRAMES_REQUIRED) {
                        // Calculate PPG signal (difference from baseline)
                        float ppgValue = rawGreenValue - baselineGreen;
                        ppgSignal.add(ppgValue);

                        Log.v(TAG, "PPG Sample " + ppgSignal.size() + ": " + ppgValue +
                                " (raw=" + rawGreenValue + ", baseline=" + baselineGreen + ")");

                        // Update UI on main thread
                        uiHandler.post(() -> {
                            // Add data to signal view for live visualization
                            if (ppgSignalView != null) {
                                ppgSignalView.addDataPoint(ppgValue);
                            }

                            // Update status
                            tvStatus.setText("Recording PPG... (" + ppgSignal.size() + "/" + MIN_SIGNAL_LENGTH + ")");

                            // Calculate and display heart rate every 3 seconds (approximately 90 frames)
                            if (ppgSignal.size() % 90 == 0 && ppgSignal.size() >= 90) {
                                calculateAndDisplayHeartRate();
                            }
                        });

                    } else {
                        uiHandler.post(() ->
                                tvStatus.setText("Finger detected, stabilizing... (" +
                                        stableFrameCount + "/" + STABLE_FRAMES_REQUIRED + ")")
                        );
                    }
                } else {
                    // Finger not properly detected
                    stableFrameCount = Math.max(0, stableFrameCount - 1);
                    uiHandler.post(() ->
                            tvStatus.setText("Position finger over camera (signal: " +
                                    String.format("%.0f", rawGreenValue) + ", need > " +
                                    String.format("%.0f", FINGER_DETECTION_THRESHOLD) + ")")
                    );
                }

            } catch (Exception e) {
                Log.e(TAG, "Error in image analysis", e);
            } finally {
                imageProxy.close();
            }
        }
    }

    /**
     * Improved green channel extraction with better error handling
     */
    @OptIn(markerClass = ExperimentalGetImage.class)
    private float extractGreenChannelImproved(androidx.camera.core.ImageProxy imageProxy) {
        try {
            Image image = imageProxy.getImage();
            if (image == null) {
                Log.w(TAG, "Image is null");
                return 0;
            }

            // Get image planes
            Image.Plane[] planes = image.getPlanes();
            if (planes.length < 3) {
                Log.w(TAG, "Not enough image planes: " + planes.length);
                return 0;
            }

            // Extract Y plane (brightness)
            ByteBuffer yBuffer = planes[0].getBuffer();
            int ySize = yBuffer.remaining();

            if (ySize == 0) {
                Log.w(TAG, "Y buffer is empty");
                return 0;
            }

            byte[] yPlane = new byte[ySize];
            yBuffer.get(yPlane);

            int width = image.getWidth();
            int height = image.getHeight();

            // Sample from center region where finger should be
            int centerX = width / 2;
            int centerY = height / 2;
            int sampleRadius = Math.min(width, height) / 8; // Smaller, more focused area

            long sum = 0;
            int count = 0;

            // Sample every 4th pixel for performance
            for (int y = centerY - sampleRadius; y < centerY + sampleRadius; y += 4) {
                for (int x = centerX - sampleRadius; x < centerX + sampleRadius; x += 4) {
                    if (x >= 0 && x < width && y >= 0 && y < height) {
                        int index = y * width + x;
                        if (index < yPlane.length) {
                            // Convert signed byte to unsigned
                            int pixelValue = yPlane[index] & 0xFF;
                            sum += pixelValue;
                            count++;
                        }
                    }
                }
            }

            if (count == 0) {
                Log.w(TAG, "No pixels sampled");
                return 0;
            }

            float avgGreen = (float) sum / count;
            Log.v(TAG, "Green extraction: " + count + " pixels, avg=" + avgGreen);

            return avgGreen;

        } catch (Exception e) {
            Log.e(TAG, "Error extracting green channel", e);
            return 0;
        }
    }

    private void calculateAndDisplayHeartRate() {
        if (ppgSignal.size() < 90) return;

        try {
            // Use recent signal for heart rate calculation
            int windowSize = Math.min(300, ppgSignal.size()); // 10 seconds window
            List<Float> recentSignal = ppgSignal.subList(ppgSignal.size() - windowSize, ppgSignal.size());

            float heartRate = ppgProcessor.calculateHeartRate(recentSignal);

            // Validate heart rate range
            if (heartRate >= 40 && heartRate <= 200) {
                heartRateData.add(heartRate);
                tvHeartRate.setText(String.format("HR: %.0f bpm", heartRate));
                Log.d(TAG, "Heart rate calculated: " + heartRate);
            } else {
                Log.d(TAG, "Invalid heart rate calculated: " + heartRate);
                if (!heartRateData.isEmpty()) {
                    // Use last valid heart rate
                    float lastHR = heartRateData.get(heartRateData.size() - 1);
                    tvHeartRate.setText(String.format("HR: %.0f bpm", lastHR));
                }
            }
        } catch (Exception e) {
            Log.e(TAG, "Error calculating heart rate", e);
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (isMeasuring) {
            stopMeasurement();
        }
        turnOffFlash();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (cameraExecutor != null) {
            cameraExecutor.shutdown();
        }
        if (measurementTimer != null) {
            measurementTimer.cancel();
        }
        turnOffFlash();
    }

    @Override
    public void onBackPressed() {
        if (isMeasuring) stopMeasurement();
        super.onBackPressed();
    }
}