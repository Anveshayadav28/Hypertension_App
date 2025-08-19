package com.ppgapp.hypertension.utils;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.util.AttributeSet;
import android.view.View;

import java.util.ArrayList;
import java.util.List;

/**
 * Custom view to display real-time PPG signal
 */
public class PPGSignalView extends View {
    private static final String TAG = "PPGSignalView";
    private static final int MAX_DATA_POINTS = 600; // Show last 20 seconds at 30fps
    private static final int GRID_LINES = 5;

    private List<Float> dataPoints;
    private Paint signalPaint;
    private Paint gridPaint;
    private Paint backgroundPaint;
    private Path signalPath;

    private float minValue = Float.MAX_VALUE;
    private float maxValue = Float.MIN_VALUE;
    private boolean autoScale = true;

    public PPGSignalView(Context context) {
        super(context);
        init();
    }

    public PPGSignalView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public PPGSignalView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        dataPoints = new ArrayList<>();
        signalPath = new Path();

        // Signal line paint
        signalPaint = new Paint();
        signalPaint.setColor(Color.GREEN);
        signalPaint.setStrokeWidth(3.0f);
        signalPaint.setStyle(Paint.Style.STROKE);
        signalPaint.setAntiAlias(true);

        // Grid paint
        gridPaint = new Paint();
        gridPaint.setColor(Color.GRAY);
        gridPaint.setStrokeWidth(1.0f);
        gridPaint.setAlpha(100);
        gridPaint.setStyle(Paint.Style.STROKE);

        // Background paint
        backgroundPaint = new Paint();
        backgroundPaint.setColor(Color.BLACK);
        backgroundPaint.setStyle(Paint.Style.FILL);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);

        int width = getWidth();
        int height = getHeight();

        if (width == 0 || height == 0) return;

        // Draw background
        canvas.drawRect(0, 0, width, height, backgroundPaint);

        // Draw grid
        drawGrid(canvas, width, height);

        // Draw signal
        if (dataPoints.size() > 1) {
            drawSignal(canvas, width, height);
        }


    }

    private void drawGrid(Canvas canvas, int width, int height) {
        // Vertical lines
        for (int i = 0; i <= GRID_LINES; i++) {
            float x = (float) i / GRID_LINES * width;
            canvas.drawLine(x, 0, x, height, gridPaint);
        }

        // Horizontal lines
        for (int i = 0; i <= GRID_LINES; i++) {
            float y = (float) i / GRID_LINES * height;
            canvas.drawLine(0, y, width, y, gridPaint);
        }
    }

    private void drawSignal(Canvas canvas, int width, int height) {
        signalPath.reset();

        synchronized (dataPoints) {
            if (dataPoints.isEmpty()) return;

            // Update min/max for auto-scaling
            if (autoScale) {
                updateMinMax();
            }

            float range = maxValue - minValue;
            if (range == 0) range = 1; // Avoid division by zero

            int startIndex = Math.max(0, dataPoints.size() - MAX_DATA_POINTS);
            int visiblePoints = dataPoints.size() - startIndex;

            if (visiblePoints <= 1) return;

            // Calculate first point
            float firstValue = dataPoints.get(startIndex);
            float firstX = 0;
            float firstY = height - ((firstValue - minValue) / range * height);
            signalPath.moveTo(firstX, firstY);

            // Draw line to subsequent points
            for (int i = 1; i < visiblePoints; i++) {
                float value = dataPoints.get(startIndex + i);
                float x = ((float) i / (visiblePoints - 1)) * width;
                float y = height - ((value - minValue) / range * height);

                // Clamp y to view bounds
                y = Math.max(0, Math.min(height, y));

                signalPath.lineTo(x, y);
            }

            canvas.drawPath(signalPath, signalPaint);
        }
    }

    private void updateMinMax() {
        if (dataPoints.isEmpty()) return;

        minValue = Float.MAX_VALUE;
        maxValue = Float.MIN_VALUE;

        int startIndex = Math.max(0, dataPoints.size() - MAX_DATA_POINTS);

        for (int i = startIndex; i < dataPoints.size(); i++) {
            float value = dataPoints.get(i);
            minValue = Math.min(minValue, value);
            maxValue = Math.max(maxValue, value);
        }

        // Add some padding
        float padding = (maxValue - minValue) * 0.1f;
        minValue -= padding;
        maxValue += padding;
    }

    /**
     * Add a new data point to the signal
     */
    public void addDataPoint(float value) {
        synchronized (dataPoints) {
            dataPoints.add(value);

            // Keep only recent data points
            if (dataPoints.size() > MAX_DATA_POINTS * 2) {
                dataPoints = dataPoints.subList(dataPoints.size() - MAX_DATA_POINTS,
                        dataPoints.size());
            }
        }

        // Trigger redraw on UI thread
        post(this::invalidate);
    }

    /**
     * Add multiple data points at once
     */
    public void addDataPoints(List<Float> values) {
        synchronized (dataPoints) {
            dataPoints.addAll(values);

            // Keep only recent data points
            if (dataPoints.size() > MAX_DATA_POINTS * 2) {
                dataPoints = dataPoints.subList(dataPoints.size() - MAX_DATA_POINTS,
                        dataPoints.size());
            }
        }

        post(this::invalidate);
    }

    /**
     * Clear all data points
     */
    public void clearSignal() {
        synchronized (dataPoints) {
            dataPoints.clear();
            minValue = Float.MAX_VALUE;
            maxValue = Float.MIN_VALUE;
        }

        post(this::invalidate);
    }

    /**
     * Get current signal data
     */
    public List<Float> getSignalData() {
        synchronized (dataPoints) {
            return new ArrayList<>(dataPoints);
        }
    }

    /**
     * Set signal color
     */
    public void setSignalColor(int color) {
        signalPaint.setColor(color);
        invalidate();
    }

    /**
     * Set background color
     */
    public void setBackgroundColor(int color) {
        backgroundPaint.setColor(color);
        invalidate();
    }

    /**
     * Enable/disable auto-scaling
     */
    public void setAutoScale(boolean autoScale) {
        this.autoScale = autoScale;
        if (autoScale) {
            updateMinMax();
        }
        invalidate();
    }

    /**
     * Set manual scale range
     */
    public void setScaleRange(float minValue, float maxValue) {
        this.autoScale = false;
        this.minValue = minValue;
        this.maxValue = maxValue;
        invalidate();
    }

    /**
     * Get signal quality based on recent data
     */
    public int getSignalQuality() {
        synchronized (dataPoints) {
            if (dataPoints.size() < 30) return 0;

            // Get recent points
            int startIndex = Math.max(0, dataPoints.size() - 30);
            List<Float> recentPoints = dataPoints.subList(startIndex, dataPoints.size());

            // Calculate signal variability
            float mean = calculateMean(recentPoints);
            float variance = calculateVariance(recentPoints, mean);
            float snr = mean / Math.max(variance, 0.001f);

            // Convert to quality score (0-100)
            int quality = (int) Math.min(100, Math.max(0, snr * 10));
            return quality;
        }
    }

    private float calculateMean(List<Float> values) {
        float sum = 0;
        for (float value : values) {
            sum += value;
        }
        return sum / values.size();
    }

    private float calculateVariance(List<Float> values, float mean) {
        float sumSquaredDiff = 0;
        for (float value : values) {
            float diff = value - mean;
            sumSquaredDiff += diff * diff;
        }
        return sumSquaredDiff / values.size();
    }
}