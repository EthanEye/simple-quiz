package quizapp;

import java.awt.CardLayout;
import java.awt.Dimension;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.UnsupportedFlavorException;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.WindowEvent;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import javax.swing.Action;
import javax.swing.JFrame;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.TransferHandler;

/** The app window. Switches between the start screen, the quiz, and the results. */
final class MainWindow extends JFrame {

    private static final String HOME = "home";
    private static final String QUIZ = "quiz";
    private static final String RESULTS = "results";

    private final Settings settings = Settings.load();
    private final CardLayout cards = new CardLayout();
    private final JPanel deck = new JPanel(cards);

    final Action openAction = Ui.action("Open Quiz Files…", this::chooseFiles);
    final Action folderAction = Ui.action("Choose Folder…", this::chooseLibraryFolder);
    private final Action homeAction = Ui.action("Start Screen", this::goHome);
    private final Action restartAction = Ui.action("Restart Quiz", this::restartCurrent);

    private final HomePanel home;
    private final QuizPanel quizPanel;
    private final ResultsPanel resultsPanel;
    private String screen = HOME;
    private Quiz quiz;

    MainWindow() {
        super(QuizApp.NAME);
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        home = new HomePanel(this, settings);
        quizPanel = new QuizPanel(this, settings);
        resultsPanel = new ResultsPanel(this);
        deck.add(home, HOME);
        deck.add(quizPanel, QUIZ);
        deck.add(resultsPanel, RESULTS);
        setContentPane(deck);
        setJMenuBar(menus());
        setTransferHandler(new FileDrop());
        setMinimumSize(new Dimension(620, 520));
        setSize(960, 780);
        setLocationRelativeTo(null);
        showHome();
    }

    // ----- screens -------------------------------------------------------------------------------

    void showHome() {
        quizPanel.deactivate();
        home.refresh();
        show(HOME, QuizApp.NAME);
        getRootPane().setDefaultButton(null);
    }

    /** Starts the whole quiz from the beginning. */
    void start(Quiz quiz) {
        this.quiz = quiz;
        startSession(new Session(quiz, quiz.title(), quiz.questions(),
                settings.shuffleQuestions, settings.shuffleChoices));
    }

    /** Starts a new run with only the questions that were missed. */
    void retryMissed(Session finished) {
        List<Question> missed = finished.missed().stream().map(Session.Item::question).toList();
        if (!missed.isEmpty()) {
            startSession(new Session(finished.quiz(), finished.quiz().title() + " — Missed Questions",
                    missed, settings.shuffleQuestions, settings.shuffleChoices));
        }
    }

    void showResults(Session session) {
        resultsPanel.show(session);
        quizPanel.deactivate();
        show(RESULTS, QuizApp.NAME + " — " + session.title());
        getRootPane().setDefaultButton(resultsPanel.defaultButton());
    }

    private void startSession(Session session) {
        quizPanel.start(session);
        show(QUIZ, QuizApp.NAME + " — " + session.title());
        getRootPane().setDefaultButton(quizPanel.primaryButton());
    }

    private void show(String name, String title) {
        screen = name;
        cards.show(deck, name);
        setTitle(title);
        restartAction.setEnabled(quiz != null && !name.equals(HOME));
    }

    private void goHome() {
        if (screen.equals(QUIZ) && quizPanel.inProgress()
                && !Ui.confirm(this, "Leave Quiz", "Leave this quiz? Your answers so far will be lost.", "Leave")) {
            return;
        }
        showHome();
    }

    private void restartCurrent() {
        if (quiz == null) {
            return;
        }
        if (screen.equals(QUIZ) && quizPanel.inProgress() && !Ui.confirm(this, "Restart Quiz",
                "Start this quiz over from the beginning? Your answers so far will be cleared.", "Restart")) {
            return;
        }
        start(quiz);
    }

    // ----- opening files -------------------------------------------------------------------------

    /** Loads quiz files (or folders of them) and starts a quiz with all of their questions. */
    void openFiles(List<Path> paths) {
        List<Path> files = expand(paths);
        if (files.isEmpty()) {
            JOptionPane.showMessageDialog(this, "There are no .json files to open.", "Open Quiz",
                    JOptionPane.WARNING_MESSAGE);
            return;
        }
        if (screen.equals(QUIZ) && quizPanel.inProgress()
                && !Ui.confirm(this, "Open Quiz", "Start a new quiz? Your answers so far will be lost.", "Open")) {
            return;
        }
        Path folder = files.get(0).toAbsolutePath().getParent();
        if (folder != null) {
            settings.lastFolder = folder.toString();
            settings.save();
        }

        List<QuizFile> loaded = files.stream().map(QuizFile::read).toList();
        List<String> details = new ArrayList<>();
        for (QuizFile f : loaded) {
            if (f.error() != null) {
                details.add(f.name() + ": " + f.error());
            }
            for (String problem : f.problems()) {
                details.add(f.name() + ", " + problem);
            }
        }
        Quiz next = Quiz.of(loaded);
        if (next.questions().isEmpty()) {
            Ui.showDetails(this, "Couldn't Start the Quiz",
                    "There are no usable questions" + (files.size() == 1 ? " in this file." : " in these files."),
                    details.isEmpty() ? List.of("No questions were found.") : details, JOptionPane.ERROR_MESSAGE);
            return;
        }
        if (!details.isEmpty()) {
            Ui.showDetails(this, "Some Questions Were Skipped",
                    "Starting with " + Ui.plural(next.questions().size(), "question") + ". These were skipped:",
                    details, JOptionPane.WARNING_MESSAGE);
        }
        start(next);
    }

