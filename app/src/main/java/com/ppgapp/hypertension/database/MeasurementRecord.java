package com.ppgapp.hypertension.database;

public class MeasurementRecord {
    private long id;
    private long userId;
    private float systolic;
    private float diastolic;
    private float heartRate;
    private String classification;
    private float confidence;
    private long measurementDate; // stored as timestamp in millis
    private String ppgFeatures;

    public MeasurementRecord() {}

    public MeasurementRecord(long userId, float systolic, float diastolic, float heartRate,
                             String classification, float confidence, String ppgFeatures) {
        this.userId = userId;
        this.systolic = systolic;
        this.diastolic = diastolic;
        this.heartRate = heartRate;
        this.classification = classification;
        this.confidence = confidence;
        this.ppgFeatures = ppgFeatures;
    }

    // Getters and Setters
    public long getId() {
        return id;
    }

    public void setId(long id) {
        this.id = id;
    }

    public long getUserId() {
        return userId;
    }

    public void setUserId(long userId) {
        this.userId = userId;
    }

    public float getSystolic() {
        return systolic;
    }

    public void setSystolic(float systolic) {
        this.systolic = systolic;
    }

    public float getDiastolic() {
        return diastolic;
    }

    public void setDiastolic(float diastolic) {
        this.diastolic = diastolic;
    }

    public float getHeartRate() {
        return heartRate;
    }

    public void setHeartRate(float heartRate) {
        this.heartRate = heartRate;
    }

    public String getClassification() {
        return classification;
    }

    public void setClassification(String classification) {
        this.classification = classification;
    }

    public float getConfidence() {
        return confidence;
    }

    public void setConfidence(float confidence) {
        this.confidence = confidence;
    }

    public long getMeasurementDate() {
        return measurementDate;
    }

    public void setMeasurementDate(long measurementDate) {
        this.measurementDate = measurementDate;
    }

    public String getPpgFeatures() {
        return ppgFeatures;
    }

    public void setPpgFeatures(String ppgFeatures) {
        this.ppgFeatures = ppgFeatures;
    }

    // Helper methods for UI
    public String getBloodPressureString() {
        return String.format("%.0f/%.0f mmHg", systolic, diastolic);
    }

    public String getMeasurementDateString() {
        return new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss")
                .format(new java.util.Date(measurementDate));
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
                return "Unknown";
        }
    }
}
