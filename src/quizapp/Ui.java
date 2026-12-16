package quizapp;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.FileDialog;
import java.awt.Font;
import java.awt.Frame;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Toolkit;
import java.awt.event.ActionEvent;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;
import javax.swing.AbstractAction;
import javax.swing.Action;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.ScrollPaneLayout;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

/** Small helpers for building the Swing UI. */
final class Ui {

    private static final String OS = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);

    private Ui() {
    }

    static boolean isMac() {
        return OS.startsWith("mac");
    }

    static boolean isWindows() {
        return OS.contains("win");
    }

    /** Cmd on macOS, Ctrl elsewhere. */
    static int menuMask() {
        return Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx();
    }

    // ----- painting ------------------------------------------------------------------------------

    static void smooth(Graphics2D g2) {
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
    }

    /** Uses the desktop's text antialiasing (ClearType on Windows), or plain antialiasing. */
    static void textQuality(Graphics2D g2) {
        Object hints = Toolkit.getDefaultToolkit().getDesktopProperty("awt.font.desktophints");
        if (hints instanceof Map<?, ?> map) {
            g2.addRenderingHints(map);
        } else {
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        }
    }

    // ----- components ----------------------------------------------------------------------------

    static WrapLabel wrap(String text, float size, int style, Color color) {
        return new WrapLabel(text, Theme.font(size, style), color);
    }

    static JLabel label(String text, float size, int style, Color color) {
        JLabel label = new JLabel(text);
        label.setFont(Theme.font(size, style));
        label.setForeground(color);
        return label;
    }

    /** A small caption above a value, e.g. "CORRECT ANSWER" over the answer. */
    static Column labeled(String caption, String value, Color valueColor) {
        Column c = new Column(3);
        c.add(wrap(caption.toUpperCase(Locale.ROOT), 11f, Font.BOLD, Theme.MUTED));
        c.add(wrap(value, 14.5f, Font.PLAIN, valueColor));
        return c;
    }

    static Component space(int height) {
        return Box.createRigidArea(new java.awt.Dimension(0, height));
    }

    /** Wraps a component with empty space above it, so hiding the wrapper hides the space too. */
    static Column margin(Component c, int top) {
        Column holder = new Column(0);
        holder.setBorder(BorderFactory.createEmptyBorder(top, 0, 0, 0));
        holder.add(c);
        return holder;
    }

    /** Lays components out left to right with 8px gaps; glue pushes the rest to the right. */
    static JPanel row(Component... items) {
        JPanel row = new JPanel();
        row.setOpaque(false);
        row.setLayout(new BoxLayout(row, BoxLayout.X_AXIS));
        boolean hasGlue = false;
        Component previous = null;
        for (Component c : items) {
            boolean glue = isGlue(c);
            if (previous != null && !glue && !isGlue(previous)) {
                row.add(Box.createHorizontalStrut(8));
            }
            row.add(c);
            hasGlue |= glue;
            previous = c;
        }
        if (!hasGlue) {
            row.add(Box.createHorizontalGlue());
        }
        return row;
    }

    private static boolean isGlue(Component c) {
        return c instanceof Box.Filler f && f.getMaximumSize().width >= Short.MAX_VALUE;
    }

    static Action action(String name, Runnable run) {
        return new AbstractAction(name) {
            @Override
            public void actionPerformed(ActionEvent e) {
                run.run();
            }
        };
    }

    /** A button that never takes keyboard focus, so Enter always goes to the main button. */
    static JButton secondaryButton(Action action) {
        JButton button = new JButton(action);
        button.setFocusable(false);
        return button;
    }

    static JButton secondaryButton(String name, Runnable run) {
        return secondaryButton(action(name, run));
    }

    /** A scroll pane without borders that scrolls vertically only. */
    static JScrollPane scroller(JComponent view) {
        JScrollPane sp = new JScrollPane(view,
                JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED, JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        sp.setLayout(new TwoPassScrollPaneLayout());
        sp.setBorder(BorderFactory.createEmptyBorder());
        sp.setViewportBorder(null);
        sp.setBackground(Theme.BACKGROUND);
        sp.getViewport().setBackground(Theme.BACKGROUND);
        sp.getVerticalScrollBar().setUnitIncrement(20);
        return sp;
    }

    /**
     * Wrapped text gets taller as the viewport gets narrower, so the scroll pane's first layout
     * pass can guess wrong about needing a scrollbar. A second pass sees the real width.
     */
    private static final class TwoPassScrollPaneLayout extends ScrollPaneLayout {
        @Override
        public void layoutContainer(Container parent) {
            super.layoutContainer(parent);
            super.layoutContainer(parent);
        }
    }

    static DocumentListener onChange(Runnable run) {
        return new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                run.run();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                run.run();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                run.run();
            }
        };
    }

    // ----- text ----------------------------------------------------------------------------------

    /** "A", "B", ... for the first 26 choices, then numbers. */
    static String keyLabel(int position) {
        return position < 26 ? String.valueOf((char) ('A' + position)) : Integer.toString(position + 1);
    }

    static String plural(int n, String word) {
        return n + " " + word + (n == 1 ? "" : "s");
    }

    // ----- dialogs -------------------------------------------------------------------------------

    static boolean confirm(Component parent, String title, String message, String okLabel) {
        Object[] options = {okLabel, "Cancel"};
        int choice = JOptionPane.showOptionDialog(parent, message, title, JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.QUESTION_MESSAGE, null, options, options[0]);
        return choice == 0;
    }

    /** A message with a scrollable list of details, e.g. problems found in a quiz file. */
    static void showDetails(Component parent, String title, String intro, List<String> details, int type) {
        JTextArea area = new JTextArea(String.join("\n\n", details));
        area.setEditable(false);
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setFont(Theme.font(13f, Font.PLAIN));
        area.setColumns(54);
        area.setRows(Math.min(14, Math.max(3, details.size() * 2)));
        area.setCaretPosition(0);
        JPanel panel = new JPanel(new BorderLayout(0, 10));
        panel.add(new JLabel(intro), BorderLayout.NORTH);
        panel.add(new JScrollPane(area), BorderLayout.CENTER);
        JOptionPane.showMessageDialog(parent, panel, title, type);
    }

    /** A read-only, selectable block of monospaced text in a dialog. */
    static void showText(Component parent, String title, String text) {
        JTextArea area = new JTextArea(text);
        area.setEditable(false);
        area.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 13));
        area.setMargin(new java.awt.Insets(10, 12, 10, 12));
        area.setCaretPosition(0);
        JScrollPane sp = new JScrollPane(area);
        sp.setPreferredSize(new java.awt.Dimension(660, 480));
        JOptionPane.showMessageDialog(parent, sp, title, JOptionPane.PLAIN_MESSAGE);
    }

    // ----- files ---------------------------------------------------------------------------------

    /** The native Open dialog, allowing several .json files to be picked. */
    static List<Path> chooseJsonFiles(Frame owner, Path startFolder) {
        FileDialog dialog = new FileDialog(owner, "Open Quiz Files", FileDialog.LOAD);
        dialog.setMultipleMode(true);
        if (startFolder != null) {
            dialog.setDirectory(startFolder.toString());
        }
        dialog.setFilenameFilter((dir, name) -> name.toLowerCase(Locale.ROOT).endsWith(".json"));
        if (isWindows()) {
            dialog.setFile("*.json"); // Windows ignores FilenameFilter but understands a pattern
        }
        dialog.setVisible(true);
        return Arrays.stream(dialog.getFiles()).map(File::toPath).toList();
    }

    /** A folder picker: the native one on macOS, Swing's elsewhere. Returns null if cancelled. */
    static Path chooseFolder(Frame owner, String title, Path startFolder) {
        if (isMac()) {
            System.setProperty("apple.awt.fileDialogForDirectories", "true");
            try {
                FileDialog dialog = new FileDialog(owner, title, FileDialog.LOAD);
                if (startFolder != null) {
                    dialog.setDirectory(startFolder.toString());
                }
                dialog.setVisible(true);
                return dialog.getFile() == null ? null : Path.of(dialog.getDirectory(), dialog.getFile());
            } finally {
                System.setProperty("apple.awt.fileDialogForDirectories", "false");
            }
        }
        JFileChooser chooser = new JFileChooser(startFolder == null ? null : startFolder.toFile());
        chooser.setDialogTitle(title);
        chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        return chooser.showOpenDialog(owner) == JFileChooser.APPROVE_OPTION
                ? chooser.getSelectedFile().toPath() : null;
    }

    /** The .json files directly inside a folder, sorted by name. */
    static List<Path> jsonFiles(Path folder) {
        try (Stream<Path> files = Files.list(folder)) {
            return files
                    .filter(p -> {
                        String name = p.getFileName().toString();
                        return !name.startsWith(".") && name.toLowerCase(Locale.ROOT).endsWith(".json")
                                && Files.isRegularFile(p);
                    })
                    .sorted(Comparator.comparing(p -> p.getFileName().toString().toLowerCase(Locale.ROOT)))
                    .limit(500)
                    .toList();
        } catch (IOException | RuntimeException e) {
            return List.of();
        }
    }
}
