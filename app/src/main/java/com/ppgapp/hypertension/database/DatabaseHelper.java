package com.ppgapp.hypertension.database;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import android.util.Log;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.List;

public class DatabaseHelper extends SQLiteOpenHelper {

    private static final String DATABASE_NAME = "HypertensionClassifier.db";
    private static final int DATABASE_VERSION = 2; // Updated version to handle schema changes
    private static final String TAG = "DatabaseHelper";

    // Users table
    private static final String TABLE_USERS = "users";
    private static final String COLUMN_USER_ID = "id";
    private static final String COLUMN_USERNAME = "username";
    private static final String COLUMN_EMAIL = "email";
    private static final String COLUMN_PASSWORD_HASH = "password_hash";
    private static final String COLUMN_AGE = "age";
    private static final String COLUMN_GENDER = "gender";
    private static final String COLUMN_CREATED_AT = "created_at";

    // Measurements table
    private static final String TABLE_MEASUREMENTS = "measurements";
    private static final String COLUMN_MEASUREMENT_ID = "id";
    private static final String COLUMN_MEASUREMENT_USER_ID = "user_id";
    private static final String COLUMN_SYSTOLIC = "systolic";
    private static final String COLUMN_DIASTOLIC = "diastolic";
    private static final String COLUMN_HEART_RATE = "heart_rate";
    private static final String COLUMN_CLASSIFICATION_RESULT = "classification_result";
    private static final String COLUMN_CONFIDENCE_SCORE = "confidence_score";
    private static final String COLUMN_MEASUREMENT_DATE = "measurement_date";
    private static final String COLUMN_FEATURES_JSON = "features_json";

    // SQL statements
    private static final String CREATE_USERS_TABLE = "CREATE TABLE " + TABLE_USERS + "("
            + COLUMN_USER_ID + " INTEGER PRIMARY KEY AUTOINCREMENT,"
            + COLUMN_USERNAME + " TEXT UNIQUE NOT NULL,"
            + COLUMN_EMAIL + " TEXT UNIQUE NOT NULL,"
            + COLUMN_PASSWORD_HASH + " TEXT NOT NULL,"
            + COLUMN_AGE + " INTEGER,"
            + COLUMN_GENDER + " TEXT,"
            + COLUMN_CREATED_AT + " INTEGER NOT NULL"
            + ")";

    private static final String CREATE_MEASUREMENTS_TABLE = "CREATE TABLE " + TABLE_MEASUREMENTS + "("
            + COLUMN_MEASUREMENT_ID + " INTEGER PRIMARY KEY AUTOINCREMENT,"
            + COLUMN_MEASUREMENT_USER_ID + " INTEGER NOT NULL,"
            + COLUMN_SYSTOLIC + " INTEGER,"
            + COLUMN_DIASTOLIC + " INTEGER,"
            + COLUMN_HEART_RATE + " INTEGER,"
            + COLUMN_CLASSIFICATION_RESULT + " TEXT NOT NULL,"
            + COLUMN_CONFIDENCE_SCORE + " REAL NOT NULL,"
            + COLUMN_MEASUREMENT_DATE + " INTEGER NOT NULL,"
            + COLUMN_FEATURES_JSON + " TEXT NOT NULL,"
            + "FOREIGN KEY(" + COLUMN_MEASUREMENT_USER_ID + ") REFERENCES "
            + TABLE_USERS + "(" + COLUMN_USER_ID + ")"
            + ")";

