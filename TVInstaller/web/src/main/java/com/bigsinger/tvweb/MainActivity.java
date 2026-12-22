package com.bigsinger.tvweb;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.text.DecimalFormat;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;

public abstract class MainActivity extends Activity implements Receiver.Listener {
    protected abstract int screenLayout();

    private static final int PERMISSION = 1;
    private static final int VIEWER = 2;
    private static final String[] UNITS = {"B", "KB", "MB", "GB", "TB"};
    private final Handler main = new Handler(Looper.getMainLooper());
    private final AtomicBoolean installing = new AtomicBoolean();
    private final DecimalFormat units = new DecimalFormat("0.#");
    private final FileAdapter adapter = new FileAdapter();
    private Inbox inbox;
    private Receiver receiver;
    private ListView list;
    private Button toggle;
    private TextView transfer;
    private File pending;
    private boolean enabled = true;
    private boolean external;
    private volatile boolean ready;
    private final Runnable expire = () -> receiver.stop();

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(screenLayout());
        inbox = InboxProvider.inbox(this);
        receiver = new Receiver(this, inbox, this);
        list = findViewById(R.id.list);
        list.setEmptyView(findViewById(R.id.empty));
        list.setAdapter(adapter);
        list.setOnItemClickListener((parent, view, index, id) -> options(adapter.getItem(index)));
        transfer = findViewById(R.id.transfer);
        toggle = findViewById(R.id.toggle);
        toggle.setOnClickListener(v -> {
            enabled = !enabled;
            toggle.setText(enabled ? R.string.stop : R.string.start);
            if (enabled) {
                connection("正在启动", null, null, null);
                receiver.start();
            } else {
                receiver.stop();
                connection("已暂停", null, null, null);
            }
        });
        refresh();
    }

    @Override protected void onStart() {
        super.onStart();
        main.removeCallbacks(expire);
        if (enabled) receiver.start();
    }

    @Override protected void onResume() {
        super.onResume();
        ready = true;
    }

    @Override protected void onPause() {
        ready = false;
        super.onPause();
    }

    @Override protected void onStop() {
        // Keep the browser paired briefly while Android shows its installer.
        if (external && !isFinishing()) main.postDelayed(expire, 120000);
        else receiver.stop();
        super.onStop();
    }

    @Override protected void onDestroy() {
        receiver.destroy();
        main.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    @Override public void connection(String message, String url, String code, Bitmap bitmap) {
        boolean active = url != null;
        TextView status = findViewById(R.id.status);
        status.setText("●  " + message);
        status.setTextColor(active ? 0xff6edbb0 : 0xffeac279);
        ImageView qr = findViewById(R.id.qr);
        qr.setVisibility(active ? View.VISIBLE : View.GONE);
        qr.setImageBitmap(bitmap);
        ((TextView) findViewById(R.id.hint)).setText(active ? getString(R.string.hint) : message);
        ((TextView) findViewById(R.id.address)).setText(url);
        ((TextView) findViewById(R.id.code)).setText(active ? "连接码  " + code : null);
        if (!active) transfer.setVisibility(View.GONE);
    }

    @Override public void update(String name, long bytes, long total) {
        main.post(() -> {
            if (name == null) {
                transfer.setVisibility(View.GONE);
            } else {
                transfer.setText("正在接收  " + (total == 0 ? 100 : bytes * 100 / total) + "%    " + name);
                transfer.setVisibility(View.VISIBLE);
            }
        });
    }

    @Override public void changed() {
        main.post(this::refresh);
    }

    private String size(long bytes) {
        double value = bytes;
        int unit = 0;
        while (value >= 1024 && unit < 4) {
            value /= 1024;
            unit++;
        }
        return units.format(value) + " " + UNITS[unit];
    }

    private void refresh() {
        if (isDestroyed()) return;
        File selected = (File) list.getSelectedItem();
        int index = Math.max(0, list.getSelectedItemPosition());
        boolean focus = list.hasFocus() || adapter.files.length == 0;
        adapter.files = inbox.list();
        int count = adapter.files.length;
        adapter.notifyDataSetChanged();
        ((TextView) findViewById(R.id.count)).setText(getString(R.string.list_title) + "  " + count);
        ((TextView) findViewById(R.id.space)).setText("可用 " + size(inbox.available()));
        if (count == 0) {
            toggle.requestFocus();
        } else if (focus) {
            for (int i = 0; i < count; i++) {
                if (adapter.files[i].equals(selected)) index = i;
            }
            list.requestFocus();
            list.setSelection(Math.min(index, count - 1));
        }
    }

    private void options(File file) {
        String[] commands = {Inbox.apk(file) ? "安装" : "打开", "删除"};
        new AlertDialog.Builder(this).setTitle(Inbox.name(file))
                .setItems(commands, (dialog, which) -> {
                    if (which == 0) {
                        if (Inbox.apk(file)) install(file);
                        else view(file);
                    } else {
                        new AlertDialog.Builder(this).setTitle("删除文件？")
                                .setMessage(Inbox.name(file))
                                .setNegativeButton("取消", null)
                                .setPositiveButton("删除", (d, w) -> {
                                    if (!file.delete()) toast("文件不存在或无法删除");
                                    refresh();
                                }).show();
                    }
                }).show();
    }

    @Override public boolean install(File file) {
        if (!ready || !installing.compareAndSet(false, true)) return false;
        main.post(() -> {
            if (!ready || !file.isFile()) {
                installing.set(false);
            } else if (Build.VERSION.SDK_INT >= 26 && !getPackageManager().canRequestPackageInstalls()) {
                pending = file;
                new AlertDialog.Builder(this).setTitle("允许安装未知应用")
                        .setMessage("请在系统设置中授权，然后返回继续安装。\n" + Inbox.name(file))
                        .setNegativeButton("取消", (dialog, which) -> finishExternal())
                        .setOnCancelListener(dialog -> finishExternal())
                        .setPositiveButton("前往设置", (dialog, which) -> {
                            Intent intent = new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                    Uri.parse("package:" + getPackageName()));
                            launch(intent, PERMISSION);
                        }).show();
            } else {
                view(file);
            }
        });
        return true;
    }

    private void view(File file) {
        Uri uri = Build.VERSION.SDK_INT < 24 ? Uri.fromFile(file)
                : new Uri.Builder().scheme("content").authority(getPackageName() + ".inbox")
                .appendPath(Inbox.id(file)).build();
        Intent intent = new Intent(Intent.ACTION_VIEW).setDataAndType(uri, InboxProvider.type(file));
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        launch(intent, VIEWER);
    }

    private void launch(Intent intent, int request) {
        try {
            external = true;
            startActivityForResult(intent, request);
        } catch (ActivityNotFoundException | SecurityException e) {
            finishExternal();
            toast(request == PERMISSION ? "请在系统设置中允许安装未知应用" : "没有可打开此文件的应用");
        }
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request == PERMISSION && pending != null && pending.isFile()
                && Build.VERSION.SDK_INT >= 26 && getPackageManager().canRequestPackageInstalls()) {
            File apk = pending;
            pending = null;
            view(apk);
        } else {
            finishExternal();
        }
    }

    private void finishExternal() {
        pending = null;
        external = false;
        installing.set(false);
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }

    private final class FileAdapter extends BaseAdapter {
        private final SimpleDateFormat format = new SimpleDateFormat("MM-dd HH:mm", Locale.US);
        private File[] files = new File[0];

        @Override public int getCount() { return files.length; }
        @Override public File getItem(int position) { return files[position]; }
        @Override public long getItemId(int position) { return position; }

        @Override public View getView(int position, View row, ViewGroup parent) {
            if (row == null) row = getLayoutInflater().inflate(R.layout.file_row, parent, false);
            File file = getItem(position);
            ((ImageView) row.findViewById(R.id.icon)).setImageResource(Inbox.apk(file) ? R.drawable.apk : R.drawable.file);
            ((TextView) row.findViewById(R.id.name)).setText(Inbox.name(file));
            ((TextView) row.findViewById(R.id.detail)).setText(size(file.length())
                    + "    " + format.format(new Date(file.lastModified())));
            return row;
        }
    }
}
