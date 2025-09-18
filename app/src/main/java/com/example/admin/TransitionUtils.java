package com.example.admin;

import android.app.Activity;
import android.content.Intent;

/**
 * Utility class for handling slide transition animations between activities
 */
public class TransitionUtils {

    /**
     * Navigate to a new activity with slide transition (current slides out left, new slides in from right)
     * @param currentActivity The current activity
     * @param targetActivityClass The target activity class
     */
    public static void slideToNextActivity(Activity currentActivity, Class<?> targetActivityClass) {
        Intent intent = new Intent(currentActivity, targetActivityClass);
        currentActivity.startActivity(intent);
        
        // Apply slide animations
        currentActivity.overridePendingTransition(
            R.anim.slide_in_right,
            R.anim.slide_out_left
        );
    }

    /**
     * Navigate to a new activity with slide transition and finish current activity
     * @param currentActivity The current activity
     * @param targetActivityClass The target activity class
     */
    public static void slideToNextActivityAndFinish(Activity currentActivity, Class<?> targetActivityClass) {
        Intent intent = new Intent(currentActivity, targetActivityClass);
        currentActivity.startActivity(intent);
        currentActivity.finish();
        
        // Apply slide animations
        currentActivity.overridePendingTransition(
            R.anim.slide_in_right,
            R.anim.slide_out_left
        );
    }

    /**
     * Navigate back with slide transition (current slides out right, previous slides in from left)
     * @param currentActivity The current activity
     * @param targetActivityClass The target activity class
     */
    public static void slideBackToActivity(Activity currentActivity, Class<?> targetActivityClass) {
        Intent intent = new Intent(currentActivity, targetActivityClass);
        currentActivity.startActivity(intent);
        currentActivity.finish();
        
        // Apply slide animations for back navigation
        currentActivity.overridePendingTransition(
            R.anim.slide_in_left,
            R.anim.slide_out_right
        );
    }

    /**
     * Override the default activity transition animations
     * Call this in onCreate() of activities that should have custom transitions
     * @param activity The activity to apply transitions to
     */
    public static void overrideActivityTransitions(Activity activity) {
        // This method can be used to set default transitions for an activity
        // Currently not used, but available for future customization
    }
}
