package quizapp;

import java.util.prefs.Preferences;

/** User options, remembered between launches. */
final class Settings {

    boolean shuffleQuestions = true;
    boolean shuffleChoices = true;
    boolean allowTypos = true;
    /** Folder listed on the start screen; null means "use the default quizzes folder". */
    String libraryFolder;
    /** Folder the Open dialog starts in. */
    String lastFolder;

    private static Preferences node() {
        try {
            return Preferences.userRoot().node("quizapp");
        } catch (RuntimeException e) {
            return null;
        }
    }

    static Settings load() {
        Settings s = new Settings();
        Preferences p = node();
        if (p != null) {
            try {
                s.shuffleQuestions = p.getBoolean("shuffleQuestions", true);
                s.shuffleChoices = p.getBoolean("shuffleChoices", true);
                s.allowTypos = p.getBoolean("allowTypos", true);
                s.libraryFolder = p.get("libraryFolder", null);
                s.lastFolder = p.get("lastFolder", null);
            } catch (RuntimeException ignored) {
                // keep defaults
            }
        }
        return s;
    }

    void save() {
        Preferences p = node();
        if (p == null) {
            return;
        }
        try {
            p.putBoolean("shuffleQuestions", shuffleQuestions);
            p.putBoolean("shuffleChoices", shuffleChoices);
            p.putBoolean("allowTypos", allowTypos);
            put(p, "libraryFolder", libraryFolder);
            put(p, "lastFolder", lastFolder);
            p.flush();
        } catch (Exception ignored) {
            // Preferences are a convenience; never fail because of them.
        }
    }

    private static void put(Preferences p, String key, String value) {
        if (value == null) {
            p.remove(key);
        } else {
            p.put(key, value);
        }
    }
}
