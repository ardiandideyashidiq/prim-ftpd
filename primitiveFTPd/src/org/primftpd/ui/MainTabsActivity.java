package org.primftpd.ui;

import android.content.SharedPreferences;
import android.os.Build;
import android.os.Bundle;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.Toast;

import com.google.android.material.appbar.AppBarLayout;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.bottomnavigation.BottomNavigationView;

import org.greenrobot.eventbus.EventBus;
import org.greenrobot.eventbus.Subscribe;
import org.greenrobot.eventbus.ThreadMode;
import org.primftpd.R;
import org.primftpd.events.ServerStateChangedEvent;
import org.primftpd.log.LogController;
import org.primftpd.prefs.FtpPrefsFragment;
import org.primftpd.prefs.LoadPrefsUtil;
import org.primftpd.prefs.Logging;
import org.primftpd.util.NotificationUtil;
import org.primftpd.util.ServicesStartStopUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Arrays;
import java.util.List;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.fragment.app.FragmentTransaction;
import androidx.lifecycle.ViewModelProvider;

public class MainTabsActivity extends AppCompatActivity implements SharedPreferences.OnSharedPreferenceChangeListener {

    private static final String TAG_SERVER = "tab_server";
    private static final String TAG_QR = "tab_qr";
    private static final String TAG_TOOLS = "tab_tools";
    private static final String TAG_SETTINGS = "tab_settings";

    private Logger logger = LoggerFactory.getLogger(getClass());

    protected MenuItem startIcon;
    protected MenuItem stopIcon;

    private MaterialToolbar topToolbar;
    private BottomNavigationView bottomNav;
    private View fragmentContainer;

    private Fragment serverFragment;
    private Fragment qrFragment;
    private Fragment toolsFragment;
    private Fragment settingsFragment;
    private Fragment activeRootFragment;

    SharedViewModel vm;

    protected PftpdFragment createPftpdFragment() {
        return new PftpdFragment();
    }

