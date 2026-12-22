package com.bigsinger.tvweb;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.Build;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import android.webkit.MimeTypeMap;

import java.io.File;
import java.io.FileNotFoundException;
import java.util.Locale;

public final class InboxProvider extends ContentProvider {
    private static Inbox instance;

    static synchronized Inbox inbox(Context context) {
        if (instance == null) {
            // Legacy package installers require a readable file:// path.
            File root = Build.VERSION.SDK_INT < 24 ? context.getExternalFilesDir(null) : null;
            instance = new Inbox(root == null ? context.getFilesDir() : root);
        }
        return instance;
    }

    static String type(File file) {
        if (Inbox.apk(file)) return "application/vnd.android.package-archive";
        String name = Inbox.name(file);
        String ext = name.substring(name.lastIndexOf('.') + 1).toLowerCase(Locale.US);
        String type = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext);
        return type == null ? "application/octet-stream" : type;
    }

    @Override public boolean onCreate() {
        return true;
    }

    private File resolve(Uri uri) {
        if (uri.getPathSegments().size() != 1) return null;
        return inbox(getContext()).find(uri.getLastPathSegment());
    }

    @Override public String getType(Uri uri) {
        File file = resolve(uri);
        return file == null ? null : type(file);
    }

    @Override public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        File file = resolve(uri);
        if (!"r".equals(mode) || file == null) throw new FileNotFoundException();
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY);
    }

    @Override public Cursor query(Uri uri, String[] projection, String selection,
                                  String[] args, String order) {
        String[] columns = projection != null ? projection
                : new String[]{OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE};
        MatrixCursor result = new MatrixCursor(columns);
        File file = resolve(uri);
        if (file != null) {
            MatrixCursor.RowBuilder row = result.newRow();
            for (String key : columns) {
                if (OpenableColumns.DISPLAY_NAME.equals(key)) row.add(Inbox.name(file));
                else if (OpenableColumns.SIZE.equals(key)) row.add(file.length());
                else row.add(null);
            }
        }
        return result;
    }

    @Override public Uri insert(Uri uri, ContentValues values) { throw new UnsupportedOperationException(); }
    @Override public int delete(Uri uri, String s, String[] args) { throw new UnsupportedOperationException(); }
    @Override public int update(Uri uri, ContentValues values, String s, String[] args) {
        throw new UnsupportedOperationException();
    }
}
