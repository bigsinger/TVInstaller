package com.bigsinger.tvsuite;

import android.os.Bundle;

public final class WebActivity extends com.bigsinger.tvweb.MainActivity {
    @Override protected int screenLayout() {
        return R.layout.activity_web;
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        ModeTabs.bind(this, Mode.WEB, () -> findViewById(R.id.toggle).requestFocus(), R.id.toggle);
    }
}
