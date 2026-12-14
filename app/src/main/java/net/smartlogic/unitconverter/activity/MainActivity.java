package net.smartlogic.unitconverter.activity;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.SharedPreferences.OnSharedPreferenceChangeListener;
import android.net.Uri;
import android.os.Bundle;
import android.util.SparseArray;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.ImageButton;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.ActionBar;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.splashscreen.SplashScreen;
import androidx.core.view.GravityCompat;
import androidx.drawerlayout.widget.DrawerLayout;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentTransaction;
import androidx.preference.PreferenceManager;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.navigation.NavigationView;

import net.smartlogic.unitconverter.R;
import net.smartlogic.unitconverter.app.AppConst;
import net.smartlogic.unitconverter.calculator.basic.CalculatorFragment;
import net.smartlogic.unitconverter.converter.ConverterFragment;
import net.smartlogic.unitconverter.fragment.ExploreFragment;
import net.smartlogic.unitconverter.fragment.FavoritesFragment;
import net.smartlogic.unitconverter.fragment.HistoryFragment;
import net.smartlogic.unitconverter.games.GamesConfig;
import net.smartlogic.unitconverter.games.GamesFragment;
import net.smartlogic.unitconverter.helper.FavoritesRepository;
import net.smartlogic.unitconverter.helper.Preferences;
import net.smartlogic.unitconverter.model.CalculationHistoryItem;
import net.smartlogic.unitconverter.model.CalculatorCatalog;
import net.smartlogic.unitconverter.theme.ThemeApplier;
import net.smartlogic.unitconverter.theme.ThemeManager;
import net.smartlogic.unitconverter.theme.WindowChrome;
import net.smartlogic.unitconverter.calculator.tools.timer.TimerFragment;
import net.smartlogic.unitconverter.calculator.tools.age.AgeCalculatorFragment;
import net.smartlogic.unitconverter.calculator.tools.bmi.BmiCalculatorFragment;
import net.smartlogic.unitconverter.measure.MeasureTools;
import net.smartlogic.unitconverter.measure.common.MeasureFragment;
import net.smartlogic.unitconverter.measure.guide.GuideActivity;
import net.smartlogic.unitconverter.measure.guide.GuideContent;
import net.smartlogic.unitconverter.calculator.finance.emi.EmiCalculatorFragment;
import net.smartlogic.unitconverter.calculator.tools.fuel.FuelEfficiencyCalculatorFragment;
import net.smartlogic.unitconverter.calculator.tools.percentage.PercentageCalculatorFragment;
import net.smartlogic.unitconverter.calculator.finance.investment.InvestmentCalculatorFragment;
import net.smartlogic.unitconverter.calculator.finance.investment.InvestmentInputs;

public class MainActivity extends AppCompatActivity implements OnSharedPreferenceChangeListener {

    public static final String EXTRA_OPEN_TIMER = "open_timer";
    private static final long EXIT_BACK_WINDOW_MS = 2000L;
    private long lastExitBackAt = -1L;
    private android.widget.Toast exitToast;
    private static final String SAVED_TAB_TAG = "main_tab_tag";
    private final java.util.ArrayList<Integer> toolBackStack = new java.util.ArrayList<>();
    private String lastOpenedTool;
    private boolean toolReportPending;

