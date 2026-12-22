package ro.val.tvhome;

import android.accessibilityservice.AccessibilityService;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.view.KeyEvent;
import android.view.accessibility.AccessibilityEvent;
import java.util.HashSet;
import java.util.Set;

/** Opens Val TV on the Home button, or when the stock launcher comes to the front. */
public class HomeService extends AccessibilityService {
    private final Set<String> launchers = new HashSet<>();

    @Override protected void onServiceConnected() {
        Intent home = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
        for (ResolveInfo r : getPackageManager().queryIntentActivities(home, PackageManager.MATCH_ALL)) {
            String pkg = r.activityInfo.packageName;
            // Settings and setup screens also register as "home"; never redirect those.
            if (pkg.equals(getPackageName()) || pkg.contains("settings") || pkg.contains("setup")
                    || pkg.contains("projectivy")) continue;
            launchers.add(pkg);
        }
    }

    @Override protected boolean onKeyEvent(KeyEvent event) {
        if (event.getKeyCode() != KeyEvent.KEYCODE_HOME) return false;
        if (event.getAction() == KeyEvent.ACTION_UP) openHome();
        return true;
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent event) {
        CharSequence pkg = event.getPackageName();
        CharSequence cls = event.getClassName();
        // Only full screens of the stock launcher, not its popups or side panels.
        if (pkg != null && cls != null && launchers.contains(pkg.toString())
                && cls.toString().endsWith("Activity")) openHome();
    }

    @Override public void onInterrupt() { }

    private void openHome() {
        startActivity(new Intent(this, MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP));
    }
}
