package com.bigsinger.tvsuite;

import android.content.Context;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;

import com.tvig.installer.service.BaseDownloadService;

public final class GitHubDownloadService extends BaseDownloadService {
    interface Listener {
        void onDownloadEvent(Intent event);
    }

    // Only the GitHub screen consumes events. Retain the latest state while it is off-screen.
    private final Handler main = new Handler(Looper.getMainLooper());
    private static Listener current;
    private static Intent pending;

    static void start(Context context, String url, String fileName) {
        Intent intent = new Intent(context, GitHubDownloadService.class);
        intent.putExtra(EXTRA_URL, url);
        intent.putExtra(EXTRA_FILE_NAME, fileName);
        context.startService(intent);
    }

    static void attach(Listener listener) {
        current = listener;
        if (pending != null) {
            Intent event = pending;
            pending = null;
            listener.onDownloadEvent(event);
        }
    }

    static void detach(Listener listener) {
        if (current == listener) current = null;
    }

    @Override protected void publish(Intent event) {
        main.post(() -> {
            if (current != null) current.onDownloadEvent(event);
            else pending = event;
        });
    }
}
