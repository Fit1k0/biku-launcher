package com.biku.launcher;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class MainActivity extends Activity {

    private static final String PREFS_NAME = "biku_oneui_prefs";
    private static final String KEY_COLUMNS = "grid_columns";
    private static final String KEY_SHOW_CLOCK = "show_clock";
    private static final String KEY_SHOW_SEARCH = "show_search";

    private static class AppItem {
        final String label;
        final String packageName;
        final Drawable icon;

        AppItem(String label, String packageName, Drawable icon) {
            this.label = label;
            this.packageName = packageName;
            this.icon = icon;
        }
    }

    private final List<AppItem> allApps = new ArrayList<>();
    private final List<AppItem> filteredApps = new ArrayList<>();
    private AppAdapter adapter;

    private SharedPreferences prefs;
    private int gridColumns = 4;
    private boolean showClock = true;
    private boolean showSearch = true;

    private FrameLayout rootFrame;
    private LinearLayout homeScreen;
    private LinearLayout appDrawerSheet;
    private ScrollView settingsSheet;

    private LinearLayout headerCard;
    private EditText searchInput;
    private GridView drawerGrid;
    private TextView drawerCountView;
    private TextView clockView;
    private TextView dateView;

    private float downY = 0f;
    private boolean isDrawerOpen = false;

    private final Handler clockHandler = new Handler(Looper.getMainLooper());
    private final Runnable clockRunnable = new Runnable() {
        @Override
        public void run() {
            updateClock();
            clockHandler.postDelayed(this, 1000);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        gridColumns = prefs.getInt(KEY_COLUMNS, 4);
        showClock = prefs.getBoolean(KEY_SHOW_CLOCK, true);
        showSearch = prefs.getBoolean(KEY_SHOW_SEARCH, true);

        rootFrame = new FrameLayout(this);
        rootFrame.setBackgroundColor(Color.parseColor("#2E000000"));

        buildHomeScreen();
        buildAppDrawerSheet();
        buildSettingsSheet();

        rootFrame.addView(homeScreen, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
        ));

        FrameLayout.LayoutParams drawerParams = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
        );
        drawerParams.topMargin = dp(64);
        rootFrame.addView(appDrawerSheet, drawerParams);

        FrameLayout.LayoutParams settingsParams = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
        );
        settingsParams.topMargin = dp(84);
        rootFrame.addView(settingsSheet, settingsParams);

        setContentView(rootFrame);

        loadApps();
        adapter = new AppAdapter();
        drawerGrid.setAdapter(adapter);
        applyPreferencesToUi();
        updateClock();

        appDrawerSheet.post(() -> {
            if (!isDrawerOpen) {
                appDrawerSheet.setTranslationY(rootFrame.getHeight());
            }
        });
        settingsSheet.post(() -> settingsSheet.setTranslationY(rootFrame.getHeight()));
    }

    private void buildHomeScreen() {
        homeScreen = new LinearLayout(this);
        homeScreen.setOrientation(LinearLayout.VERTICAL);
        homeScreen.setPadding(dp(18), dp(40), dp(18), dp(22));

        View dragHandle = new View(this);
        dragHandle.setBackground(roundRect(Color.parseColor("#66FFFFFF"), dp(4)));
        LinearLayout.LayoutParams handleParams = new LinearLayout.LayoutParams(dp(42), dp(5));
        handleParams.gravity = Gravity.CENTER_HORIZONTAL;
        handleParams.bottomMargin = dp(12);
        homeScreen.addView(dragHandle, handleParams);

        headerCard = new LinearLayout(this);
        headerCard.setOrientation(LinearLayout.VERTICAL);
        headerCard.setPadding(dp(22), dp(18), dp(22), dp(18));
        headerCard.setBackground(roundRect(Color.parseColor("#66151922"), dp(28)));

        clockView = new TextView(this);
        clockView.setTextColor(Color.WHITE);
        clockView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 48);
        clockView.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));

        dateView = new TextView(this);
        dateView.setTextColor(Color.parseColor("#D9FFFFFF"));
        dateView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        dateView.setPadding(0, dp(4), 0, 0);

        headerCard.addView(clockView);
        headerCard.addView(dateView);
        homeScreen.addView(headerCard, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        ));

        TextView swipeHintCard = new TextView(this);
        swipeHintCard.setText("Потяни вниз для всех приложений");
        swipeHintCard.setTextColor(Color.parseColor("#E6FFFFFF"));
        swipeHintCard.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        swipeHintCard.setGravity(Gravity.CENTER);
        swipeHintCard.setPadding(dp(18), dp(16), dp(18), dp(16));
        swipeHintCard.setBackground(roundRect(Color.parseColor("#551B212C"), dp(24)));
        swipeHintCard.setOnClickListener(v -> openDrawer());

        LinearLayout.LayoutParams hintParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        hintParams.topMargin = dp(14);
        homeScreen.addView(swipeHintCard, hintParams);

        View spacer = new View(this);
        homeScreen.addView(spacer, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
        ));

        LinearLayout bottomActions = new LinearLayout(this);
        bottomActions.setOrientation(LinearLayout.HORIZONTAL);
        bottomActions.setPadding(dp(14), dp(14), dp(14), dp(14));
        bottomActions.setBackground(roundRect(Color.parseColor("#66151922"), dp(28)));

        Button allAppsBtn = new Button(this);
        allAppsBtn.setText("Приложения");
        allAppsBtn.setAllCaps(false);
        allAppsBtn.setTextColor(Color.WHITE);
        allAppsBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        allAppsBtn.setBackground(roundRect(Color.parseColor("#772A3F66"), dp(20)));
        allAppsBtn.setOnClickListener(v -> openDrawer());

        LinearLayout.LayoutParams leftBtnParams = new LinearLayout.LayoutParams(0, dp(48), 1f);
        leftBtnParams.rightMargin = dp(8);
        bottomActions.addView(allAppsBtn, leftBtnParams);

        Button launcherSettingsBtn = new Button(this);
        launcherSettingsBtn.setText("Настройки");
        launcherSettingsBtn.setAllCaps(false);
        launcherSettingsBtn.setTextColor(Color.WHITE);
        launcherSettingsBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        launcherSettingsBtn.setBackground(roundRect(Color.parseColor("#66232A38"), dp(20)));
        launcherSettingsBtn.setOnClickListener(v -> openSettings());

        LinearLayout.LayoutParams rightBtnParams = new LinearLayout.LayoutParams(0, dp(48), 1f);
        rightBtnParams.leftMargin = dp(8);
        bottomActions.addView(launcherSettingsBtn, rightBtnParams);

        homeScreen.addView(bottomActions, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        ));

        View.OnTouchListener swipeDownListener = (v, event) -> {
            if (event.getAction() == MotionEvent.ACTION_DOWN) {
                downY = event.getRawY();
            } else if (event.getAction() == MotionEvent.ACTION_UP) {
                float deltaY = event.getRawY() - downY;
                if (deltaY > dp(70)) {
                    openDrawer();
                    return true;
                }
            }
            return false;
        };

        homeScreen.setOnTouchListener(swipeDownListener);
        headerCard.setOnTouchListener(swipeDownListener);
        spacer.setOnTouchListener(swipeDownListener);
    }
  private void buildAppDrawerSheet() {
        appDrawerSheet = new LinearLayout(this);
        appDrawerSheet.setOrientation(LinearLayout.VERTICAL);
        appDrawerSheet.setPadding(dp(16), dp(14), dp(16), dp(16));
        appDrawerSheet.setBackground(roundRectTop(Color.parseColor("#E612161F"), dp(32)));

        LinearLayout topBar = new LinearLayout(this);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        topBar.setPadding(dp(4), 0, dp(4), dp(10));

        drawerCountView = new TextView(this);
        drawerCountView.setTextColor(Color.WHITE);
        drawerCountView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        drawerCountView.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        topBar.addView(drawerCountView, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        Button closeDrawerBtn = new Button(this);
        closeDrawerBtn.setText("Назад");
        closeDrawerBtn.setAllCaps(false);
        closeDrawerBtn.setTextColor(Color.WHITE);
        closeDrawerBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        closeDrawerBtn.setPadding(dp(14), dp(6), dp(14), dp(6));
        closeDrawerBtn.setBackground(roundRect(Color.parseColor("#66283142"), dp(18)));
        closeDrawerBtn.setOnClickListener(v -> closeDrawer());
        topBar.addView(closeDrawerBtn, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(36)));

        appDrawerSheet.addView(topBar);

        searchInput = new EditText(this);
        searchInput.setHint("Поиск приложений");
        searchInput.setHintTextColor(Color.parseColor("#99FFFFFF"));
        searchInput.setTextColor(Color.WHITE);
        searchInput.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        searchInput.setSingleLine(true);
        searchInput.setPadding(dp(18), dp(12), dp(18), dp(12));
        searchInput.setBackground(roundRect(Color.parseColor("#771E2533"), dp(22)));
        searchInput.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                filterApps(s.toString());
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });

        LinearLayout.LayoutParams searchParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        searchParams.bottomMargin = dp(12);
        appDrawerSheet.addView(searchInput, searchParams);

        drawerGrid = new GridView(this);
        drawerGrid.setNumColumns(gridColumns);
        drawerGrid.setVerticalSpacing(dp(16));
        drawerGrid.setHorizontalSpacing(dp(8));
        drawerGrid.setPadding(dp(8), dp(12), dp(8), dp(12));
        drawerGrid.setBackground(roundRect(Color.parseColor("#551A202C"), dp(26)));
        drawerGrid.setOnItemClickListener((parent, view, position, id) -> {
            AppItem item = filteredApps.get(position);
            launchPackage(item.packageName);
        });

        appDrawerSheet.addView(drawerGrid, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
        ));
    }

    private void buildSettingsSheet() {
        settingsSheet = new ScrollView(this);
        settingsSheet.setPadding(dp(16), dp(16), dp(16), dp(20));
        settingsSheet.setBackground(roundRectTop(Color.parseColor("#F212161F"), dp(32)));

        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);

        TextView titleView = new TextView(this);
        titleView.setText("Настройки Biku Launcher");
        titleView.setTextColor(Color.WHITE);
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        titleView.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        container.addView(titleView);

        TextView colsLabel = new TextView(this);
        colsLabel.setText("Столбцы сетки приложений");
        colsLabel.setTextColor(Color.parseColor("#D9FFFFFF"));
        colsLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        LinearLayout.LayoutParams colsLabelParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        colsLabelParams.topMargin = dp(16);
        colsLabelParams.bottomMargin = dp(8);
        container.addView(colsLabel, colsLabelParams);

        LinearLayout colsRow = new LinearLayout(this);
        colsRow.setOrientation(LinearLayout.HORIZONTAL);

        Button cols4Btn = new Button(this);
        cols4Btn.setText("4 столбца");
        cols4Btn.setAllCaps(false);
        cols4Btn.setTextColor(Color.WHITE);
        cols4Btn.setBackground(roundRect(Color.parseColor("#66283142"), dp(18)));
        cols4Btn.setOnClickListener(v -> {
            gridColumns = 4;
            prefs.edit().putInt(KEY_COLUMNS, 4).apply();
            applyPreferencesToUi();
        });

        LinearLayout.LayoutParams b4 = new LinearLayout.LayoutParams(0, dp(44), 1f);
        b4.rightMargin = dp(8);
        colsRow.addView(cols4Btn, b4);

        Button cols5Btn = new Button(this);
        cols5Btn.setText("5 столбцов");
        cols5Btn.setAllCaps(false);
        cols5Btn.setTextColor(Color.WHITE);
        cols5Btn.setBackground(roundRect(Color.parseColor("#66283142"), dp(18)));
        cols5Btn.setOnClickListener(v -> {
            gridColumns = 5;
            prefs.edit().putInt(KEY_COLUMNS, 5).apply();
            applyPreferencesToUi();
        });

        LinearLayout.LayoutParams b5 = new LinearLayout.LayoutParams(0, dp(44), 1f);
        b5.leftMargin = dp(8);
        colsRow.addView(cols5Btn, b5);

        container.addView(colsRow);

        Switch clockSwitch = new Switch(this);
        clockSwitch.setText("Показывать часы и дату");
        clockSwitch.setTextColor(Color.WHITE);
        clockSwitch.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        clockSwitch.setChecked(showClock);
        clockSwitch.setPadding(dp(16), dp(14), dp(16), dp(14));
        clockSwitch.setBackground(roundRect(Color.parseColor("#551D2432"), dp(20)));
        clockSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
            showClock = isChecked;
            prefs.edit().putBoolean(KEY_SHOW_CLOCK, isChecked).apply();
            applyPreferencesToUi();
        });

        LinearLayout.LayoutParams sw1 = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        sw1.topMargin = dp(14);
        container.addView(clockSwitch, sw1);

        Switch searchSwitch = new Switch(this);
        searchSwitch.setText("Строка поиска в приложениях");
        searchSwitch.setTextColor(Color.WHITE);
        searchSwitch.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        searchSwitch.setChecked(showSearch);
        searchSwitch.setPadding(dp(16), dp(14), dp(16), dp(14));
        searchSwitch.setBackground(roundRect(Color.parseColor("#551D2432"), dp(20)));
        searchSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
            showSearch = isChecked;
            prefs.edit().putBoolean(KEY_SHOW_SEARCH, isChecked).apply();
            applyPreferencesToUi();
        });

        LinearLayout.LayoutParams sw2 = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        sw2.topMargin = dp(10);
        container.addView(searchSwitch, sw2);

        Button systemSettingsBtn = new Button(this);
        systemSettingsBtn.setText("Открыть настройки Android");
        systemSettingsBtn.setAllCaps(false);
        systemSettingsBtn.setTextColor(Color.WHITE);
        systemSettingsBtn.setBackground(roundRect(Color.parseColor("#772A3F66"), dp(20)));
        systemSettingsBtn.setOnClickListener(v -> startActivity(new Intent(Settings.ACTION_SETTINGS)));

        LinearLayout.LayoutParams sysParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(48)
        );
        sysParams.topMargin = dp(16);
        container.addView(systemSettingsBtn, sysParams);

        Button closeSettingsBtn = new Button(this);
        closeSettingsBtn.setText("Готово");
        closeSettingsBtn.setAllCaps(false);
        closeSettingsBtn.setTextColor(Color.WHITE);
        closeSettingsBtn.setBackground(roundRect(Color.parseColor("#66283142"), dp(20)));
        closeSettingsBtn.setOnClickListener(v -> closeSettings());

        LinearLayout.LayoutParams doneParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(46)
        );
        doneParams.topMargin = dp(10);
        container.addView(closeSettingsBtn, doneParams);

        settingsSheet.addView(container);
    }

    private void applyPreferencesToUi() {
        if (headerCard != null) {
            headerCard.setVisibility(showClock ? View.VISIBLE : View.GONE);
        }
        if (searchInput != null) {
            searchInput.setVisibility(showSearch ? View.VISIBLE : View.GONE);
        }
        if (drawerGrid != null) {
            drawerGrid.setNumColumns(gridColumns);
        }
    }

    private void openDrawer() {
        isDrawerOpen = true;
        closeSettings();
        appDrawerSheet.animate().translationY(0f).setDuration(220).start();
    }

    private void closeDrawer() {
        isDrawerOpen = false;
        if (searchInput != null) {
            searchInput.setText("");
        }
        float targetY = rootFrame.getHeight() > 0 ? rootFrame.getHeight() : dp(900);
        appDrawerSheet.animate().translationY(targetY).setDuration(200).start();
    }

    private void openSettings() {
        float targetY = rootFrame.getHeight() > 0 ? rootFrame.getHeight() : dp(900);
        if (settingsSheet.getTranslationY() >= targetY * 0.8f) {
            settingsSheet.setTranslationY(targetY);
        }
        settingsSheet.animate().translationY(0f).setDuration(220).start();
    }

    private void closeSettings() {
        float targetY = rootFrame.getHeight() > 0 ? rootFrame.getHeight() : dp(900);
        settingsSheet.animate().translationY(targetY).setDuration(180).start();
    }

    @Override
    protected void onResume() {
        super.onResume();
        updateClock();
        clockHandler.removeCallbacks(clockRunnable);
        clockHandler.postDelayed(clockRunnable, 1000);
    }

    @Override
    protected void onPause() {
        super.onPause();
        clockHandler.removeCallbacks(clockRunnable);
    }

    private void updateClock() {
        Date now = new Date();
        SimpleDateFormat timeFmt = new SimpleDateFormat("HH:mm", Locale.getDefault());
        SimpleDateFormat dateFmt = new SimpleDateFormat("EEE, d MMMM", new Locale("ru"));
        clockView.setText(timeFmt.format(now));
        dateView.setText(dateFmt.format(now));
    }

    private void launchPackage(String packageName) {
        Intent launchIntent = getPackageManager().getLaunchIntentForPackage(packageName);
        if (launchIntent != null) {
            startActivity(launchIntent);
        }
    }

    private void loadApps() {
        allApps.clear();
        filteredApps.clear();

        PackageManager pm = getPackageManager();
        Intent mainIntent = new Intent(Intent.ACTION_MAIN, null);
        mainIntent.addCategory(Intent.CATEGORY_LAUNCHER);

        List<ResolveInfo> resolveInfos = pm.queryIntentActivities(mainIntent, 0);
        String selfPackage = getPackageName();

        for (ResolveInfo info : resolveInfos) {
            String pkg = info.activityInfo.packageName;
            if (selfPackage.equals(pkg)) continue;
            CharSequence titleCs = info.loadLabel(pm);
            String title = titleCs != null ? titleCs.toString() : pkg;
            Drawable icon = info.loadIcon(pm);
            allApps.add(new AppItem(title, pkg, icon));
        }

        Collections.sort(allApps, Comparator.comparing(a -> a.label.toLowerCase()));
        filteredApps.addAll(allApps);
        if (drawerCountView != null) {
            drawerCountView.setText("Приложения (" + allApps.size() + ")");
        }
    }

    private void filterApps(String query) {
        filteredApps.clear();
        String q = query == null ? "" : query.trim().toLowerCase();
        if (q.isEmpty()) {
            filteredApps.addAll(allApps);
        } else {
            for (AppItem item : allApps) {
                if (item.label.toLowerCase().contains(q)) {
                    filteredApps.add(item);
                }
            }
        }
        if (adapter != null) {
            adapter.notifyDataSetChanged();
        }
    }

    @Override
    public void onBackPressed() {
        if (settingsSheet != null && settingsSheet.getTranslationY() < rootFrame.getHeight() * 0.5f) {
            closeSettings();
        } else if (isDrawerOpen) {
            closeDrawer();
        }
    }

    private GradientDrawable roundRect(int fillColor, int radiusPx) {
        GradientDrawable gd = new GradientDrawable();
        gd.setShape(GradientDrawable.RECTANGLE);
        gd.setColor(fillColor);
        gd.setCornerRadius(radiusPx);
        return gd;
    }

    private GradientDrawable roundRectTop(int fillColor, int radiusPx) {
        GradientDrawable gd = new GradientDrawable();
        gd.setShape(GradientDrawable.RECTANGLE);
        gd.setColor(fillColor);
        gd.setCornerRadii(new float[]{radiusPx, radiusPx, radiusPx, radiusPx, 0f, 0f, 0f, 0f});
        return gd;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private class AppAdapter extends BaseAdapter {
        @Override
        public int getCount() {
            return filteredApps.size();
        }

        @Override
        public Object getItem(int position) {
            return filteredApps.get(position);
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            LinearLayout itemLayout;
            ImageView iconView;
            TextView labelView;

            if (convertView == null) {
                itemLayout = new LinearLayout(MainActivity.this);
                itemLayout.setOrientation(LinearLayout.VERTICAL);
                itemLayout.setGravity(Gravity.CENTER_HORIZONTAL);
                itemLayout.setPadding(dp(4), dp(6), dp(4), dp(6));

                iconView = new ImageView(MainActivity.this);
                int iconSize = gridColumns == 5 ? dp(44) : dp(50);
                LinearLayout.LayoutParams iconParams = new LinearLayout.LayoutParams(iconSize, iconSize);
                iconView.setLayoutParams(iconParams);
                iconView.setScaleType(ImageView.ScaleType.FIT_CENTER);

                labelView = new TextView(MainActivity.this);
                labelView.setTextColor(Color.WHITE);
                labelView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
                labelView.setGravity(Gravity.CENTER);
                labelView.setMaxLines(1);
                labelView.setPadding(0, dp(6), 0, 0);

                itemLayout.addView(iconView);
                itemLayout.addView(labelView);
                itemLayout.setTag(new ViewHolder(iconView, labelView));
            } else {
                itemLayout = (LinearLayout) convertView;
                ViewHolder holder = (ViewHolder) itemLayout.getTag();
                iconView = holder.iconView;
                labelView = holder.labelView;
            }

            AppItem item = filteredApps.get(position);
            iconView.setImageDrawable(item.icon);
            labelView.setText(item.label);
            return itemLayout;
        }
    }

    private static class ViewHolder {
        final ImageView iconView;
        final TextView labelView;

        ViewHolder(ImageView iconView, TextView labelView) {
            this.iconView = iconView;
            this.labelView = labelView;
        }
    }
} 
