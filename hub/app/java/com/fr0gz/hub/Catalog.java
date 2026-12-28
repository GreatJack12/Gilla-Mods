package com.fr0gz.hub;

/**
 * Everything build-specific about the bundled apps lives here:
 * which APKs are embedded, their package names, the in-app guide and the card text.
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

    /**
     * Steps shown in the "How to use" card at the top of the screen, in order.
     * Each entry is {heading, body}.
     */
    public static final String[][] GUIDE = {
        {"FIRST TIME \u00b7 ONE SETTING",
            "Tap Install & open on any card. The headset opens a settings page once: turn on "
                + "\u201cAllow from this source\u201d for Fr0gz Hub, then go back. The install "
                + "continues by itself."},
        {"PATH A \u00b7 GILLA MOD, NO ROOT (EASIEST)",
            "1. Tap \u201cGilla mod (no root)\u201d \u2192 Install & open. SpoomzLauncher opens.\n"
                + "2. In SpoomzLauncher tap INSTALL NEW GILLA. It downloads and installs the mod. "
                + "Needs Wi-Fi; keep about 3 GB free.\n"
                + "3. Tap LAUNCH GILLA. Turn on the private-room toggle first if you want a "
                + "private room."},
        {"PATH B \u00b7 GILLA MOD, ROOTED",
            "1. Tap \u201cRoot your Quest\u201d \u2192 Install & open. Follow the steps inside "
                + "C.N.E. until it finishes. If the headset restarts, open Fr0gz Hub again.\n"
                + "2. Tap \u201cGilla mod (rooted)\u201d \u2192 Install & open. Zako opens.\n"
                + "3. In Zako tap INSTALL / UPDATE MOD and allow root. Then tap ARM BYPASS, then "
                + "LAUNCH GILLA."},
        {"UNDO ROOT",
            "Tap \u201cUnroot and clean up\u201d \u2192 Install & open, then use DeRootify."},
        {"THE CARDS BELOW",
            "They sit in the order you need them. Each card repeats its own steps. After an app "
                + "is installed, its card changes to Open and Uninstall."},
    };

    /** Card order follows the guide: Path A, Path B, undo root, optional. */
    public static final Tool[] TOOLS = {
        new Tool("spoomz", "apks/spoomz.apk", "com.spoomz.launcher",
            "Gilla mod (no root)",
            "PATH A \u00b7 STEP 1 \u00b7 NO ROOT",
            "Installs SpoomzLauncher, the no-root Gilla mod. In the app: tap INSTALL NEW GILLA, "
                + "wait for the download, then tap LAUNCH GILLA. Needs Wi-Fi."),
        new Tool("root", "apks/cne.apk", "cne.root.app",
            "Root your Quest",
            "PATH B \u00b7 STEP 1 \u00b7 ROOT",
            "Installs C.N.E., the one-tap Quest root kit (Tiramisu / Fugu exploit with KernelSU). "
                + "In the app: follow its own on-screen steps. You only need this for the rooted "
                + "Gilla mod."),
        new Tool("zako", "apks/zako.apk", "com.gilla.launcher",
            "Gilla mod (rooted)",
            "PATH B \u00b7 STEP 2 \u00b7 AFTER ROOT",
            "Installs Zako Launcher. Root the Quest first (Path B, step 1). In the app: tap "
                + "INSTALL / UPDATE MOD and allow root, then tap ARM BYPASS. Its scripts live "
                + "under /data/adb/gilla."),
        new Tool("derootify", "apks/derootify.apk", "com.derootify.app",
            "Unroot and clean up",
            "UNDO ROOT \u00b7 CLEANUP",
            "Installs DeRootify. In the app: use its buttons to remove the root manager apps and "
                + "leftover root files (Tiramisu, Frida logs, old downloads) and clean the "
                + "Downloads folder."),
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
        "Fr0gz Hub \u2014 made by Fr0gz. The hub only installs and opens the apps below and does not change them.",
        "SpoomzLauncher \u2014 signed SPOOMZ (no-root Gilla mod launcher)",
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
