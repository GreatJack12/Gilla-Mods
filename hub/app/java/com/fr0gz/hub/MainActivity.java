package com.fr0gz.hub;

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
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.HashMap;
import java.util.Map;

/**
 * One screen: one card per bundled app. Each card installs the embedded APK and
 * opens it, so the user never moves files around by hand.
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

    private final Handler ui = new Handler(Looper.getMainLooper());
    private final Map<String, Card> cards = new HashMap<>();
    private final Map<String, String> errors = new HashMap<>();
    private final BroadcastReceiver receiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            installer.handleResult(intent);
        }
    };

    private ApkInstaller installer;
    private Catalog.Tool pendingAfterPermission;
    private TextView gameStatus;
    private Button gameOpen;

    private static final class Card {
        Catalog.Tool tool;
        TextView status;
        Button primary;
        Button uninstall;
        boolean installed;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        installer = new ApkInstaller(this);
        setContentView(buildUi());

        IntentFilter filter = new IntentFilter(ApkInstaller.ACTION_RESULT);
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED);
        } else {
            registerReceiver(receiver, filter);
        }
        refresh();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
        if (pendingAfterPermission != null && !installer.isBusy()) {
            Catalog.Tool tool = pendingAfterPermission;
            pendingAfterPermission = null;
            if (getPackageManager().canRequestPackageInstalls()) {
                startInstall(tool);
            }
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

    // ---------------------------------------------------------------- install flow

    private void startInstall(Catalog.Tool tool) {
        if (installer.isBusy()) {
            return;
        }
        if (!getPackageManager().canRequestPackageInstalls()) {
            pendingAfterPermission = tool;
            toast("Turn on \"Allow from this source\" for " + getString(R.string.app_name) + ", then come back.");
            openInstallPermissionSettings();
            return;
        }
        errors.remove(tool.id);
        installer.install(tool.id, tool.asset, this);
        refresh();
    }

    private void openInstallPermissionSettings() {
        Intent app = new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:" + getPackageName()));
        try {
            startActivity(app);
            return;
        } catch (RuntimeException ignored) {
            // fall through to the more general screens
        }
        try {
            startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES));
        } catch (RuntimeException ignored) {
            // fall through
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
            errors.put(id, "Could not open the headset's install dialog: " + e.getMessage());
            refresh();
        }
    }

    @Override
    public void onInstalled(final String id) {
        refresh();
        final Catalog.Tool tool = Catalog.byId(id);
        if (tool == null) {
            return;
        }
        ui.postDelayed(new Runnable() {
            @Override
            public void run() {
                openPackage(tool.pkg);
            }
        }, 350);
    }

    @Override
    public void onFailed(String id, int status, String reason) {
        errors.put(id, reason);
        refresh();
    }

    // ---------------------------------------------------------------- actions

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

    /** Returns versionName, empty string if unknown, or null when not installed. */
    private String installedVersion(String pkg) {
        try {
            PackageInfo info = getPackageManager().getPackageInfo(pkg, 0);
            return info.versionName == null ? "" : info.versionName;
        } catch (PackageManager.NameNotFoundException e) {
            return null;
        }
    }

    private String findGame() {
        for (String pkg : Catalog.GAME_PACKAGES) {
            if (installedVersion(pkg) != null) {
                return pkg;
            }
        }
        return null;
    }

    // ---------------------------------------------------------------- UI state

    private void refresh() {
        String busy = installer.activeId();
        for (Catalog.Tool tool : Catalog.TOOLS) {
            Card card = cards.get(tool.id);
            if (card == null) {
                continue;
            }
            String version = installedVersion(tool.pkg);
            card.installed = version != null;
            boolean installing = tool.id.equals(busy);

            if (installing) {
                card.primary.setText("Installing\u2026 " + installer.percent() + "%");
                card.status.setText("Installing. Confirm the headset's dialog if it asks.");
                card.status.setTextColor(COL_BODY);
            } else if (card.installed) {
                card.primary.setText("Open");
                card.uninstall.setVisibility(View.VISIBLE);
                card.status.setText("Installed" + (version.isEmpty() ? "" : " \u00b7 v" + version));
                card.status.setTextColor(COL_ACCENT);
            } else {
                card.primary.setText("Install & open");
                card.uninstall.setVisibility(View.GONE);
                String error = errors.get(tool.id);
                if (error != null) {
                    card.status.setText(error);
                    card.status.setTextColor(COL_ERROR);
                } else {
                    card.status.setText("Not installed");
                    card.status.setTextColor(COL_MUTED);
                }
            }
            card.primary.setEnabled(busy == null);
            card.uninstall.setEnabled(busy == null);
        }
        refreshGame(busy);
    }

    private void refreshGame(String busy) {
        if (gameStatus == null) {
            return;
        }
        String pkg = findGame();
        if (pkg == null) {
            gameStatus.setText("Not installed yet. A mod launcher above installs Gilla for you.");
            gameStatus.setTextColor(COL_MUTED);
            gameOpen.setVisibility(View.GONE);
        } else {
            String version = installedVersion(pkg);
            gameStatus.setText("Installed: " + (version.isEmpty() ? pkg : "v" + version + " (" + pkg + ")"));
            gameStatus.setTextColor(COL_ACCENT);
            gameOpen.setVisibility(View.VISIBLE);
            gameOpen.setEnabled(busy == null);
        }
    }

    // ---------------------------------------------------------------- UI construction

    private View buildUi() {
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(COL_BG);
        scroll.setFillViewport(true);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(24);
        root.setPadding(pad, pad, pad, pad);
        scroll.addView(root, new ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView title = label(getString(R.string.app_name), 32, COL_TITLE, true);
        root.addView(title);
        root.addView(spaced(label(getString(R.string.tagline), 16, COL_BODY, false), 4));

        root.addView(spaced(buildGuideCard(), 16));

        for (Catalog.Tool tool : Catalog.TOOLS) {
            root.addView(spaced(buildCard(tool), 16));
        }
        root.addView(spaced(buildGameCard(), 16));
        root.addView(spaced(buildCredits(), 16));

        String version = "";
        try {
            version = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (PackageManager.NameNotFoundException ignored) {
            // keep empty
        }
        TextView footer = label(getString(R.string.app_name) + " " + version + " \u00b7 for Meta Quest (Android 10+)",
            13, COL_MUTED, false);
        footer.setGravity(Gravity.CENTER_HORIZONTAL);
        root.addView(spaced(footer, 18));

        return scroll;
    }

    private View buildCard(final Catalog.Tool tool) {
        LinearLayout card = cardBox();

        TextView name = label(tool.title, 22, COL_TITLE, true);
        card.addView(name);
        card.addView(spaced(label(tool.tag, 12, COL_ACCENT, true), 3));
        card.addView(spaced(label(tool.desc, 15, COL_BODY, false), 8));

        final Card holder = new Card();
        holder.tool = tool;
        holder.status = label("", 14, COL_MUTED, false);
        card.addView(spaced(holder.status, 10));

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);

        holder.primary = primaryButton();
        holder.primary.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (installer.isBusy()) {
                    return;
                }
                if (holder.installed) {
                    openPackage(tool.pkg);
                } else {
                    startInstall(tool);
                }
            }
        });
        row.addView(holder.primary);

        holder.uninstall = secondaryButton("Uninstall");
        holder.uninstall.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (installer.isBusy()) {
                    return;
                }
                try {
                    startActivity(new Intent(Intent.ACTION_DELETE, Uri.parse("package:" + tool.pkg)));
                } catch (RuntimeException e) {
                    toast("Could not open the uninstall dialog.");
                }
            }
        });
        LinearLayout.LayoutParams uninstallLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        uninstallLp.leftMargin = dp(8);
        row.addView(holder.uninstall, uninstallLp);

        card.addView(spaced(row, 12));
        cards.put(tool.id, holder);
        return card;
    }

    private View buildGameCard() {
        LinearLayout card = cardBox();
        card.addView(label("Gilla game", 18, COL_TITLE, true));
        gameStatus = label("", 15, COL_MUTED, false);
        card.addView(spaced(gameStatus, 6));
        gameOpen = primaryButton();
        gameOpen.setText("Open Gilla");
        gameOpen.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String pkg = findGame();
                if (pkg != null) {
                    openPackage(pkg);
                }
            }
        });
        card.addView(spaced(gameOpen, 12));
        return card;
    }

    private View buildGuideCard() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(roundRect(COL_CARD, 18, 0xFF3D5C2C, 1));
        int p = dp(18);
        card.setPadding(p, p, p, p);
        card.addView(label("How to use \u2014 in order", 24, COL_TITLE, true));
        for (String[] section : Catalog.GUIDE) {
            card.addView(spaced(label(section[0], 13, COL_ACCENT, true), 12));
            card.addView(spaced(label(section[1], 15, COL_BODY, false), 3));
        }
        return card;
    }

    private View buildCredits() {
        LinearLayout card = cardBox();
        card.addView(label("Credits", 16, COL_TITLE, true));
        StringBuilder sb = new StringBuilder();
        for (String line : Catalog.CREDITS) {
            sb.append("\u2022 ").append(line).append('\n');
        }
        TextView body = label(sb.toString().trim(), 13, COL_MUTED, false);
        card.addView(spaced(body, 6));
        return card;
    }

    private LinearLayout cardBox() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(roundRect(COL_CARD, 18, COL_STROKE, 1));
        int p = dp(18);
        card.setPadding(p, p, p, p);
        return card;
    }

    private Button primaryButton() {
        Button button = new Button(this);
        button.setAllCaps(false);
        button.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        button.setTypeface(Typeface.DEFAULT_BOLD);
        button.setMinHeight(dp(56));
        button.setMinimumHeight(dp(56));
        button.setMinWidth(dp(160));
        button.setPadding(dp(24), dp(10), dp(24), dp(10));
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
        button.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        button.setTypeface(Typeface.DEFAULT_BOLD);
        button.setMinHeight(dp(48));
        button.setPadding(dp(16), dp(10), dp(16), dp(10));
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

    private void toast(String text) {
        Toast.makeText(this, text, Toast.LENGTH_LONG).show();
    }
}
