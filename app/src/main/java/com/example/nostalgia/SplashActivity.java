package com.example.nostalgia;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;

public class SplashActivity extends AppCompatActivity {

    private static final int SPLASH_DELAY = 2000;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_splash);

        new Handler(Looper.getMainLooper()).postDelayed(() -> {

            if (FirebaseAuth.getInstance().getCurrentUser() != null) {

                // User is already logged in
                startActivity(new Intent(
                        SplashActivity.this,
                        HomeActivity.class
                ));

            } else {

                // User needs to log in
                startActivity(new Intent(
                        SplashActivity.this,
                        LoginActivity.class
                ));
            }

            finish();

        }, SPLASH_DELAY);
    }
}
