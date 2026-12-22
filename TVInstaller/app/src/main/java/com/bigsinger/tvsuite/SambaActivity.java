package com.bigsinger.tvsuite;

import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;

import com.bigsinger.tvinstaller.ui.ScanActivity;

public final class SambaActivity extends ScanActivity {
    @Override protected int screenLayout() {
        return R.layout.activity_scan;
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        ViewGroup devices = findViewById(R.id.deviceList);
        ModeTabs.bind(this, Mode.SAMBA, () -> {
            if (devices.getChildCount() > 0) devices.getChildAt(0).requestFocus();
            else findViewById(R.id.manualIpButton).requestFocus();
        }, R.id.deviceScroll);
        devices.setOnHierarchyChangeListener(new ViewGroup.OnHierarchyChangeListener() {
            @Override public void onChildViewAdded(View parent, View child) {
                updateFocus(devices);
            }
            @Override public void onChildViewRemoved(View parent, View child) {
                updateFocus(devices);
            }
        });
        updateFocus(devices);
    }

    private void updateFocus(ViewGroup devices) {
        boolean hasDevices = devices.getChildCount() > 0;
        findViewById(R.id.deviceScroll).setFocusable(hasDevices);
        int up = hasDevices ? R.id.deviceScroll : R.id.sambaTab;
        findViewById(R.id.manualIpButton).setNextFocusUpId(up);
        findViewById(R.id.refreshButton).setNextFocusUpId(up);
        if (hasDevices) devices.getChildAt(0).setNextFocusUpId(R.id.sambaTab);
    }
}
