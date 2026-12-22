package ro.val.tvhome;

import android.app.Activity;
import android.app.ActivityManager;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import java.util.*;

public class MainActivity extends Activity {
    private static final int COLUMNS = 5;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private GridLayout grid;
    private TextView ram;
    private Button clean;
    private int loadId;

    private static class AppItem {
        String name; Drawable image; boolean banner; Intent intent;
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.BLACK);
        root.setPadding(dp(40), dp(24), dp(40), dp(16));

        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setClipChildren(false);
        clean = button("Curăță RAM");
        clean.setOnClickListener(v -> cleanRam());
        Button settings = button("Setări");
        settings.setOnClickListener(v -> open(new Intent(Settings.ACTION_SETTINGS)));
        Button home = button("Activează Home");
        home.setOnClickListener(v -> open(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        bar.addView(clean);
        bar.addView(settings);
        bar.addView(home);

        ram = text("", 16);
        ram.setGravity(Gravity.END);
        bar.addView(ram, new LinearLayout.LayoutParams(0, -2, 1));
        TextClock clock = new TextClock(this);
        clock.setTextColor(Color.WHITE);
        clock.setTextSize(24);
        clock.setFormat24Hour("HH:mm");
        clock.setFormat12Hour("HH:mm");
        clock.setPadding(dp(24), 0, 0, 0);
        bar.addView(clock);
        root.addView(bar);

        grid = new GridLayout(this);
        grid.setColumnCount(COLUMNS);
        grid.setClipChildren(false);
        grid.setClipToPadding(false);
        grid.setPadding(0, dp(16), 0, dp(16));
        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.addView(grid);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(root);
        clean.requestFocus();
    }

    @Override protected void onResume() {
        super.onResume();
        showRam();
        loadApps();
    }

    @Override public void onBackPressed() { }

    private void loadApps() {
        final int id = ++loadId;
        new Thread(() -> {
            PackageManager pm = getPackageManager();
            Map<String, AppItem> found = new HashMap<>();
            for (String category : new String[]{Intent.CATEGORY_LEANBACK_LAUNCHER, Intent.CATEGORY_LAUNCHER}) {
                Intent query = new Intent(Intent.ACTION_MAIN).addCategory(category);
                for (ResolveInfo r : pm.queryIntentActivities(query, 0)) {
                    String pkg = r.activityInfo.packageName;
                    if (pkg.equals(getPackageName()) || found.containsKey(pkg)) continue;
                    AppItem app = new AppItem();
                    app.name = r.loadLabel(pm).toString();
                    app.image = r.activityInfo.loadBanner(pm);
                    if (app.image == null) app.image = r.activityInfo.applicationInfo.loadBanner(pm);
                    app.banner = app.image != null;
                    if (app.image == null) app.image = r.loadIcon(pm);
                    app.intent = new Intent(Intent.ACTION_MAIN).addCategory(category)
                            .setClassName(pkg, r.activityInfo.name)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    found.put(pkg, app);
                }
            }
            List<AppItem> apps = new ArrayList<>(found.values());
            apps.sort((a, b) -> a.name.compareToIgnoreCase(b.name));
            ui.post(() -> { if (id == loadId) showApps(apps); });
        }).start();
    }

    private String shown = "";

    private void showApps(List<AppItem> apps) {
        StringBuilder key = new StringBuilder();
        for (AppItem a : apps) key.append(a.intent.getComponent()).append(';');
        if (key.toString().equals(shown)) return;
        shown = key.toString();
        grid.removeAllViews();
        int screen = getResources().getDisplayMetrics().widthPixels - dp(80);
        int width = screen / COLUMNS - dp(16);
        for (AppItem app : apps) {
            LinearLayout tile = new LinearLayout(this);
            tile.setOrientation(LinearLayout.VERTICAL);
            tile.setGravity(Gravity.CENTER_HORIZONTAL);
            ImageView image = new ImageView(this);
            image.setImageDrawable(app.image);
            image.setScaleType(app.banner ? ImageView.ScaleType.CENTER_CROP : ImageView.ScaleType.FIT_CENTER);
            if (!app.banner) image.setPadding(dp(14), dp(14), dp(14), dp(14));
            image.setBackground(box(Color.rgb(28, 28, 30)));
            image.setClipToOutline(true);
            tile.addView(image, new LinearLayout.LayoutParams(width, width * 9 / 16));
            TextView label = text(app.name, 14);
            label.setSingleLine(true);
            label.setGravity(Gravity.CENTER);
            tile.addView(label, new LinearLayout.LayoutParams(width, -2));
            tile.setFocusable(true);
            tile.setClickable(true);
            tile.setOnFocusChangeListener((v, focus) -> zoom(v, focus));
            tile.setOnClickListener(v -> open(app.intent));
            GridLayout.LayoutParams p = new GridLayout.LayoutParams();
            p.setMargins(dp(8), dp(10), dp(8), dp(10));
            grid.addView(tile, p);
        }
    }

    private void cleanRam() {
        ActivityManager am = (ActivityManager) getSystemService(ACTIVITY_SERVICE);
        long before = free();
        for (ApplicationInfo app : getPackageManager().getInstalledApplications(0)) {
            if (!app.packageName.equals(getPackageName())) am.killBackgroundProcesses(app.packageName);
        }
        ui.postDelayed(() -> {
            showRam();
            long gained = Math.max(0, free() - before);
            Toast.makeText(this, "Eliberat: " + gained + " MB", Toast.LENGTH_LONG).show();
        }, 1500);
    }

    private long free() {
        ActivityManager.MemoryInfo info = new ActivityManager.MemoryInfo();
        ((ActivityManager) getSystemService(ACTIVITY_SERVICE)).getMemoryInfo(info);
        return info.availMem / (1024 * 1024);
    }

    private void showRam() { ram.setText("RAM liber: " + free() + " MB"); }

    private void open(Intent intent) {
        try { startActivity(intent); }
        catch (Exception e) { Toast.makeText(this, "Nu se poate deschide pe acest TV", Toast.LENGTH_SHORT).show(); }
    }

    private Button button(String label) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextColor(Color.WHITE);
        b.setBackground(box(Color.rgb(44, 44, 46)));
        b.setPadding(dp(20), dp(8), dp(20), dp(8));
        b.setStateListAnimator(null);
        b.setOnFocusChangeListener((v, focus) -> {
            b.setBackground(box(focus ? Color.WHITE : Color.rgb(44, 44, 46)));
            b.setTextColor(focus ? Color.BLACK : Color.WHITE);
        });
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2);
        p.setMarginEnd(dp(12));
        b.setLayoutParams(p);
        return b;
    }

    private void zoom(View v, boolean focus) {
        float s = focus ? 1.1f : 1f;
        v.animate().scaleX(s).scaleY(s).setDuration(120).start();
    }

    private TextView text(String value, int size) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(Color.LTGRAY);
        return t;
    }

    private GradientDrawable box(int color) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(12));
        return d;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
