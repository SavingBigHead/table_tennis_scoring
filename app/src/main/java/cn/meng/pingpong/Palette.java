package cn.meng.pingpong;

import android.graphics.Color;

/** Material 3 surface, container, primary and tertiary color roles. */
final class Palette {
    final int background, surface, surfaceHigh, text, muted, line, primary, primaryContainer,
            onPrimaryContainer, secondaryContainer, onSecondaryContainer, onPrimary, error;
    final boolean dark;
    Palette(boolean dark) {
        this.dark = dark;
        background = c(dark ? "101511" : "F7FAF4");
        surface = c(dark ? "1B211C" : "EDF2EA");
        surfaceHigh = c(dark ? "29312A" : "E3E9E0");
        text = c(dark ? "E0E5DC" : "19211B");
        muted = c(dark ? "B5BFB4" : "69756B");
        line = c(dark ? "414B42" : "D4DDD2");
        primary = c(dark ? "A5D4B4" : "386A50");
        primaryContainer = c(dark ? "264E38" : "D3EBD9");
        onPrimaryContainer = c(dark ? "C9EED4" : "193D29");
        secondaryContainer = c(dark ? "303D4B" : "DFE9F5");
        onSecondaryContainer = c(dark ? "D4E4F7" : "2B4663");
        onPrimary = c(dark ? "103823" : "FFFFFF");
        error = c(dark ? "FFB4AB" : "9B4141");
    }
    static int c(String hex) { return Color.parseColor("#" + hex); }
}
