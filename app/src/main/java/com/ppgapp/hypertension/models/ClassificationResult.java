package com.ppgapp.hypertension.models;

public class ClassificationResult {
    private float systolic;
    private float diastolic;
    private float heartRate;
    private String classification;
    private float confidence;
    private long timestamp;

    public ClassificationResult(float systolic, float diastolic, float heartRate,
                                String classification, float confidence) {
        this.systolic = systolic;
        this.diastolic = diastolic;
        this.heartRate = heartRate;
        this.classification = classification;
        this.confidence = confidence;
        this.timestamp = System.currentTimeMillis();
    }

    // Getters
    public float getSystolic() {
        return systolic;
    }

    public float getDiastolic() {
        return diastolic;
    }

    public float getHeartRate() {
        return heartRate;
    }

    public String getClassification() {
        return classification;
    }

    public float getConfidence() {
        return confidence;
    }

    public long getTimestamp() {
        return timestamp;
    }

    // Setters
    public void setSystolic(float systolic) {
        this.systolic = systolic;
    }

    public void setDiastolic(float diastolic) {
        this.diastolic = diastolic;
    }

    public void setHeartRate(float heartRate) {
        this.heartRate = heartRate;
    }

    public void setClassification(String classification) {
        this.classification = classification;
    }

    public void setConfidence(float confidence) {
        this.confidence = confidence;
    }

    public void setTimestamp(long timestamp) {
        this.timestamp = timestamp;
    }

    // Utility methods
    public String getBloodPressureString() {
        return String.format("%.0f/%.0f mmHg", systolic, diastolic);
    }

    public String getClassificationColor() {
        switch (classification.toLowerCase()) {
            case "normotensive":
                return "#4CAF50"; // Green
            case "prehypertensive":
                return "#FF9800"; // Orange
            case "hypertensive":
                return "#F44336"; // Red
            default:
                return "#757575"; // Gray
        }
    }

    public String getRiskLevel() {
        switch (classification.toLowerCase()) {
            case "normotensive":
                return "Low Risk";
            case "prehypertensive":
                return "Moderate Risk";
            case "hypertensive":
                return "High Risk";
            default:
                return "Unknown Risk";
        }
    }

    public String getRecommendation() {
        switch (classification.toLowerCase()) {
            case "normotensive":
                return "Your blood pressure is in the normal range. Continue maintaining a healthy lifestyle with regular exercise and a balanced diet.";
            case "prehypertensive":
                return "Your blood pressure is elevated. Consider lifestyle modifications such as reducing sodium intake, increasing physical activity, and managing stress. Consult your healthcare provider for personalized advice.";
            case "hypertensive":
                return "Your blood pressure indicates hypertension. Please consult with a healthcare professional immediately for proper evaluation and treatment. Monitor your blood pressure regularly.";
            default:
                return "Please consult with a healthcare professional for proper blood pressure evaluation.";
        }
    }

    public boolean isHighRisk() {
        return classification.toLowerCase().equals("hypertensive") ||
                systolic >= 140 || diastolic >= 90;
    }

    public boolean requiresAttention() {
        return !classification.toLowerCase().equals("normotensive");
    }

    @Override
    public String toString() {
        return String.format("BP: %.0f/%.0f mmHg, HR: %.0f bpm, Classification: %s (%.1f%% confidence)",
                systolic, diastolic, heartRate, classification, confidence * 100);
    }
}