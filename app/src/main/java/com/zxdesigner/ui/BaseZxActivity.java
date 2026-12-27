package com.zxdesigner.ui;

import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;

import androidx.appcompat.app.AppCompatActivity;

import com.zxdesigner.util.Responsive;

/**
 * Base activity applying consistent safe system-bar / cutout / IME insets
 * across all Android phones, foldables, tablets, and font/display scales.
 */
public abstract class BaseZxActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
    }

    @Override
    public void setContentView(View view) {
        super.setContentView(view);
        Responsive.applySafeInsets(view);
    }

    @Override
    public void setContentView(View view, ViewGroup.LayoutParams params) {
        super.setContentView(view, params);
        Responsive.applySafeInsets(view);
    }
}
