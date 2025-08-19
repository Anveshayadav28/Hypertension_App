package com.ppgapp.hypertension.database;

public class ClassificationResult {
    private String classification;
    private float confidence;

    public ClassificationResult(String classification, float confidence) {
        this.classification = classification;
        this.confidence = confidence;
    }

    public String getClassification() {
        return classification;
    }

    public float getConfidence() {
        return confidence;
    }
}
