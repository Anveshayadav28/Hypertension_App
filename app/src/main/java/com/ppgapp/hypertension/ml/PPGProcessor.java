package com.ppgapp.hypertension.ml;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class PPGProcessor {
    private static final double SAMPLING_RATE = 30.0; // 30 FPS
    private static final double LOW_CUTOFF = 0.5; // 0.5 Hz
    private static final double HIGH_CUTOFF = 4.0; // 4 Hz

    public List<Float> filterSignal(List<Float> rawSignal) {
        if (rawSignal == null || rawSignal.size() < 10) {
            return new ArrayList<>();
        }

        // Apply denoising and normalization
        List<Float> denoised = removeNoise(rawSignal);
        List<Float> filtered = bandpassFilter(denoised, LOW_CUTOFF, HIGH_CUTOFF, SAMPLING_RATE);
        List<Float> normalized = normalizeSignal(filtered);

        return normalized;
    }

    private List<Float> removeNoise(List<Float> signal) {
        List<Float> denoised = new ArrayList<>();

        // Simple moving average filter to remove high-frequency noise
        int windowSize = 5;

        for (int i = 0; i < signal.size(); i++) {
            float sum = 0;
            int count = 0;

            for (int j = Math.max(0, i - windowSize/2);
                 j <= Math.min(signal.size() - 1, i + windowSize/2); j++) {
                sum += signal.get(j);
                count++;
            }

            denoised.add(sum / count);
        }

        return denoised;
    }

    private List<Float> bandpassFilter(List<Float> signal, double lowCutoff, double highCutoff, double samplingRate) {
        // Simple bandpass filter implementation
        // For production, consider using more sophisticated filters like Butterworth

        List<Float> filtered = new ArrayList<>(signal);

        // High-pass filter (remove DC component and very low frequencies)
        filtered = highPassFilter(filtered, lowCutoff, samplingRate);

        // Low-pass filter (remove high frequencies)
        filtered = lowPassFilter(filtered, highCutoff, samplingRate);

        return filtered;
    }

    private List<Float> highPassFilter(List<Float> signal, double cutoffFreq, double samplingRate) {
        List<Float> filtered = new ArrayList<>();

        // Simple high-pass filter using difference equation
        double alpha = 1.0 / (1.0 + (2.0 * Math.PI * cutoffFreq / samplingRate));

        if (signal.isEmpty()) return filtered;

        filtered.add(signal.get(0));

        for (int i = 1; i < signal.size(); i++) {
            float filteredValue = (float) (alpha * (filtered.get(i-1) + signal.get(i) - signal.get(i-1)));
            filtered.add(filteredValue);
        }

        return filtered;
    }

    private List<Float> lowPassFilter(List<Float> signal, double cutoffFreq, double samplingRate) {
        List<Float> filtered = new ArrayList<>();

        // Simple low-pass filter using exponential smoothing
        double alpha = (2.0 * Math.PI * cutoffFreq / samplingRate) / (1.0 + (2.0 * Math.PI * cutoffFreq / samplingRate));

        if (signal.isEmpty()) return filtered;

        filtered.add(signal.get(0));

        for (int i = 1; i < signal.size(); i++) {
            float filteredValue = (float) (alpha * signal.get(i) + (1 - alpha) * filtered.get(i-1));
            filtered.add(filteredValue);
        }

        return filtered;
    }

    private List<Float> normalizeSignal(List<Float> signal) {
        if (signal.isEmpty()) return new ArrayList<>();

        // Calculate mean and standard deviation
        float mean = calculateMean(signal);
        float stdDev = calculateStdDev(signal, mean);

        // Avoid division by zero
        if (stdDev == 0) {
            return new ArrayList<>(Collections.nCopies(signal.size(), 0.0f));
        }

        // Z-score normalization
        List<Float> normalized = new ArrayList<>();
        for (float value : signal) {
            normalized.add((value - mean) / stdDev);
        }

        return normalized;
    }

    public List<Integer> findPeaks(List<Float> signal) {
        List<Integer> peaks = new ArrayList<>();

        if (signal.size() < 3) return peaks;

        // Calculate adaptive threshold
        float mean = calculateMean(signal);
        float stdDev = calculateStdDev(signal, mean);
        float threshold = mean + 0.5f * stdDev;

        // Find peaks with minimum distance constraint
        int minDistance = (int) (SAMPLING_RATE * 0.4); // Minimum 0.4 seconds between peaks (150 BPM max)
        int lastPeakIndex = -minDistance;

        for (int i = 1; i < signal.size() - 1; i++) {
            float current = signal.get(i);
            float prev = signal.get(i - 1);
            float next = signal.get(i + 1);

            // Check if it's a local maximum above threshold
            if (current > prev && current > next && current > threshold) {
                // Check minimum distance from last peak
                if (i - lastPeakIndex >= minDistance) {
                    peaks.add(i);
                    lastPeakIndex = i;
                }
            }
        }

        return peaks;
    }

    public float calculateHeartRate(List<Float> signal) {
        List<Integer> peaks = findPeaks(signal);

        if (peaks.size() < 2) return 0;

        // Calculate average interval between peaks
        List<Float> intervals = new ArrayList<>();
        for (int i = 1; i < peaks.size(); i++) {
            float interval = (peaks.get(i) - peaks.get(i-1)) / (float) SAMPLING_RATE;
            intervals.add(interval);
        }

        if (intervals.isEmpty()) return 0;

        float avgInterval = calculateMean(intervals);
        float heartRate = 60.0f / avgInterval; // Convert to BPM

        // Sanity check for physiologically reasonable heart rate
        if (heartRate < 40 || heartRate > 200) {
            return 0;
        }

        return heartRate;
    }

    public float calculateHRV(List<Float> signal) {
        List<Integer> peaks = findPeaks(signal);

        if (peaks.size() < 3) return 0;

        // Calculate RR intervals
        List<Float> rrIntervals = new ArrayList<>();
        for (int i = 1; i < peaks.size(); i++) {
            float interval = (peaks.get(i) - peaks.get(i-1)) / (float) SAMPLING_RATE * 1000; // in ms
            rrIntervals.add(interval);
        }

        if (rrIntervals.size() < 2) return 0;

        // Calculate RMSSD (Root Mean Square of Successive Differences)
        float sumSquaredDiffs = 0;
        for (int i = 1; i < rrIntervals.size(); i++) {
            float diff = rrIntervals.get(i) - rrIntervals.get(i-1);
            sumSquaredDiffs += diff * diff;
        }

        return (float) Math.sqrt(sumSquaredDiffs / (rrIntervals.size() - 1));
    }

    private float calculateMean(List<Float> data) {
        if (data.isEmpty()) return 0;

        float sum = 0;
        for (float value : data) {
            sum += value;
        }
        return sum / data.size();
    }

    private float calculateStdDev(List<Float> data, float mean) {
        if (data.isEmpty()) return 0;

        float sumSquaredDiff = 0;
        for (float value : data) {
            float diff = value - mean;
            sumSquaredDiff += diff * diff;
        }

        return (float) Math.sqrt(sumSquaredDiff / data.size());
    }

    public float[] getStatisticalFeatures(List<Float> signal) {
        if (signal.isEmpty()) return new float[4];

        float mean = calculateMean(signal);
        float stdDev = calculateStdDev(signal, mean);
        float skewness = calculateSkewness(signal, mean, stdDev);
        float kurtosis = calculateKurtosis(signal, mean, stdDev);

        return new float[]{mean, stdDev, skewness, kurtosis};
    }

    private float calculateSkewness(List<Float> data, float mean, float stdDev) {
        if (data.isEmpty() || stdDev == 0) return 0;

        float sum = 0;
        for (float value : data) {
            sum += Math.pow((value - mean) / stdDev, 3);
        }

        return sum / data.size();
    }

    private float calculateKurtosis(List<Float> data, float mean, float stdDev) {
        if (data.isEmpty() || stdDev == 0) return 0;

        float sum = 0;
        for (float value : data) {
            sum += Math.pow((value - mean) / stdDev, 4);
        }

        return (sum / data.size()) - 3; // Subtract 3 for excess kurtosis
    }
}