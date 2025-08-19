package com.ppgapp.hypertension.ml;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.util.Log;

import com.ppgapp.hypertension.models.ClassificationResult;

import org.tensorflow.lite.Interpreter;

import java.io.FileInputStream;
import java.io.IOException;
import java.nio.MappedByteBuffer;
import java.nio.channels.FileChannel;

public class HypertensionClassifier {
    private static final String TAG = "HypertensionClassifier";
    private static final String MODEL_FILE = "hypertension_model.tflite";

    // Blood pressure classification thresholds (AHA guidelines)
    private static final float NORMAL_SYSTOLIC_MAX = 120;
    private static final float NORMAL_DIASTOLIC_MAX = 80;
    private static final float PREHYPERTENSION_SYSTOLIC_MAX = 139;
    private static final float PREHYPERTENSION_DIASTOLIC_MAX = 89;

    private Interpreter tflite;
    private Context context;
    private boolean modelLoaded = false;

    public HypertensionClassifier(Context context) {
        this.context = context;
        loadModel();
    }

    private void loadModel() {
        try {
            MappedByteBuffer modelBuffer = loadModelFile();
            if (modelBuffer != null) {
                tflite = new Interpreter(modelBuffer);
                modelLoaded = true;
                Log.i(TAG, "Model loaded successfully");
            } else {
                Log.w(TAG, "Model file not found, using rule-based classification");
                modelLoaded = false;
            }
        } catch (Exception e) {
            Log.e(TAG, "Error loading model: " + e.getMessage());
            modelLoaded = false;
        }
    }

    private MappedByteBuffer loadModelFile() {
        try {
            AssetFileDescriptor fileDescriptor = context.getAssets().openFd(MODEL_FILE);
            FileInputStream inputStream = new FileInputStream(fileDescriptor.getFileDescriptor());
            FileChannel fileChannel = inputStream.getChannel();
            long startOffset = fileDescriptor.getStartOffset();
            long declaredLength = fileDescriptor.getDeclaredLength();
            return fileChannel.map(FileChannel.MapMode.READ_ONLY, startOffset, declaredLength);
        } catch (IOException e) {
            Log.w(TAG, "Model file not found in assets: " + e.getMessage());
            return null;
        }
    }

    public ClassificationResult classify(float[] features) {
        if (modelLoaded && tflite != null) {
            return classifyWithML(features);
        } else {
            return classifyWithRules(features);
        }
    }

    private ClassificationResult classifyWithML(float[] features) {
        try {
            // Prepare input [1, 15]
            float[][] input = new float[1][features.length];
            input[0] = features;

            // Prepare output [1, 2] = {SBP, DBP}
            float[][] output = new float[1][2];

            // Run inference
            tflite.run(input, output);

            float systolic = output[0][0];
            float diastolic = output[0][1];
            float heartRate = features[0];

            // Classify based on values
            String classification;
            if (systolic <= NORMAL_SYSTOLIC_MAX && diastolic <= NORMAL_DIASTOLIC_MAX) {
                classification = "Normotensive";
            } else if (systolic <= PREHYPERTENSION_SYSTOLIC_MAX && diastolic <= PREHYPERTENSION_DIASTOLIC_MAX) {
                classification = "Prehypertensive";
            } else {
                classification = "Hypertensive";
            }

            return new ClassificationResult(
                    systolic,
                    diastolic,
                    heartRate,
                    classification,
                    1.0f // ML regression gives direct values, so confidence is fixed
            );

        } catch (Exception e) {
            Log.e(TAG, "Error during ML regression: " + e.getMessage());
            return classifyWithRules(features);
        }
    }

    // -------------------- Rule-based fallback (unchanged) --------------------

    private ClassificationResult classifyWithRules(float[] features) {
        float heartRate = features[0];
        float hrv = features[1];
        float avgPeakHeight = features[2];

        float estimatedSystolic = estimateSystolicBP(heartRate, hrv, avgPeakHeight);
        float estimatedDiastolic = estimateDiastolicBP(heartRate, hrv, avgPeakHeight);

        String classification;
        float confidence;

        if (estimatedSystolic <= NORMAL_SYSTOLIC_MAX && estimatedDiastolic <= NORMAL_DIASTOLIC_MAX) {
            classification = "Normotensive";
            confidence = 0.75f;
        } else if (estimatedSystolic <= PREHYPERTENSION_SYSTOLIC_MAX && estimatedDiastolic <= PREHYPERTENSION_DIASTOLIC_MAX) {
            classification = "Prehypertensive";
            confidence = 0.70f;
        } else {
            classification = "Hypertensive";
            confidence = 0.65f;
        }

        return new ClassificationResult(
                estimatedSystolic,
                estimatedDiastolic,
                heartRate,
                classification,
                confidence
        );
    }

    private float estimateSystolicBP(float heartRate, float hrv, float avgPeakHeight) {
        float baseSystolic = 120;
        float hrContribution = (heartRate - 70) * 0.5f;
        float hrvContribution = Math.max(0, (50 - hrv)) * 0.2f;
        float peakContribution = avgPeakHeight * 10;
        float estimatedSystolic = baseSystolic + hrContribution + hrvContribution + peakContribution;
        return Math.max(90, Math.min(200, estimatedSystolic));
    }

    private float estimateDiastolicBP(float heartRate, float hrv, float avgPeakHeight) {
        float baseDiastolic = 80;
        float hrContribution = (heartRate - 70) * 0.3f;
        float hrvContribution = Math.max(0, (50 - hrv)) * 0.15f;
        float peakContribution = avgPeakHeight * 5;
        float estimatedDiastolic = baseDiastolic + hrContribution + hrvContribution + peakContribution;
        return Math.max(60, Math.min(120, estimatedDiastolic));
    }

    private float[] estimateBloodPressure(float[] features, int classificationIndex) {
        float heartRate = features[0];
        float hrv = features[1];
        float avgPeakHeight = features[2];

        float systolic, diastolic;
        switch (classificationIndex) {
            case 0:
                systolic = 110 + (heartRate - 70) * 0.3f;
                diastolic = 70 + (heartRate - 70) * 0.2f;
                break;
            case 1:
                systolic = 130 + (heartRate - 70) * 0.4f;
                diastolic = 85 + (heartRate - 70) * 0.25f;
                break;
            case 2:
                systolic = 150 + (heartRate - 70) * 0.5f;
                diastolic = 95 + (heartRate - 70) * 0.3f;
                break;
            default:
                systolic = estimateSystolicBP(heartRate, hrv, avgPeakHeight);
                diastolic = estimateDiastolicBP(heartRate, hrv, avgPeakHeight);
                break;
        }

        if (hrv < 30) {
            systolic += 5;
            diastolic += 3;
        }

        systolic = Math.max(90, Math.min(200, systolic));
        diastolic = Math.max(60, Math.min(120, diastolic));

        if (systolic <= diastolic) {
            systolic = diastolic + 20;
        }

        return new float[]{systolic, diastolic};
    }

    private int getMaxIndex(float[] array) {
        int maxIndex = 0;
        float maxValue = array[0];
        for (int i = 1; i < array.length; i++) {
            if (array[i] > maxValue) {
                maxValue = array[i];
                maxIndex = i;
            }
        }
        return maxIndex;
    }

    public void close() {
        if (tflite != null) {
            tflite.close();
        }
    }

    public boolean isModelLoaded() {
        return modelLoaded;
    }

    public String getModelInfo() {
        if (modelLoaded) {
            return "TensorFlow Lite model loaded successfully";
        } else {
            return "Using rule-based classification (ML model not available)";
        }
    }
}