    public DatabaseHelper(Context context) {
        super(context, DATABASE_NAME, null, DATABASE_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        Log.d(TAG, "Creating database tables");
        db.execSQL(CREATE_USERS_TABLE);
        db.execSQL(CREATE_MEASUREMENTS_TABLE);
        Log.d(TAG, "Database tables created successfully");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        Log.w(TAG, "Upgrading database from version " + oldVersion + " to " + newVersion);

        if (oldVersion < 2) {
            try {
                db.execSQL("ALTER TABLE " + TABLE_USERS + " ADD COLUMN " + COLUMN_AGE + " INTEGER");
                db.execSQL("ALTER TABLE " + TABLE_USERS + " ADD COLUMN " + COLUMN_GENDER + " TEXT");
            } catch (Exception e) {
                Log.e(TAG, "Error upgrading users table, recreating...", e);
            }

            db.execSQL("DROP TABLE IF EXISTS " + TABLE_MEASUREMENTS);
            db.execSQL(CREATE_MEASUREMENTS_TABLE);
        }
    }

    // User management methods
    public long createUser(String username, String email, String password) {
        return createUser(username, email, password, 0, null);
    }

    public long createUser(String username, String email, String password, int age, String gender) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues values = new ContentValues();

        values.put(COLUMN_USERNAME, username);
        values.put(COLUMN_EMAIL, email);
        values.put(COLUMN_PASSWORD_HASH, hashPassword(password));
        values.put(COLUMN_AGE, age);
        values.put(COLUMN_GENDER, gender);
        values.put(COLUMN_CREATED_AT, System.currentTimeMillis());

        long userId = db.insert(TABLE_USERS, null, values);
        db.close();

        Log.d(TAG, "Created user with ID: " + userId + ", Username: " + username);
        return userId;
    }

