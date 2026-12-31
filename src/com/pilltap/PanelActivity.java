package com.pilltap;

import android.app.Activity;
import android.content.*;
import android.content.pm.PackageManager;
import android.os.Bundle;

/** A second icon that opens the panel at once: for Quick ball, the side bar and other launchers of apps. Hidden until it is switched on. */
public class PanelActivity extends Activity {
    @Override protected void onCreate(Bundle b) { super.onCreate(b); if (!Menu.hideOpen()) Actions.run(getApplicationContext(), "menu"); finish(); } // a second tap closes it, as the double tap does

    static boolean on(Context c) { return c.getPackageManager().getComponentEnabledSetting(name(c)) == PackageManager.COMPONENT_ENABLED_STATE_ENABLED; }
    static void on(Context c, boolean v) { c.getPackageManager().setComponentEnabledSetting(name(c), v ? PackageManager.COMPONENT_ENABLED_STATE_ENABLED : PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP); }
    private static ComponentName name(Context c) { return new ComponentName(c, PanelActivity.class); }
}
