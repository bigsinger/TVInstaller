package com.bigsinger.tvsuite;

import android.app.Activity;
import android.os.Bundle;

public final class LauncherActivity extends Activity {
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (isTaskRoot()) {
            ModeTabs.open(this, ModeTabs.lastUsed(this));
        } else {
            finish();
        }
    }
}
