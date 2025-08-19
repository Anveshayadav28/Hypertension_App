package com.ppgapp.hypertension.activities;

import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.Lifecycle;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.ProgressBar;

import com.ppgapp.hypertension.R;
import com.ppgapp.hypertension.database.DatabaseHelper;
import com.ppgapp.hypertension.database.User;
import com.ppgapp.hypertension.utils.ValidationUtils;

public class SignupActivity extends AppCompatActivity {
    private static final String TAG = "SignupActivity";

    private EditText etName, etEmail, etPassword, etConfirmPassword, etAge;
    private RadioGroup rgGender;
    private RadioButton rbMale, rbFemale;
    private Button btnSignup;
    private TextView tvLogin;
    private ProgressBar progressBar;
    private DatabaseHelper databaseHelper;
    private SharedPreferences sharedPreferences;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_signup);

        try {
            initViews();
            setupClickListeners();

            if (savedInstanceState != null) {
                // Restore saved form data
                etName.setText(savedInstanceState.getString("name", ""));
                etEmail.setText(savedInstanceState.getString("email", ""));
                etPassword.setText(savedInstanceState.getString("password", ""));
                etConfirmPassword.setText(savedInstanceState.getString("confirmPassword", ""));
                etAge.setText(savedInstanceState.getString("age", ""));
            }

        } catch (Exception e) {
            Log.e(TAG, "Error in onCreate", e);
            Toast.makeText(this, "Failed to initialize signup page", Toast.LENGTH_SHORT).show();
            finish();
        }
    }

    private void initViews() {
        etName = findViewById(R.id.etName);
        etEmail = findViewById(R.id.etEmail);
        etPassword = findViewById(R.id.etPassword);
        etConfirmPassword = findViewById(R.id.etConfirmPassword);
        etAge = findViewById(R.id.etAge);
        rgGender = findViewById(R.id.rgGender);
        rbMale = findViewById(R.id.rbMale);
        rbFemale = findViewById(R.id.rbFemale);
        btnSignup = findViewById(R.id.btnSignup);
        tvLogin = findViewById(R.id.tvLogin);
        progressBar = findViewById(R.id.progressBar);

        databaseHelper = new DatabaseHelper(this);
        sharedPreferences = getSharedPreferences("PPGAppPrefs", MODE_PRIVATE);
    }

    private void setupClickListeners() {
        btnSignup.setOnClickListener(v -> attemptSignup());
        tvLogin.setOnClickListener(v -> navigateToLogin());
    }

    private void attemptSignup() {
        String name = etName.getText().toString().trim();
        String email = etEmail.getText().toString().trim();
        String password = etPassword.getText().toString().trim();
        String confirmPassword = etConfirmPassword.getText().toString().trim();
        String ageStr = etAge.getText().toString().trim();

        etName.setError(null);
        etEmail.setError(null);
        etPassword.setError(null);
        etConfirmPassword.setError(null);
        etAge.setError(null);

        boolean cancel = false;
        View focusView = null;

        int selectedGenderId = rgGender.getCheckedRadioButtonId();
        if (selectedGenderId == -1) {
            Toast.makeText(this, "Please select your gender", Toast.LENGTH_SHORT).show();
            return;
        }

        int age = 0;
        if (TextUtils.isEmpty(ageStr)) {
            etAge.setError("Age is required");
            focusView = etAge;
            cancel = true;
        } else {
            try {
                age = Integer.parseInt(ageStr);
                if (age < 18 || age > 100) {
                    etAge.setError("Age must be between 18 and 100");
                    focusView = etAge;
                    cancel = true;
                }
            } catch (NumberFormatException e) {
                etAge.setError("Please enter a valid age");
                focusView = etAge;
                cancel = true;
            }
        }

        if (!password.equals(confirmPassword)) {
            etConfirmPassword.setError("Passwords do not match");
            focusView = etConfirmPassword;
            cancel = true;
        }

        if (TextUtils.isEmpty(password)) {
            etPassword.setError("Password is required");
            focusView = etPassword;
            cancel = true;
        } else if (password.length() < 6) {
            etPassword.setError("Password must be at least 6 characters");
            focusView = etPassword;
            cancel = true;
        }

        if (TextUtils.isEmpty(email)) {
            etEmail.setError("Email is required");
            focusView = etEmail;
            cancel = true;
        } else if (!ValidationUtils.isValidEmail(email)) {
            etEmail.setError("Please enter a valid email address");
            focusView = etEmail;
            cancel = true;
        }

        if (TextUtils.isEmpty(name)) {
            etName.setError("Name is required");
            focusView = etName;
            cancel = true;
        } else if (name.length() < 2) {
            etName.setError("Name must be at least 2 characters");
            focusView = etName;
            cancel = true;
        }

        if (cancel) {
            if (focusView != null) focusView.requestFocus();
        } else {
            showProgress(true);
            String gender = selectedGenderId == R.id.rbMale ? "Male" : "Female";

            // Logging signup attempt
            Log.d(TAG, "Attempting signup for user: " + email);

            performSignup(name, email, password, age, gender);
        }
    }

    private void performSignup(String name, String email, String password, int age, String gender) {
        new Thread(() -> {
            try {
                Thread.sleep(1000); // simulate processing

                boolean userExists = databaseHelper.checkUserExists(email);

                runOnUiThread(() -> {
                    showProgress(false);
                    if (userExists) {
                        etEmail.setError("An account with this email already exists");
                        etEmail.requestFocus();
                    } else {
                        User newUser = new User(name, email, password, age, gender);
                        long userId = databaseHelper.addUser(newUser);

                        if (userId > 0) {
                            newUser.setId(userId);
                            saveUserSession(newUser);
                            Toast.makeText(SignupActivity.this, "Account created successfully! Welcome, " + name + "!", Toast.LENGTH_LONG).show();

                            // Lifecycle-safe navigation with added logs
                            navigateToLogin();
                        } else {
                            Toast.makeText(SignupActivity.this, "Failed to create account. Please try again.", Toast.LENGTH_LONG).show();
                        }
                    }
                });
            } catch (InterruptedException e) {
                Log.e(TAG, "Signup thread interrupted", e);
                runOnUiThread(() -> Toast.makeText(SignupActivity.this, "Signup process was interrupted", Toast.LENGTH_SHORT).show());
            } catch (Exception e) {
                Log.e(TAG, "Error during signup", e);
                runOnUiThread(() -> Toast.makeText(SignupActivity.this, "An error occurred during signup", Toast.LENGTH_SHORT).show());
            }
        }).start();
    }

    private void saveUserSession(User user) {
        try {
            SharedPreferences.Editor editor = sharedPreferences.edit();
            editor.putBoolean("isLoggedIn", true);
            editor.putLong("userId", user.getId());
            editor.putString("userName", user.getName());
            editor.putString("userEmail", user.getEmail());
            editor.putInt("userAge", user.getAge());
            editor.putString("userGender", user.getGender());
            editor.apply();
        } catch (Exception e) {
            Log.e(TAG, "Error saving user session", e);
        }
    }

    private void showProgress(boolean show) {
        try {
            progressBar.setVisibility(show ? View.VISIBLE : View.GONE);
            btnSignup.setEnabled(!show);
            btnSignup.setText(show ? "Creating Account..." : "Create Account");
        } catch (Exception e) {
            Log.e(TAG, "Error showing progress", e);
        }
    }

    // ✅ Lifecycle-safe navigation with logging
    private void navigateToLogin() {
        if (!isDestroyed() && !isFinishing()) {
            Log.d("Navigation", "Attempting to start LoginActivity from: " + this.getClass().getSimpleName());
            Log.d("Navigation", "App state - isResumed: " + getLifecycle().getCurrentState().isAtLeast(Lifecycle.State.RESUMED));

            if (getLifecycle().getCurrentState().isAtLeast(Lifecycle.State.RESUMED)) {
                startActivity(new Intent(SignupActivity.this, LoginActivity.class));
                finish();
            } else {
                Log.w(TAG, "Cannot navigate to login - app not in foreground");
            }
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (databaseHelper != null) databaseHelper.close();
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString("name", etName.getText().toString());
        outState.putString("email", etEmail.getText().toString());
        outState.putString("password", etPassword.getText().toString());
        outState.putString("confirmPassword", etConfirmPassword.getText().toString());
        outState.putString("age", etAge.getText().toString());
    }

    @Override
    protected void onRestoreInstanceState(Bundle savedInstanceState) {
        super.onRestoreInstanceState(savedInstanceState);
        etName.setText(savedInstanceState.getString("name"));
        etEmail.setText(savedInstanceState.getString("email"));
        etPassword.setText(savedInstanceState.getString("password"));
        etConfirmPassword.setText(savedInstanceState.getString("confirmPassword"));
        etAge.setText(savedInstanceState.getString("age"));
    }
}
