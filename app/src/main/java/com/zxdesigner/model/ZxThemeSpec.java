package com.zxdesigner.model;

import java.io.Serializable;

public class ZxThemeSpec implements Serializable {
    // Background
    public String backgroundType = "SOLID"; // SOLID, GRADIENT, IMAGE
    public String backgroundColor = "#060608";
    public String gradientStart = "#050507";
    public String gradientEnd = "#0D2B1D";
    public String backgroundImagePath = "";
    public String imageFit = "CENTER_CROP"; // CENTER_CROP, FIT_CENTER, FIT_XY
    public float blurRadius = 0f;
    public float backgroundOpacity = 1.0f;

    // Colors
    public String primaryColor = "#00FF87";
    public String secondaryColor = "#12151C";
    public String accentColor = "#00E5FF";
    public String textColor = "#F5F7FA";
    public String buttonColor = "#00FF87";
    public String cardColor = "#13161B";

    // Animation
    public String transitionAnimation = "FADE"; // FADE, SLIDE, SCALE, ZOOM, NONE
    public String particleEffect = "NONE"; // NONE, NEON_DOTS, MATRIX_GRID, GLOW_ORBS
    public int animationDurationMs = 300;

    // Typography
    public String fontFamily = "sans-serif"; // sans-serif, sans-serif-medium, monospace, serif
    public float fontScale = 1.0f;
    public String fontWeight = "NORMAL"; // NORMAL, MEDIUM, BOLD

    public ZxThemeSpec copy() {
        ZxThemeSpec c = new ZxThemeSpec();
        c.backgroundType = backgroundType;
        c.backgroundColor = backgroundColor;
        c.gradientStart = gradientStart;
        c.gradientEnd = gradientEnd;
        c.backgroundImagePath = backgroundImagePath;
        c.imageFit = imageFit;
        c.blurRadius = blurRadius;
        c.backgroundOpacity = backgroundOpacity;
        c.primaryColor = primaryColor;
        c.secondaryColor = secondaryColor;
        c.accentColor = accentColor;
        c.textColor = textColor;
        c.buttonColor = buttonColor;
        c.cardColor = cardColor;
        c.transitionAnimation = transitionAnimation;
        c.particleEffect = particleEffect;
        c.animationDurationMs = animationDurationMs;
        c.fontFamily = fontFamily;
        c.fontScale = fontScale;
        c.fontWeight = fontWeight;
        return c;
    }
}
