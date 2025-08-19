package com.ppgapp.hypertension.ml;

import java.util.ArrayList;
import java.util.List;

public class FeatureExtractor {
    private PPGProcessor ppgProcessor;

    public FeatureExtractor() {
        this.ppgProcessor = new PPGProcessor();
    }

    public float[] extractFeatures(List<Float> ppgSignal) {
        if (ppgSignal == null || ppgSignal.size() < 100) {
            // Return default features if signal is too short
            return new float[15]; // 15 features total
        }

        List<Float> features = new ArrayList<>();

        // 1. Heart Rate and HRV features
        float heartRate = ppgProcessor.calculateHeartRate(ppgSignal);
        float hrv = ppgProcessor.calculateHRV(ppgSignal);
        features.add(heartRate);
        features.add(hrv);

        // 2. Peak-based features
        List<Integer> peaks = ppgProcessor.findPeaks(ppgSignal);
        float[] peakFeatures = extractPeakFeatures(ppgSignal, peaks);
        for (float feature : peakFeatures) {
            features.add(feature);
        }

        // 3. Statistical features
        float[] statisticalFeatures = ppgProcessor.getStatisticalFeatures(ppgSignal);
        for (float feature : statisticalFeatures) {
            features.add(feature);
        }

        // 4. Morphological features
        float[] morphologicalFeatures = extractMorphologicalFeatures(ppgSignal, peaks);
        for (float feature : morphologicalFeatures) {
            features.add(feature);
        }

        // 5. Frequency domain features
        float[] frequencyFeatures = extractFrequencyFeatures(ppgSignal);
        for (float feature : frequencyFeatures) {
            features.add(feature);
        }

        // Convert to array and ensure we have exactly 15 features
        float[] featureArray = new float[15];
        for (int i = 0; i < Math.min(features.size(), 15); i++) {
            featureArray[i] = features.get(i);
        }

        return featureArray;
    }

    private float[] extractPeakFeatures(List<Float> signal, List<Integer> peaks) {
        float[] features = new float[4];

        if (peaks.isEmpty()) {
            return features; // All zeros
        }

        // Average peak height
        float totalPeakHeight = 0;
        for (int peakIndex : peaks) {
            totalPeakHeight += signal.get(peakIndex);
        }
        features[0] = totalPeakHeight / peaks.size();

        // Peak height variability
        float meanPeakHeight = features[0];
        float peakHeightVariance = 0;
        for (int peakIndex : peaks) {
            float diff = signal.get(peakIndex) - meanPeakHeight;
            peakHeightVariance += diff * diff;
        }
        features[1] = peaks.size() > 1 ? (float) Math.sqrt(peakHeightVariance / (peaks.size() - 1)) : 0;

        // Average peak-to-peak interval
        if (peaks.size() > 1) {
            float totalInterval = 0;
            for (int i = 1; i < peaks.size(); i++) {
                totalInterval += peaks.get(i) - peaks.get(i-1);
            }
            features[2] = totalInterval / (peaks.size() - 1);
        }

        // Peak interval variability
        if (peaks.size() > 2) {
            List<Float> intervals = new ArrayList<>();
            for (int i = 1; i < peaks.size(); i++) {
                intervals.add((float) (peaks.get(i) - peaks.get(i-1)));
            }
            float meanInterval = features[2];
            float intervalVariance = 0;
            for (float interval : intervals) {
                float diff = interval - meanInterval;
                intervalVariance += diff * diff;
            }
            features[3] = (float) Math.sqrt(intervalVariance / (intervals.size() - 1));
        }

        return features;
    }

