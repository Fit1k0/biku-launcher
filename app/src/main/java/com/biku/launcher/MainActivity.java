package com.biku.launcher;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.ListView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

public class MainActivity extends Activity {

    private static class AppItem {
        final String label;
        final String packageName;

        AppItem(String label, String packageName) {
            this.label = label;
            this.packageName = packageName;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        ListView listView = new ListView(this);
        setContentView(listView);

        PackageManager pm = getPackageManager();
        Intent mainIntent = new Intent(Intent.ACTION_MAIN, null);
        mainIntent.addCategory(Intent.CATEGORY_LAUNCHER);

        List<ResolveInfo> resolveInfos = pm.queryIntentActivities(mainIntent, 0);
        List<AppItem> apps = new ArrayList<>();

        for (ResolveInfo info : resolveInfos) {
            String label = info.loadLabel(pm).toString();
            String pkg = info.activityInfo.packageName;
            if (!pkg.equals(getPackageName())) {
                apps.add(new AppItem(label, pkg));
            }
        }

        Collections.sort(apps, new Comparator<AppItem>() {
            @Override
            public int compare(AppItem a, AppItem b) {
                return a.label.compareToIgnoreCase(b.label);
            }
        });

        ArrayAdapter<AppItem> adapter = new ArrayAdapter<>(
                this,
                android.R.layout.simple_list_item_1,
                apps
        );
        listView.setAdapter(adapter);

        listView.setOnItemClickListener((parent, view, position, id) -> {
            AppItem selected = apps.get(position);
            Intent launchIntent = pm.getLaunchIntentForPackage(selected.packageName);
            if (launchIntent != null) {
                startActivity(launchIntent);
            }
        });
    }

    @Override
    public void onBackPressed() {
        // На рабочем столе кнопка «Назад» не должна закрывать лаунчер
    }
}
