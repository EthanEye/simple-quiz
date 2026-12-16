package quizapp;

import java.awt.Desktop;
import java.io.File;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

/**
 * Quiz: a desktop app that turns JSON files of questions into a quiz.
 *
 * <pre>
 *   java -jar Quiz.jar                     open the start screen
 *   java -jar Quiz.jar my-quiz.json ...    start a quiz from one or more files
 * </pre>
 */
public final class QuizApp {

    static final String NAME = "Quiz";

    private QuizApp() {
    }

    public static void main(String[] args) {
        // macOS: use the system menu bar and name the app. Must be set before any AWT class loads.
        System.setProperty("apple.laf.useScreenMenuBar", "true");
        System.setProperty("apple.awt.application.name", NAME);
        System.setProperty("apple.awt.application.appearance", "NSAppearanceNameAqua");

        List<Path> files = new ArrayList<>();
        for (String arg : args) {
            try {
                files.add(Path.of(arg));
            } catch (InvalidPathException e) {
                System.err.println("Not a valid path: " + arg);
            }
        }

        AtomicBoolean reported = new AtomicBoolean();
        Thread.setDefaultUncaughtExceptionHandler((thread, error) -> {
            error.printStackTrace();
            if (reported.compareAndSet(false, true)) {
                SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(null,
                        "Something went wrong:\n" + error, NAME, JOptionPane.ERROR_MESSAGE));
            }
        });

        SwingUtilities.invokeLater(() -> {
            try {
                UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
            } catch (Exception ignored) {
                // the default look and feel works too
            }
            MainWindow window = new MainWindow();
            listenForOpenedFiles(window);
            window.setVisible(true);
            if (!files.isEmpty()) {
                window.openFiles(files);
            }
        });
    }

    /** When packaged as a native app, files opened from Finder or Explorer arrive here. */
    private static void listenForOpenedFiles(MainWindow window) {
        try {
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.APP_OPEN_FILE)) {
                Desktop.getDesktop().setOpenFileHandler(event -> {
                    List<Path> paths = event.getFiles().stream().map(File::toPath).toList();
                    SwingUtilities.invokeLater(() -> window.openFiles(paths));
                });
            }
        } catch (RuntimeException ignored) {
            // not supported on this platform
        }
    }

    /** The folder containing Quiz.jar (or the compiled classes). */
    static Path appFolder() {
        try {
            Path location = Path.of(QuizApp.class.getProtectionDomain().getCodeSource().getLocation().toURI());
            return location.getParent();
        } catch (Exception e) {
            return null;
        }
    }
}
