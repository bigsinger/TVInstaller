package com.bigsinger.tvweb;

import java.io.EOFException;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UnsupportedEncodingException;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Pattern;

final class Inbox {
    static final int MAX_COUNT = 500;
    static final long RESERVE = 64L * 1024 * 1024;
    private static final int ID_LENGTH = 36;
    private static final Pattern UNSAFE = Pattern.compile("[/\\\\\\p{Cntrl}\\p{Cf}\\p{Zl}\\p{Zp}]");
    private final File directory;
    private final AtomicBoolean receiving = new AtomicBoolean();

    interface Progress {
        void update(String name, long bytes, long total);
    }

    static final class Rejected extends IOException {
        Rejected(String reason) {
            super(reason);
        }
    }

    Inbox(File filesDir) {
        directory = new File(filesDir, "inbox");
        directory.mkdirs();
        File[] parts = directory.listFiles((dir, name) -> name.endsWith(".part.tmp") && name.startsWith("."));
        if (parts != null) {
            for (File part : parts) part.delete();
        }
    }

    // An ID is never reused, even if a file of the same name is uploaded again.
    static String id(File file) {
        return file.getName().substring(0, ID_LENGTH);
    }

    static String name(File file) {
        return file.getName().substring(ID_LENGTH + 1);
    }

    static boolean apk(File file) {
        return name(file).toLowerCase(Locale.US).endsWith(".apk");
    }

    long available() {
        return Math.max(0L, directory.getUsableSpace() - RESERVE);
    }

    private File[] entries() {
        File[] files = directory.listFiles((dir, name) ->
                name.length() > ID_LENGTH + 1 && name.charAt(ID_LENGTH) == '_' && !name.startsWith("."));
        return files != null ? files : new File[0];
    }

    File[] list() {
        File[] files = entries();
        Arrays.sort(files, (a, b) -> {
            int order = Long.compare(b.lastModified(), a.lastModified());
            return order != 0 ? order : name(a).compareTo(name(b));
        });
        return files;
    }

    File find(String id) {
        if (id == null || id.length() != ID_LENGTH) return null;
        for (File file : entries()) {
            if (id(file).equals(id) && file.isFile()) return file;
        }
        return null;
    }

    private String uniqueName(String input) throws UnsupportedEncodingException, Rejected {
        String name = input == null ? "" : input.trim();
        if (name.isEmpty() || name.startsWith(".") || name.getBytes("UTF-8").length > 200
                || UNSAFE.matcher(name).find()) {
            throw new Rejected("文件名无效或过长");
        }
        Set<String> existing = new HashSet<>();
        for (File file : entries()) existing.add(name(file));
        if (existing.size() >= MAX_COUNT) throw new Rejected("文件已满，请先删除部分文件");
        int dot = name.lastIndexOf('.');
        String base = dot > 0 ? name.substring(0, dot) : name;
        String extension = dot > 0 ? name.substring(dot) : "";
        String candidate = name;
        for (int i = 1; existing.contains(candidate); i++) {
            candidate = base + " (" + i + ")" + extension;
        }
        return candidate;
    }

    File receive(String inputName, long length, InputStream input, Progress progress) throws IOException {
        if (!receiving.compareAndSet(false, true)) throw new Rejected("电视正在接收其他文件，请稍后再试");
        File part = null;
        try {
            String name = uniqueName(inputName);
            if (length < 0) throw new Rejected("文件大小无效");
            if (length > available()) throw new Rejected("电视剩余空间不足");
            String id = UUID.randomUUID().toString();
            File target = new File(directory, id + "_" + name);
            part = new File(directory, "." + id + ".part.tmp");
            byte[] buffer = new byte[65536];
            progress.update(name, 0, length);
            try (FileOutputStream stream = new FileOutputStream(part)) {
                long count = 0;
                long last = System.nanoTime();
                while (count < length) {
                    int n = input.read(buffer, 0, (int) Math.min(length - count, buffer.length));
                    if (n < 0) throw new EOFException();
                    stream.write(buffer, 0, n);
                    count += n;
                    if (System.nanoTime() - last > 250_000_000L) {
                        if (length - count > available()) throw new Rejected("电视剩余空间不足");
                        progress.update(name, count, length);
                        last = System.nanoTime();
                    }
                }
            }
            if (!part.renameTo(target)) throw new IOException("Cannot commit upload");
            return target;
        } finally {
            if (part != null) part.delete();
            progress.update(null, 0, 0);
            receiving.set(false);
        }
    }
}