    private BottomNavigationView bottomNavigationView;
    private DrawerLayout drawerLayout;
    private NavigationView navigationView;
    private Context context;
    private final SparseArray<Fragment> tabFragments = new SparseArray<>();
    private Fragment activeFragment;
    private boolean initialTabSelected;
    private FavoritesRepository favoritesRepository;
    private String activeCalculatorId = CalculatorCatalog.ID_BASIC;
    private Fragment timerFragment;
    private boolean timerVisible;
    private final OnBackPressedCallback timerBackCallback = new OnBackPressedCallback(false) {
        @Override public void handleOnBackPressed() { hideTimerScreen(true); }
    };
    private final OnBackPressedCallback drawerBackCallback = new OnBackPressedCallback(true) {
        @Override public void handleOnBackPressed() { closeNavigationDrawerIfOpen(); }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        SplashScreen.installSplashScreen(this);
        setTheme(R.style.AppTheme);
        super.onCreate(savedInstanceState);
        net.smartlogic.unitconverter.helper.AppLanguage.initializeAfterActivityCreated(this);
        setContentView(R.layout.activity_main);
        if (savedInstanceState != null) {
            var restoredBackStack = savedInstanceState.getIntegerArrayList("tool_back_stack");
            if (restoredBackStack != null) toolBackStack.addAll(restoredBackStack);
            lastOpenedTool = savedInstanceState.getString("last_opened_tool");
        }
        // Root fallback: later drawer, Timer and workspace callbacks keep priority.
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override public void handleOnBackPressed() {
                if (activeFragment instanceof HistoryFragment) { closeHistory(); return; }
                if (activeFragment instanceof MeasureFragment) { closeMeasure(); return; }
                if (activeFragment instanceof AgeCalculatorFragment) { closeAge(); return; }
                if (activeFragment instanceof InvestmentCalculatorFragment) { closeInvestment(); return; }
                if (activeFragment instanceof EmiCalculatorFragment) { closeEmi(); return; }
                if (activeFragment instanceof BmiCalculatorFragment) { closeBmi(); return; }
                if (activeFragment instanceof FuelEfficiencyCalculatorFragment) { closeFuel(); return; }
                if (activeFragment instanceof PercentageCalculatorFragment) { closePercentage(); return; }
                long now = android.os.SystemClock.elapsedRealtime();
                if (lastExitBackAt >= 0 && now - lastExitBackAt <= EXIT_BACK_WINDOW_MS) {
                    if (exitToast != null) exitToast.cancel();
                    finish();
                    return;
                }
                lastExitBackAt = now;
                if (exitToast != null) exitToast.cancel();
                exitToast = android.widget.Toast.makeText(MainActivity.this,
                        R.string.press_back_again_to_exit, android.widget.Toast.LENGTH_SHORT);
                exitToast.show();
            }
        });

        ActionBar actionBar = getSupportActionBar();
        if (actionBar != null) {
            actionBar.setDisplayShowTitleEnabled(false);
            actionBar.setDisplayShowCustomEnabled(true);
            actionBar.setCustomView(R.layout.action_bar_brand);
            actionBar.setElevation(0f);
            View customView = actionBar.getCustomView();
            ImageButton menuButton = customView.findViewById(R.id.btn_nav_menu);
            if (menuButton != null) {
                menuButton.setOnClickListener(v -> {
                    if (activeFragment instanceof HistoryFragment) closeHistory();
                    else if (activeFragment instanceof MeasureFragment) closeMeasure();
                    else if (activeFragment instanceof AgeCalculatorFragment) closeAge();
                    else if (activeFragment instanceof InvestmentCalculatorFragment) closeInvestment();
                    else if (activeFragment instanceof EmiCalculatorFragment) closeEmi();
                    else if (activeFragment instanceof BmiCalculatorFragment) closeBmi();
                    else if (activeFragment instanceof FuelEfficiencyCalculatorFragment) closeFuel();
                    else if (activeFragment instanceof PercentageCalculatorFragment) closePercentage();
                    else openDrawer();
                });
            }
        }
        WindowChrome.apply(this);
        context = this;
        favoritesRepository = FavoritesRepository.getInstance(this);

        drawerLayout = findViewById(R.id.drawer_layout);
        drawerLayout.addDrawerListener(new DrawerLayout.SimpleDrawerListener() {
            @Override public void onDrawerOpened(@NonNull View drawerView) {
                lastExitBackAt = -1L;
                // Register when opened so the drawer takes precedence over fragment Back handlers.
                drawerBackCallback.remove();
                getOnBackPressedDispatcher().addCallback(MainActivity.this, drawerBackCallback);
            }

            @Override public void onDrawerClosed(@NonNull View drawerView) {
                drawerBackCallback.remove();
            }
        });
        navigationView = findViewById(R.id.nav_view);
        setupDrawerMenu();

        PreferenceManager.setDefaultValues(this, R.xml.root_preferences, true);
        Preferences.getInstance(this).getPreferences().registerOnSharedPreferenceChangeListener(this);

        // Resolved before fragments restore, which records the last used tool.
        String startupScreen = Preferences.getInstance(this).getStartupTarget();
        if (savedInstanceState == null) {
            CalculatorCatalog.Entry startup = CalculatorCatalog.getById(startupScreen);
            AppConst.CURRENT_TAG = (CalculatorCatalog.ID_UNIT.equals(startupScreen) || CalculatorCatalog.ID_CURRENCY.equals(startupScreen)
                    || startup != null && startup.destination == CalculatorCatalog.Destination.UNIT_CATEGORY)
                    ? AppConst.TAG_CONVERTER : AppConst.TAG_CALC;
            AppConst.CONVERTER_TAB = CalculatorCatalog.ID_CURRENCY.equals(startupScreen)
                    ? ConverterFragment.TAB_CURRENCY : ConverterFragment.TAB_UNIT;
        }
        restoreFragmentsIfNeeded(savedInstanceState);
        getOnBackPressedDispatcher().addCallback(this, timerBackCallback);
        setUpBottomNavigation();
        net.smartlogic.unitconverter.helper.AdMobManager.getInstance(this).prepareGamesAds(this,
                () -> !isFinishing() && !isDestroyed(), this::invalidateOptionsMenu);
        ThemeApplier.applyNavigation(bottomNavigationView, navigationView);
        net.smartlogic.unitconverter.helper.InAppUpdate.check(this);
        if (shouldOpenTimer(getIntent())) {
            showTimerScreen();
        } else if (savedInstanceState == null) {
            navigateToEntry(CalculatorCatalog.getById(startupScreen));
        }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        if (shouldOpenTimer(intent)) {
            showTimerScreen();
        }
        // Applied in onPostResume, when fragment transactions are allowed again.
        pendingToolId = intent.getStringExtra(EXTRA_OPEN_TOOL);
    }

    public static final String EXTRA_OPEN_TOOL = "open_tool";
    private String pendingToolId;

    public boolean isTimerScreenVisible() { return timerVisible; }

    /** True when this launch came from a notification, widget, shortcut or deep link. */
    public boolean isOpenedFromNotificationOrLink() {
        Intent intent = getIntent();
        return intent != null && (intent.getData() != null || intent.getBooleanExtra(EXTRA_OPEN_TIMER, false)
                || intent.hasExtra(EXTRA_OPEN_TOOL) || !Intent.ACTION_MAIN.equals(intent.getAction()));
    }

    /** True while the keyboard is up or a dialog/popup holds window focus. */
    public boolean isInputActive() {
        androidx.core.view.WindowInsetsCompat insets = androidx.core.view.ViewCompat
                .getRootWindowInsets(getWindow().getDecorView());
        return !hasWindowFocus()
                || (insets != null && insets.isVisible(androidx.core.view.WindowInsetsCompat.Type.ime()));
    }

    private boolean shouldOpenTimer(@Nullable Intent intent) {
        return intent != null && intent.getBooleanExtra(EXTRA_OPEN_TIMER, false);
    }

    private void setupDrawerMenu() {
        navigationView.getMenu().clear();
        int order = 0;
        for (CalculatorCatalog.Section section : CalculatorCatalog.getSections()) {
            android.view.SubMenu subMenu = navigationView.getMenu().addSubMenu(
                    getString(section.titleRes));
            for (CalculatorCatalog.Entry entry : section.entries) {
                if (entry.destination == CalculatorCatalog.Destination.EXPLORE
                        || entry.destination == CalculatorCatalog.Destination.FAVORITES) {
                    continue;
                }
                subMenu.add(Menu.NONE, entry.menuId, order++, getString(entry.titleRes))
                        .setIcon(entry.iconRes);
            }
        }
        navigationView.getMenu().add(Menu.NONE, R.id.menu_games_privacy, order, R.string.games_privacy_options)
                .setVisible(false);
        navigationView.setNavigationItemSelectedListener(item -> {
            if (item.getItemId() == R.id.menu_games_privacy) {
                net.smartlogic.unitconverter.helper.AdMobManager.getInstance(this).showGamesPrivacyOptions(this);
                drawerLayout.closeDrawer(GravityCompat.START);
                return true;
            }
            CalculatorCatalog.Entry entry = CalculatorCatalog.getByMenuId(item.getItemId());
            if (entry != null) {
                navigateToEntry(entry);
            }
            drawerLayout.closeDrawer(GravityCompat.START);
            return true;
        });
    }

    private void openDrawer() {
        if (drawerLayout != null) {
            drawerLayout.openDrawer(GravityCompat.START);
        }
    }

    public void navigateToEntry(@NonNull CalculatorCatalog.Entry entry) {
        switch (entry.destination) {
            case BASIC_CALCULATOR:
                selectTab(R.id.calculator);
                break;
            case UNIT_CONVERTER:
                selectTab(R.id.converter);
                runOnConverterFragment(ConverterFragment::openUnitMode);
                break;
            case UNIT_CATEGORY:
                selectTab(R.id.converter);
                runOnConverterFragment(fragment -> fragment.openUnitCategory(entry.unitCategoryId));
                break;
            case CURRENCY:
                selectTab(R.id.converter);
                runOnConverterFragment(ConverterFragment::openCurrencyMode);
                break;
            case EXPLORE:
                selectTab(R.id.explore);
                break;
            case FAVORITES:
                selectTab(R.id.favorites);
                break;
            case SETTINGS:
                startActivity(new Intent(this, SettingsActivity.class));
                overridePendingTransition(R.anim.slide_in_right, R.anim.slide_out_left);
                break;
            case HISTORY:
                selectTab(R.id.history);
                break;
            case TIMER:
                showTimerScreen();
                break;
            case AGE_CALCULATOR:
                selectTab(R.id.age_calculator);
                break;
            case FD_CALCULATOR: selectTab(R.id.fd_calculator); break;
            case RD_CALCULATOR: selectTab(R.id.rd_calculator); break;
            case SIP_CALCULATOR: selectTab(R.id.sip_calculator); break;
            case EMI_CALCULATOR:
                selectTab(R.id.emi_calculator);
                break;
            case BMI_CALCULATOR:
                selectTab(R.id.bmi_calculator);
                break;
            case FUEL_EFFICIENCY_CALCULATOR:
                selectTab(R.id.fuel_efficiency_calculator);
                break;
            case PERCENTAGE_CALCULATOR:
                selectTab(R.id.percentage_calculator);
                break;
            case MEASURE_TOOL:
                selectTab(MeasureTools.viewIdFor(entry.id));
                net.smartlogic.unitconverter.helper.AdMobManager.getInstance(this).maybeShowMeasureAd(this);
                break;
            case MEASURE_PROJECTS:
                startActivity(net.smartlogic.unitconverter.measure.projects.ProjectsActivity.list(this));
                break;
            case RATE_APP:
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(getString(R.string.url_app_link))));
                break;
            case SHARE_APP:
                shareApp();
                break;
            default:
                break;
        }
        refreshActiveCalculatorId();
        updateFavoriteMenuItem();
    }

    public boolean closeNavigationDrawerIfOpen() {
        if (drawerLayout == null || !drawerLayout.isDrawerOpen(GravityCompat.START)) return false;
        drawerLayout.closeDrawer(GravityCompat.START);
        return true;
    }

    public void restoreFromHistory(@NonNull CalculationHistoryItem item) {
        net.smartlogic.unitconverter.helper.UsageAnalytics.event("history_restore", "source", "history");
        CalculatorCatalog.Entry entry = CalculatorCatalog.getById(item.calculatorId());
        if (entry == null) {
            entry = CalculatorCatalog.getById(CalculatorCatalog.ID_BASIC);
        }
        if (entry == null) {
            return;
        }

        final CalculatorCatalog.Entry targetEntry = entry;
        switch (targetEntry.destination) {
            case MEASURE_TOOL:
                int measureId = MeasureTools.viewIdFor(targetEntry.id);
                selectTab(measureId);
                findViewById(R.id.frame_layout).post(() -> {
                    if (tabFragments.get(measureId) instanceof MeasureFragment measure) measure.restoreFromHistory(item);
                });
                break;
            case FD_CALCULATOR:
            case RD_CALCULATOR:
            case SIP_CALCULATOR:
                int investmentId = targetEntry.destination == CalculatorCatalog.Destination.FD_CALCULATOR ? R.id.fd_calculator
                        : targetEntry.destination == CalculatorCatalog.Destination.RD_CALCULATOR ? R.id.rd_calculator : R.id.sip_calculator;
                selectTab(investmentId);
                findViewById(R.id.frame_layout).post(() -> {
                    Fragment investment = tabFragments.get(investmentId);
                    if (investment instanceof InvestmentCalculatorFragment f) f.restoreFromHistory(item.payload());
                });
                break;
            case EMI_CALCULATOR:
                selectTab(R.id.emi_calculator);
                findViewById(R.id.frame_layout).post(() -> {
                    Fragment fragment = tabFragments.get(R.id.emi_calculator);
                    if (fragment instanceof EmiCalculatorFragment emi) emi.restoreFromHistory(item.payload());
                });
                break;
            case BMI_CALCULATOR:
                selectTab(R.id.bmi_calculator);
                findViewById(R.id.frame_layout).post(() -> {
                    Fragment fragment = tabFragments.get(R.id.bmi_calculator);
                    if (fragment instanceof BmiCalculatorFragment bmi) bmi.restoreFromHistory(item.expression());
                });
                break;
            case FUEL_EFFICIENCY_CALCULATOR:
                selectTab(R.id.fuel_efficiency_calculator);
                findViewById(R.id.frame_layout).post(() -> {
                    Fragment fragment = tabFragments.get(R.id.fuel_efficiency_calculator);
                    if (fragment instanceof FuelEfficiencyCalculatorFragment fuel) {
                        fuel.restoreFromHistory(item.expression(), item.payload());
                    }
                });
                break;
            case PERCENTAGE_CALCULATOR:
                selectTab(R.id.percentage_calculator);
                findViewById(R.id.frame_layout).post(() -> {
                    Fragment fragment = tabFragments.get(R.id.percentage_calculator);
                    if (fragment instanceof PercentageCalculatorFragment percentage) {
                        percentage.restoreFromHistory(item.expression(), item.payload());
                    }
                });
                break;
            case BASIC_CALCULATOR:
                selectTab(R.id.calculator);
                runOnCalculatorFragment(fragment -> fragment.restoreFromHistory(item));
                break;
            case UNIT_CATEGORY:
                selectTab(R.id.converter);
                runOnConverterFragment(fragment -> {
                    fragment.openConvertWorkspace();
                    fragment.openUnitCategory(targetEntry.unitCategoryId);
                });
                break;
            case CURRENCY:
                selectTab(R.id.converter);
                runOnConverterFragment(fragment -> {
                    fragment.openConvertWorkspace();
                    fragment.openCurrencyMode();
                });
                break;
            default:
                selectTab(R.id.calculator);
                runOnCalculatorFragment(fragment -> fragment.restoreFromHistory(item));
                break;
        }
        refreshActiveCalculatorId();
        updateFavoriteMenuItem();
    }

    private void shareApp() {
        net.smartlogic.unitconverter.helper.UsageAnalytics.event("share_opened", "content_type", "app");
        Intent sharingIntent = new Intent(Intent.ACTION_SEND);
        sharingIntent.setType("text/plain");
        sharingIntent.putExtra(Intent.EXTRA_SUBJECT, getString(R.string.share_app_subject, getString(R.string.brand_name)));
        sharingIntent.putExtra(Intent.EXTRA_TEXT,
                getString(R.string.note_share_body, getString(R.string.brand_name), getString(R.string.url_app_link)));
        startActivity(Intent.createChooser(sharingIntent, getString(R.string.share)));
    }

    private void runOnConverterFragment(@NonNull ConverterFragment.ReadyAction action) {
        Runnable task = () -> {
            Fragment fragment = tabFragments.get(R.id.converter);
            if (fragment instanceof ConverterFragment) {
                ((ConverterFragment) fragment).runWhenReady(action);
            }
        };

        Fragment fragment = tabFragments.get(R.id.converter);
        if (fragment instanceof ConverterFragment) {
            task.run();
            return;
        }

        selectTab(R.id.converter);
        findViewById(R.id.frame_layout).post(task);
    }

    private void runOnCalculatorFragment(@NonNull CalculatorAction action) {
        Runnable task = () -> {
            Fragment fragment = tabFragments.get(R.id.calculator);
            if (fragment instanceof CalculatorFragment) {
                action.run((CalculatorFragment) fragment);
            }
        };

        Fragment fragment = tabFragments.get(R.id.calculator);
        if (fragment instanceof CalculatorFragment) {
            task.run();
            return;
        }

        selectTab(R.id.calculator);
        findViewById(R.id.frame_layout).post(task);
    }

    private interface CalculatorAction {
        void run(@NonNull CalculatorFragment fragment);
    }

    private void restoreFragmentsIfNeeded(@Nullable Bundle savedInstanceState) {
        if (savedInstanceState == null) {
            return;
        }
        AppConst.CURRENT_TAG = savedInstanceState.getString(SAVED_TAB_TAG, AppConst.CURRENT_TAG);
        registerRestoredFragment(R.id.calculator, AppConst.TAG_CALC);
        registerRestoredFragment(R.id.converter, AppConst.TAG_CONVERTER);
        registerRestoredFragment(R.id.history, AppConst.TAG_HISTORY);
        registerRestoredFragment(R.id.age_calculator, AppConst.TAG_AGE);
        registerRestoredFragment(R.id.bmi_calculator, AppConst.TAG_BMI);
        registerRestoredFragment(R.id.fuel_efficiency_calculator, AppConst.TAG_FUEL_EFFICIENCY);
        registerRestoredFragment(R.id.percentage_calculator, AppConst.TAG_PERCENTAGE);
        registerRestoredFragment(R.id.emi_calculator, AppConst.TAG_EMI);
        registerRestoredFragment(R.id.fd_calculator, CalculatorCatalog.ID_FD);
        registerRestoredFragment(R.id.rd_calculator, CalculatorCatalog.ID_RD);
        registerRestoredFragment(R.id.sip_calculator, CalculatorCatalog.ID_SIP);
        for (int measureId : MeasureTools.viewIds()) registerRestoredFragment(measureId, MeasureTools.idFor(measureId));
        registerRestoredFragment(R.id.explore, AppConst.TAG_EXPLORE);
        registerRestoredFragment(R.id.favorites, AppConst.TAG_FAVORITES);
        registerRestoredFragment(R.id.play, GamesConfig.TAG);
        Fragment restoredTimer = getSupportFragmentManager().findFragmentByTag(AppConst.TAG_TIMER);
        if (restoredTimer != null) {
            timerFragment = restoredTimer;
            timerVisible = !restoredTimer.isHidden();
            timerBackCallback.setEnabled(timerVisible);
            if (timerVisible) {
                activeFragment = restoredTimer;
                updateHistoryChrome(false);
            }
        }
    }

    private void registerRestoredFragment(int menuId, String tag) {
        Fragment fragment = getSupportFragmentManager().findFragmentByTag(tag);
        if (fragment != null) {
            tabFragments.put(menuId, fragment);
            if (!fragment.isHidden()) {
                activeFragment = fragment;
            }
        }
    }

    private void setUpBottomNavigation() {
        bottomNavigationView = findViewById(R.id.navigation);
        bottomNavigationView.setOnItemSelectedListener(item -> {
            selectTab(item.getItemId());
            refreshActiveCalculatorId();
            updateFavoriteMenuItem();
            return true;
        });

        if (!initialTabSelected) {
            initialTabSelected = true;
            if (timerVisible) return;
            int restoredId = resolveMenuIdForTag(AppConst.CURRENT_TAG);
            if (restoredId == R.id.history || restoredId == R.id.age_calculator || restoredId == R.id.bmi_calculator
                    || restoredId == R.id.fuel_efficiency_calculator || restoredId == R.id.percentage_calculator
                    || restoredId == R.id.emi_calculator || isInvestmentId(restoredId)
                    || MeasureTools.isMeasure(restoredId)) selectTab(restoredId);
            else bottomNavigationView.setSelectedItemId(restoredId);
        }
    }

    private void selectTab(int itemId) {
        selectTab(itemId, true);
    }

    private void selectTab(int itemId, boolean openWorkspace) {
        lastExitBackAt = -1L;
        int previous = resolveMenuIdForTag(AppConst.CURRENT_TAG);
        if (openWorkspace && itemId != previous) {
            if (isDetailDestination(itemId)) {
                int existing = toolBackStack.indexOf(itemId);
                if (existing >= 0) toolBackStack.subList(existing, toolBackStack.size()).clear();
                else toolBackStack.add(previous);
            } else toolBackStack.clear();
        }
        Fragment fragment = tabFragments.get(itemId);
        FragmentTransaction transaction = getSupportFragmentManager().beginTransaction();
        if (timerVisible && timerFragment != null) {
            // Hide Timer and reveal the selected tab in one transaction.
            transaction.hide(timerFragment);
            timerVisible = false;
            timerBackCallback.setEnabled(false);
        }

        if (fragment == null) {
            fragment = createFragmentFor(itemId);
            if (activeFragment == null) {
                transaction.add(R.id.frame_layout, fragment, fragmentTagFor(itemId));
            } else {
                transaction.hide(activeFragment)
                        .add(R.id.frame_layout, fragment, fragmentTagFor(itemId));
            }
            tabFragments.put(itemId, fragment);
        } else if (fragment != activeFragment) {
            transaction.hide(activeFragment).show(fragment);
        }

        transaction.commit();
        if (fragment != activeFragment) net.smartlogic.unitconverter.helper.UsageAnalytics.event(
                "screen_view", "screen_name", getResources().getResourceEntryName(itemId));
        activeFragment = fragment;
        if (openWorkspace && itemId == R.id.converter && fragment instanceof ConverterFragment) {
            ((ConverterFragment) fragment).openConvertWorkspace();
        }
        updateCurrentTag(itemId);
        updateHistoryChrome(itemId == R.id.history);
        onToolDestinationChanged();
    }

    public void closeHistory() {
        net.smartlogic.unitconverter.helper.InAppReview.maybeRequest(this);
        returnToPreviousTool();
        refreshActiveCalculatorId();
        updateFavoriteMenuItem();
    }

    private void closeAge() {
        returnToPreviousTool();
        refreshActiveCalculatorId();
        updateFavoriteMenuItem();
    }

    private void closeEmi() {
        if (activeFragment instanceof EmiCalculatorFragment emi && emi.handleBack()) return;
        returnToPreviousTool();
        refreshActiveCalculatorId();
        updateFavoriteMenuItem();
    }

    private static boolean isDetailDestination(int id) {
        return id == R.id.history || id == R.id.age_calculator || id == R.id.bmi_calculator
                || id == R.id.fuel_efficiency_calculator || id == R.id.percentage_calculator
                || id == R.id.emi_calculator || isInvestmentId(id) || MeasureTools.isMeasure(id);
    }

    private void returnToPreviousTool() {
        int previous = toolBackStack.isEmpty() ? R.id.calculator : toolBackStack.remove(toolBackStack.size() - 1);
        selectTab(previous, false);
    }

    private static boolean isInvestmentId(int itemId) {
        return itemId == R.id.fd_calculator || itemId == R.id.rd_calculator || itemId == R.id.sip_calculator;
    }

    private void closeInvestment() {
        if (activeFragment instanceof InvestmentCalculatorFragment investment && investment.handleBack()) return;
        returnToPreviousTool();
        refreshActiveCalculatorId();
        updateFavoriteMenuItem();
    }

    private void closeBmi() {
        returnToPreviousTool();
        refreshActiveCalculatorId();
        updateFavoriteMenuItem();
    }

    private void closeFuel() {
        returnToPreviousTool();
        refreshActiveCalculatorId();
        updateFavoriteMenuItem();
    }

    private void closePercentage() {
        returnToPreviousTool();
        refreshActiveCalculatorId();
        updateFavoriteMenuItem();
    }

    private void closeMeasure() {
        if (activeFragment instanceof MeasureFragment measure && measure.handleBack()) return;
        returnToPreviousTool();
        refreshActiveCalculatorId();
        updateFavoriteMenuItem();
    }

    private void updateHistoryChrome(boolean history) {
        boolean age = activeFragment instanceof AgeCalculatorFragment;
        boolean bmi = activeFragment instanceof BmiCalculatorFragment;
        boolean fuel = activeFragment instanceof FuelEfficiencyCalculatorFragment;
        boolean percentage = activeFragment instanceof PercentageCalculatorFragment;
        boolean emi = activeFragment instanceof EmiCalculatorFragment;
        boolean investment = activeFragment instanceof InvestmentCalculatorFragment;
        boolean secondary = history || age || bmi || fuel || percentage || emi || investment
                || activeFragment instanceof MeasureFragment;
        if (bottomNavigationView != null) {
            bottomNavigationView.setVisibility(history ? View.GONE : View.VISIBLE);
            MenuItem selected = bottomNavigationView.getMenu().findItem(resolveMenuIdForTag(AppConst.CURRENT_TAG));
            if (!history && selected != null) selected.setChecked(true);
        }
        android.widget.TextView title = findViewById(R.id.tv_app_bar_brand);
        ImageButton navigation = findViewById(R.id.btn_nav_menu);
        if (title != null) title.setText(investment ? InvestmentCalculatorFragment.title(((InvestmentCalculatorFragment) activeFragment).kind()) : timerVisible ? R.string.timer : emi ? R.string.emi_calculator
                : percentage ? R.string.percentage_calculator
                : fuel ? R.string.fuel_efficiency_calculator
                : bmi ? R.string.bmi_calculator : age ? R.string.age_calculator
                : history ? R.string.nav_history : activeFragment instanceof ExploreFragment ? R.string.nav_explore
                : R.string.app_bar_brand);
        if (title != null && activeFragment instanceof MeasureFragment measure) {
            title.setText(CalculatorCatalog.titleForId(this, measure.toolId()));
        }
        if (navigation != null) {
            navigation.setImageResource(secondary ? R.drawable.ic_settings_back : R.drawable.ic_menu);
            navigation.setContentDescription(getString(secondary ? R.string.history_back : R.string.nav_open_drawer));
        }
        WindowChrome.apply(this);
        invalidateOptionsMenu();
    }

    @NonNull
    private Fragment createFragmentFor(int itemId) {
        if (MeasureTools.isMeasure(itemId)) return MeasureTools.create(itemId);
        if (itemId == R.id.fd_calculator) return InvestmentCalculatorFragment.create(InvestmentInputs.Kind.FD);
        if (itemId == R.id.rd_calculator) return InvestmentCalculatorFragment.create(InvestmentInputs.Kind.RD);
        if (itemId == R.id.sip_calculator) return InvestmentCalculatorFragment.create(InvestmentInputs.Kind.SIP);
        if (itemId == R.id.emi_calculator) return new EmiCalculatorFragment();
        if (itemId == R.id.bmi_calculator) return new BmiCalculatorFragment();
        if (itemId == R.id.fuel_efficiency_calculator) return new FuelEfficiencyCalculatorFragment();
        if (itemId == R.id.percentage_calculator) return new PercentageCalculatorFragment();
        if (itemId == R.id.age_calculator) return new AgeCalculatorFragment();
        if (itemId == R.id.play) return new GamesFragment();
        if (itemId == R.id.calculator) {
            return CalculatorFragment.newInstance();
        }
        if (itemId == R.id.converter) {
            return ConverterFragment.newInstance();
        }
        if (itemId == R.id.history) {
            return HistoryFragment.newInstance();
        }
        if (itemId == R.id.explore) {
            return ExploreFragment.newInstance();
        }
        if (itemId == R.id.favorites) {
            return FavoritesFragment.newInstance();
        }
        return CalculatorFragment.newInstance();
    }

    private void updateCurrentTag(int itemId) {
        if (MeasureTools.isMeasure(itemId)) { AppConst.CURRENT_TAG = MeasureTools.idFor(itemId); return; }
        if (isInvestmentId(itemId)) { AppConst.CURRENT_TAG = fragmentTagFor(itemId); return; }
        if (itemId == R.id.emi_calculator) { AppConst.CURRENT_TAG = AppConst.TAG_EMI; return; }
        if (itemId == R.id.bmi_calculator) { AppConst.CURRENT_TAG = AppConst.TAG_BMI; return; }
        if (itemId == R.id.fuel_efficiency_calculator) { AppConst.CURRENT_TAG = AppConst.TAG_FUEL_EFFICIENCY; return; }
        if (itemId == R.id.percentage_calculator) { AppConst.CURRENT_TAG = AppConst.TAG_PERCENTAGE; return; }
        if (itemId == R.id.age_calculator) { AppConst.CURRENT_TAG = AppConst.TAG_AGE; return; }
        if (itemId == R.id.play) {
            AppConst.CURRENT_TAG = GamesConfig.TAG;
            return;
        }
        if (itemId == R.id.calculator) {
            AppConst.CURRENT_TAG = AppConst.TAG_CALC;
        } else if (itemId == R.id.converter) {
            AppConst.CURRENT_TAG = AppConst.TAG_CONVERTER;
        } else if (itemId == R.id.history) {
            AppConst.CURRENT_TAG = AppConst.TAG_HISTORY;
        } else if (itemId == R.id.explore) {
            AppConst.CURRENT_TAG = AppConst.TAG_EXPLORE;
        } else if (itemId == R.id.favorites) {
            AppConst.CURRENT_TAG = AppConst.TAG_FAVORITES;
        }
    }

    private int resolveMenuIdForTag(@NonNull String tag) {
        if (MeasureTools.viewIdFor(tag) != 0) return MeasureTools.viewIdFor(tag);
        if (CalculatorCatalog.ID_FD.equals(tag)) return R.id.fd_calculator;
        if (CalculatorCatalog.ID_RD.equals(tag)) return R.id.rd_calculator;
        if (CalculatorCatalog.ID_SIP.equals(tag)) return R.id.sip_calculator;
        if (AppConst.TAG_EMI.equals(tag)) return R.id.emi_calculator;
        if (AppConst.TAG_BMI.equals(tag)) return R.id.bmi_calculator;
        if (AppConst.TAG_FUEL_EFFICIENCY.equals(tag)) return R.id.fuel_efficiency_calculator;
        if (AppConst.TAG_PERCENTAGE.equals(tag)) return R.id.percentage_calculator;
        if (AppConst.TAG_AGE.equals(tag)) return R.id.age_calculator;
        if (GamesConfig.TAG.equals(tag)) return R.id.play;
        if (AppConst.TAG_CALC.equals(tag)) {
            return R.id.calculator;
        }
        if (AppConst.TAG_CONVERTER.equals(tag)) {
            return R.id.converter;
        }
        if (AppConst.TAG_HISTORY.equals(tag)) {
            return R.id.history;
        }
        if (AppConst.TAG_EXPLORE.equals(tag)) {
            return R.id.explore;
        }
        if (AppConst.TAG_FAVORITES.equals(tag)) {
            return R.id.favorites;
        }
        return R.id.calculator;
    }

    @NonNull
    private String fragmentTagFor(int itemId) {
        if (MeasureTools.isMeasure(itemId)) return MeasureTools.idFor(itemId);
        if (itemId == R.id.fd_calculator) return CalculatorCatalog.ID_FD;
        if (itemId == R.id.rd_calculator) return CalculatorCatalog.ID_RD;
        if (itemId == R.id.sip_calculator) return CalculatorCatalog.ID_SIP;
        if (itemId == R.id.emi_calculator) return AppConst.TAG_EMI;
        if (itemId == R.id.bmi_calculator) return AppConst.TAG_BMI;
        if (itemId == R.id.fuel_efficiency_calculator) return AppConst.TAG_FUEL_EFFICIENCY;
        if (itemId == R.id.percentage_calculator) return AppConst.TAG_PERCENTAGE;
        if (itemId == R.id.age_calculator) return AppConst.TAG_AGE;
        if (itemId == R.id.play) return GamesConfig.TAG;
        if (itemId == R.id.calculator) {
            return AppConst.TAG_CALC;
        }
        if (itemId == R.id.converter) {
            return AppConst.TAG_CONVERTER;
        }
        if (itemId == R.id.history) {
            return AppConst.TAG_HISTORY;
        }
        if (itemId == R.id.explore) {
            return AppConst.TAG_EXPLORE;
        }
        if (itemId == R.id.favorites) {
            return AppConst.TAG_FAVORITES;
        }
        return AppConst.TAG_CALC;
    }

    /** Coalesce destination/mode/category changes after pending fragment UI work. */
    public void onToolDestinationChanged() {
        if (toolReportPending) return;
        toolReportPending = true;
        findViewById(R.id.frame_layout).post(() -> {
            toolReportPending = false;
            if (isFinishing() || isDestroyed()) return;
            // The converter can change category without changing screen.
            invalidateOptionsMenu();
            String id = null;
            if (activeFragment instanceof ConverterFragment converter) id = converter.getActiveCatalogId();
            else if (timerVisible) id = CalculatorCatalog.ID_TIMER;
            else {
                String tag = AppConst.CURRENT_TAG;
                if (AppConst.TAG_CALC.equals(tag)) id = CalculatorCatalog.ID_BASIC;
                else if (CalculatorCatalog.getById(tag) != null) id = tag;
            }
            var entry = id == null ? null : CalculatorCatalog.getById(id);
            if (entry == null || !entry.isTool()) id = null;
            if (!java.util.Objects.equals(lastOpenedTool, id)) {
                lastOpenedTool = id;
                if (id != null) net.smartlogic.unitconverter.helper.UsageAnalytics.toolOpened(id);
            }
        });
    }

    /** The tool on screen, or null on screens that are not a tool. */
    @Nullable
    private String currentToolId() {
        if (timerVisible) return CalculatorCatalog.ID_TIMER;
        if (activeFragment instanceof MeasureFragment measure) return measure.toolId();
        if (activeFragment instanceof InvestmentCalculatorFragment investment) {
            return InvestmentCalculatorFragment.toolId(investment.kind());
        }
        if (activeFragment instanceof EmiCalculatorFragment) return CalculatorCatalog.ID_EMI;
        if (activeFragment instanceof AgeCalculatorFragment) return CalculatorCatalog.ID_AGE;
        if (activeFragment instanceof BmiCalculatorFragment) return CalculatorCatalog.ID_BMI;
        if (activeFragment instanceof FuelEfficiencyCalculatorFragment) return CalculatorCatalog.ID_FUEL_EFFICIENCY;
        if (activeFragment instanceof PercentageCalculatorFragment) return CalculatorCatalog.ID_PERCENTAGE;
        if (activeFragment instanceof CalculatorFragment) return CalculatorCatalog.ID_BASIC;
        if (activeFragment instanceof ConverterFragment converter) return converter.getActiveCatalogId();
        return null;
    }

    private void refreshActiveCalculatorId() {
        String current = currentToolId();
        if (current != null) activeCalculatorId = current;
        if (activeCalculatorId != null) {
            Preferences.getInstance(this).setLastUsedTool(activeCalculatorId.startsWith("unit:")
                    ? CalculatorCatalog.ID_UNIT : activeCalculatorId);
        }
    }

    private void showTimerScreen() {
        lastExitBackAt = -1L;
        FragmentTransaction transaction = getSupportFragmentManager().beginTransaction();
        if (timerFragment == null) {
            timerFragment = getSupportFragmentManager().findFragmentByTag(AppConst.TAG_TIMER);
        }
        if (timerFragment == null) {
            timerFragment = TimerFragment.newInstance();
            if (activeFragment != null && !timerVisible) {
                transaction.hide(activeFragment);
            }
            transaction.add(R.id.frame_layout, timerFragment, AppConst.TAG_TIMER);
        } else if (!timerVisible) {
            if (activeFragment != null) {
                transaction.hide(activeFragment);
            }
            transaction.show(timerFragment);
        }
        transaction.commit();
        timerVisible = true;
        timerBackCallback.remove();
        getOnBackPressedDispatcher().addCallback(this, timerBackCallback);
        timerBackCallback.setEnabled(true);
        activeFragment = timerFragment;
        updateHistoryChrome(false);
        refreshActiveCalculatorId();
        updateFavoriteMenuItem();
        onToolDestinationChanged();
    }

    private void hideTimerScreen(boolean restoreTab) {
        if (!timerVisible || timerFragment == null) {
            return;
        }
        FragmentTransaction transaction = getSupportFragmentManager().beginTransaction();
        transaction.hide(timerFragment);
        if (restoreTab) {
            Fragment tabFragment = tabFragments.get(resolveMenuIdForTag(AppConst.CURRENT_TAG));
            if (tabFragment != null) {
                transaction.show(tabFragment);
                activeFragment = tabFragment;
            }
        }
        transaction.commit();
        timerVisible = false;
        timerBackCallback.setEnabled(false);
        updateHistoryChrome(activeFragment instanceof HistoryFragment);
        refreshActiveCalculatorId();
        updateFavoriteMenuItem();
        onToolDestinationChanged();
    }

    private void updateFavoriteMenuItem() {
        invalidateOptionsMenu();
    }

    @Override
    public boolean onPrepareOptionsMenu(@NonNull Menu menu) {
        boolean history = activeFragment instanceof HistoryFragment;
        for (int i = 0; i < menu.size(); i++) {
            MenuItem item = menu.getItem(i);
            item.setVisible(!(activeFragment instanceof AgeCalculatorFragment)
                    && !(activeFragment instanceof TimerFragment)
                    && !(activeFragment instanceof GamesFragment)
                    && item.getItemId() == (history ? R.id.menu_clear_history : R.id.menu_history));
            if (item.getItemId() == R.id.menu_bmi_reset) {
                boolean tool = activeFragment instanceof BmiCalculatorFragment
                        || activeFragment instanceof FuelEfficiencyCalculatorFragment
                        || activeFragment instanceof PercentageCalculatorFragment;
                item.setVisible(tool);
                if (activeFragment instanceof FuelEfficiencyCalculatorFragment) {
                    item.setTitle(R.string.fuel_reset);
                } else if (activeFragment instanceof PercentageCalculatorFragment) {
                    item.setTitle(R.string.percentage_reset);
                } else if (activeFragment instanceof BmiCalculatorFragment) {
                    item.setTitle(R.string.bmi_reset);
                }
            }
            if (activeFragment instanceof MeasureFragment measure) {
                if (item.getItemId() == R.id.menu_bmi_reset) {
                    item.setVisible(true);
                    item.setTitle(R.string.measure_reset);
                }
                if (item.getItemId() == R.id.menu_measure_help) item.setVisible(measure.helpRes() != 0);
                if (item.getItemId() == R.id.menu_save_to_project) item.setVisible(true);
            }
            if (item.getItemId() == R.id.menu_clear_history) item.setEnabled(history && ((HistoryFragment) activeFragment).hasHistory());
            if (item.getIcon() != null) item.getIcon().setTint(ThemeManager.get().primaryContentColor());
        }
        prepareFavoriteItem(menu);
        // Keep consent controls reachable from the drawer with a History-only app bar.
        MenuItem privacy = navigationView.getMenu().findItem(R.id.menu_games_privacy);
        if (privacy != null) privacy.setVisible(net.smartlogic.unitconverter.helper.AdMobManager
                .getInstance(this).isGamesPrivacyOptionsRequired());
        // AppCompat installs the menu presenter after the initial window chrome pass.
        WindowChrome.apply(this);
        return super.onPrepareOptionsMenu(menu);
    }

    /** The heart of the tool on screen: in the app bar, or in the overflow when the bar is full. */
    private void prepareFavoriteItem(@NonNull Menu menu) {
        MenuItem item = menu.findItem(R.id.menu_favorite);
        if (item == null) return;
        MenuItem reset = menu.findItem(R.id.menu_bmi_reset);
        if (reset != null) reset.setShowAsAction(MenuItem.SHOW_AS_ACTION_ALWAYS);
        String id = currentToolId();
        CalculatorCatalog.Entry entry = id == null ? null : CalculatorCatalog.getById(id);
        boolean eligible = entry != null && entry.isFavoriteEligible();
        item.setVisible(eligible);
        if (!eligible) return;
        boolean favorite = favoritesRepository.isFavorite(entry.id);
        item.setTitle(favorite ? R.string.remove_from_favorites : R.string.add_to_favorites);
        item.setIcon(favorite ? R.drawable.ic_favorite : R.drawable.ic_favorite_border);
        if (item.getIcon() != null) {
            item.setIcon(item.getIcon().mutate());
            item.getIcon().setTint(favorite ? ThemeManager.get().accentContentColor()
                    : ThemeManager.get().primaryContentColor());
        }
        MenuItem save = menu.findItem(R.id.menu_save_to_project);
        boolean overflow = save != null && save.isVisible();
        int icons = 0;
        for (int action : new int[]{R.id.menu_history, R.id.menu_bmi_reset, R.id.menu_measure_help, R.id.menu_settings}) {
            MenuItem other = menu.findItem(action);
            if (other != null && other.isVisible()) icons++;
        }
        boolean room = titleFits(icons + 1, overflow);
        item.setShowAsAction(room ? MenuItem.SHOW_AS_ACTION_ALWAYS : MenuItem.SHOW_AS_ACTION_NEVER);
        // With large text the new overflow button alone can cut the title, so Reset joins the heart.
        if (!room && reset != null && reset.isVisible() && !titleFits(icons, true)) {
            reset.setShowAsAction(MenuItem.SHOW_AS_ACTION_NEVER);
        }
    }

    /** True when the screen title stays complete beside this many action icons. */
    private boolean titleFits(int icons, boolean overflow) {
        android.widget.TextView title = findViewById(R.id.tv_app_bar_brand);
        if (title == null) return true;
        float density = getResources().getDisplayMetrics().density;
        // Navigation button, action icons, overflow button and the bar's own insets.
        float used = (48 + 48 * icons + (overflow ? 40 : 0) + 16) * density;
        float titleWidth = title.getPaint().measureText(title.getText().toString());
        return used + titleWidth <= getResources().getDisplayMetrics().widthPixels;
    }

    @Override protected void onStop() {
        lastExitBackAt = -1L;
        if (exitToast != null) exitToast.cancel();
        super.onStop();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        Preferences.getInstance(this).getPreferences().unregisterOnSharedPreferenceChangeListener(this);
    }

    @Override
    public void onSharedPreferenceChanged(SharedPreferences sharedPreferences, @Nullable String key) {
    }

    @Override
    public boolean onCreateOptionsMenu(@NonNull Menu menu) {
        getMenuInflater().inflate(R.menu.menu, menu);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        int id = item.getItemId();
        if (id == R.id.menu_bmi_reset && activeFragment instanceof BmiCalculatorFragment bmi) {
            bmi.reset();
            return true;
        }
        if (id == R.id.menu_bmi_reset && activeFragment instanceof FuelEfficiencyCalculatorFragment fuel) {
            fuel.reset();
            return true;
        }
        if (id == R.id.menu_bmi_reset && activeFragment instanceof PercentageCalculatorFragment percentage) {
            percentage.reset();
            return true;
        }
        if (id == R.id.menu_save_to_project && activeFragment instanceof MeasureFragment measure) {
            measure.saveToProject();
            return true;
        }
        if (id == R.id.menu_bmi_reset && activeFragment instanceof MeasureFragment measure) {
            measure.reset();
            return true;
        }
        if (id == R.id.menu_measure_help && activeFragment instanceof MeasureFragment measure) {
            if (GuideContent.indexOf(measure.toolId()) >= 0) {
                startActivity(GuideActivity.forTool(this, measure.toolId()));
                return true;
            }
            var dialog = new androidx.appcompat.app.AlertDialog.Builder(this)
                    .setTitle(R.string.measure_help).setMessage(measure.helpRes())
                    .setPositiveButton(android.R.string.ok, null).show();
            ThemeApplier.applyDialog(dialog);
            return true;
        }
        if (id == R.id.menu_clear_history && activeFragment instanceof HistoryFragment history) {
            history.showClearHistoryConfirmation();
            return true;
        }
        if (id == R.id.menu_history) {
            selectTab(R.id.history);
            return true;
        }
        if (id == R.id.menu_games_privacy) {
            net.smartlogic.unitconverter.helper.AdMobManager.getInstance(this).showGamesPrivacyOptions(this);
            return true;
        }
        if (id == R.id.menu_favorite) {
            String tool = currentToolId();
            CalculatorCatalog.Entry entry = tool == null ? null : CalculatorCatalog.getById(tool);
            if (entry != null && entry.isFavoriteEligible()
                    && favoritesRepository.toggleFromUser(this, entry.id)) {
                updateFavoriteMenuItem();
            }
            return true;
        }
        if (id == R.id.menu_other_apps) {
            Intent launchActivity = new Intent(Intent.ACTION_VIEW, Uri.parse(getString(R.string.url_other_apps)));
            startActivity(launchActivity);
            return true;
        }
        if (id == R.id.menu_settings) {
            Intent settingsActivity = new Intent(context, SettingsActivity.class);
            startActivity(settingsActivity);
            overridePendingTransition(R.anim.slide_in_right, R.anim.slide_out_left);
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    @Override
    protected void onResume() {
        super.onResume();
        net.smartlogic.unitconverter.helper.UsageAnalytics.event("theme_active", "theme_id",
                net.smartlogic.unitconverter.theme.ThemeManager.get().id());
        WindowChrome.apply(this);
        ThemeApplier.applyNavigation(bottomNavigationView, navigationView);
        ThemeApplier.apply(findViewById(R.id.drawer_layout));
    }

    @Override
    protected void onPostResume() {
        int currentId = resolveMenuIdForTag(AppConst.CURRENT_TAG);
        // A widget/notification may have opened Timer during onCreate.
        // Reselecting a tab here would immediately hide that screen.
        if (!timerVisible) {
            if (currentId == R.id.history || currentId == R.id.age_calculator || currentId == R.id.bmi_calculator
                    || currentId == R.id.fuel_efficiency_calculator || currentId == R.id.percentage_calculator
                    || currentId == R.id.emi_calculator || isInvestmentId(currentId)
                    || MeasureTools.isMeasure(currentId)) {
                if (MeasureTools.isMeasure(currentId) && !(activeFragment instanceof MeasureFragment)
                        || currentId == R.id.history && !(activeFragment instanceof HistoryFragment)
                        || currentId == R.id.age_calculator && !(activeFragment instanceof AgeCalculatorFragment)
                        || currentId == R.id.bmi_calculator && !(activeFragment instanceof BmiCalculatorFragment)
                        || currentId == R.id.fuel_efficiency_calculator
                                && !(activeFragment instanceof FuelEfficiencyCalculatorFragment)
                        || currentId == R.id.percentage_calculator
                                && !(activeFragment instanceof PercentageCalculatorFragment)
                        || isInvestmentId(currentId) && !(activeFragment instanceof InvestmentCalculatorFragment)
                        || currentId == R.id.emi_calculator && !(activeFragment instanceof EmiCalculatorFragment)) selectTab(currentId);
            } else {
                bottomNavigationView.setSelectedItemId(currentId);
            }
        }
        refreshActiveCalculatorId();
        updateFavoriteMenuItem();
        super.onPostResume();
        if (pendingToolId != null) {
            CalculatorCatalog.Entry pending = CalculatorCatalog.getById(pendingToolId);
            pendingToolId = null;
            if (pending != null) navigateToEntry(pending);
        }
    }

    @Override protected void onSaveInstanceState(@NonNull Bundle outState) {
        outState.putString(SAVED_TAB_TAG, AppConst.CURRENT_TAG);
        outState.putIntegerArrayList("tool_back_stack", new java.util.ArrayList<>(toolBackStack));
        outState.putString("last_opened_tool", lastOpenedTool);
        super.onSaveInstanceState(outState);
    }
}
