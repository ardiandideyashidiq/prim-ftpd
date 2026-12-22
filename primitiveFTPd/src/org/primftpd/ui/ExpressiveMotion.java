package org.primftpd.ui;

import android.annotation.SuppressLint;
import android.content.Context;
import android.provider.Settings;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.Interpolator;

/**
 * Material 3 Expressive spring physics motion helper.
 * Provides damped-harmonic-oscillator spring animations matching
 * MotionScheme.expressive() without requiring extra runtime dependencies.
 */
public final class ExpressiveMotion {

    /**
     * Expressive spring duration tuned to match Design spec transitions
     * (280ms reveal, 450-520ms settle for bouncy springs).
     */
    public static final long DURATION_REVEAL_MS = 280L;
    public static final long DURATION_SPRING_MS = 480L;
    public static final long DURATION_PRESS_MS = 120L;

    /**
     * Damped spring interpolator for bouncy M3 Expressive settles.
     */
    public static final Interpolator SPRING_INTERPOLATOR = new SpringInterpolator(0.55f, 10.5f);

    /**
     * Softer spring for larger cards and screen containers.
     */
    public static final Interpolator SOFT_SPRING_INTERPOLATOR = new SpringInterpolator(0.68f, 8.5f);

    private ExpressiveMotion() {
    }

    /**
     * Returns true if system reduced-motion / animator duration scale is disabled.
     */
    public static boolean isReducedMotion(Context context) {
        if (context == null) {
            return false;
        }
        try {
            float scale = Settings.Global.getFloat(
                    context.getContentResolver(),
                    Settings.Global.ANIMATOR_DURATION_SCALE,
                    1.0f);
            return scale == 0f;
        } catch (Exception ignored) {
            return false;
        }
    }

    /**
     * Attaches a tactile spring scale press/release animation to any clickable view.
     */
    @SuppressLint("ClickableViewAccessibility")
    public static void attachSpringTouch(View view, float pressedScale) {
        if (view == null) {
            return;
        }
        view.setOnTouchListener((v, event) -> {
            if (isReducedMotion(v.getContext())) {
                return false;
            }
            int action = event.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN) {
                v.animate()
                        .scaleX(pressedScale)
                        .scaleY(pressedScale)
                        .setDuration(DURATION_PRESS_MS)
                        .setInterpolator(SOFT_SPRING_INTERPOLATOR)
                        .start();
            } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                v.animate()
                        .scaleX(1f)
                        .scaleY(1f)
                        .setDuration(DURATION_SPRING_MS)
                        .setInterpolator(SPRING_INTERPOLATOR)
                        .start();
            }
            return false;
        });
    }

    /**
     * Plays a quick spring pop animation (e.g. when server state toggles).
     */
    public static void springPop(View view) {
        if (view == null) {
            return;
        }
        if (isReducedMotion(view.getContext())) {
            return;
        }
        view.animate().cancel();
        view.setScaleX(0.92f);
        view.setScaleY(0.92f);
        view.animate()
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(DURATION_SPRING_MS)
                .setInterpolator(SPRING_INTERPOLATOR)
                .start();
    }

    /**
     * Expressive entrance animation for screens/cards (fade + subtle rise with spring settle).
     */
    public static void springEnter(View view, long delayMs) {
        if (view == null) {
            return;
        }
        if (isReducedMotion(view.getContext())) {
            view.setAlpha(1f);
            view.setTranslationY(0f);
            return;
        }
        view.setAlpha(0f);
        view.setTranslationY(24f);
        view.animate()
                .alpha(1f)
                .translationY(0f)
                .setStartDelay(delayMs)
                .setDuration(DURATION_SPRING_MS)
                .setInterpolator(SOFT_SPRING_INTERPOLATOR)
                .start();
    }

    /**
     * Cross-fade + subtle scale-in for tab/destination switching.
     */
    public static void springSwitchIn(View view) {
        if (view == null) {
            return;
        }
        if (isReducedMotion(view.getContext())) {
            view.setAlpha(1f);
            view.setTranslationY(0f);
            view.setScaleX(1f);
            view.setScaleY(1f);
            return;
        }
        view.animate().cancel();
        view.setAlpha(0f);
        view.setTranslationY(18f);
        view.setScaleX(0.985f);
        view.setScaleY(0.985f);
        view.animate()
                .alpha(1f)
                .translationY(0f)
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(DURATION_REVEAL_MS)
                .setInterpolator(SOFT_SPRING_INTERPOLATOR)
                .start();
    }

    /**
     * Simple damped harmonic oscillator interpolator:
     * f(t) = 1 - e^(-damping * t * 10) * cos(stiffness * t)
     */
    private static final class SpringInterpolator implements Interpolator {
        private final float damping;
        private final float frequency;

        SpringInterpolator(float damping, float frequency) {
            this.damping = damping;
            this.frequency = frequency;
        }

        @Override
        public float getInterpolation(float input) {
            if (input <= 0f) {
                return 0f;
            }
            if (input >= 1f) {
                return 1f;
            }
            double decay = Math.exp(-damping * input * 10.0);
            return (float) (1.0 - decay * Math.cos(frequency * input));
        }
    }
}
