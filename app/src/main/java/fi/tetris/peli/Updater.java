package fi.tetris.peli;

import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.os.Build;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Finds the newest published GitHub release and hands its APK to Android's installer.
 * Android asks the user before installing, and refuses an APK signed with another key.
 */
public class Updater extends BroadcastReceiver {
    static final String LATEST = "https://api.github.com/repos/D1abetus/Tetris/releases/latest";
    static final String DOWNLOADS = "https://github.com/D1abetus/Tetris/releases/download/";
    private static final long MAX_SIZE = 100L << 20;

    /** Hears what happened, on any thread. The states are listed at Sheets.onUpdate. */
    interface Listener {
        void onUpdate(JSONObject event);
    }

    static volatile Listener listener;
    private static final AtomicBoolean installing = new AtomicBoolean();

    static class Release {
        final String version;
        final String url;
        final long size;

        Release(String version, String url, long size) {
            this.version = version;
            this.url = url;
            this.size = size;
        }
    }

    static void check() {
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    Release r = parse(read(LATEST));
                    tell("latest", "version", r.version);
                } catch (IOException | JSONException | RuntimeException e) {
                    tell("offline", null, null);
                }
            }
        }).start();
    }

    static void install(final Context context) {
        if (!installing.compareAndSet(false, true)) {
            return;
        }
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    download(context, parse(read(LATEST)));
                } catch (IOException | JSONException | RuntimeException e) {
                    tell("failed", null, null);
                } finally {
                    installing.set(false);
                }
            }
        }).start();
    }

    static Release parse(String json) throws JSONException {
        JSONObject release = new JSONObject(json);
        String version = release.getString("tag_name").replaceFirst("^[vV]", "");
        JSONArray assets = release.getJSONArray("assets");
        for (int i = 0; i < assets.length(); i++) {
            JSONObject a = assets.getJSONObject(i);
            String url = a.getString("browser_download_url");
            long size = a.getLong("size");
            if (url.startsWith(DOWNLOADS) && url.endsWith(".apk") && size > 0 && size <= MAX_SIZE) {
                return new Release(version, url, size);
            }
        }
        throw new JSONException("The release has no APK");
    }

    private static HttpURLConnection open(String url) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(15000);
        c.setReadTimeout(30000);
        c.setRequestProperty("User-Agent", "Tetris"); // GitHub requires one
        if (c.getResponseCode() != 200) {
            c.disconnect();
            throw new IOException("HTTP error");
        }
        return c;
    }

    static String read(String url) throws IOException {
        HttpURLConnection c = open(url);
        try (InputStream in = c.getInputStream()) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            for (int n; (n = in.read(buffer)) > 0; ) {
                out.write(buffer, 0, n);
                if (out.size() > 1 << 20) {
                    throw new IOException("Answer too long");
                }
            }
            return out.toString("UTF-8");
        } finally {
            c.disconnect();
        }
    }

    private static void download(Context context, Release release) throws IOException {
        PackageInstaller installer = context.getPackageManager().getPackageInstaller();
        for (PackageInstaller.SessionInfo old : installer.getMySessions()) {
            try {
                installer.abandonSession(old.getSessionId()); // left over from an interrupted update
            } catch (SecurityException e) {
                // already gone
            }
        }
        PackageInstaller.SessionParams params =
                new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
        params.setAppPackageName(context.getPackageName());
        params.setSize(release.size);
        int id = installer.createSession(params);
        PackageInstaller.Session session = installer.openSession(id);
        boolean done = false;
        try {
            copy(release, session);
            Intent result = new Intent(context, Updater.class);
            // The installer adds its answer to the intent, so it has to be mutable.
            int flags = PendingIntent.FLAG_UPDATE_CURRENT
                    | (Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0);
            session.commit(PendingIntent.getBroadcast(context, id, result, flags).getIntentSender());
            done = true;
        } finally {
            if (!done) {
                session.abandon();
            }
            session.close();
        }
    }

    private static void copy(Release release, PackageInstaller.Session session) throws IOException {
        HttpURLConnection c = open(release.url);
        try (InputStream in = c.getInputStream();
                OutputStream out = session.openWrite("base.apk", 0, release.size)) {
            byte[] buffer = new byte[32768];
            long total = 0;
            int shown = -1;
            for (int n; (n = in.read(buffer)) > 0; ) {
                total += n;
                if (total > release.size) {
                    throw new IOException("Too long");
                }
                out.write(buffer, 0, n);
                int percent = (int) (100 * total / release.size);
                if (percent != shown) {
                    shown = percent;
                    tell("progress", "percent", percent);
                }
            }
            if (total != release.size) {
                throw new IOException("Cut short");
            }
            session.fsync(out);
        } finally {
            c.disconnect();
        }
    }

    private static void tell(String state, String key, Object value) {
        Listener l = listener;
        if (l == null) {
            return;
        }
        try {
            JSONObject event = new JSONObject().put("state", state);
            if (key != null) {
                event.put(key, value);
            }
            l.onUpdate(event);
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }

    /** The installer's answer: first a request to show its question, later the result. */
    @Override
    @SuppressWarnings("deprecation") // the typed getParcelableExtra needs Android 13
    public void onReceive(Context context, Intent intent) {
        int status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
        if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            Intent question = intent.getParcelableExtra(Intent.EXTRA_INTENT);
            if (question == null) {
                tell("failed", null, null);
                return;
            }
            tell("confirm", null, null);
            context.startActivity(question.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } else if (status == PackageInstaller.STATUS_FAILURE_ABORTED) {
            tell("cancelled", null, null);
        } else if (status != PackageInstaller.STATUS_SUCCESS) {
            tell("failed", null, null);
        }
    }
}
