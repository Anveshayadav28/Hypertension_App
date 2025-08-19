package com.ppgapp.hypertension.utils;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.ImageFormat;
import android.graphics.Rect;
import android.graphics.YuvImage;
import android.media.Image;
import android.util.Log;

import androidx.annotation.OptIn;
import androidx.camera.core.ExperimentalGetImage;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;

/**
 * Helper class for camera operations and PPG signal extraction
 */
public class CameraHelper {
    private static final String TAG = "CameraHelper";

    public interface PPGSignalListener {
        void onSignalExtracted(float greenValue);
        void onFingerDetected(boolean detected);
    }

    private PPGSignalListener listener;
    private static final float FINGER_DETECTION_THRESHOLD = 150.0f;

    public CameraHelper(PPGSignalListener listener) {
        this.listener = listener;
    }

    /**
     * Extract green channel value from camera frame for PPG analysis
     */
    public void processFrame(androidx.camera.core.ImageProxy imageProxy) {
        try {
            float greenValue = extractGreenChannelFromYUV(imageProxy);

            if (greenValue > 0) {
                boolean fingerDetected = greenValue > FINGER_DETECTION_THRESHOLD;

                if (listener != null) {
                    listener.onSignalExtracted(greenValue);
                    listener.onFingerDetected(fingerDetected);
                }

                Log.v(TAG, "Green channel value: " + greenValue + ", Finger detected: " + fingerDetected);
            }

        } catch (Exception e) {
            Log.e(TAG, "Error processing frame", e);
        }
    }

    /**
     * Extract green channel from YUV image format (more efficient)
     */
    @OptIn(markerClass = ExperimentalGetImage.class)
    private float extractGreenChannelFromYUV(androidx.camera.core.ImageProxy imageProxy) {
        try {
            Image image = imageProxy.getImage();
            if (image == null) return 0;

            Image.Plane[] planes = image.getPlanes();
            if (planes.length < 3) return 0;

            // Get YUV data
            ByteBuffer yBuffer = planes[0].getBuffer();
            ByteBuffer uBuffer = planes[1].getBuffer();
            ByteBuffer vBuffer = planes[2].getBuffer();

            int ySize = yBuffer.remaining();
            int uSize = uBuffer.remaining();
            int vSize = vBuffer.remaining();

            byte[] nv21 = new byte[ySize + uSize + vSize];

            yBuffer.get(nv21, 0, ySize);
            vBuffer.get(nv21, ySize, vSize);
            uBuffer.get(nv21, ySize + vSize, uSize);

            // Sample center region for better finger detection
            int width = image.getWidth();
            int height = image.getHeight();
            int centerX = width / 2;
            int centerY = height / 2;
            int sampleRadius = Math.min(width, height) / 8; // Sample smaller area

            float greenSum = 0;
            int pixelCount = 0;

            // Sample pixels in center region
            for (int y = centerY - sampleRadius; y < centerY + sampleRadius; y += 2) {
                for (int x = centerX - sampleRadius; x < centerX + sampleRadius; x += 2) {
                    if (x >= 0 && x < width && y >= 0 && y < height) {
                        int yIndex = y * width + x;
                        if (yIndex < ySize) {
                            // Convert YUV to RGB and extract green
                            int yValue = nv21[yIndex] & 0xFF;
                            int uIndex = ySize + (y / 2) * (width / 2) + (x / 2);
                            int vIndex = ySize + uSize + (y / 2) * (width / 2) + (x / 2);

                            if (uIndex < ySize + uSize && vIndex < nv21.length) {
                                int uValue = (nv21[uIndex] & 0xFF) - 128;
                                int vValue = (nv21[vIndex] & 0xFF) - 128;

                                // YUV to RGB conversion
                                int r = (int) (yValue + 1.402 * vValue);
                                int g = (int) (yValue - 0.344 * uValue - 0.714 * vValue);
                                int b = (int) (yValue + 1.772 * uValue);

                                // Clamp values
                                g = Math.max(0, Math.min(255, g));

                                greenSum += g;
                                pixelCount++;
                            }
                        }
                    }
                }
            }

            return pixelCount > 0 ? greenSum / pixelCount : 0;

        } catch (Exception e) {
            Log.e(TAG, "Error in YUV processing", e);
            return extractGreenChannelFromBitmap(imageProxy);
        }
    }

