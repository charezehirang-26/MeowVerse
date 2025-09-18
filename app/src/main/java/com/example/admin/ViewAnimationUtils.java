package com.example.admin;

import android.view.View;
import android.view.animation.Animation;
import android.view.animation.AnimationUtils;

/**
 * Utility class for applying animations to views
 * This class provides easy-to-use methods for common animations
 */
public class ViewAnimationUtils {

    /**
     * Apply fade-in animation to a view
     * @param view The view to animate
     */
    public static void fadeIn(View view) {
        if (view != null) {
            Animation animation = AnimationUtils.loadAnimation(view.getContext(), R.anim.fade_in);
            view.startAnimation(animation);
        }
    }

    /**
     * Apply fade-out animation to a view
     * @param view The view to animate
     */
    public static void fadeOut(View view) {
        if (view != null) {
            Animation animation = AnimationUtils.loadAnimation(view.getContext(), R.anim.fade_out);
            view.startAnimation(animation);
        }
    }

    /**
     * Apply bounce-in animation to a view
     * @param view The view to animate
     */
    public static void bounceIn(View view) {
        if (view != null) {
            Animation animation = AnimationUtils.loadAnimation(view.getContext(), R.anim.bounce_in);
            view.startAnimation(animation);
        }
    }

    /**
     * Apply shake animation to a view (useful for errors or attention)
     * @param view The view to animate
     */
    public static void shake(View view) {
        if (view != null) {
            Animation animation = AnimationUtils.loadAnimation(view.getContext(), R.anim.shake);
            view.startAnimation(animation);
        }
    }

    /**
     * Apply button press animation to a view
     * @param view The view to animate
     */
    public static void buttonPress(View view) {
        if (view != null) {
            Animation animation = AnimationUtils.loadAnimation(view.getContext(), R.anim.button_press);
            view.startAnimation(animation);
        }
    }

    /**
     * Apply button release animation to a view
     * @param view The view to animate
     */
    public static void buttonRelease(View view) {
        if (view != null) {
            Animation animation = AnimationUtils.loadAnimation(view.getContext(), R.anim.button_release);
            view.startAnimation(animation);
        }
    }

    /**
     * Apply button press and release animation sequence
     * @param view The view to animate
     */
    public static void buttonPressAndRelease(View view) {
        if (view != null) {
            buttonPress(view);
            view.postDelayed(() -> buttonRelease(view), 150);
        }
    }

    /**
     * Apply upward button animation (moves up and back down)
     * @param view The view to animate
     */
    public static void buttonUpward(View view) {
        if (view != null) {
            Animation animation = AnimationUtils.loadAnimation(view.getContext(), R.anim.button_upward);
            view.startAnimation(animation);
        }
    }

    /**
     * Make a view visible with fade-in animation
     * @param view The view to show
     */
    public static void showWithFadeIn(View view) {
        if (view != null) {
            view.setVisibility(View.VISIBLE);
            fadeIn(view);
        }
    }

    /**
     * Hide a view with fade-out animation
     * @param view The view to hide
     */
    public static void hideWithFadeOut(View view) {
        if (view != null) {
            Animation animation = AnimationUtils.loadAnimation(view.getContext(), R.anim.fade_out);
            animation.setAnimationListener(new Animation.AnimationListener() {
                @Override
                public void onAnimationStart(Animation animation) {}

                @Override
                public void onAnimationEnd(Animation animation) {
                    view.setVisibility(View.GONE);
                }

                @Override
                public void onAnimationRepeat(Animation animation) {}
            });
            view.startAnimation(animation);
        }
    }
}
