package quizapp;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.util.ArrayList;
import java.util.List;
import javax.swing.JComponent;

/** Read-only text that word-wraps to whatever width it is given. Honors "\n" line breaks. */
final class WrapLabel extends JComponent implements HeightForWidth {

    /** Extra room so glyphs drawn with slightly different metrics are never clipped. */
    private static final int SAFETY = 2;

    private String text = "";
    private float lineSpacing = 1.3f;
    private int cachedWidth = -1;
    private List<String> cachedLines;

    WrapLabel(String text, Font font, Color color) {
        setFont(font);
        setForeground(color);
        setText(text);
    }

    void setText(String text) {
        this.text = text == null ? "" : text.replace("\r\n", "\n").replace('\r', '\n').replace("\t", "    ");
        cachedLines = null;
        revalidate();
        repaint();
    }

    String getText() {
        return text;
    }

    WrapLabel lineSpacing(float spacing) {
        lineSpacing = spacing;
        revalidate();
        return this;
    }

    @Override
    public void setFont(Font font) {
        super.setFont(font);
        cachedLines = null;
    }

    int lineHeight() {
        FontMetrics fm = getFontMetrics(getFont());
        return Math.round((fm.getAscent() + fm.getDescent()) * lineSpacing);
    }

    @Override
    public int heightForWidth(int width) {
        Insets in = getInsets();
        return lines(width - in.left - in.right).size() * lineHeight() + in.top + in.bottom;
    }

    @Override
    public Dimension getPreferredSize() {
        if (isPreferredSizeSet()) {
            return super.getPreferredSize();
        }
        Insets in = getInsets();
        FontMetrics fm = getFontMetrics(getFont());
        int natural = 0;
        for (String line : text.split("\n", -1)) {
            natural = Math.max(natural, fm.stringWidth(line));
        }
        int width = getWidth() > 0 ? getWidth() : Math.min(natural + SAFETY + in.left + in.right, 560);
        return new Dimension(width, heightForWidth(width));
    }

    @Override
    public Dimension getMinimumSize() {
        return new Dimension(24, lineHeight());
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        try {
            Ui.textQuality(g2);
            g2.setFont(getFont());
            g2.setColor(getForeground());
            FontMetrics fm = getFontMetrics(getFont());
            Insets in = getInsets();
            int lh = lineHeight();
            int y = in.top + (lh - fm.getAscent() - fm.getDescent()) / 2 + fm.getAscent();
            for (String line : lines(getWidth() - in.left - in.right)) {
                g2.drawString(line, in.left, y);
                y += lh;
            }
        } finally {
            g2.dispose();
        }
    }

    private List<String> lines(int width) {
        int w = Math.max(1, width - SAFETY);
        if (cachedLines == null || cachedWidth != w) {
            cachedLines = wrap(text, getFontMetrics(getFont()), w);
            cachedWidth = w;
        }
        return cachedLines;
    }

    /** Greedy word wrap. Words longer than a whole line are broken between characters. */
    static List<String> wrap(String text, FontMetrics fm, int width) {
        List<String> out = new ArrayList<>();
        int space = fm.charWidth(' ');
        for (String paragraph : text.split("\n", -1)) {
            if (fm.stringWidth(paragraph) <= width) {
                out.add(paragraph);
                continue;
            }
            StringBuilder line = new StringBuilder();
            int lineWidth = 0;
            boolean started = false;
            for (String word : paragraph.split(" ", -1)) {
                int wordWidth = fm.stringWidth(word);
                if (started && lineWidth + space + wordWidth <= width) {
                    line.append(' ').append(word);
                    lineWidth += space + wordWidth;
                    continue;
                }
                if (started) {
                    out.add(line.toString());
                    line.setLength(0);
                }
                while (wordWidth > width && word.length() > 1) {
                    int cut = fittingChars(word, fm, width);
                    out.add(word.substring(0, cut));
                    word = word.substring(cut);
                    wordWidth = fm.stringWidth(word);
                }
                line.append(word);
                lineWidth = wordWidth;
                started = true;
            }
            out.add(line.toString());
        }
        return out;
    }

    private static int fittingChars(String word, FontMetrics fm, int width) {
        int n = 1;
        while (n < word.length() && fm.stringWidth(word.substring(0, n + 1)) <= width) {
            n++;
        }
        if (n < word.length() && n > 1 && Character.isHighSurrogate(word.charAt(n - 1))) {
            n--;
        }
        return n;
    }
}
