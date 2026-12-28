package com.fr0gz.rooted;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.StateSet;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Fr0gz Rooted: one screen, three steps.
 *   1. Root the Quest (the C.N.E. root kit is bundled in this APK).
 *   2. Install the mod payload into /data/adb/gilla (runs deploy.sh as root).
 *   3. Arm the bypass / launch the real Gilla with the watcher on.
 * The commands are the ones the Zako loader ran; the payload files are unchanged.
 */
public final class MainActivity extends Activity implements ApkInstaller.Listener {

    private static final int COL_BG = 0xFF0F141A;
    private static final int COL_CARD = 0xFF19212B;
    private static final int COL_STROKE = 0xFF2A3646;
    private static final int COL_TITLE = 0xFFFFFFFF;
    private static final int COL_BODY = 0xFFC7D0DB;
    private static final int COL_MUTED = 0xFF8B98A8;
    private static final int COL_ACCENT = 0xFF8BE05B;
    private static final int COL_ACCENT_DOWN = 0xFF6FBF45;
    private static final int COL_ACCENT_OFF = 0xFF2B3644;
    private static final int COL_ON_ACCENT = 0xFF0F1A0C;
    private static final int COL_ERROR = 0xFFFF8E80;

    private static final String CNE_PKG = "cne.root.app";
    private static final String GILLA_PKG = "com.playgilla.gilla";
    private static final int GILLA_BUILD = 515899;
    private static final String DIR = "/data/adb/gilla";
    private static final String GITHUB_URL = "https://github.com/GreatJack12/Gilla-Mods";
    private static final String VERSION = "1.1.1";

    /** Same check the Zako loader ran before it allowed the next step. */
    private static final String CHECK_CMD = "V=" + Payload.VERSION
        + "; if [ \"$(cat " + DIR + "/payload.version 2>/dev/null)\" = \"$V\" ]"
        + " && [ -x " + DIR + "/frida-inject ] && [ -f " + DIR + "/menu.js ]"
        + " && [ -f " + DIR + "/appsafety.js ] && [ -f " + DIR + "/root_hide.js ]"
        + " && [ -x " + DIR + "/watch.sh ] && [ -x " + DIR + "/zako_bypass.sh ]"
        + " && [ -f " + DIR + "/zako_bypass_spoofer.js ]"
        + " && ls /data/user/0/" + GILLA_PKG + "/files/gilla-menu/libgillamenu-*.so >/dev/null 2>&1"
        + "; then echo READY; else echo MISSING; fi";

    private interface Done {
        void run(RootShell.Result r);
    }

    private static final class GillaInfo {
        int code;
    }

