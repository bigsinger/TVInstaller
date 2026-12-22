package com.bigsinger.tvweb;

import android.content.Context;
import android.graphics.Bitmap;
import android.net.ConnectivityManager;
import android.net.LinkAddress;
import android.net.LinkProperties;
import android.net.Network;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.WriterException;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.security.SecureRandom;
import java.util.Collections;
import java.util.Locale;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

final class Receiver {
    interface Listener extends WebServer.Listener {
        void connection(String message, String url, String code, Bitmap qr);
    }

    private final Context context;
    private final Inbox inbox;
    private final Listener listener;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ScheduledExecutorService worker = Executors.newSingleThreadScheduledExecutor();
    private final SecureRandom random = new SecureRandom();
    private ScheduledFuture<?> checks;
    private WebServer server;
    private String activeAddress;
    private String page;
    private volatile int generation;

    Receiver(Context context, Inbox inbox, Listener listener) {
        this.context = context.getApplicationContext();
        this.inbox = inbox;
        this.listener = listener;
    }

    void start() {
        if (checks != null) return;
        int current = ++generation;
        checks = worker.scheduleWithFixedDelay(() -> check(current), 0, 4, TimeUnit.SECONDS);
    }

    void stop() {
        if (checks == null) return;
        generation++;
        checks.cancel(false);
        checks = null;
        worker.execute(this::disconnect);
    }

    void destroy() {
        stop();
        worker.shutdown();
    }

    private void disconnect() {
        if (server != null) server.stop();
        server = null;
        activeAddress = null;
    }

    private void check(int current) {
        try {
            String ip = findAddress();
            if (ip != null && ip.equals(activeAddress) && server.isAlive()) return;
            disconnect();
            if (ip == null) {
                display(current, "请连接局域网", null, null, null);
                return;
            }
            if (page == null) page = readPage();
            String code = String.format(Locale.US, "%06d", random.nextInt(1000000));
            for (int port = 8080; port <= 8089; port++) {
                server = new WebServer(ip, port, code, page, inbox, listener);
                try {
                    server.start(30000);
                    break;
                } catch (IOException e) {
                    disconnect();
                    if (port == 8089) throw e;
                }
            }
            activeAddress = ip;
            String url = "http://" + ip + ":" + server.getListeningPort();
            display(current, "接收中", url, code, qr(url + "/#" + code));
        } catch (IOException | WriterException | RuntimeException e) {
            disconnect();
            display(current, "服务启动失败，正在重试", null, null, null);
        }
    }

    private void display(int current, String message, String url, String code, Bitmap qr) {
        main.post(() -> {
            if (generation == current) listener.connection(message, url, code, qr);
        });
    }

    private String readPage() throws IOException {
        try (InputStream input = context.getAssets().open("index.html")) {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int n;
            while ((n = input.read(buffer)) != -1) bytes.write(buffer, 0, n);
            return bytes.toString("UTF-8");
        }
    }

    private String findAddress() throws IOException {
        if (Build.VERSION.SDK_INT >= 23) {
            ConnectivityManager cm = (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
            Network network = cm.getActiveNetwork();
            LinkProperties links = network == null ? null : cm.getLinkProperties(network);
            if (links != null && !virtual(links.getInterfaceName())) {
                for (LinkAddress link : links.getLinkAddresses()) {
                    if (lan(link.getAddress())) return link.getAddress().getHostAddress();
                }
            }
        }
        for (NetworkInterface net : Collections.list(NetworkInterface.getNetworkInterfaces())) {
            if (!net.isUp() || virtual(net.getName())) continue;
            for (InetAddress ip : Collections.list(net.getInetAddresses())) {
                if (lan(ip)) return ip.getHostAddress();
            }
        }
        return null;
    }

    private static boolean virtual(String name) {
        return name == null || name.matches("(tun|ppp|rmnet|ccmni|p2p|vpn|veth|dummy).*");
    }

    private static boolean lan(InetAddress ip) {
        return ip instanceof Inet4Address && ip.isSiteLocalAddress();
    }

    private static Bitmap qr(String content) throws WriterException {
        BitMatrix bits = new QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, 512, 512);
        int size = bits.getWidth();
        int[] pixels = new int[size * size];
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                pixels[y * size + x] = bits.get(x, y) ? 0xff10141a : 0xffffffff;
            }
        }
        return Bitmap.createBitmap(pixels, size, size, Bitmap.Config.RGB_565);
    }
}