    private float[] extractMorphologicalFeatures(List<Float> signal, List<Integer> peaks) {
        float[] features = new float[5];

        if (peaks.isEmpty()) {
            return features;
        }

        // Features for each pulse cycle
        List<Float> systolicUpslopes = new ArrayList<>();
        List<Float> diastolicDownslopes = new ArrayList<>();
        List<Float> pulseWidths = new ArrayList<>();
        List<Float> notchTopeakTimes = new ArrayList<>();
        List<Float> peakToNotchRatios = new ArrayList<>();

        for (int i = 0; i < peaks.size(); i++) {
            int peakIndex = peaks.get(i);

            // Find pulse boundaries
            int startIndex = (i > 0) ? (peaks.get(i-1) + peakIndex) / 2 : Math.max(0, peakIndex - 30);
            int endIndex = (i < peaks.size()-1) ? (peakIndex + peaks.get(i+1)) / 2 : Math.min(signal.size()-1, peakIndex + 30);

            if (endIndex <= startIndex) continue;

            // Systolic upslope (from start to peak)
            if (peakIndex > startIndex) {
                float upslope = (signal.get(peakIndex) - signal.get(startIndex)) / (peakIndex - startIndex);
                systolicUpslopes.add(upslope);
            }

            // Diastolic downslope (from peak to end)
            if (endIndex > peakIndex) {
                float downslope = (signal.get(endIndex) - signal.get(peakIndex)) / (endIndex - peakIndex);
                diastolicDownslopes.add(downslope);
            }

            // Pulse width
            pulseWidths.add((float) (endIndex - startIndex));

            // Find notch (dicrotic notch) - minimum after peak before next upstroke
            int notchIndex = findNotch(signal, peakIndex, endIndex);
            if (notchIndex > peakIndex) {
                float notchToPeakTime = notchIndex - peakIndex;
                notchTopeakTimes.add(notchToPeakTime);

                float peakToNotchRatio = signal.get(peakIndex) / Math.max(signal.get(notchIndex), 0.001f);
                peakToNotchRatios.add(peakToNotchRatio);
            }
        }

        // Calculate feature averages
        features[0] = calculateMean(systolicUpslopes);
        features[1] = calculateMean(diastolicDownslopes);
        features[2] = calculateMean(pulseWidths);
        features[3] = calculateMean(notchTopeakTimes);
        features[4] = calculateMean(peakToNotchRatios);

        return features;
    }

    private int findNotch(List<Float> signal, int peakIndex, int endIndex) {
        // Find minimum value between peak and end of pulse
        int notchIndex = peakIndex;
        float minValue = signal.get(peakIndex);

        for (int i = peakIndex + 1; i < endIndex && i < signal.size(); i++) {
            if (signal.get(i) < minValue) {
                minValue = signal.get(i);
                notchIndex = i;
            }
        }

        return notchIndex;
    }

    private float[] extractFrequencyFeatures(List<Float> signal) {
        // Simplified frequency domain analysis
        // In production, you might want to use FFT
        float[] features = new float[2];

        if (signal.size() < 64) {
            return features;
        }

        // Calculate power in different frequency bands
        float lowFreqPower = 0;
        float highFreqPower = 0;

        // Simple approximation using signal derivatives
        List<Float> firstDerivative = calculateDerivative(signal);
        List<Float> secondDerivative = calculateDerivative(firstDerivative);

        // Low frequency power (approximated by signal variance)
        float signalMean = calculateMean(signal);
        for (float value : signal) {
            lowFreqPower += (value - signalMean) * (value - signalMean);
        }
        lowFreqPower /= signal.size();

        // High frequency power (approximated by second derivative variance)
        float derivMean = calculateMean(secondDerivative);
        for (float value : secondDerivative) {
            highFreqPower += (value - derivMean) * (value - derivMean);
        }
        highFreqPower /= secondDerivative.size();

        features[0] = lowFreqPower;
        features[1] = highFreqPower;

        return features;
    }

    private List<Float> calculateDerivative(List<Float> signal) {
        List<Float> derivative = new ArrayList<>();

        if (signal.size() < 2) {
            return derivative;
        }

        // Central difference for interior points
        derivative.add(signal.get(1) - signal.get(0)); // Forward difference for first point

        for (int i = 1; i < signal.size() - 1; i++) {
            derivative.add((signal.get(i+1) - signal.get(i-1)) / 2.0f);
        }

        derivative.add(signal.get(signal.size()-1) - signal.get(signal.size()-2)); // Backward difference for last point

        return derivative;
    }

    private float calculateMean(List<Float> data) {
        if (data.isEmpty()) return 0;

        float sum = 0;
        for (float value : data) {
            sum += value;
        }
        return sum / data.size();
    }

    public String[] getFeatureNames() {
        return new String[]{
                "heart_rate", "hrv", "avg_peak_height", "peak_height_var",
                "avg_peak_interval", "peak_interval_var", "avg_systolic_upslope",
                "avg_diastolic_downslope", "avg_pulse_width", "avg_notch_to_peak_time",
                "avg_peak_to_notch_ratio", "low_freq_power", "high_freq_power",
                "signal_mean", "signal_std"
        };
    }
}