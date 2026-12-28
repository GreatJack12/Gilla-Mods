package com.fr0gz.rooted;

import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;

import java.io.InputStream;
import java.io.OutputStream;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Installs the bundled C.N.E. root kit APK (stored uncompressed in assets/apks)
 * through a PackageInstaller session. One install runs at a time; results
 * arrive through the broadcast sent by PackageInstaller (see ACTION_RESULT).
 */
public final class ApkInstaller {

    public static final String ACTION_RESULT = "com.fr0gz.rooted.action.INSTALL_RESULT";

    public interface Listener {
        void onProgress(String id, int percent);

        /** The system wants the user to confirm the install; start this activity. */
        void onConfirmNeeded(String id, Intent confirm);

        void onInstalled(String id);

        void onFailed(String id, int status, String reason);
    }

    private final Context app;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final Object lock = new Object();

    private String activeId;
    private int activeSession = -1;
    private volatile int percent;
    private Listener listener;

    public ApkInstaller(Context context) {
        this.app = context.getApplicationContext();
    }

    public boolean isBusy() {
        synchronized (lock) {
            return activeId != null;
        }
    }

    public String activeId() {
        synchronized (lock) {
            return activeId;
        }
    }

    public int percent() {
        return percent;
    }

    public void install(String id, String assetPath, Listener callback) {
        synchronized (lock) {
            if (activeId != null) {
                return;
            }
            activeId = id;
            activeSession = -1;
            percent = 0;
            listener = callback;
        }
        final String installId = id;
        io.execute(new Runnable() {
            @Override
            public void run() {
                doInstall(installId, assetPath);
            }
        });
    }

    private void doInstall(String id, String assetPath) {
        try {
            PackageInstaller installer = app.getPackageManager().getPackageInstaller();
            PackageInstaller.SessionParams params =
                new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
            long size = assetSize(assetPath);
            params.setSize(size);

            int sessionId = installer.createSession(params);
            synchronized (lock) {
                activeSession = sessionId;
            }

            try (PackageInstaller.Session session = installer.openSession(sessionId)) {
                try (InputStream in = app.getAssets().open(assetPath);
                     OutputStream out = session.openWrite("base.apk", 0, size)) {
                    byte[] buffer = new byte[256 * 1024];
                    long done = 0;
                    long lastReport = 0;
                    int n;
                    while ((n = in.read(buffer)) > 0) {
                        out.write(buffer, 0, n);
                        done += n;
                        if (done - lastReport >= 1024 * 1024) {
                            lastReport = done;
                            reportProgress(id, (int) (done * 100 / size));
                        }
                    }
                    session.fsync(out);
                }

                Intent result = new Intent(ACTION_RESULT).setPackage(app.getPackageName());
                PendingIntent pending = PendingIntent.getBroadcast(app, sessionId, result,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_MUTABLE);
                percent = 100;
                notifyProgress(id);
                session.commit(pending.getIntentSender());
            }
        } catch (Throwable t) {
            fail(id, -1, "Could not start the install: " + describe(t));
        }
    }

    /** Assets must be stored uncompressed (aapt2 -0 apk) so the size is known up front. */
    private long assetSize(String assetPath) throws Exception {
        try (android.content.res.AssetFileDescriptor fd = app.getAssets().openFd(assetPath)) {
            long length = fd.getLength();
            if (length <= 0) {
                throw new IllegalStateException("empty asset " + assetPath);
            }
            return length;
        } catch (java.io.IOException e) {
            throw new IllegalStateException("asset is compressed or missing: " + assetPath);
        }
    }

    private void reportProgress(String id, int value) {
        percent = value;
        notifyProgress(id);
    }

    private void notifyProgress(final String id) {
        final Listener l;
        synchronized (lock) {
            if (activeId == null || !activeId.equals(id)) {
                return;
            }
            l = listener;
        }
        final int p = percent;
        if (l != null) {
            main.post(new Runnable() {
                @Override
                public void run() {
                    l.onProgress(id, p);
                }
            });
        }
    }

    /** Called from the activity's broadcast receiver on the main thread. */
    public void handleResult(Intent intent) {
        final String id;
        final Listener l;
        synchronized (lock) {
            int sessionId = intent.getIntExtra(PackageInstaller.EXTRA_SESSION_ID, -1);
            if (activeId == null || activeSession == -1 || sessionId != activeSession) {
                return;
            }
            id = activeId;
            l = listener;
        }

        int status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
        if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            final Intent confirm = confirmIntent(intent);
            if (confirm == null) {
                fail(id, status, "The headset did not send an install dialog.");
                return;
            }
            if (l != null) {
                main.post(new Runnable() {
                    @Override
                    public void run() {
                        l.onConfirmNeeded(id, confirm);
                    }
                });
            }
            return;
        }

        if (status == PackageInstaller.STATUS_SUCCESS) {
            final Listener done = clear(id);
            if (done != null) {
                main.post(new Runnable() {
                    @Override
                    public void run() {
                        done.onInstalled(id);
                    }
                });
            }
            return;
        }

        String message = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE);
        final String reason = reasonFor(status, message);
        final int code = status;
        final Listener done = clear(id);
        if (done != null) {
            main.post(new Runnable() {
                @Override
                public void run() {
                    done.onFailed(id, code, reason);
                }
            });
        }
    }

    private void fail(String id, int status, String reason) {
        Listener done = clear(id);
        if (done != null) {
            final Listener l = done;
            final int code = status;
            final String why = reason;
            main.post(new Runnable() {
                @Override
                public void run() {
                    l.onFailed(id, code, why);
                }
            });
        }
    }

    private Listener clear(String id) {
        synchronized (lock) {
            if (activeId == null || !activeId.equals(id)) {
                return null;
            }
            Listener l = listener;
            activeId = null;
            activeSession = -1;
            listener = null;
            percent = 0;
            return l;
        }
    }

    @SuppressWarnings("deprecation")
    private static Intent confirmIntent(Intent intent) {
        if (Build.VERSION.SDK_INT >= 33) {
            return intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent.class);
        }
        return intent.getParcelableExtra(Intent.EXTRA_INTENT);
    }

    private static String reasonFor(int status, String message) {
        String m = message == null ? "" : message;
        if (m.contains("signatures do not match") || m.contains("UPDATE_INCOMPATIBLE")
                || m.contains("INSTALL_FAILED_UPDATE_INCOMPATIBLE")) {
            return "A different copy of the root kit is installed. Remove it first, then install again.";
        }
        switch (status) {
            case PackageInstaller.STATUS_FAILURE_BLOCKED:
                return "The headset blocked the install. Allow installs from this app, then try again.";
            case PackageInstaller.STATUS_FAILURE_ABORTED:
                return "Install was cancelled.";
            case PackageInstaller.STATUS_FAILURE_INVALID:
                return "The bundled root kit APK is damaged. Rebuild the app.";
            case PackageInstaller.STATUS_FAILURE_CONFLICT:
                return "A different copy of the root kit is installed. Remove it first, then install again.";
            case PackageInstaller.STATUS_FAILURE_STORAGE:
                return "Not enough free space on the headset (the root kit needs about 185 MB).";
            case PackageInstaller.STATUS_FAILURE_INCOMPATIBLE:
                return "This app cannot run on this headset.";
            default:
                return "Install failed (" + status + ")" + (m.isEmpty() ? "." : ": " + m);
        }
    }

    private static String describe(Throwable t) {
        String message = t.getMessage();
        return message == null || message.isEmpty() ? t.getClass().getSimpleName() : message;
    }
}