    public User authenticateUser(String username, String password) {
        SQLiteDatabase db = this.getReadableDatabase();
        String hashedPassword = hashPassword(password);

        String[] columns = {COLUMN_USER_ID, COLUMN_USERNAME, COLUMN_EMAIL, COLUMN_AGE, COLUMN_GENDER, COLUMN_CREATED_AT};
        String selection = COLUMN_USERNAME + " = ? AND " + COLUMN_PASSWORD_HASH + " = ?";
        String[] selectionArgs = {username, hashedPassword};

        Cursor cursor = db.query(TABLE_USERS, columns, selection, selectionArgs, null, null, null);

        User user = null;
        if (cursor.moveToFirst()) {
            user = new User();
            user.setId(cursor.getLong(cursor.getColumnIndexOrThrow(COLUMN_USER_ID)));
            user.setName(cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_USERNAME)));
            user.setEmail(cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_EMAIL)));
            user.setAge(cursor.getInt(cursor.getColumnIndexOrThrow(COLUMN_AGE)));
            user.setGender(cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_GENDER)));
            user.setCreatedAt(cursor.getLong(cursor.getColumnIndexOrThrow(COLUMN_CREATED_AT)));

            Log.d(TAG, "User authenticated successfully: " + user.getName() + " (ID: " + user.getId() + ")");
        } else {
            Log.d(TAG, "Authentication failed for username: " + username);
        }

        cursor.close();
        db.close();
        return user;
    }

    public User authenticateUserByEmail(String email, String password) {
        SQLiteDatabase db = this.getReadableDatabase();
        String hashedPassword = hashPassword(password);

        String[] columns = {COLUMN_USER_ID, COLUMN_USERNAME, COLUMN_EMAIL, COLUMN_AGE, COLUMN_GENDER, COLUMN_CREATED_AT};
        String selection = COLUMN_EMAIL + " = ? AND " + COLUMN_PASSWORD_HASH + " = ?";
        String[] selectionArgs = {email, hashedPassword};

        Cursor cursor = db.query(TABLE_USERS, columns, selection, selectionArgs, null, null, null);

        User user = null;
        if (cursor.moveToFirst()) {
            user = new User();
            user.setId(cursor.getLong(cursor.getColumnIndexOrThrow(COLUMN_USER_ID)));
            user.setName(cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_USERNAME)));
            user.setEmail(cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_EMAIL)));
            user.setAge(cursor.getInt(cursor.getColumnIndexOrThrow(COLUMN_AGE)));
            user.setGender(cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_GENDER)));
            user.setCreatedAt(cursor.getLong(cursor.getColumnIndexOrThrow(COLUMN_CREATED_AT)));

            Log.d(TAG, "User authenticated by email successfully: " + user.getName() + " (ID: " + user.getId() + ")");
        } else {
            Log.d(TAG, "Authentication failed for email: " + email);
        }

        cursor.close();
        db.close();
        return user;
    }

    public boolean isUsernameExists(String username) {
        SQLiteDatabase db = this.getReadableDatabase();
        String[] columns = {COLUMN_USER_ID};
        String selection = COLUMN_USERNAME + " = ?";
        String[] selectionArgs = {username};

        Cursor cursor = db.query(TABLE_USERS, columns, selection, selectionArgs, null, null, null);
        boolean exists = cursor.getCount() > 0;

        cursor.close();
        db.close();
        return exists;
    }

    public boolean isEmailExists(String email) {
        SQLiteDatabase db = this.getReadableDatabase();
        String[] columns = {COLUMN_USER_ID};
        String selection = COLUMN_EMAIL + " = ?";
        String[] selectionArgs = {email};

        Cursor cursor = db.query(TABLE_USERS, columns, selection, selectionArgs, null, null, null);
        boolean exists = cursor.getCount() > 0;

        cursor.close();
        db.close();
        return exists;
    }

    public boolean checkUserExists(String email) {
        return isEmailExists(email);
    }

    public long addUser(User user) {
        return createUser(user.getName(), user.getEmail(), user.getPassword(), user.getAge(), user.getGender());
    }

    // Inner class for backward compatibility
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

    // Measurement management methods
    public long saveMeasurement(long userId, ClassificationResult result, String featuresJson) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues values = new ContentValues();

        values.put(COLUMN_MEASUREMENT_USER_ID, userId);
        values.put(COLUMN_CLASSIFICATION_RESULT, result.getClassification());
        values.put(COLUMN_CONFIDENCE_SCORE, result.getConfidence());
        values.put(COLUMN_MEASUREMENT_DATE, System.currentTimeMillis());
        values.put(COLUMN_FEATURES_JSON, featuresJson);

        long measurementId = db.insert(TABLE_MEASUREMENTS, null, values);
        db.close();

        Log.d(TAG, "Saved measurement with ID: " + measurementId + " for user: " + userId);
        return measurementId;
    }

    public long addMeasurement(MeasurementRecord record) {
        SQLiteDatabase db = this.getWritableDatabase();
        long result = -1;
        try {
            Log.d(TAG, "addMeasurement: Starting to save measurement for userId: " + record.getUserId());

            ContentValues values = new ContentValues();
            values.put(COLUMN_MEASUREMENT_USER_ID, record.getUserId());
            // ✅ Columns are INTEGER in schema; round floats to avoid type issues on some devices
            values.put(COLUMN_SYSTOLIC, Math.round(record.getSystolic()));
            values.put(COLUMN_DIASTOLIC, Math.round(record.getDiastolic()));
            values.put(COLUMN_HEART_RATE, Math.round(record.getHeartRate()));
            values.put(COLUMN_CLASSIFICATION_RESULT, record.getClassification());
            values.put(COLUMN_CONFIDENCE_SCORE, record.getConfidence());
            values.put(COLUMN_FEATURES_JSON, record.getPpgFeatures() == null ? "" : record.getPpgFeatures());
            values.put(COLUMN_MEASUREMENT_DATE, System.currentTimeMillis());

            Log.d(TAG, "addMeasurement: Inserting values: " + values.toString());

            result = db.insert(TABLE_MEASUREMENTS, null, values);
            if (result == -1) {
                Log.e(TAG, "addMeasurement: insert failed");
            } else {
                Log.d(TAG, "addMeasurement: Successfully inserted with ID: " + result);
            }
        } catch (Exception e) {
            Log.e(TAG, "addMeasurement: exception while inserting", e);
            result = -1;
        } finally {
            db.close();
        }
        return result;
    }

    public List<MeasurementRecord> getUserMeasurements(long userId) {
        SQLiteDatabase db = this.getReadableDatabase();
        List<MeasurementRecord> measurements = new ArrayList<>();

        Log.d(TAG, "getUserMeasurements: Querying for userId: " + userId);

        String[] columns = {
                COLUMN_MEASUREMENT_ID,
                COLUMN_SYSTOLIC,
                COLUMN_DIASTOLIC,
                COLUMN_HEART_RATE,
                COLUMN_CLASSIFICATION_RESULT,
                COLUMN_CONFIDENCE_SCORE,
                COLUMN_MEASUREMENT_DATE,
                COLUMN_FEATURES_JSON
        };

        String selection = COLUMN_MEASUREMENT_USER_ID + " = ?";
        String[] selectionArgs = {String.valueOf(userId)};
        String orderBy = COLUMN_MEASUREMENT_DATE + " DESC";

        Log.d(TAG, "getUserMeasurements: SQL Query - SELECT * FROM " + TABLE_MEASUREMENTS +
                " WHERE " + COLUMN_MEASUREMENT_USER_ID + " = " + userId + " ORDER BY " + orderBy);

        Cursor cursor = db.query(TABLE_MEASUREMENTS, columns, selection, selectionArgs, null, null, orderBy);

        Log.d(TAG, "getUserMeasurements: Query returned " + cursor.getCount() + " records");

        while (cursor.moveToNext()) {
            MeasurementRecord record = new MeasurementRecord();
            record.setId(cursor.getLong(cursor.getColumnIndexOrThrow(COLUMN_MEASUREMENT_ID)));
            record.setUserId(userId);
            record.setSystolic(cursor.getInt(cursor.getColumnIndexOrThrow(COLUMN_SYSTOLIC)));
            record.setDiastolic(cursor.getInt(cursor.getColumnIndexOrThrow(COLUMN_DIASTOLIC)));
            record.setHeartRate(cursor.getInt(cursor.getColumnIndexOrThrow(COLUMN_HEART_RATE)));
            record.setClassification(cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_CLASSIFICATION_RESULT)));
            record.setConfidence(cursor.getFloat(cursor.getColumnIndexOrThrow(COLUMN_CONFIDENCE_SCORE)));
            record.setMeasurementDate(cursor.getLong(cursor.getColumnIndexOrThrow(COLUMN_MEASUREMENT_DATE)));
            record.setPpgFeatures(cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_FEATURES_JSON)));
            measurements.add(record);

            Log.d(TAG, "getUserMeasurements: Added record ID " + record.getId() +
                    ": " + record.getBloodPressureString() + " - " + record.getClassification());
        }

        cursor.close();
        db.close();

        Log.d(TAG, "getUserMeasurements: Returning " + measurements.size() + " measurements");
        return measurements;
    }

    public MeasurementRecord getLatestMeasurement(long userId) {
        SQLiteDatabase db = this.getReadableDatabase();
        MeasurementRecord record = null;

        Log.d(TAG, "getLatestMeasurement: Querying for userId: " + userId);

        String[] columns = {
                COLUMN_MEASUREMENT_ID,
                COLUMN_SYSTOLIC,
                COLUMN_DIASTOLIC,
                COLUMN_HEART_RATE,
                COLUMN_CLASSIFICATION_RESULT,
                COLUMN_CONFIDENCE_SCORE,
                COLUMN_MEASUREMENT_DATE,
                COLUMN_FEATURES_JSON
        };

        String selection = COLUMN_MEASUREMENT_USER_ID + " = ?";
        String[] selectionArgs = {String.valueOf(userId)};
        String orderBy = COLUMN_MEASUREMENT_DATE + " DESC";
        String limit = "1";

        Cursor cursor = db.query(
                TABLE_MEASUREMENTS,
                columns,
                selection,
                selectionArgs,
                null,
                null,
                orderBy,
                limit
        );

        if (cursor != null && cursor.moveToFirst()) {
            record = new MeasurementRecord();
            record.setId(cursor.getLong(cursor.getColumnIndexOrThrow(COLUMN_MEASUREMENT_ID)));
            record.setUserId(userId);
            record.setSystolic(cursor.getInt(cursor.getColumnIndexOrThrow(COLUMN_SYSTOLIC)));
            record.setDiastolic(cursor.getInt(cursor.getColumnIndexOrThrow(COLUMN_DIASTOLIC)));
            record.setHeartRate(cursor.getInt(cursor.getColumnIndexOrThrow(COLUMN_HEART_RATE)));
            record.setClassification(cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_CLASSIFICATION_RESULT)));
            record.setConfidence(cursor.getFloat(cursor.getColumnIndexOrThrow(COLUMN_CONFIDENCE_SCORE)));
            record.setMeasurementDate(cursor.getLong(cursor.getColumnIndexOrThrow(COLUMN_MEASUREMENT_DATE)));
            record.setPpgFeatures(cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_FEATURES_JSON)));

            Log.d(TAG, "getLatestMeasurement: Found latest measurement: " + record.getBloodPressureString());
        } else {
            Log.d(TAG, "getLatestMeasurement: No measurements found for userId: " + userId);
        }

        if (cursor != null) cursor.close();
        db.close();
        return record;
    }

    // ✅ NEW DEBUG METHODS
    public List<MeasurementRecord> getAllMeasurements() {
        SQLiteDatabase db = this.getReadableDatabase();
        List<MeasurementRecord> measurements = new ArrayList<>();

        String[] columns = {
                COLUMN_MEASUREMENT_ID,
                COLUMN_MEASUREMENT_USER_ID,
                COLUMN_SYSTOLIC,
                COLUMN_DIASTOLIC,
                COLUMN_HEART_RATE,
                COLUMN_CLASSIFICATION_RESULT,
                COLUMN_CONFIDENCE_SCORE,
                COLUMN_MEASUREMENT_DATE,
                COLUMN_FEATURES_JSON
        };

        String orderBy = COLUMN_MEASUREMENT_DATE + " DESC";

        Cursor cursor = db.query(TABLE_MEASUREMENTS, columns, null, null, null, null, orderBy);

        Log.d(TAG, "getAllMeasurements: Found " + cursor.getCount() + " total measurements");

        while (cursor.moveToNext()) {
            MeasurementRecord record = new MeasurementRecord();
            record.setId(cursor.getLong(cursor.getColumnIndexOrThrow(COLUMN_MEASUREMENT_ID)));
            record.setUserId(cursor.getLong(cursor.getColumnIndexOrThrow(COLUMN_MEASUREMENT_USER_ID)));
            record.setSystolic(cursor.getInt(cursor.getColumnIndexOrThrow(COLUMN_SYSTOLIC)));
            record.setDiastolic(cursor.getInt(cursor.getColumnIndexOrThrow(COLUMN_DIASTOLIC)));
            record.setHeartRate(cursor.getInt(cursor.getColumnIndexOrThrow(COLUMN_HEART_RATE)));
            record.setClassification(cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_CLASSIFICATION_RESULT)));
            record.setConfidence(cursor.getFloat(cursor.getColumnIndexOrThrow(COLUMN_CONFIDENCE_SCORE)));
            record.setMeasurementDate(cursor.getLong(cursor.getColumnIndexOrThrow(COLUMN_MEASUREMENT_DATE)));
            record.setPpgFeatures(cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_FEATURES_JSON)));
            measurements.add(record);
        }

        cursor.close();
        db.close();
        return measurements;
    }

    public void debugPrintAllMeasurements() {
        Log.d(TAG, "=== DEBUG: All Measurements ===");
        SQLiteDatabase db = this.getReadableDatabase();
        Cursor cursor = db.rawQuery("SELECT * FROM " + TABLE_MEASUREMENTS, null);
        Log.d(TAG, "Total measurements in database: " + cursor.getCount());

        while (cursor.moveToNext()) {
            long userId = cursor.getLong(cursor.getColumnIndexOrThrow(COLUMN_MEASUREMENT_USER_ID));
            String bp = cursor.getInt(cursor.getColumnIndexOrThrow(COLUMN_SYSTOLIC)) + "/" +
                    cursor.getInt(cursor.getColumnIndexOrThrow(COLUMN_DIASTOLIC));
            String classification = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_CLASSIFICATION_RESULT));
            long date = cursor.getLong(cursor.getColumnIndexOrThrow(COLUMN_MEASUREMENT_DATE));

            Log.d(TAG, "Measurement: userId=" + userId + ", BP=" + bp +
                    ", classification=" + classification + ", date=" + date);
        }
        cursor.close();
        db.close();
        Log.d(TAG, "=== END DEBUG ===");
    }

    public void debugPrintAllUsers() {
        Log.d(TAG, "=== DEBUG: All Users ===");
        SQLiteDatabase db = this.getReadableDatabase();
        Cursor cursor = db.rawQuery("SELECT * FROM " + TABLE_USERS, null);
        Log.d(TAG, "Total users in database: " + cursor.getCount());

        while (cursor.moveToNext()) {
            long userId = cursor.getLong(cursor.getColumnIndexOrThrow(COLUMN_USER_ID));
            String username = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_USERNAME));
            String email = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_EMAIL));

            Log.d(TAG, "User: ID=" + userId + ", username=" + username + ", email=" + email);
        }
        cursor.close();
        db.close();
        Log.d(TAG, "=== END DEBUG ===");
    }

    public int getMeasurementCountForUser(long userId) {
        SQLiteDatabase db = this.getReadableDatabase();
        String selection = COLUMN_MEASUREMENT_USER_ID + " = ?";
        String[] selectionArgs = {String.valueOf(userId)};

        Cursor cursor = db.query(TABLE_MEASUREMENTS, new String[]{"COUNT(*)"}, selection, selectionArgs, null, null, null);
        int count = 0;
        if (cursor.moveToFirst()) {
            count = cursor.getInt(0);
        }
        cursor.close();
        db.close();

        Log.d(TAG, "getMeasurementCountForUser: User " + userId + " has " + count + " measurements");
        return count;
    }

    public void clearAllMeasurements() {
        SQLiteDatabase db = this.getWritableDatabase();
        int deletedRows = db.delete(TABLE_MEASUREMENTS, null, null);
        db.close();
        Log.d(TAG, "clearAllMeasurements: Deleted " + deletedRows + " measurements");
    }
    // Add this method to your DatabaseHelper.java class

    /**
     * Delete a measurement record by ID
     * @param measurementId The ID of the measurement to delete
     * @return true if deletion was successful, false otherwise
     */
    public boolean deleteMeasurement(long measurementId) {
        SQLiteDatabase db = this.getWritableDatabase();
        try {
            Log.d(TAG, "deleteMeasurement: Attempting to delete measurement ID: " + measurementId);

            String whereClause = COLUMN_MEASUREMENT_ID + " = ?";
            String[] whereArgs = {String.valueOf(measurementId)};

            int rowsDeleted = db.delete(TABLE_MEASUREMENTS, whereClause, whereArgs);

            Log.d(TAG, "deleteMeasurement: Rows deleted: " + rowsDeleted);

            return rowsDeleted > 0;
        } catch (Exception e) {
            Log.e(TAG, "Error deleting measurement", e);
            return false;
        } finally {
            db.close();
        }
    }

    /**
     * Delete all measurements for a specific user
     * @param userId The user ID
     * @return Number of measurements deleted
     */
    public int deleteAllUserMeasurements(long userId) {
        SQLiteDatabase db = this.getWritableDatabase();
        try {
            Log.d(TAG, "deleteAllUserMeasurements: Deleting all measurements for user ID: " + userId);

            String whereClause = COLUMN_MEASUREMENT_USER_ID + " = ?";
            String[] whereArgs = {String.valueOf(userId)};

            int rowsDeleted = db.delete(TABLE_MEASUREMENTS, whereClause, whereArgs);

            Log.d(TAG, "deleteAllUserMeasurements: Rows deleted: " + rowsDeleted);

            return rowsDeleted;
        } catch (Exception e) {
            Log.e(TAG, "Error deleting user measurements", e);
            return 0;
        } finally {
            db.close();
        }
    }

    private String hashPassword(String password) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(password.getBytes());
            StringBuilder hexString = new StringBuilder();

            for (byte b : hash) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) {
                    hexString.append('0');
                }
                hexString.append(hex);
            }

            return hexString.toString();
        } catch (NoSuchAlgorithmException e) {
            Log.e(TAG, "Error hashing password", e);
            return password; // Fallback (not secure, but prevents app crash)
        }
    }
}