    @Override
    public void onCreate(Bundle savedInstanceState) {
        logger.trace("onCreate()");

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            EdgeToEdge.enable(this);
        }
        super.onCreate(savedInstanceState);
        setContentView(R.layout.tabs_activity);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            getWindow().setNavigationBarContrastEnforced(false);
        }

        AppBarLayout appBarLayout = findViewById(R.id.app_bar);
        topToolbar = findViewById(R.id.top_toolbar);
        fragmentContainer = findViewById(R.id.fragment_container);
        bottomNav = findViewById(R.id.bottom_nav);

        setSupportActionBar(topToolbar);

        // Edge-to-edge padding for top app bar and bottom navigation bar
        ViewCompat.setOnApplyWindowInsetsListener(appBarLayout, (v, insetsCompat) -> {
            final Insets insets = insetsCompat.getInsets(
                    WindowInsetsCompat.Type.systemBars()
                            | WindowInsetsCompat.Type.displayCutout());
            v.setPadding(insets.left, insets.top, insets.right, 0);
            return insetsCompat;
        });
        ViewCompat.setOnApplyWindowInsetsListener(bottomNav, (v, insetsCompat) -> {
            final Insets insets = insetsCompat.getInsets(
                    WindowInsetsCompat.Type.systemBars()
                            | WindowInsetsCompat.Type.displayCutout());
            v.setPadding(insets.left, 0, insets.right, insets.bottom);
            return insetsCompat;
        });

        vm = new ViewModelProvider(this).get(SharedViewModel.class);
        vm.init(this, logger);
        vm.setLeanBack(false);
        vm.setFingerprintsFragmentTabIndex(2);

        FragmentManager fm = getSupportFragmentManager();
        if (savedInstanceState == null) {
            serverFragment = createPftpdFragment();
            qrFragment = new QrFragment();
            toolsFragment = new ToolsFragment();
            settingsFragment = new FtpPrefsFragment();

            fm.beginTransaction()
                    .add(R.id.fragment_container, settingsFragment, TAG_SETTINGS).hide(settingsFragment)
                    .add(R.id.fragment_container, toolsFragment, TAG_TOOLS).hide(toolsFragment)
                    .add(R.id.fragment_container, qrFragment, TAG_QR).hide(qrFragment)
                    .add(R.id.fragment_container, serverFragment, TAG_SERVER)
                    .commit();
            activeRootFragment = serverFragment;
        } else {
            serverFragment = fm.findFragmentByTag(TAG_SERVER);
            qrFragment = fm.findFragmentByTag(TAG_QR);
            toolsFragment = fm.findFragmentByTag(TAG_TOOLS);
            settingsFragment = fm.findFragmentByTag(TAG_SETTINGS);
            if (serverFragment == null) serverFragment = createPftpdFragment();
            if (qrFragment == null) qrFragment = new QrFragment();
            if (toolsFragment == null) toolsFragment = new ToolsFragment();
            if (settingsFragment == null) settingsFragment = new FtpPrefsFragment();
            activeRootFragment = serverFragment;
        }

        fm.addOnBackStackChangedListener(this::syncToolbarWithBackStack);

        topToolbar.setNavigationOnClickListener(v -> {
            if (fm.getBackStackEntryCount() > 0) {
                fm.popBackStack();
            }
        });

        bottomNav.setOnItemSelectedListener(this::onBottomNavSelected);
        bottomNav.setOnItemReselectedListener(item -> {
            if (fm.getBackStackEntryCount() > 0) {
                fm.popBackStack(null, FragmentManager.POP_BACK_STACK_INCLUSIVE);
            }
        });

        // Apply subtle spring press feel to bottom navigation bar items
        ExpressiveMotion.springEnter(bottomNav, 60L);

        // listen for events
        EventBus.getDefault().register(this);

        SharedPreferences prefs = LoadPrefsUtil.getPrefs(this);
        prefs.registerOnSharedPreferenceChangeListener(this);

        // Show first-launch onboarding & permissions setup (skip on Android TV / Leanback)
        if (savedInstanceState == null
                && !(this instanceof LeanbackActivity)
                && !prefs.getBoolean(OnboardingActivity.PREF_KEY_ONBOARDING_DONE, false)) {
            startActivity(new android.content.Intent(this, OnboardingActivity.class));
        }
    }

    private boolean onBottomNavSelected(@NonNull MenuItem item) {
        int id = item.getItemId();
        FragmentManager fm = getSupportFragmentManager();
        if (fm.getBackStackEntryCount() > 0) {
            fm.popBackStack(null, FragmentManager.POP_BACK_STACK_INCLUSIVE);
        }

        Fragment target;
        String title;
        if (id == R.id.nav_server) {
            target = serverFragment;
            title = getString(R.string.app_name);
        } else if (id == R.id.nav_qr) {
            target = qrFragment;
            title = getString(R.string.nav_qr);
            vm.updateQrCode();
        } else if (id == R.id.nav_tools) {
            target = toolsFragment;
            title = getString(R.string.nav_tools);
        } else if (id == R.id.nav_settings) {
            target = settingsFragment;
            title = getString(R.string.prefs);
        } else {
            return false;
        }

        switchToRootFragment(target, title);
        return true;
    }

    private void switchToRootFragment(Fragment target, String title) {
        if (target == null || target == activeRootFragment) {
            return;
        }
        FragmentTransaction tx = getSupportFragmentManager().beginTransaction();
        if (activeRootFragment != null && activeRootFragment.isAdded()) {
            tx.hide(activeRootFragment);
        }
        if (target.isAdded()) {
            tx.show(target);
        } else {
            tx.add(R.id.fragment_container, target);
        }
        tx.commit();
        activeRootFragment = target;

        topToolbar.setTitle(title);
        topToolbar.setNavigationIcon(null);
        ExpressiveMotion.springSwitchIn(target.getView() != null ? target.getView() : fragmentContainer);
    }

    /**
     * Opens a secondary tool fragment (e.g., Client Actions, Fingerprints, PubKeys, Clean Space, About)
     * on top of the current tab with back-stack navigation and spring entrance animation.
     */
    public void openSecondaryFragment(Fragment fragment, String title) {
        FragmentManager fm = getSupportFragmentManager();
        FragmentTransaction tx = fm.beginTransaction();
        tx.setReorderingAllowed(true);
        if (activeRootFragment != null && activeRootFragment.isAdded()) {
            tx.hide(activeRootFragment);
        }
        tx.add(R.id.fragment_container, fragment);
        tx.addToBackStack(title);
        tx.commit();

        topToolbar.setTitle(title);
        topToolbar.setNavigationIcon(androidx.appcompat.R.drawable.abc_ic_ab_back_material);
        fragmentContainer.post(() -> {
            if (fragment.getView() != null) {
                ExpressiveMotion.springSwitchIn(fragment.getView());
            }
        });
    }

    public void openQrTab() {
        if (bottomNav != null) {
            bottomNav.setSelectedItemId(R.id.nav_qr);
        }
    }

    public void openFingerprintsScreen() {
        openSecondaryFragment(new KeysFingerprintsFragment(), getString(R.string.iconKeysFingerprints));
    }

    private void syncToolbarWithBackStack() {
        FragmentManager fm = getSupportFragmentManager();
        int count = fm.getBackStackEntryCount();
        if (count > 0) {
            String name = fm.getBackStackEntryAt(count - 1).getName();
            topToolbar.setTitle(name != null ? name : getString(R.string.nav_tools));
            topToolbar.setNavigationIcon(androidx.appcompat.R.drawable.abc_ic_ab_back_material);
        } else {
            topToolbar.setNavigationIcon(null);
            int selected = bottomNav.getSelectedItemId();
            if (selected == R.id.nav_qr) {
                topToolbar.setTitle(getString(R.string.nav_qr));
            } else if (selected == R.id.nav_tools) {
                topToolbar.setTitle(getString(R.string.nav_tools));
            } else if (selected == R.id.nav_settings) {
                topToolbar.setTitle(getString(R.string.prefs));
            } else {
                topToolbar.setTitle(getString(R.string.app_name));
            }
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        EventBus.getDefault().unregister(this);

        SharedPreferences prefs = LoadPrefsUtil.getPrefs(this);
        prefs.unregisterOnSharedPreferenceChangeListener(this);
    }

    @Override
    protected void onResume() {
        super.onResume();
        logger.debug("onResume()");
        updateButtonStates();
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        logger.debug("onCreateOptionsMenu()");

        getMenuInflater().inflate(R.menu.pftpd, menu);

        startIcon = menu.findItem(R.id.menu_start);
        stopIcon = menu.findItem(R.id.menu_stop);

        updateButtonStates();

        return true;
    }

    protected void updateButtonStates() {
        logger.debug("updateButtonStates()");

        boolean atLeastOneRunning = ServicesStartStopUtil.checkServicesRunning(this).atLeastOneRunning();

        if (!atLeastOneRunning) {
            NotificationUtil.removeStatusbarNotification(this);
        }

        if (startIcon == null || stopIcon == null) {
            return;
        }

        startIcon.setVisible(!atLeastOneRunning);
        stopIcon.setVisible(atLeastOneRunning);
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        logger.debug("onOptionsItemSelected()");
        int itemId = item.getItemId();
        if (itemId == R.id.menu_start) {
            handleStart();
        } else if (itemId == R.id.menu_stop) {
            handleStop();
        }

        return super.onOptionsItemSelected(item);
    }

    public void handleStart() {
        logger.trace("handleStart()");

        ServicesStartStopUtil.startServers(this,
                vm.getPrefsBean(),
                vm.getKeyFingerprintProvider(),
                getSupportFragmentManager(),
                vm.getChosenIp());
    }

    public void handleStop() {
        logger.trace("handleStop()");
        ServicesStartStopUtil.stopServers(this);
    }

    @Subscribe(threadMode = ThreadMode.MAIN, sticky = true)
    public void onEvent(ServerStateChangedEvent event) {
        logger.debug("got ServerStateChangedEvent");
        updateButtonStates();
    }

    @Override
    public void onSharedPreferenceChanged(SharedPreferences sharedPreferences, String key) {
        boolean atLeastOneRunning = ServicesStartStopUtil.checkServicesRunning(this).atLeastOneRunning();
        if (atLeastOneRunning) {
            Toast.makeText(
                    this,
                    R.string.restartServer,
                    Toast.LENGTH_LONG).show();
        }
        if (LoadPrefsUtil.PREF_KEY_LOGGING.equals(key)) {
            handleLoggingPref();
        }
        if (LoadPrefsUtil.PREF_KEY_HOSTKEY_ALGOS.equals(key)) {
            GenKeysAskDialogFragment askDiag = new GenKeysAskDialogFragment();
            askDiag.show(getSupportFragmentManager(), PftpdFragment.DIALOG_TAG);
        }
    }

    protected void handleLoggingPref() {
        Logging logging = LogController.readPrefs(this);
        logger.debug("got 'logging': {}", logging);

        Logging activeLogging = LogController.getActiveConfig();

        boolean recreateLogger = activeLogging != logging;

        if (recreateLogger) {
            LogController.setActiveConfig(this, logging);
            this.logger = LoggerFactory.getLogger(getClass());
            logger.debug("changed logging");

            List<Fragment> roots = Arrays.asList(serverFragment, qrFragment, toolsFragment, settingsFragment);
            for (Fragment fragment : roots) {
                if (fragment instanceof RecreateLogger) {
                    ((RecreateLogger) fragment).recreateLogger();
                }
            }
        }
    }
}
