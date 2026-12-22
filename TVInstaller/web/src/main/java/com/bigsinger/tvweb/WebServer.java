package com.bigsinger.tvweb;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.Socket;
import java.net.URLDecoder;
import java.util.Map;

import fi.iki.elonen.NanoHTTPD;
import fi.iki.elonen.NanoHTTPD.Response.Status;

final class WebServer extends NanoHTTPD {
    interface Listener extends Inbox.Progress {
        void changed();
        boolean install(File apk);
    }

    private final Inbox inbox;
    private final String address;
    private final String code;
    private final String page;
    private final Listener listener;
    private long window;
    private int failures;

    WebServer(String address, int port, String code, String page, Inbox inbox, Listener listener) {
        super("0.0.0.0", port);
        this.address = address;
        this.code = code;
        this.page = page;
        this.inbox = inbox;
        this.listener = listener;
        setAsyncRunner(new DefaultAsyncRunner() {
            @Override public void exec(ClientHandler client) {
                if (getRunning().size() >= 10) client.close();
                else super.exec(client);
            }
        });
    }

    @Override protected ClientHandler createClientHandler(Socket socket, InputStream stream) {
        ClientHandler client = super.createClientHandler(socket, stream);
        InetAddress peer = socket.getInetAddress();
        if (!peer.isLoopbackAddress() && (!peer.isSiteLocalAddress()
                || !address.equals(socket.getLocalAddress().getHostAddress()))) {
            client.close();
        }
        return client;
    }

    private synchronized Status authenticate(String pin) {
        long now = System.nanoTime();
        if (now - window >= 30_000_000_000L || failures == 0) {
            failures = 0;
            window = now;
        }
        if (failures >= 10) return Status.TOO_MANY_REQUESTS;
        if (!code.equals(pin)) {
            if (pin != null) failures++;
            return Status.UNAUTHORIZED;
        }
        return Status.OK;
    }

    @Override public Response serve(IHTTPSession session) {
        Response response;
        try {
            response = handle(session);
        } catch (Inbox.Rejected e) {
            response = message(Status.CONFLICT, e.getMessage());
        } catch (IllegalArgumentException e) {
            response = message(Status.BAD_REQUEST, "请求格式有误");
        } catch (IOException | JSONException e) {
            response = message(Status.INTERNAL_ERROR, "接收失败，请检查网络和电视存储空间");
        }
        response.closeConnection(true);
        response.addHeader("Cache-Control", "no-store");
        response.addHeader("Referrer-Policy", "no-referrer");
        response.addHeader("X-Content-Type-Options", "nosniff");
        response.addHeader("Content-Security-Policy", "default-src 'none'; connect-src 'self'; "
                + "script-src 'unsafe-inline'; style-src 'unsafe-inline'; img-src data:; "
                + "frame-ancestors 'none'; base-uri 'none'; form-action 'none'");
        return response;
    }

    private Response handle(IHTTPSession session) throws IOException, JSONException {
        Map<String, String> headers = session.getHeaders();
        String host = headers.get("host");
        String origin = headers.get("origin");
        boolean local = "127.0.0.1".equals(session.getRemoteIpAddress())
                && host != null && host.matches("(127\\.0\\.0\\.1|localhost):[0-9]+");
        if ((!local && !(address + ":" + getListeningPort()).equals(host))
                || (origin != null && !origin.equals("http://" + host))) {
            return message(Status.FORBIDDEN, "请使用电视上显示的地址");
        }
        String uri = session.getUri();
        Method method = session.getMethod();
        if (method == Method.GET && "/".equals(uri)) {
            return newFixedLengthResponse(Status.OK, "text/html; charset=utf-8", page);
        }
        Status status = authenticate(headers.get("x-tv-code"));
        if (status == Status.TOO_MANY_REQUESTS) return message(status, "尝试过多，请在 30 秒后重试");
        if (status != Status.OK) return message(status, "连接码不正确，请查看电视屏幕");
        if (method == Method.GET && "/files".equals(uri)) {
            JSONArray files = new JSONArray();
            for (File f : inbox.list()) {
                files.put(new JSONObject().put("id", Inbox.id(f)).put("name", Inbox.name(f))
                        .put("size", f.length()).put("apk", Inbox.apk(f)).put("time", f.lastModified()));
            }
            JSONObject data = new JSONObject().put("files", files).put("available", inbox.available());
            return newFixedLengthResponse(Status.OK, "application/json; charset=utf-8", data.toString());
        }
        if (method != Method.POST) return message(Status.METHOD_NOT_ALLOWED, "不支持的操作");
        if ("/upload".equals(uri)) {
            String encoded = headers.get("x-file-name");
            if (encoded == null || headers.containsKey("transfer-encoding") || !headers.containsKey("content-length")) {
                return message(Status.BAD_REQUEST, "缺少文件名或大小");
            }
            File file = inbox.receive(URLDecoder.decode(encoded, "UTF-8"),
                    Long.parseLong(headers.get("content-length")), session.getInputStream(), listener);
            listener.changed();
            return message(Status.CREATED, Inbox.name(file));
        }
        File file = inbox.find(headers.get("x-file-id"));
        if (file == null) return message(Status.NOT_FOUND, "文件已不存在");
        if ("/delete".equals(uri)) {
            if (!file.delete()) return message(Status.CONFLICT, "无法删除文件");
            listener.changed();
            return message(Status.OK, "已删除文件");
        }
        if ("/install".equals(uri)) {
            if (!Inbox.apk(file)) return message(Status.BAD_REQUEST, "只能安装 APK 文件");
            if (!listener.install(file)) return message(Status.CONFLICT, "请先完成电视上的操作");
            return message(Status.ACCEPTED, "请在电视上确认安装");
        }
        return message(Status.NOT_FOUND, "操作不存在");
    }

    private static Response message(Status status, String text) {
        return newFixedLengthResponse(status, "text/plain; charset=utf-8", text);
    }
}
