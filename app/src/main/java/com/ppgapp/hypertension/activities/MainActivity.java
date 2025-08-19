package com.ppgapp.hypertension.activities;

import androidx.appcompat.app.AppCompatActivity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;

import com.ppgapp.hypertension.R;

public class MainActivity extends AppCompatActivity {
    private static final int SPLASH_TIME_OUT = 3000; // 3 seconds
    private static final int MODE_PRIVATE = android.content.Context.MODE_PRIVATE;

    private ProgressBar progressBar;
    private TextView appTitle, appSubtitle;
    private SharedPreferences sharedPreferences;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        initViews();
        setupSplashScreen();
    }

    private void initViews() {
        progressBar = findViewById(R.id.progressBar);
        appTitle = findViewById(R.id.appTitle);
        appSubtitle = findViewById(R.id.appSubtitle);

        // Initialize SharedPreferences for session management
        sharedPreferences = getSharedPreferences("PPGAppPrefs", MODE_PRIVATE);
    }

    private void setupSplashScreen() {
        appTitle.setAlpha(0f);
        appSubtitle.setAlpha(0f);

        appTitle.animate()
                .alpha(1f)
                .setDuration(1000)
                .start();

        appSubtitle.animate()
                .alpha(1f)
                .setDuration(1000)
                .setStartDelay(500)
                .start();

        progressBar.setVisibility(View.VISIBLE);

        new Handler(Looper.getMainLooper()).postDelayed(new Runnable() {
            @Override
            public void run() {
                checkUserSession();
            }
        }, SPLASH_TIME_OUT);
    }

    private void checkUserSession() {
        boolean isLoggedIn = sharedPreferences.getBoolean("isLoggedIn", false);

        Intent intent;
        if (isLoggedIn) {
            intent = new Intent(MainActivity.this, DashboardActivity.class);
        } else {
            intent = new Intent(MainActivity.this, LoginActivity.class);
        }

        startActivity(intent);
        finish();
    }
}
