package com.gillahub.app;

/**
 * Everything build-specific about the bundled apps lives here:
 * which APKs are embedded, their package names and the text shown on the cards.
 * Asset paths are relative to the APK's assets/ folder.
 */
public final class Catalog {

    public static final class Tool {
        public final String id;
        public final String asset;
        public final String pkg;
        public final String title;
        public final String tag;
        public final String desc;

        Tool(String id, String asset, String pkg, String title, String tag, String desc) {
            this.id = id;
            this.asset = asset;
            this.pkg = pkg;
            this.title = title;
            this.tag = tag;
            this.desc = desc;
        }
    }

    /** Card order is the recommended flow. */
    public static final Tool[] TOOLS = {
        new Tool("spoomz", "apks/spoomz.apk", "com.spoomz.launcher",
            "Gilla mod (no root)",
            "STEP 1 \u00b7 EASIEST \u00b7 NO ROOT",
            "Installs SpoomzLauncher. Open it and tap INSTALL NEW GILLA: it downloads the modded "
                + "Gilla and installs it for you. The toggle sets a private room before LAUNCH GILLA. "
                + "Needs Wi-Fi."),
        new Tool("root", "apks/cne.apk", "cne.root.app",
            "Root your Quest",
            "STEP 2 \u00b7 ONLY FOR THE ROOTED MOD",
            "Installs C.N.E., the one-tap Quest root kit (Tiramisu / Fugu exploit with KernelSU). "
                + "Open it and follow its own on-screen steps. You only need this for the rooted "
                + "Gilla mod below."),
        new Tool("zako", "apks/zako.apk", "com.gilla.launcher",
            "Gilla mod (rooted)",
            "STEP 3 \u00b7 AFTER STEP 2",
            "Installs Zako Launcher. With the Quest rooted, open Zako and tap INSTALL / UPDATE MOD, "
                + "then ARM BYPASS. It keeps its scripts under /data/adb/gilla."),
        new Tool("derootify", "apks/derootify.apk", "com.derootify.app",
            "Unroot and clean up",
            "CLEANUP \u00b7 UNDO ROOT",
            "Installs DeRootify. It removes the root manager apps and leftover root files "
                + "(Tiramisu, Frida logs, old downloads) and cleans the Downloads folder."),
        new Tool("lightning", "apks/lightning.apk", "com.threethan.launcher",
            "Lightning Launcher+",
            "OPTIONAL \u00b7 EXTRA",
            "Installs Lightning Launcher+, a full Quest app launcher by threethan (GPL-3.0). "
                + "Not needed for Gilla; handy for opening apps that do not show in the Quest library."),
    };

    /** Checked in this order by the "Gilla game" card. */
    public static final String[] GAME_PACKAGES = {
        "com.gilla.play",
        "com.playgilla.gilla",
    };

    public static final String[] CREDITS = {
        "SpoomzLauncher \u2014 signed SPOOMZ (non-root Gilla mod launcher)",
        "Zako Launcher \u2014 signed KAI (rooted Gilla mod launcher)",
        "C.N.E. root kit \u2014 signed ANDROIDD (Tiramisu / Fugu root tool)",
        "DeRootify \u2014 github.com/RandomShitTest/DeRootify",
        "Lightning Launcher+ \u2014 by threethan, GPL-3.0, github.com/threethan/LightningLauncher",
    };

    private Catalog() {
    }

    public static Tool byId(String id) {
        for (Tool tool : TOOLS) {
            if (tool.id.equals(id)) {
                return tool;
            }
        }
        return null;
    }
}
