package com.example.nostalgia;

import android.os.Bundle;
import android.view.View;

import androidx.annotation.LayoutRes;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

public class BaseActivity extends AppCompatActivity {

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
    }

    @Override
    public void setContentView(@LayoutRes int layoutResID) {
        super.setContentView(layoutResID);

        View rootView = findViewById(android.R.id.content)
                .getRootView();

        View contentView = ((android.view.ViewGroup) rootView)
                .getChildAt(0);

        if (contentView != null) {
            final int left = contentView.getPaddingLeft();
            final int top = contentView.getPaddingTop();
            final int right = contentView.getPaddingRight();
            final int bottom = contentView.getPaddingBottom();

            ViewCompat.setOnApplyWindowInsetsListener(
                    contentView, (view, windowInsets) -> {

                        Insets systemBars = windowInsets.getInsets(
                                WindowInsetsCompat.Type.systemBars()
                        );

                        view.setPadding(
                                left + systemBars.left,
                                top + systemBars.top,
                                right + systemBars.right,
                                bottom + systemBars.bottom
                        );

                        return windowInsets;
                    });

            ViewCompat.requestApplyInsets(contentView);
        }
    }
}