    private final Handler ui = new Handler(Looper.getMainLooper());
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final BroadcastReceiver receiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            installer.handleResult(intent);
        }
    };

    private ApkInstaller installer;
    private Context app;
    private boolean pendingCneAfterPermission;
    private boolean checkRootOnResume;

    private Boolean rooted;      // null = checking
    private Boolean modReady;    // null = unknown
    private boolean busy;        // root action running
    private String rootStatus = "";
    private String modStatus = "";
    private String playStatus = "Nothing done yet.";
    private String identityStatus = "";
    private String logText = "(log is empty)";

    private TextView chipRootValue;
    private TextView chipModValue;
    private TextView chipGillaValue;
    private TextView rootStatusView;
    private TextView modStatusView;
    private TextView playStatusView;
    private TextView identityStatusView;
    private TextView logView;
    private TextView gillaLine;
    private Button btnCne;
    private Button btnCheckRoot;
    private Button btnInstallMod;
    private Button btnLaunch;
    private Button btnArm;
    private Button btnStop;
    private Button btnStatus;
    private Button btnLog;
    private Button btnIdStatus;
    private Button btnIdNew;
    private Button btnIdUnban;
    private Button btnIdReset;
    private Button btnGithub;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        installer = new ApkInstaller(this);
        app = getApplicationContext();
        try {
            setContentView(buildUi());
        } catch (Throwable t) {
            // Never leave a black screen: show the reason as plain text.
            TextView err = new TextView(this);
            err.setText("Fr0gz Rooted could not build the screen:\n\n" + t);
            err.setTextColor(0xFFFFFFFF);
            err.setTextSize(16);
            err.setPadding(48, 48, 48, 48);
            setContentView(err);
            return;
        }

        IntentFilter filter = new IntentFilter(ApkInstaller.ACTION_RESULT);
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED);
        } else {
            registerReceiver(receiver, filter);
        }
        refresh();
        probeRoot(true);
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
        if (pendingCneAfterPermission && !installer.isBusy() && getPackageManager().canRequestPackageInstalls()) {
            pendingCneAfterPermission = false;
            startCneInstall();
        }
        if (checkRootOnResume && !busy && !installer.isBusy()) {
            checkRootOnResume = false;
            probeRoot(true);
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        ui.removeCallbacksAndMessages(null);
        try {
            unregisterReceiver(receiver);
        } catch (IllegalArgumentException ignored) {
            // receiver was never registered
        }
    }

    // ---------------------------------------------------------------- root / payload

    private void probeRoot(final boolean checkModAfter) {
        if (busy || installer.isBusy()) {
            return;
        }
        rooted = null;
        busy = true;
        rootStatus = "Checking root\u2026";
        refresh();
        io.execute(new Runnable() {
            @Override
            public void run() {
                final RootShell.Result r = RootShell.run("id", 40);
                final boolean yes = r.ran && r.output.contains("uid=0");
                ui.post(new Runnable() {
                    @Override
                    public void run() {
                        rooted = yes;
                        if (yes) {
                            rootStatus = "Root access granted.";
                        } else if (!r.ran) {
                            rootStatus = "No root found. Finish Step 1: install the root kit and root the headset.";
                        } else if (r.contains("Timed out")) {
                            rootStatus = "Root prompt was not answered. Allow Fr0gz Rooted in SukiSU/Magisk "
                                + "(mount namespace Global), then tap Check root.";
                        } else {
                            rootStatus = "Not rooted yet.";
                        }
                        busy = false;
                        if (yes) {
                            refresh();
                            if (checkModAfter) {
                                checkMod();
                            }
                        } else {
                            modReady = false;
                            modStatus = "Root first (Step 1).";
                            refresh();
                        }
                    }
                });
            }
        });
    }

    private void checkMod() {
        if (busy) {
            return;
        }
        if (!Boolean.TRUE.equals(rooted)) {
            modReady = false;
            modStatus = "Root first (Step 1).";
            refresh();
            return;
        }
        busy = true;
        modStatus = "Checking installed payload\u2026";
        refresh();
        io.execute(new Runnable() {
            @Override
            public void run() {
                final RootShell.Result r = RootShell.run(CHECK_CMD, 40);
                final boolean ready = r.ran && r.output.contains("READY");
                ui.post(new Runnable() {
                    @Override
                    public void run() {
                        modReady = ready;
                        if (ready) {
                            modStatus = "Mod installed and ready (" + Payload.VERSION + ").";
                        } else if (!r.ran) {
                            modStatus = "Root access is required.";
                        } else if (r.contains("Timed out")) {
                            modStatus = "Root prompt was not answered.";
                        } else {
                            modStatus = "Not installed yet. Tap Install / update mod.";
                        }
                        busy = false;
                        refresh();
                    }
                });
            }
        });
    }

    private void installMod() {
        if (busy) {
            return;
        }
        if (!Boolean.TRUE.equals(rooted)) {
            toast("Root first: finish Step 1.");
            return;
        }
        busy = true;
        modStatus = "Extracting payload\u2026";
        refresh();
        io.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    final File stage = Payload.prepare(app);
                    ui.post(new Runnable() {
                        @Override
                        public void run() {
                            modStatus = "Installing payload with root\u2026";
                            refresh();
                        }
                    });
                    String cmd = "sh '" + sq(stage.getAbsolutePath() + "/deploy.sh") + "' '"
                        + sq(stage.getAbsolutePath()) + "' '" + Payload.VERSION + "'";
                    final RootShell.Result r = RootShell.run(cmd, 240);
                    if (!r.ran) {
                        ui.post(new Runnable() {
                            @Override
                            public void run() {
                                modReady = false;
                                modStatus = "Root access is required.";
                                busy = false;
                                refresh();
                            }
                        });
                        return;
                    }
                    final boolean deployed = r.output.contains("payload=" + Payload.VERSION + " installed");
                    if (!deployed) {
                        final String why = lastLines(r.output, 5);
                        ui.post(new Runnable() {
                            @Override
                            public void run() {
                                modStatus = "Payload install failed: " + (why.isEmpty() ? ("exit " + r.exit) : why);
                                busy = false;
                                refresh();
                            }
                        });
                        return;
                    }
                    final RootShell.Result c = RootShell.run(CHECK_CMD, 40);
                    final boolean ready = c.output.contains("READY");
                    ui.post(new Runnable() {
                        @Override
                        public void run() {
                            modReady = ready;
                            modStatus = ready
                                ? "Mod installed and ready (" + Payload.VERSION + ")."
                                : "Payload files are incomplete after install. Tap Install / update mod again.";
                            busy = false;
                            refresh();
                        }
                    });
                } catch (final Throwable t) {
                    ui.post(new Runnable() {
                        @Override
                        public void run() {
                            modReady = false;
                            modStatus = "Payload setup failed: " + describe(t);
                            busy = false;
                            refresh();
                        }
                    });
                }
            }
        });
    }

    /** Runs one root command on the worker thread; done() runs on the UI thread. */
    private void runRoot(final String busyText, final String command, final int timeout, final int target, final Done done) {
        if (busy) {
            return;
        }
        busy = true;
        if (target == 0) {
            playStatus = busyText;
        } else if (target == 1) {
            identityStatus = busyText;
        } else if (target == 2) {
            modStatus = busyText;
        }
        refresh();
        io.execute(new Runnable() {
            @Override
            public void run() {
                final RootShell.Result r = RootShell.run(command, timeout);
                ui.post(new Runnable() {
                    @Override
                    public void run() {
                        busy = false;
                        if (!r.ran) {
                            String m = "Root access is required. Allow Fr0gz Rooted in SukiSU/Magisk; "
                                + "if it is already allowed, set its mount namespace to Global and retry.";
                            if (target == 0) {
                                playStatus = m;
                            } else if (target == 1) {
                                identityStatus = m;
                            } else if (target == 2) {
                                modStatus = m;
                            }
                        } else {
                            done.run(r);
                        }
                        refresh();
                    }
                });
            }
        });
    }

    private boolean readyForPlay() {
        if (!Boolean.TRUE.equals(rooted)) {
            toast("Root first: finish Step 1.");
            return false;
        }
        if (!Boolean.TRUE.equals(modReady)) {
            toast("Install the mod first (Step 2).");
            return false;
        }
        return true;
    }

    private void launchGilla() {
        if (busy || !readyForPlay()) {
            return;
        }
        runRoot("Arming bypass and starting Gilla\u2026", "sh " + DIR + "/watch.sh auto", 60, 0,
            new Done() {
                @Override
                public void run(RootShell.Result r) {
                    logText = clip(r.output, 4000);
                    if (r.output.contains("launching gilla")) {
                        playStatus = "Bypass active. Gilla is starting, wait for the lobby.";
                    } else if (r.output.contains("unsupported gilla build")) {
                        playStatus = "This loader supports Gilla build " + GILLA_BUILD + " only.";
                    } else {
                        playStatus = "Launch failed: " + lastLines(r.output, 4);
                    }
                }
            });
    }

    private void armBypass() {
        if (busy || !readyForPlay()) {
            return;
        }
        runRoot("Arming bypass watcher\u2026", "sh " + DIR + "/watch.sh start", 60, 0,
            new Done() {
                @Override
                public void run(RootShell.Result r) {
                    logText = clip(r.output, 4000);
                    if (r.output.contains("watcher started") || r.output.contains("watcher already running")) {
                        playStatus = "Bypass armed. Open Gilla when you are ready.";
                    } else {
                        playStatus = "Bypass watcher did not start: " + lastLines(r.output, 4);
                    }
                }
            });
    }

    private void stopBypass() {
        if (busy || !Boolean.TRUE.equals(rooted)) {
            if (!busy) {
                toast("Root first: finish Step 1.");
            }
            return;
        }
        runRoot("Stopping bypass\u2026", "sh " + DIR + "/watch.sh stop", 40, 0, new Done() {
            @Override
            public void run(RootShell.Result r) {
                logText = clip(r.output, 4000);
                playStatus = r.output.contains("watcher stopped")
                    ? "Bypass stopped. Tap Launch Gilla or Arm bypass."
                    : "Stop failed: " + lastLines(r.output, 4);
            }
        });
    }

    private void watcherStatus() {
        if (busy || !Boolean.TRUE.equals(rooted)) {
            if (!busy) {
                toast("Root first: finish Step 1.");
            }
            return;
        }
        runRoot("Reading bypass status\u2026", "sh " + DIR + "/watch.sh status", 40, 0, new Done() {
            @Override
            public void run(RootShell.Result r) {
                playStatus = lastLines(r.output, 8);
            }
        });
    }

    private void readLog() {
        if (busy || !Boolean.TRUE.equals(rooted)) {
            if (!busy) {
                toast("Root first: finish Step 1.");
            }
            return;
        }
        runRoot("Reading watch.log\u2026", "tail -n 40 " + DIR + "/watch.log 2>/dev/null", 40, -1,
            new Done() {
                @Override
                public void run(RootShell.Result r) {
                    logText = clip(r.output, 4000);
                    if (logText.isEmpty()) {
                        logText = "(watch.log is empty)";
                    }
                }
            });
    }

    private void identity(final String arg, final String busyText) {
        if (busy || !readyForPlay()) {
            return;
        }
        final String okText;
        if (arg.equals("new")) {
            okText = "Local client ID set.";
        } else if (arg.equals("unban")) {
            okText = "Local Gilla data cleared.";
        } else if (arg.equals("reset")) {
            okText = "Stock identity restored.";
        } else {
            okText = null;
        }
        runRoot(busyText, "sh " + DIR + "/zako_bypass.sh " + arg, 60, 1, new Done() {
            @Override
            public void run(RootShell.Result r) {
                logText = clip(r.output, 4000);
                if (okText == null) {
                    identityStatus = lastLines(r.output, 8);
                } else if (r.exit == 0) {
                    identityStatus = okText;
                } else {
                    identityStatus = "Failed: " + lastLines(r.output, 3);
                }
            }
        });
    }

    // ---------------------------------------------------------------- root kit install

    private void onCneClick() {
        if (busy || installer.isBusy()) {
            return;
        }
        if (installedVersion(CNE_PKG) != null) {
            checkRootOnResume = true;
            openPackage(CNE_PKG);
        } else {
            startCneInstall();
        }
    }

    private void startCneInstall() {
        if (installer.isBusy() || busy) {
            return;
        }
        if (!getPackageManager().canRequestPackageInstalls()) {
            pendingCneAfterPermission = true;
            toast("Turn on \"Allow from this source\" for Fr0gz Rooted, then come back.");
            openInstallPermissionSettings();
            return;
        }
        rootStatus = "Installing the root kit\u2026";
        installer.install("cne", "apks/cne.apk", this);
        refresh();
    }

    private void openInstallPermissionSettings() {
        Intent appIntent = new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:" + getPackageName()));
        try {
            startActivity(appIntent);
            return;
        } catch (RuntimeException ignored) {
            // fall through
        }
        try {
            startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES));
        } catch (RuntimeException ignored) {
            // nothing else to open
        }
    }

    @Override
    public void onProgress(String id, int percent) {
        refresh();
    }

    @Override
    public void onConfirmNeeded(String id, Intent confirm) {
        refresh();
        try {
            startActivity(confirm);
        } catch (RuntimeException e) {
            rootStatus = "Could not open the headset's install dialog: " + e.getMessage();
            refresh();
        }
    }

    @Override
    public void onInstalled(final String id) {
        rootStatus = "Root kit installed. Opening C.N.E.\u2026";
        refresh();
        ui.postDelayed(new Runnable() {
            @Override
            public void run() {
                checkRootOnResume = true;
                openPackage(CNE_PKG);
            }
        }, 400);
    }

    @Override
    public void onFailed(String id, int status, String reason) {
        rootStatus = reason;
        refresh();
    }

    // ---------------------------------------------------------------- helpers

    private void openPackage(String pkg) {
        Intent launch = getPackageManager().getLaunchIntentForPackage(pkg);
        if (launch == null) {
            toast("Could not open it. Look for it in your app library.");
            return;
        }
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            startActivity(launch);
        } catch (RuntimeException e) {
            toast("Could not open it: " + e.getMessage());
        }
    }

    private void openUrl(String url) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (RuntimeException e) {
            toast("Could not open the link: " + e.getMessage());
        }
    }

    /** Returns versionName, empty string if unknown, or null when not installed. */
    private String installedVersion(String pkg) {
        try {
            PackageInfo info = getPackageManager().getPackageInfo(pkg, 0);
            return info.versionName == null ? "" : info.versionName;
        } catch (PackageManager.NameNotFoundException e) {
            return null;
        }
    }

    private GillaInfo gillaInfo() {
        try {
            PackageInfo info = getPackageManager().getPackageInfo(GILLA_PKG, 0);
            GillaInfo g = new GillaInfo();
            g.code = (int) info.getLongVersionCode();
            return g;
        } catch (PackageManager.NameNotFoundException e) {
            return null;
        }
    }

    private static String sq(String s) {
        return s.replace("'", "'\\''");
    }

    private static String clip(String s, int max) {
        if (s == null) {
            return "";
        }
        String t = s.trim();
        return t.length() <= max ? t : t.substring(0, max) + "\n\u2026";
    }

    private static String lastLines(String s, int count) {
        if (s == null) {
            return "";
        }
        String[] lines = s.trim().split("\r?\n");
        int start = Math.max(0, lines.length - count);
        StringBuilder sb = new StringBuilder();
        for (int i = start; i < lines.length; i++) {
            if (sb.length() > 0) {
                sb.append('\n');
            }
            sb.append(lines[i]);
        }
        return sb.toString().trim();
    }

    private static String describe(Throwable t) {
        String message = t.getMessage();
        return message == null || message.isEmpty() ? t.getClass().getSimpleName() : message;
    }

    private void toast(String text) {
        Toast.makeText(this, text, Toast.LENGTH_LONG).show();
    }

    // ---------------------------------------------------------------- UI state

    private void refresh() {
        boolean cneInstalling = "cne".equals(installer.activeId());
        boolean cneInstalled = installedVersion(CNE_PKG) != null;
        GillaInfo g = gillaInfo();

        if (rooted == null) {
            chipRootValue.setText("\u2026");
            chipRootValue.setTextColor(COL_MUTED);
        } else if (rooted) {
            chipRootValue.setText("ROOTED");
            chipRootValue.setTextColor(COL_ACCENT);
        } else {
            chipRootValue.setText("NO ROOT");
            chipRootValue.setTextColor(COL_ERROR);
        }
        if (modReady == null) {
            chipModValue.setText("\u2026");
            chipModValue.setTextColor(COL_MUTED);
        } else if (modReady) {
            chipModValue.setText("READY");
            chipModValue.setTextColor(COL_ACCENT);
        } else {
            chipModValue.setText("MISSING");
            chipModValue.setTextColor(COL_ERROR);
        }
        if (g == null) {
            chipGillaValue.setText("NOT FOUND");
            chipGillaValue.setTextColor(COL_MUTED);
        } else if (g.code == GILLA_BUILD) {
            chipGillaValue.setText(String.valueOf(g.code));
            chipGillaValue.setTextColor(COL_ACCENT);
        } else {
            chipGillaValue.setText("BUILD " + g.code);
            chipGillaValue.setTextColor(COL_ERROR);
        }

        // Step 1
        if (cneInstalling) {
            btnCne.setText("Installing\u2026 " + installer.percent() + "%");
            btnCne.setEnabled(false);
        } else if (cneInstalled) {
            btnCne.setText("Open C.N.E. root kit");
            btnCne.setEnabled(!busy);
        } else {
            btnCne.setText("Install C.N.E. & open");
            btnCne.setEnabled(!busy);
        }
        btnCheckRoot.setEnabled(!busy && !installer.isBusy());
        if (rootStatus.isEmpty()) {
            rootStatus = cneInstalled
                ? "Root kit installed. Root the headset in C.N.E., then tap Check root."
                : "The root kit is inside this app. Install it, open it and follow its steps.";
        }
        rootStatusView.setText(rootStatus);
        rootStatusView.setTextColor(Boolean.TRUE.equals(rooted) ? COL_ACCENT : COL_BODY);

        // Step 2
        btnInstallMod.setEnabled(!busy && !installer.isBusy() && Boolean.TRUE.equals(rooted));
        modStatusView.setText(modStatus.isEmpty() ? "Not checked yet." : modStatus);
        modStatusView.setTextColor(Boolean.TRUE.equals(modReady) ? COL_ACCENT : COL_BODY);

        // Step 3
        boolean canPlay = !busy && !installer.isBusy() && Boolean.TRUE.equals(rooted)
            && Boolean.TRUE.equals(modReady);
        boolean canRootAction = !busy && !installer.isBusy() && Boolean.TRUE.equals(rooted);
        btnLaunch.setEnabled(canPlay);
        btnArm.setEnabled(canPlay);
        btnStop.setEnabled(canRootAction);
        btnStatus.setEnabled(canRootAction);
        btnLog.setEnabled(canRootAction);
        playStatusView.setText(playStatus);
        if (g == null) {
            gillaLine.setText("Real Gilla (" + GILLA_PKG + ") is not installed. Install it from the Meta store.");
            gillaLine.setTextColor(COL_ERROR);
        } else if (g.code != GILLA_BUILD) {
            gillaLine.setText("Gilla build " + g.code + " is installed. This loader supports build "
                + GILLA_BUILD + " only.");
            gillaLine.setTextColor(COL_ERROR);
        } else {
            gillaLine.setText("Real Gilla build " + g.code + " detected.");
            gillaLine.setTextColor(COL_ACCENT);
        }

        // Identity tools
        btnIdStatus.setEnabled(canPlay);
        btnIdNew.setEnabled(canPlay);
        btnIdUnban.setEnabled(canPlay);
        btnIdReset.setEnabled(canPlay);
        identityStatusView.setText(identityStatus.isEmpty() ? "No identity action yet." : identityStatus);

        logView.setText(logText);
    }

    // ---------------------------------------------------------------- UI construction

    private View buildUi() {
        FrameLayout screen = new FrameLayout(this);
        screen.setBackgroundColor(COL_BG);
        ImageView bg = new ImageView(this);
        bg.setImageResource(R.drawable.bg);
        bg.setScaleType(ImageView.ScaleType.CENTER_CROP);
        bg.setContentDescription(null);
        screen.addView(bg, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        screen.addView(scroll, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        Column root = new Column(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(22);
        root.setPadding(pad, pad, pad, pad);
        scroll.addView(root, new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER_HORIZONTAL));

        // Hero banner (art/banner.webp), rounded and fitted.
        ImageView banner = new ImageView(this);
        banner.setImageResource(R.drawable.banner);
        banner.setScaleType(ImageView.ScaleType.FIT_CENTER);
        banner.setBackground(roundRect(COL_BG, 20, COL_STROKE, 1));
        banner.setClipToOutline(true);
        banner.setContentDescription("Fr0gz Rooted");
        root.addView(banner, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(236)));

        // Title row: FR0GZ / ROOTED + app icon (art/icon.webp).
        LinearLayout headerRow = new LinearLayout(this);
        headerRow.setOrientation(LinearLayout.HORIZONTAL);
        headerRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout titleCol = new LinearLayout(this);
        titleCol.setOrientation(LinearLayout.VERTICAL);
        titleCol.addView(label("FR0GZ", 40, COL_ACCENT, true));
        titleCol.addView(label("ROOTED", 40, COL_TITLE, true));
        titleCol.addView(spaced(label(getString(R.string.tagline), 15, COL_BODY, false), 4));
        headerRow.addView(titleCol, new LinearLayout.LayoutParams(
            0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        ImageView appIcon = new ImageView(this);
        appIcon.setImageResource(R.drawable.ic_app);
        appIcon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        appIcon.setContentDescription("Fr0gz Rooted icon");
        LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(dp(84), dp(84));
        iconLp.leftMargin = dp(14);
        headerRow.addView(appIcon, iconLp);
        root.addView(spaced(headerRow, 18));

        LinearLayout chips = new LinearLayout(this);
        chips.setOrientation(LinearLayout.HORIZONTAL);
        chipRootValue = addChip(chips, "ROOT");
        chipModValue = addChip(chips, "MOD");
        chipGillaValue = addChip(chips, "GILLA");
        root.addView(spaced(chips, 14));

        // ---- Step 1
        LinearLayout c1 = cardBox(true);
        c1.addView(cardHeader("1 \u00b7 Root your Quest", 22, "STEP 1 \u00b7 ROOT KIT C.N.E. (INSIDE THIS APP)",
            R.drawable.ic_step1, 72));
        c1.addView(spaced(label("This app carries the C.N.E. root kit inside it (by ANDROIDD, unchanged). "
            + "Install it, open it and follow its own steps. When the headset is rooted, come back: this app "
            + "checks for root by itself. If root was already allowed and commands fail, set Fr0gz Rooted's "
            + "mount namespace to Global in SukiSU/Magisk.", 15, COL_BODY, false), 8));
        rootStatusView = label("", 14, COL_BODY, false);
        c1.addView(spaced(rootStatusView, 10));
        LinearLayout r1 = buttonRow();
        btnCne = primaryButton();
        btnCne.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                onCneClick();
            }
        });
        r1.addView(btnCne);
        btnCheckRoot = secondaryButton("Check root");
        btnCheckRoot.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (!busy && !installer.isBusy()) {
                    checkRootOnResume = false;
                    probeRoot(true);
                }
            }
        });
        r1.addView(btnCheckRoot, gapLp(8));
        c1.addView(spaced(r1, 12));
        root.addView(spaced(c1, 16));

        // ---- Step 2
        LinearLayout c2 = cardBox(false);
        c2.addView(cardHeader("2 \u00b7 Install the menu", 22,
            "STEP 2 \u00b7 FRIDA MENU + BYPASS \u00b7 GILLA " + GILLA_BUILD, R.drawable.ic_step2, 72));
        c2.addView(spaced(label("Installs the mod payload with root: Frida injector, menu, bypass watcher, "
            + "root-hide files and the native menu library go to " + DIR + " and Gilla's data folder. "
            + "It does not start Gilla.", 15, COL_BODY, false), 8));
        modStatusView = label("", 14, COL_BODY, false);
        c2.addView(spaced(modStatusView, 10));
        btnInstallMod = primaryButton();
        btnInstallMod.setText("Install / update mod");
        btnInstallMod.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                installMod();
            }
        });
        c2.addView(spaced(btnInstallMod, 12));
        root.addView(spaced(c2, 16));

        // ---- Step 3
        LinearLayout c3 = cardBox(false);
        c3.addView(cardHeader("3 \u00b7 Arm bypass & play", 22, "STEP 3 \u00b7 REAL GILLA \u00b7 REAL SERVERS",
            R.drawable.ic_step3, 72));
        c3.addView(spaced(label("Launch Gilla with the bypass watcher on, or arm the watcher and start Gilla "
            + "yourself. The watcher hides the root and Frida traces and injects the menu when Gilla starts.",
            15, COL_BODY, false), 8));
        gillaLine = label("", 14, COL_MUTED, false);
        c3.addView(spaced(gillaLine, 8));
        playStatusView = label("", 14, COL_BODY, false);
        c3.addView(spaced(playStatusView, 6));
        btnLaunch = primaryButton();
        btnLaunch.setText("Launch Gilla (bypass on)");
        btnLaunch.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                launchGilla();
            }
        });
        c3.addView(spaced(btnLaunch, 12));
        LinearLayout r3a = buttonRow();
        btnArm = secondaryButton("Arm bypass");
        btnArm.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                armBypass();
            }
        });
        r3a.addView(btnArm);
        btnStop = secondaryButton("Stop bypass");
        btnStop.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                stopBypass();
            }
        });
        r3a.addView(btnStop, gapLp(8));
        c3.addView(spaced(r3a, 8));
        LinearLayout r3b = buttonRow();
        btnStatus = secondaryButton("Refresh status");
        btnStatus.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                watcherStatus();
            }
        });
        r3b.addView(btnStatus);
        btnLog = secondaryButton("Read log");
        btnLog.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                readLog();
            }
        });
        r3b.addView(btnLog, gapLp(8));
        c3.addView(spaced(r3b, 8));
        root.addView(spaced(c3, 16));

        // ---- Identity tools
        LinearLayout c4 = cardBox(false);
        c4.addView(cardHeader("Identity tools", 18, null, R.drawable.ic_id, 56));
        c4.addView(spaced(label("These only reset local data and local ids. A server ban is enforced by Gilla "
            + "sign-in and cannot be cleared from the device; it expires on its own.", 14, COL_MUTED, false), 6));
        identityStatusView = label("", 13, COL_BODY, false);
        identityStatusView.setTypeface(Typeface.MONOSPACE);
        c4.addView(spaced(identityStatusView, 8));
        LinearLayout r4a = buttonRow();
        btnIdStatus = secondaryButton("Identity status");
        btnIdStatus.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                identity("status", "Reading identity status\u2026");
            }
        });
        r4a.addView(btnIdStatus);
        btnIdNew = secondaryButton("New local ID");
        btnIdNew.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                identity("new", "Setting a new local client ID\u2026");
            }
        });
        r4a.addView(btnIdNew, gapLp(8));
        c4.addView(spaced(r4a, 10));
        LinearLayout r4b = buttonRow();
        btnIdUnban = secondaryButton("Clear Gilla cache");
        btnIdUnban.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                identity("unban", "Clearing local Gilla data\u2026");
            }
        });
        r4b.addView(btnIdUnban);
        btnIdReset = secondaryButton("Restore stock ID");
        btnIdReset.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                identity("reset", "Restoring stock identity\u2026");
            }
        });
        r4b.addView(btnIdReset, gapLp(8));
        c4.addView(spaced(r4b, 8));
        root.addView(spaced(c4, 16));

        // ---- Log
        LinearLayout cLog = cardBox(false);
        cLog.addView(label("Log", 18, COL_TITLE, true));
        logView = label("(log is empty)", 12, COL_MUTED, false);
        logView.setTypeface(Typeface.MONOSPACE);
        cLog.addView(spaced(logView, 8));
        root.addView(spaced(cLog, 16));

        // ---- About / link
        LinearLayout cAbout = cardBox(false);
        cAbout.addView(cardHeader("Fr0gz Rooted " + VERSION, 18, null, R.drawable.ic_app, 52));
        cAbout.addView(spaced(label("Made by Fr0gz. Root kit: C.N.E. by ANDROIDD (bundled, unchanged). "
            + "Mod payload: Zako payload files (unchanged). Gilla is by Play Gilla. Modding can get an "
            + "account or headset banned; a server ban cannot be cleared from the device.", 13, COL_MUTED, false), 6));
        btnGithub = secondaryButton("GitHub \u2014 GreatJack12/Gilla-Mods");
        btnGithub.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openUrl(GITHUB_URL);
            }
        });
        cAbout.addView(spaced(btnGithub, 10));
        root.addView(spaced(cAbout, 16));

        TextView footer = label("Fr0gz Rooted " + VERSION + " \u00b7 for Meta Quest (Android 10+)", 12, COL_MUTED, false);
        footer.setGravity(Gravity.CENTER_HORIZONTAL);
        root.addView(spaced(footer, 16));

        return screen;
    }

    /** Card heading row: title (+ small green step line) on the left, art tile on the right. */
    private LinearLayout cardHeader(String title, float titleSp, String subtitle, int iconRes, int iconDp) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.addView(label(title, titleSp, COL_TITLE, true));
        if (subtitle != null) {
            col.addView(spaced(label(subtitle, 12, COL_ACCENT, true), 3));
        }
        row.addView(col, new LinearLayout.LayoutParams(
            0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        ImageView icon = new ImageView(this);
        icon.setImageResource(iconRes);
        icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        icon.setContentDescription(title);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(iconDp), dp(iconDp));
        lp.leftMargin = dp(12);
        row.addView(icon, lp);
        return row;
    }

    /** Column that keeps a readable width on wide panels; the ScrollView centers it. */
    private final class Column extends LinearLayout {
        Column(Context context) {
            super(context);
        }

        @Override
        protected void onMeasure(int widthSpec, int heightSpec) {
            int max = dp(640);
            if (MeasureSpec.getMode(widthSpec) != MeasureSpec.UNSPECIFIED && MeasureSpec.getSize(widthSpec) > max) {
                widthSpec = MeasureSpec.makeMeasureSpec(max, MeasureSpec.EXACTLY);
            }
            super.onMeasure(widthSpec, heightSpec);
        }
    }

    /** Adds one status chip to the row and returns the TextView that shows its value. */
    private TextView addChip(LinearLayout parent, String title) {
        LinearLayout chip = new LinearLayout(this);
        chip.setOrientation(LinearLayout.VERTICAL);
        chip.setBackground(roundRect(COL_CARD, 12, COL_STROKE, 1));
        int p = dp(10);
        chip.setPadding(p, dp(8), p, dp(8));
        chip.addView(label(title, 11, COL_MUTED, true));
        TextView value = label("\u2026", 15, COL_TITLE, true);
        chip.addView(spaced(value, 1));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
            0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.rightMargin = dp(8);
        parent.addView(chip, lp);
        return value;
    }

    private LinearLayout cardBox(boolean highlight) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(roundRect(COL_CARD, 18, highlight ? 0xFF3D5C2C : COL_STROKE, 1));
        int p = dp(18);
        card.setPadding(p, p, p, p);
        return card;
    }

    private LinearLayout buttonRow() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        return row;
    }

    private LinearLayout.LayoutParams gapLp(int leftDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = dp(leftDp);
        return lp;
    }

    private Button primaryButton() {
        Button button = new Button(this);
        button.setAllCaps(false);
        button.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        button.setTypeface(Typeface.DEFAULT_BOLD);
        button.setMinHeight(dp(54));
        button.setMinimumHeight(dp(54));
        button.setMinWidth(dp(150));
        button.setPadding(dp(22), dp(10), dp(22), dp(10));
        button.setGravity(Gravity.CENTER);
        button.setStateListAnimator(null);
        button.setTextColor(new ColorStateList(
            new int[][]{{-android.R.attr.state_enabled}, StateSet.WILD_CARD},
            new int[]{COL_MUTED, COL_ON_ACCENT}));
        StateListDrawable bg = new StateListDrawable();
        bg.addState(new int[]{-android.R.attr.state_enabled}, roundRect(COL_ACCENT_OFF, 16, 0, 0));
        bg.addState(new int[]{android.R.attr.state_pressed}, roundRect(COL_ACCENT_DOWN, 16, 0, 0));
        bg.addState(StateSet.WILD_CARD, roundRect(COL_ACCENT, 16, 0, 0));
        button.setBackground(bg);
        return button;
    }

    private Button secondaryButton(String text) {
        Button button = new Button(this);
        button.setText(text);
        button.setAllCaps(false);
        button.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        button.setTypeface(Typeface.DEFAULT_BOLD);
        button.setMinHeight(dp(46));
        button.setMinimumHeight(dp(46));
        button.setPadding(dp(14), dp(8), dp(14), dp(8));
        button.setStateListAnimator(null);
        button.setTextColor(new ColorStateList(
            new int[][]{{-android.R.attr.state_enabled}, StateSet.WILD_CARD},
            new int[]{0xFF5E6B7A, 0xFFA9B6C5}));
        StateListDrawable bg = new StateListDrawable();
        bg.addState(new int[]{android.R.attr.state_pressed}, roundRect(0xFF243040, 14, 0, 0));
        bg.addState(StateSet.WILD_CARD, roundRect(0x00000000, 14, 0xFF2A3646, 1));
        button.setBackground(bg);
        return button;
    }

    private TextView label(CharSequence text, float sizeSp, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp);
        view.setTextColor(color);
        view.setLineSpacing(0f, 1.12f);
        if (bold) {
            view.setTypeface(Typeface.DEFAULT_BOLD);
        }
        return view;
    }

    private View spaced(View view, int topDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(topDp);
        view.setLayoutParams(lp);
        return view;
    }

    private Drawable roundRect(int fill, float radiusDp, int strokeColor, float strokeDp) {
        GradientDrawable shape = new GradientDrawable();
        shape.setShape(GradientDrawable.RECTANGLE);
        shape.setColor(fill);
        shape.setCornerRadius(dp(radiusDp));
        if (strokeColor != 0) {
            shape.setStroke(Math.max(1, dp(strokeDp)), strokeColor);
        }
        return shape;
    }

    private int dp(float value) {
        return Math.round(TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP, value, getResources().getDisplayMetrics()));
    }
}
