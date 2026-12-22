package com.bigsinger.tvsuite;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.view.KeyEvent;
import android.view.View;
import android.widget.LinearLayout;

final class ModeTabs {
    private static final String PREFS = "navigation";
    private static final String LAST = "last_mode";
    private static final String FOCUS_TAB = "focus_tab";

    static Mode lastUsed(Activity screen) {
        return Mode.restore(screen.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(LAST, null));
    }

    static void open(Activity screen, Mode mode) {
        if (screen.isFinishing()) return;
        Class<? extends Activity> target;
        switch (mode) {
            case WEB: target = WebActivity.class; break;
            case GITHUB: target = GitHubActivity.class; break;
            default: target = SambaActivity.class;
        }
        Intent intent = new Intent(screen, target);
        intent.putExtra(FOCUS_TAB, !(screen instanceof LauncherActivity));
        screen.startActivity(intent);
        screen.finish();
        screen.overridePendingTransition(0, 0);
    }

    static void bind(Activity screen, Mode active, Runnable enterContent, int... topControls) {
        LinearLayout tabs = screen.findViewById(R.id.modes);
        View selected = tabs.getChildAt(active.ordinal());
        selected.setSelected(true);
        for (Mode mode : Mode.values()) {
            View tab = tabs.getChildAt(mode.ordinal());
            tab.setOnClickListener(v -> {
                if (mode == active) enterContent.run();
                else open(screen, mode);
            });
            tab.setOnKeyListener((v, key, event) -> {
                if (key != KeyEvent.KEYCODE_DPAD_DOWN) return false;
                if (event.getAction() == KeyEvent.ACTION_DOWN) enterContent.run();
                return true;
            });
        }
        for (int id : topControls) {
            screen.findViewById(id).setNextFocusUpId(selected.getId());
        }
        screen.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(LAST, active.name()).apply();
        // Let the original screen set its initial focus on cold start.
        if (screen.getIntent().getBooleanExtra(FOCUS_TAB, false)) {
            tabs.post(selected::requestFocus);
        }
    }

    private ModeTabs() {}
}
