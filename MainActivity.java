package com.biku.launcher;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class MainActivity extends Activity {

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

    private TextView clockView;
    private TextView dateView;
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

        // Прозрачный фон, чтобы были видны системные обои
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.parseColor("#33000000"));
        root.setPadding(dp(18), dp(42), dp(18), dp(18));

        // Блок часов и даты в духе One UI
        LinearLayout headerCard = new LinearLayout(this);
        headerCard.setOrientation(LinearLayout.VERTICAL);
        headerCard.setGravity(Gravity.START);
        headerCard.setPadding(dp(20), dp(18), dp(20), dp(18));
        headerCard.setBackground(roundRect(Color.parseColor("#55181C24"), dp(26)));

        clockView = new TextView(this);
        clockView.setTextColor(Color.WHITE);
        clockView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 44);
        clockView.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));

        dateView = new TextView(this);
        dateView.setTextColor(Color.parseColor("#D9FFFFFF"));
        dateView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        dateView.setPadding(0, dp(4), 0, 0);

        headerCard.addView(clockView);
        headerCard.addView(dateView);
        root.addView(headerCard, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        ));

        // Поиск в скруглённой капсуле
        EditText searchInput = new EditText(this);
        searchInput.setHint("Поиск приложений");
        searchInput.setHintTextColor(Color.parseColor("#99FFFFFF"));
        searchInput.setTextColor(Color.WHITE);
        searchInput.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        searchInput.setSingleLine(true);
        searchInput.setPadding(dp(20), dp(14), dp(20), dp(14));
        searchInput.setBackground(roundRect(Color.parseColor("#661E2430"), dp(24)));

        LinearLayout.LayoutParams searchParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        searchParams.topMargin = dp(14);
        root.addView(searchInput, searchParams);

        // Сетка приложений в скруглённом контейнере One UI
        GridView gridView = new GridView(this);
        gridView.setNumColumns(4);
        gridView.setVerticalSpacing(dp(18));
        gridView.setHorizontalSpacing(dp(8));
        gridView.setPadding(dp(12), dp(16), dp(12), dp(16));
        gridView.setBackground(roundRect(Color.parseColor("#4D181C24"), dp(28)));

        LinearLayout.LayoutParams gridParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
        );
        gridParams.topMargin = dp(14);
        root.addView(gridView, gridParams);

        // Нижняя панель быстрого действия
        Button settingsBtn = new Button(this);
        settingsBtn.setText("Настройки экрана и приложений");
        settingsBtn.setAllCaps(false);
        settingsBtn.setTextColor(Color.WHITE);
        settingsBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        settingsBtn.setPadding(dp(16), dp(12), dp(16), dp(12));
        settingsBtn.setBackground(roundRect(Color.parseColor("#77263A5E"), dp(22)));

        LinearLayout.LayoutParams btnParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        btnParams.topMargin = dp(12);
        root.addView(settingsBtn, btnParams);

        setContentView(root);

        loadApps();
        adapter = new AppAdapter();
        gridView.setAdapter(adapter);
        updateClock();

        gridView.setOnItemClickListener((parent, view, position, id) -> {
            AppItem item = filteredApps.get(position);
            launchPackage(item.packageName);
        });

        settingsBtn.setOnClickListener(v -> {
            Intent intent = new Intent(android.provider.Settings.ACTION_SETTINGS);
            startActivity(intent);
        });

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
        // Не закрывать лаунчер по кнопке «Назад»
    }

    private GradientDrawable roundRect(int fillColor, int radiusPx) {
        GradientDrawable gd = new GradientDrawable();
        gd.setShape(GradientDrawable.RECTANGLE);
        gd.setColor(fillColor);
        gd.setCornerRadius(radiusPx);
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
                int iconSize = dp(50);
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