    private static List<Path> expand(List<Path> paths) {
        Set<Path> out = new LinkedHashSet<>();
        for (Path p : paths) {
            if (Files.isDirectory(p)) {
                out.addAll(Ui.jsonFiles(p));
            } else {
                out.add(p);
            }
        }
        return new ArrayList<>(out);
    }

    private void chooseFiles() {
        Path start = existingFolder(settings.lastFolder);
        List<Path> chosen = Ui.chooseJsonFiles(this, start != null ? start : libraryFolder());
        if (!chosen.isEmpty()) {
            openFiles(chosen);
        }
    }

    private void chooseLibraryFolder() {
        Path chosen = Ui.chooseFolder(this, "Choose a Folder of Quiz Files", libraryFolder());
        if (chosen != null) {
            settings.libraryFolder = chosen.toString();
            settings.save();
            home.refresh();
        }
    }

    /** The folder listed on the start screen: the chosen one, else "quizzes" next to the app. */
    Path libraryFolder() {
        Path chosen = existingFolder(settings.libraryFolder);
        if (chosen != null) {
            return chosen;
        }
        Path appFolder = QuizApp.appFolder();
        if (appFolder != null && Files.isDirectory(appFolder.resolve("quizzes"))) {
            return appFolder.resolve("quizzes");
        }
        Path here = Path.of("quizzes").toAbsolutePath();
        return Files.isDirectory(here) ? here : null;
    }

    private static Path existingFolder(String path) {
        if (path == null) {
            return null;
        }
        try {
            Path p = Path.of(path);
            return Files.isDirectory(p) ? p : null;
        } catch (RuntimeException e) {
            return null;
        }
    }

    // ----- menus ---------------------------------------------------------------------------------

    private JMenuBar menus() {
        int mask = Ui.menuMask();
        JMenuBar bar = new JMenuBar();

        JMenu file = new JMenu("File");
        file.add(item(openAction, KeyStroke.getKeyStroke(KeyEvent.VK_O, mask)));
        file.add(item(folderAction, null));
        file.addSeparator();
        file.add(item(homeAction, null));
        if (!Ui.isMac()) {
            file.addSeparator();
            file.add(item(Ui.action("Exit",
                    () -> dispatchEvent(new WindowEvent(this, WindowEvent.WINDOW_CLOSING))), null));
        }
        bar.add(file);

        JMenu quizMenu = new JMenu("Quiz");
        quizMenu.add(item(quizPanel.hintAction,
                KeyStroke.getKeyStroke(KeyEvent.VK_H, mask | InputEvent.SHIFT_DOWN_MASK)));
        quizMenu.add(item(quizPanel.revealAction, null));
        quizMenu.addSeparator();
        quizMenu.add(item(restartAction, KeyStroke.getKeyStroke(KeyEvent.VK_R, mask)));
        quizMenu.add(item(quizPanel.endAction, null));
        bar.add(quizMenu);

        JMenu help = new JMenu("Help");
        help.add(item(Ui.action("Question File Format",
                () -> Ui.showText(this, "Question File Format", Help.FORMAT)), null));
        help.add(item(Ui.action("Keyboard Shortcuts",
                () -> Ui.showText(this, "Keyboard Shortcuts", Help.shortcuts())), null));
        bar.add(help);
        return bar;
    }

    private static JMenuItem item(Action action, KeyStroke accelerator) {
        JMenuItem item = new JMenuItem(action);
        item.setAccelerator(accelerator);
        return item;
    }

    /** Accepts .json files (or folders) dropped anywhere on the window. */
    private final class FileDrop extends TransferHandler {
        @Override
        public boolean canImport(TransferSupport support) {
            if (!support.isDataFlavorSupported(DataFlavor.javaFileListFlavor)) {
                return false;
            }
            if (support.isDrop() && (support.getSourceDropActions() & COPY) == COPY) {
                support.setDropAction(COPY);
            }
            return true;
        }

        @Override
        public boolean importData(TransferSupport support) {
            if (!canImport(support)) {
                return false;
            }
            try {
                List<?> dropped = (List<?>) support.getTransferable().getTransferData(DataFlavor.javaFileListFlavor);
                List<Path> paths = dropped.stream()
                        .filter(File.class::isInstance)
                        .map(f -> ((File) f).toPath())
                        .toList();
                // Open after the drop finishes so dialogs don't block the drag.
                SwingUtilities.invokeLater(() -> openFiles(paths));
                return !paths.isEmpty();
            } catch (UnsupportedFlavorException | IOException | ClassCastException e) {
                return false;
            }
        }
    }
}
