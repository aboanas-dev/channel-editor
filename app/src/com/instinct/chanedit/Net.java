package com.instinct.chanedit;

import android.app.DownloadManager;
import android.content.Context;
import android.net.Uri;
import android.os.Environment;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/**
 * The only network code in the app, and it only ever runs when the user asks for it
 * (or on the quiet version check at open, which fails silently). Nothing about the
 * user, the device or the file is ever sent: these are plain GET requests.
 */
public final class Net {

    public interface Cb {
        void ok(String body);
        void fail(String message);
    }

    private Net() {}

    /** GET a small text/JSON document on a background thread (8s connect, 12s read, 4 MB cap). */
    public static void get(final String url, final Cb cb) {
        new Thread(() -> {
            HttpURLConnection c = null;
            try {
                c = (HttpURLConnection) new URL(url).openConnection();
                c.setConnectTimeout(8000);
                c.setReadTimeout(12000);
                c.setRequestProperty("User-Agent", "ChanEdit-Android");
                c.setRequestProperty("Accept", "application/json");
                c.setInstanceFollowRedirects(true);
                int code = c.getResponseCode();
                if (code < 200 || code >= 300) {
                    cb.fail("الخادم رد بكود " + code);
                    return;
                }
                try (InputStream in = c.getInputStream()) {
                    ByteArrayOutputStream out = new ByteArrayOutputStream();
                    byte[] b = new byte[8192];
                    int n;
                    while ((n = in.read(b)) > 0) {
                        out.write(b, 0, n);
                        if (out.size() > 4 * 1024 * 1024) break;
                    }
                    cb.ok(out.toString("UTF-8"));
                }
            } catch (Exception e) {
                cb.fail(e.getClass().getSimpleName() + (e.getMessage() == null ? "" : ": " + e.getMessage()));
            } finally {
                if (c != null) c.disconnect();
            }
        }).start();
    }

    /** Queues a download with the system downloader; the user sees it and taps it to install/open. */
    public static long download(Context ctx, String url, String fileName, String mime) {
        DownloadManager dm = (DownloadManager) ctx.getSystemService(Context.DOWNLOAD_SERVICE);
        DownloadManager.Request r = new DownloadManager.Request(Uri.parse(url));
        r.setTitle(fileName);
        r.setDescription("محرر القنوات");
        r.setMimeType(mime);
        r.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
        r.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName);
        return dm.enqueue(r);
    }

    public static String humanSize(long b) {
        if (b <= 0) return "";
        if (b < 1024) return b + " بايت";
        if (b < 1024 * 1024) return (b / 1024) + " كيلوبايت";
        return String.format(java.util.Locale.US, "%.1f", b / 1048576.0) + " ميجابايت";
    }
}