    /**
     * Fallback method using bitmap conversion (less efficient but more reliable)
     */
    @OptIn(markerClass = ExperimentalGetImage.class)
    private float extractGreenChannelFromBitmap(androidx.camera.core.ImageProxy imageProxy) {
        try {
            Image image = imageProxy.getImage();
            if (image == null) return 0;

            // Convert to bitmap
            Bitmap bitmap = imageProxyToBitmap(imageProxy);
            if (bitmap == null) return 0;

            // Sample center region
            int centerX = bitmap.getWidth() / 2;
            int centerY = bitmap.getHeight() / 2;
            int sampleSize = Math.min(bitmap.getWidth(), bitmap.getHeight()) / 6;

            float greenSum = 0;
            int pixelCount = 0;

            for (int x = centerX - sampleSize/2; x < centerX + sampleSize/2; x += 2) {
                for (int y = centerY - sampleSize/2; y < centerY + sampleSize/2; y += 2) {
                    if (x >= 0 && x < bitmap.getWidth() && y >= 0 && y < bitmap.getHeight()) {
                        int pixel = bitmap.getPixel(x, y);
                        int green = (pixel >> 8) & 0xFF;
                        greenSum += green;
                        pixelCount++;
                    }
                }
            }

            bitmap.recycle();
            return pixelCount > 0 ? greenSum / pixelCount : 0;

        } catch (Exception e) {
            Log.e(TAG, "Error in bitmap processing", e);
            return 0;
        }
    }

    /**
     * Convert ImageProxy to Bitmap
     */
    @OptIn(markerClass = ExperimentalGetImage.class)
    private Bitmap imageProxyToBitmap(androidx.camera.core.ImageProxy imageProxy) {
        try {
            Image image = imageProxy.getImage();
            if (image == null) return null;

            Image.Plane[] planes = image.getPlanes();
            ByteBuffer yBuffer = planes[0].getBuffer();
            ByteBuffer uBuffer = planes[1].getBuffer();
            ByteBuffer vBuffer = planes[2].getBuffer();

            int ySize = yBuffer.remaining();
            int uSize = uBuffer.remaining();
            int vSize = vBuffer.remaining();

            byte[] nv21 = new byte[ySize + uSize + vSize];
            yBuffer.get(nv21, 0, ySize);
            vBuffer.get(nv21, ySize, vSize);
            uBuffer.get(nv21, ySize + vSize, uSize);

            YuvImage yuvImage = new YuvImage(nv21, ImageFormat.NV21,
                    image.getWidth(), image.getHeight(), null);

            ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
            yuvImage.compressToJpeg(new Rect(0, 0,
                    image.getWidth(), image.getHeight()), 90, outputStream);

            byte[] jpegArray = outputStream.toByteArray();
            return BitmapFactory.decodeByteArray(jpegArray, 0, jpegArray.length);

        } catch (Exception e) {
            Log.e(TAG, "Error converting ImageProxy to Bitmap", e);
            return null;
        }
    }

    /**
     * Check if finger is properly placed on camera
     */
    public static boolean isFingerDetected(float greenValue) {
        return greenValue > FINGER_DETECTION_THRESHOLD;
    }

    /**
     * Get quality score of the signal (0-100)
     */
    public static int getSignalQuality(float greenValue) {
        if (greenValue < 100) return 0;
        if (greenValue > 250) return 100;
        return (int) ((greenValue - 100) / 150.0f * 100);
    }
}