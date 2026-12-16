package quizapp;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Font;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JPanel;

/** The start screen: open quiz files, pick one from the quizzes folder, and set options. */
final class HomePanel extends JPanel {

    private final MainWindow app;
    private final Column library = new Column(10);
    private final WrapLabel folderNote = Ui.wrap("", 12.5f, Font.PLAIN, Theme.MUTED);
    private final JButton openButton;

    HomePanel(MainWindow app, Settings settings) {
        super(new BorderLayout());
        this.app = app;
        setBackground(Theme.BACKGROUND);

        ScrollColumn content = new ScrollColumn(0);
        content.maxContentWidth(640).centerVertically(true);
        content.setBorder(BorderFactory.createEmptyBorder(44, 32, 44, 32));

        content.add(Ui.wrap("Quiz", 34f, Font.BOLD, Theme.TEXT));
        content.add(Ui.space(8));
        content.add(Ui.wrap("Study from JSON question files. Questions can be multiple choice or typed "
                + "answers, with optional hints, and every answer is marked right or wrong as you go.",
                15f, Font.PLAIN, Theme.MUTED).lineSpacing(1.35f));
        content.add(Ui.space(22));

        openButton = new JButton(app.openAction);
        content.add(Ui.row(openButton,
                Ui.label("or drop .json files anywhere on this window", 13f, Font.PLAIN, Theme.MUTED)));
        content.add(Ui.space(36));

        content.add(Ui.row(Ui.label("Your quizzes", 17f, Font.BOLD, Theme.TEXT),
                Box.createHorizontalGlue(),
                Ui.secondaryButton("Reload", this::refresh),
                Ui.secondaryButton(app.folderAction)));
        content.add(Ui.space(4));
        content.add(folderNote);
        content.add(Ui.space(12));
        content.add(library);
        content.add(Ui.space(36));

        content.add(Ui.label("Options", 17f, Font.BOLD, Theme.TEXT));
        content.add(Ui.space(6));
        content.add(Ui.row(option("Shuffle question order", settings.shuffleQuestions,
                on -> settings.shuffleQuestions = on, settings)));
        content.add(Ui.row(option("Shuffle answer choices", settings.shuffleChoices,
                on -> settings.shuffleChoices = on, settings)));
        content.add(Ui.row(option("Accept small typos in typed answers", settings.allowTypos,
                on -> settings.allowTypos = on, settings)));

        add(Ui.scroller(content), BorderLayout.CENTER);
    }

    JButton openButton() {
        return openButton;
    }

    private static JCheckBox option(String text, boolean value, Consumer<Boolean> set, Settings settings) {
        JCheckBox box = new JCheckBox(text, value);
        box.setOpaque(false);
        box.setFont(Theme.font(14f, Font.PLAIN));
        box.setForeground(Theme.TEXT);
        box.addActionListener(e -> {
            set.accept(box.isSelected());
            settings.save();
        });
        return box;
    }

    /** Re-reads the quizzes folder and lists its files. */
    void refresh() {
        library.removeAll();
        Path folder = app.libraryFolder();
        if (folder == null) {
            folderNote.setText("Choose a folder of .json quiz files and they'll be listed here.");
        } else {
            folderNote.setText(folder.toString());
            List<Path> files = Ui.jsonFiles(folder);
            if (files.isEmpty()) {
                RoundBox empty = new RoundBox(4, 16, 18, null, Theme.LINE_STRONG).dashed(true);
                empty.add(Ui.wrap("No .json files in this folder yet.", 14f, Font.PLAIN, Theme.MUTED));
                library.add(empty);
            }
            for (Path file : files) {
                library.add(entry(QuizFile.read(file)));
            }
        }
        library.revalidate();
        library.repaint();
    }

    private Component entry(QuizFile file) {
        RoundBox box = new RoundBox(4, 14, 18, Theme.SURFACE, Theme.LINE);
        box.clickable(() -> app.openFiles(List.of(file.path())), Theme.SURFACE_HOVER, Theme.ACCENT);
        if (file.error() != null) {
            box.add(Ui.wrap(file.name(), 15.5f, Font.BOLD, Theme.TEXT));
            box.add(Ui.wrap("Can't open: " + file.error(), 13f, Font.PLAIN, Theme.BAD));
            return box;
        }
        box.add(Ui.wrap(file.title(), 15.5f, Font.BOLD, Theme.TEXT));
        String meta = Ui.plural(file.questions().size(), "question") + "   ·   " + file.name();
        if (!file.problems().isEmpty()) {
            meta += "   ·   " + Ui.plural(file.problems().size(), "problem");
        }
        box.add(Ui.wrap(meta, 13f, Font.PLAIN, file.problems().isEmpty() ? Theme.MUTED : Theme.HINT));
        if (file.description() != null) {
            box.add(Ui.wrap(file.description(), 13.5f, Font.PLAIN, Theme.TEXT));
        }
        return box;
    }
}
