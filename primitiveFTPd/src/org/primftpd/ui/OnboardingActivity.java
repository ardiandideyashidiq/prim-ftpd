package org.primftpd.ui;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.PowerManager;
import android.provider.Settings;
import android.view.View;
import android.widget.TextView;

import com.google.android.material.button.MaterialButton;

import org.primftpd.R;
import org.primftpd.prefs.LoadPrefsUtil;

import java.util.ArrayList;
import java.util.List;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

/**
 * First-launch Material 3 Expressive onboarding screen prompting for
 * storage, background activity, notifications, and media location access.
 */
public class OnboardingActivity extends AppCompatActivity {

    public static final String PREF_KEY_ONBOARDING_DONE = "pref_m3e_onboarding_done";

    private TextView progressPill;
    private MaterialButton btnStorage;
    private MaterialButton btnBattery;
    private MaterialButton btnNotifications;
    private MaterialButton btnMedia;
    private MaterialButton btnPrimary;
    private MaterialButton btnSkip;

    private final ActivityResultLauncher<String[]> runtimePermLauncher =
            registerForActivityResult(
                    new ActivityResultContracts.RequestMultiplePermissions(),
                    result -> updatePermissionStates(true));

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            EdgeToEdge.enable(this);
        }
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_onboarding);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            getWindow().setNavigationBarContrastEnforced(false);
        }

        View root = findViewById(R.id.onboardingRoot);
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insetsCompat) -> {
            final Insets insets = insetsCompat.getInsets(
                    WindowInsetsCompat.Type.systemBars()
                            | WindowInsetsCompat.Type.displayCutout());
            v.setPadding(insets.left, insets.top, insets.right, insets.bottom);
            return insetsCompat;
        });

        progressPill = findViewById(R.id.onboardingProgressPill);
        btnStorage = findViewById(R.id.btnGrantStorage);
        btnBattery = findViewById(R.id.btnGrantBattery);
        btnNotifications = findViewById(R.id.btnGrantNotifications);
        btnMedia = findViewById(R.id.btnGrantMedia);
        btnPrimary = findViewById(R.id.btnOnboardingPrimary);
        btnSkip = findViewById(R.id.btnOnboardingSkip);

        // Staggered spring entrances
        ExpressiveMotion.springEnter(findViewById(R.id.onboardingLogo), 0L);
        ExpressiveMotion.springEnter(findViewById(R.id.onboardingTitle), 40L);
        ExpressiveMotion.springEnter(findViewById(R.id.onboardingSubtitle), 80L);
        ExpressiveMotion.springEnter(progressPill, 110L);
        ExpressiveMotion.springEnter(findViewById(R.id.cardPermStorage), 140L);
        ExpressiveMotion.springEnter(findViewById(R.id.cardPermBattery), 190L);
        ExpressiveMotion.springEnter(findViewById(R.id.cardPermNotifications), 240L);
        ExpressiveMotion.springEnter(findViewById(R.id.cardPermMedia), 290L);
        ExpressiveMotion.springEnter(findViewById(R.id.onboardingActions), 330L);

        // Tactile spring press feedback
        ExpressiveMotion.attachSpringTouch(btnStorage, 0.94f);
        ExpressiveMotion.attachSpringTouch(btnBattery, 0.94f);
        ExpressiveMotion.attachSpringTouch(btnNotifications, 0.94f);
        ExpressiveMotion.attachSpringTouch(btnMedia, 0.94f);
        ExpressiveMotion.attachSpringTouch(btnPrimary, 0.95f);

        btnStorage.setOnClickListener(v -> requestStorageAccess());
        btnBattery.setOnClickListener(v -> requestIgnoreBatteryOptimizations());
        btnNotifications.setOnClickListener(v -> requestNotificationsPermission());
        btnMedia.setOnClickListener(v -> requestMediaLocationPermission());

        btnPrimary.setOnClickListener(v -> {
            ExpressiveMotion.springPop(btnPrimary);
            if (areAllPermissionsGranted()) {
                completeOnboarding();
            } else {
                requestNextMissingPermissions();
            }
        });

        btnSkip.setOnClickListener(v -> completeOnboarding());

        updatePermissionStates(false);
    }

    @Override
    protected void onResume() {
        super.onResume();
        updatePermissionStates(true);
    }

    private boolean isStorageGranted() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            return Environment.isExternalStorageManager();
        }
        return ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE)
                == PackageManager.PERMISSION_GRANTED;
    }

    private boolean isBatteryOptimizationIgnored() {
        PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
        return pm == null || pm.isIgnoringBatteryOptimizations(getPackageName());
    }

    private boolean isNotificationsGranted() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                    == PackageManager.PERMISSION_GRANTED;
        }
        return true;
    }

    private boolean isMediaLocationGranted() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            return ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_MEDIA_LOCATION)
                    == PackageManager.PERMISSION_GRANTED;
        }
        return true;
    }

    private boolean areAllPermissionsGranted() {
        return isStorageGranted()
                && isBatteryOptimizationIgnored()
                && isNotificationsGranted()
                && isMediaLocationGranted();
    }

    private void updatePermissionStates(boolean animate) {
        boolean storage = isStorageGranted();
        boolean battery = isBatteryOptimizationIgnored();
        boolean notifications = isNotificationsGranted();
        boolean media = isMediaLocationGranted();

        applyButtonState(btnStorage, storage, animate);
        applyButtonState(btnBattery, battery, animate);
        applyButtonState(btnNotifications, notifications, animate);
        applyButtonState(btnMedia, media, animate);

        int grantedCount = (storage ? 1 : 0)
                + (battery ? 1 : 0)
                + (notifications ? 1 : 0)
                + (media ? 1 : 0);

        if (grantedCount == 4) {
            progressPill.setText(R.string.onboarding_all_granted);
            btnPrimary.setText(R.string.onboarding_continue);
            btnPrimary.setIconResource(R.drawable.ic_m3_check);
            btnSkip.setVisibility(View.INVISIBLE);
        } else {
            progressPill.setText(getString(R.string.onboarding_progress_fmt, grantedCount, 4));
            btnPrimary.setText(R.string.onboarding_grant_all);
            btnPrimary.setIcon(null);
            btnSkip.setVisibility(View.VISIBLE);
        }
    }

    private void applyButtonState(MaterialButton button, boolean granted, boolean animate) {
        boolean wasEnabled = button.isEnabled();
        if (granted) {
            button.setText(R.string.onboarding_granted);
            button.setIconResource(R.drawable.ic_m3_check);
            button.setEnabled(false);
            if (animate && wasEnabled) {
                ExpressiveMotion.springPop(button);
            }
        } else {
            button.setText(R.string.onboarding_grant);
            button.setIcon(null);
            button.setEnabled(true);
        }
    }

    private void requestStorageAccess() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                Intent intent = new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION);
                intent.setData(Uri.fromParts("package", getPackageName(), null));
                startActivity(intent);
            } catch (Exception e) {
                try {
                    startActivity(new Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION));
                } catch (Exception ignored) {
                }
            }
        } else {
            runtimePermLauncher.launch(new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE});
        }
    }

    @SuppressLint("BatteryLife")
    private void requestIgnoreBatteryOptimizations() {
        try {
            Intent intent = new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS);
            intent.setData(Uri.parse("package:" + getPackageName()));
            startActivity(intent);
        } catch (Exception e) {
            try {
                startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));
            } catch (Exception ignored) {
            }
        }
    }

    private void requestNotificationsPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runtimePermLauncher.launch(new String[]{Manifest.permission.POST_NOTIFICATIONS});
        }
    }

    private void requestMediaLocationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runtimePermLauncher.launch(new String[]{Manifest.permission.ACCESS_MEDIA_LOCATION});
        }
    }

    private void requestNextMissingPermissions() {
        List<String> runtimeMissing = new ArrayList<>();
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R && !isStorageGranted()) {
            runtimeMissing.add(Manifest.permission.WRITE_EXTERNAL_STORAGE);
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !isNotificationsGranted()) {
            runtimeMissing.add(Manifest.permission.POST_NOTIFICATIONS);
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && !isMediaLocationGranted()) {
            runtimeMissing.add(Manifest.permission.ACCESS_MEDIA_LOCATION);
        }

        if (!runtimeMissing.isEmpty()) {
            runtimePermLauncher.launch(runtimeMissing.toArray(new String[0]));
            return;
        }
        if (!isStorageGranted()) {
            requestStorageAccess();
            return;
        }
        if (!isBatteryOptimizationIgnored()) {
            requestIgnoreBatteryOptimizations();
        }
    }

    private void completeOnboarding() {
        SharedPreferences prefs = LoadPrefsUtil.getPrefs(this);
        prefs.edit().putBoolean(PREF_KEY_ONBOARDING_DONE, true).apply();
        finish();
    }
}
