package com.bigsinger.tvweb;

import org.json.JSONObject;
import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.EOFException;
import java.io.File;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.file.Files;

import static org.junit.Assert.*;

public class ReceiverTest implements WebServer.Listener {
    @Rule public TemporaryFolder temp = new TemporaryFolder();
    private static final String PIN = "001205";
    private static final byte[] DATA = {0, 3, 0, -2, 65, 89};
    private WebServer server;
    private Inbox inbox;
    private volatile File pending;
    private String result;

    @Before public void start() throws Exception {
        inbox = new Inbox(temp.getRoot());
        server = new WebServer("127.0.0.1", 0, PIN, "page", inbox, this);
        server.start(3000);
    }

    @After public void stop() {
        server.stop();
    }

    @Override public boolean install(File file) {
        pending = file;
        return true;
    }
    @Override public void changed() {}
    @Override public void update(String name, long n, long total) {}

    private int request(String path, String code, String name, String id) throws Exception {
        URL url = new URL("http://127.0.0.1:" + server.getListeningPort() + path);
        HttpURLConnection connection = (HttpURLConnection) url.openConnection();
        connection.setConnectTimeout(5000);
        connection.setReadTimeout(5000);
        if (code != null) connection.setRequestProperty("X-TV-Code", code);
        if (id != null) connection.setRequestProperty("X-File-Id", id);
        if (id != null || name != null) connection.setRequestMethod("POST");
        if (name != null) {
            connection.setRequestProperty("X-File-Name", URLEncoder.encode(name, "UTF-8"));
            connection.setDoOutput(true);
            connection.setFixedLengthStreamingMode(DATA.length);
            try (OutputStream out = connection.getOutputStream()) {
                out.write(DATA);
            }
        }
        int status = connection.getResponseCode();
        try (InputStream in = status >= 400 ? connection.getErrorStream() : connection.getInputStream()) {
            ByteArrayOutputStream body = new ByteArrayOutputStream();
            int b;
            while (in != null && (b = in.read()) != -1) body.write(b);
            result = body.toString("UTF-8");
        } finally {
            connection.disconnect();
        }
        return status;
    }

    @Test public void pinRequiredForAllOperations() throws Exception {
        assertEquals(200, request("/", null, null, null));
        assertEquals("page", result);
        assertEquals(401, request("/files", null, null, null));
        assertEquals(401, request("/upload", "000000", "demo.apk", null));
        assertEquals(401, request("/install", "000000", null, "id"));
        assertEquals(401, request("/delete", "000000", null, "id"));
        assertEquals(0, inbox.list().length);
        assertNull(pending);
        for (int i = 0; i < 7; i++) assertEquals(401, request("/files", "999999", null, null));
        assertEquals(429, request("/files", "999999", null, null));
    }

    @Test public void uploadListInstallDelete() throws Exception {
        String name = "测试 + 100% 安装.APK";
        assertEquals(201, request("/upload", PIN, name, null));
        assertEquals(name, result);
        assertNull(pending);
        assertEquals(200, request("/files", PIN, null, null));
        JSONObject file = new JSONObject(result).getJSONArray("files").getJSONObject(0);
        assertEquals(name, file.getString("name"));
        assertTrue(file.getBoolean("apk"));
        assertEquals(DATA.length, file.getLong("size"));
        String id = file.getString("id");
        assertArrayEquals(DATA, Files.readAllBytes(inbox.find(id).toPath()));
        assertEquals(202, request("/install", PIN, null, id));
        assertEquals(inbox.find(id), pending);
        assertEquals(200, request("/delete", PIN, null, id));
        assertEquals(201, request("/upload", PIN, name, null));
        assertEquals(404, request("/delete", PIN, null, id));
        assertEquals(1, inbox.list().length);
    }

    @Test public void duplicatePlainFilesAreNotInstallable() throws Exception {
        assertEquals(201, request("/upload", PIN, "demo.apk.txt", null));
        assertEquals(201, request("/upload", PIN, "demo.apk.txt", null));
        assertEquals("demo.apk (1).txt", result);
        assertEquals(2, inbox.list().length);
        assertEquals(400, request("/install", PIN, null, Inbox.id(inbox.list()[0])));
        assertNull(pending);
    }

    @Test public void namesCannotEscapeInbox() throws Exception {
        for (String name : new String[]{"../app.apk", "/etc", "foo\\bar", ".hidden", "a\nb", "a\u202eb"}) {
            assertEquals(409, request("/upload", PIN, name, null));
        }
        assertEquals(0, inbox.list().length);
        assertNull(inbox.find("../app.apk"));
    }

    @Test public void incompleteOrOversizeTransferDoesNotPublish() throws Exception {
        assertThrows(EOFException.class, () -> inbox.receive("part", DATA.length + 1,
                new ByteArrayInputStream(DATA), this));
        assertThrows(Inbox.Rejected.class, () -> inbox.receive("huge", Long.MAX_VALUE,
                new ByteArrayInputStream(DATA), this));
        assertEquals(0, new File(temp.getRoot(), "inbox").listFiles().length);
        assertEquals(201, request("/upload", PIN, "retry", null));
    }
}
