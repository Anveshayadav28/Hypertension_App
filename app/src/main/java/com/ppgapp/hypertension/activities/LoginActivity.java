package com.ppgapp.hypertension.activities;

import androidx.appcompat.app.AppCompatActivity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.ProgressBar;

import com.ppgapp.hypertension.R;
import com.ppgapp.hypertension.database.DatabaseHelper;
import com.ppgapp.hypertension.database.User;
import com.ppgapp.hypertension.utils.ValidationUtils;



public class LoginActivity extends AppCompatActivity {
    private static final String TAG = "LoginActivity";
    private EditText etEmail, etPassword;
    private Button btnLogin;
    private TextView tvSignup, tvForgotPassword;
    private ProgressBar progressBar;
    private DatabaseHelper databaseHelper;
    private SharedPreferences sharedPreferences;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);

        try {
            initViews();
            setupClickListeners();
        } catch (Exception e) {
            Log.e(TAG, "Error in onCreate", e);
            Toast.makeText(this, "Failed to initialize login page", Toast.LENGTH_SHORT).show();
            finish();
        }
    }

    private void initViews() {
        etEmail = findViewById(R.id.etEmail);
        etPassword = findViewById(R.id.etPassword);
        btnLogin = findViewById(R.id.btnLogin);
        tvSignup = findViewById(R.id.tvSignup);
        tvForgotPassword = findViewById(R.id.tvForgotPassword);
        progressBar = findViewById(R.id.progressBar);

        // Verify all views are found
        if (etEmail == null || etPassword == null || btnLogin == null ||
                tvSignup == null || progressBar == null) {
            throw new RuntimeException("One or more views not found in layout");
        }

        databaseHelper = new DatabaseHelper(this);
        sharedPreferences = getSharedPreferences("PPGAppPrefs", MODE_PRIVATE);
    }

    private void setupClickListeners() {
        btnLogin.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                try {
                    attemptLogin();
                } catch (Exception e) {
                    Log.e(TAG, "Error in login attempt", e);
                    showProgress(false);
                    Toast.makeText(LoginActivity.this, "An error occurred during login. Please try again.", Toast.LENGTH_SHORT).show();
                }
            }
        });

        tvSignup.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(LoginActivity.this, SignupActivity.class);
                startActivity(intent);
            }
        });

        if (tvForgotPassword != null) {
            tvForgotPassword.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    // TODO: Implement forgot password functionality
                    Toast.makeText(LoginActivity.this, "Forgot password feature coming soon!", Toast.LENGTH_SHORT).show();
                }
            });
        }
    }

    private void attemptLogin() {
        String email = etEmail.getText().toString().trim();
        String password = etPassword.getText().toString().trim();

        // Reset errors
        etEmail.setError(null);
        etPassword.setError(null);

        boolean cancel = false;
        View focusView = null;

        // Check for valid password
        if (TextUtils.isEmpty(password)) {
            etPassword.setError("Password is required");
            focusView = etPassword;
            cancel = true;
        } else if (password.length() < 6) {
            etPassword.setError("Password must be at least 6 characters");
            focusView = etPassword;
            cancel = true;
        }

        // Check for valid email
        if (TextUtils.isEmpty(email)) {
            etEmail.setError("Email is required");
            focusView = etEmail;
            cancel = true;
        } else if (!ValidationUtils.isValidEmail(email)) {
            etEmail.setError("Please enter a valid email address");
            focusView = etEmail;
            cancel = true;
        }

        if (cancel) {
            if (focusView != null) {
                focusView.requestFocus();
            }
        } else {
            showProgress(true);
            performLogin(email, password);
        }
    }

    private void performLogin(String email, String password) {
        // Use Thread for background processing
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    // Simulate processing time
                    Thread.sleep(1000);

                    User user = databaseHelper.authenticateUserByEmail(email, password);

                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            try {
                                showProgress(false);

                                if (user != null) {
                                    // Login successful
                                    saveUserSession(user);
                                    Toast.makeText(LoginActivity.this, "Welcome back, " + user.getName() + "!", Toast.LENGTH_SHORT).show();

                                    Intent intent = new Intent(LoginActivity.this, DashboardActivity.class);
                                    startActivity(intent);
                                    finish();
                                } else {
                                    // Login failed
                                    Toast.makeText(LoginActivity.this, "Invalid email or password", Toast.LENGTH_LONG).show();
                                    etPassword.setText("");
                                    etPassword.requestFocus();
                                }
                            } catch (Exception e) {
                                Log.e(TAG, "Error in UI thread during login", e);
                                Toast.makeText(LoginActivity.this, "An error occurred. Please try again.", Toast.LENGTH_SHORT).show();
                            }
                        }
                    });
                } catch (InterruptedException e) {
                    Log.e(TAG, "Thread interrupted", e);
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            showProgress(false);
                            Toast.makeText(LoginActivity.this, "Login process was interrupted. Please try again.", Toast.LENGTH_SHORT).show();
                        }
                    });
                } catch (Exception e) {
                    Log.e(TAG, "Error in background login process", e);
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            showProgress(false);
                            Toast.makeText(LoginActivity.this, "An error occurred during login. Please try again.", Toast.LENGTH_SHORT).show();
                        }
                    });
                }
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
            if (progressBar != null && btnLogin != null) {
                progressBar.setVisibility(show ? View.VISIBLE : View.GONE);
                btnLogin.setEnabled(!show);
                btnLogin.setText(show ? "Signing in..." : "Sign In");
            }
        } catch (Exception e) {
            Log.e(TAG, "Error showing progress", e);
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (databaseHelper != null) {
            databaseHelper.close();
        }
    }

    @Override
    public void onBackPressed() {
        super.onBackPressed();
        finishAffinity(); // Close app completely
    }
}