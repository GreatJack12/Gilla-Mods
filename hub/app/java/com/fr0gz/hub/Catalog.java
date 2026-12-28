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
        {"NO ROOT NEEDED",
            "You do not need to root your Quest and you do not need any root tool. "
                + "Fr0gz Mods works on a normal headset."},
        {"FIRST TIME \u00b7 ONE SETTING",
            "Tap Install & open on the Fr0gz Mods card. If the headset opens a settings page, "
                + "turn on \u201cAllow from this source\u201d for Fr0gz Hub, then go back. "
                + "The install continues by itself."},
        {"STEP 1 \u00b7 INSTALL FR0GZ MODS",
            "Tap Install & open on the \u201cFr0gz Mods\u201d card. Fr0gz Mods opens by itself. "
                + "If the headset asks, allow installs from Fr0gz Mods too."},
        {"STEP 2 \u00b7 INSTALL THE GILLA MOD",
            "In Fr0gz Mods tap INSTALL NEW GILLA. It downloads the mod and installs it. "
                + "Needs Wi-Fi; keep about 3 GB free. When the headset pop-up shows, tap Install."},
        {"STEP 3 \u00b7 PLAY",
            "Back in Fr0gz Mods tap LAUNCH GILLA. Turn on the private-room toggle first if you "
                + "want a private room."},
        {"AFTER THAT",
            "To update the mod, open Fr0gz Mods and tap UPDATE GILLA. "
                + "The card below changes to Open after the first install."},
    };

    /** Card order follows the guide. */
    public static final Tool[] TOOLS = {
        new Tool("mods", "apks/spoomz.apk", "com.spoomz.launcher",
            "Fr0gz Mods",
            "NO ROOT \u00b7 GILLA MOD LAUNCHER",
            "Installs Fr0gz Mods, the no-root Gilla mod launcher (Fr0gz build of the Spoomz "
                + "launcher). In the app: tap INSTALL NEW GILLA, wait for the download, then "
                + "tap LAUNCH GILLA. Needs Wi-Fi and about 3 GB free."),
    };

    /** Checked in this order by the "Gilla game" card. */
    public static final String[] GAME_PACKAGES = {
        "com.gilla.play",
        "com.playgilla.gilla",
    };

    public static final String[] CREDITS = {
        "Fr0gz Hub \u2014 made by Fr0gz. The hub only installs and opens Fr0gz Mods and does not change it.",
        "Fr0gz Mods \u2014 made by Fr0gz. Rebuilt from SpoomzLauncher (signed SPOOMZ); the Gilla mod "
            + "is downloaded from the SpoomzVR/Gillamodlauncher releases.",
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
