package quizapp;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Shape;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import javax.swing.JComponent;
import javax.swing.SwingUtilities;

/**
 * One answer option: a rounded card with a letter badge and wrapped text. A round badge means
 * "pick one"; a square badge means "select all that apply".
 */
final class ChoiceCard extends JComponent implements HeightForWidth {

    enum State {
        /** Not selected (yet). */
        IDLE,
        /** Selected, not submitted. */
        SELECTED,
        /** Picked, and correct. */
        RIGHT,
        /** Picked, but wrong. */
        WRONG,
        /** Correct, but not picked. */
        MISSED,
        /** Neither picked nor correct. */
        DIMMED
    }

    private static final int PAD_X = 16;
    private static final int PAD_Y = 14;
    private static final int BADGE = 28;
    private static final int GAP = 14;
    private static final int ARC = 16;

    private final String key;
    private final boolean square;
    private final WrapLabel label;
    private State state = State.IDLE;
    private boolean interactive = true;
    private boolean hover;
    private boolean pressed;

    ChoiceCard(String key, String text, boolean square, Runnable onClick) {
        this.key = key;
        this.square = square;
        label = new WrapLabel(text, Theme.font(15f, Font.PLAIN), Theme.TEXT);
        label.lineSpacing(1.28f);
        add(label);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                hover = true;
                repaint();
            }

            @Override
            public void mouseExited(MouseEvent e) {
                hover = false;
                pressed = false;
                repaint();
            }

            @Override
            public void mousePressed(MouseEvent e) {
                pressed = SwingUtilities.isLeftMouseButton(e);
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                boolean fire = pressed && interactive && contains(e.getPoint());
                pressed = false;
                if (fire) {
                    onClick.run();
                }
            }
        });
    }

    State state() {
        return state;
    }

    void setState(State state) {
        this.state = state;
        label.setForeground(state == State.DIMMED ? Theme.MUTED : Theme.TEXT);
        repaint();
    }

    void setInteractive(boolean interactive) {
        this.interactive = interactive;
        setCursor(Cursor.getPredefinedCursor(interactive ? Cursor.HAND_CURSOR : Cursor.DEFAULT_CURSOR));
        repaint();
    }

    // ----- layout --------------------------------------------------------------------------------

    private static int textWidth(int width) {
        return Math.max(1, width - PAD_X - BADGE - GAP - PAD_X);
    }

    /** Offsets that center the badge on the first line of text, whichever is taller. */
    private int textTop() {
        return Math.max(0, (BADGE - label.lineHeight()) / 2);
    }

    private int badgeTop() {
        return Math.max(0, (label.lineHeight() - BADGE) / 2);
    }

    @Override
    public int heightForWidth(int width) {
        int textHeight = label.heightForWidth(textWidth(width));
        return PAD_Y + Math.max(badgeTop() + BADGE, textTop() + textHeight) + PAD_Y;
    }

    @Override
    public Dimension getPreferredSize() {
        int width = getWidth() > 0 ? getWidth() : 480;
        return new Dimension(width, heightForWidth(width));
    }

    @Override
    public void doLayout() {
        int w = textWidth(getWidth());
        label.setBounds(PAD_X + BADGE + GAP, PAD_Y + textTop(), w, label.heightForWidth(w));
    }

    // ----- painting ------------------------------------------------------------------------------

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        try {
            Ui.smooth(g2);
            Color fill;
            Color line;
            Color badgeFill;
            Color badgeLine = null;
            Color mark;
            float stroke = 2f;
            switch (state) {
                case SELECTED -> {
                    fill = Theme.ACCENT_SOFT;
                    line = Theme.ACCENT;
                    badgeFill = Theme.ACCENT;
                    mark = Color.WHITE;
                }
                case RIGHT -> {
                    fill = Theme.GOOD_SOFT;
                    line = Theme.GOOD;
                    badgeFill = Theme.GOOD;
                    mark = Color.WHITE;
                }
                case WRONG -> {
                    fill = Theme.BAD_SOFT;
                    line = Theme.BAD;
                    badgeFill = Theme.BAD;
                    mark = Color.WHITE;
                }
                case MISSED -> {
                    fill = Theme.GOOD_SOFT;
                    line = Theme.GOOD;
                    badgeFill = Color.WHITE;
                    badgeLine = Theme.GOOD;
                    mark = Theme.GOOD;
                }
                case DIMMED -> {
                    fill = Theme.SURFACE;
                    line = Theme.LINE;
                    badgeFill = Theme.BADGE;
                    mark = Theme.FAINT;
                    stroke = 1.2f;
                }
                default -> {
                    boolean lit = hover && interactive;
                    fill = lit ? Theme.SURFACE_HOVER : Theme.SURFACE;
                    line = lit ? Theme.LINE_STRONG : Theme.LINE;
                    badgeFill = Theme.BADGE;
                    mark = Theme.MUTED;
                    stroke = 1.2f;
                }
            }

            float half = stroke / 2f;
            Shape card = new RoundRectangle2D.Float(half, half, getWidth() - stroke, getHeight() - stroke, ARC, ARC);
            g2.setColor(fill);
            g2.fill(card);
            g2.setColor(line);
            g2.setStroke(new BasicStroke(stroke));
            g2.draw(card);

            float bx = PAD_X;
            float by = PAD_Y + badgeTop();
            Shape badge = square
                    ? new RoundRectangle2D.Float(bx, by, BADGE, BADGE, 9, 9)
                    : new Ellipse2D.Float(bx, by, BADGE, BADGE);
            g2.setColor(badgeFill);
            g2.fill(badge);
            if (badgeLine != null) {
                g2.setColor(badgeLine);
                g2.setStroke(new BasicStroke(1.6f));
                g2.draw(badge);
            }

            g2.setColor(mark);
            if (state == State.RIGHT || state == State.MISSED) {
                drawCheck(g2, bx, by);
            } else if (state == State.WRONG) {
                drawCross(g2, bx, by);
            } else {
                drawKey(g2, bx, by);
            }
        } finally {
            g2.dispose();
        }
    }

    private void drawKey(Graphics2D g2, float bx, float by) {
        Ui.textQuality(g2);
        g2.setFont(Theme.font(key.length() > 1 ? 11.5f : 13f, Font.BOLD));
        FontMetrics fm = g2.getFontMetrics();
        float x = bx + (BADGE - fm.stringWidth(key)) / 2f;
        float y = by + (BADGE - fm.getAscent() - fm.getDescent()) / 2f + fm.getAscent();
        g2.drawString(key, x, y);
    }

    private static void drawCheck(Graphics2D g2, float bx, float by) {
        Path2D check = new Path2D.Float();
        check.moveTo(bx + BADGE * 0.29f, by + BADGE * 0.52f);
        check.lineTo(bx + BADGE * 0.44f, by + BADGE * 0.67f);
        check.lineTo(bx + BADGE * 0.72f, by + BADGE * 0.36f);
        g2.setStroke(new BasicStroke(2.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2.draw(check);
    }

    private static void drawCross(Graphics2D g2, float bx, float by) {
        float a = BADGE * 0.35f;
        float b = BADGE * 0.65f;
        g2.setStroke(new BasicStroke(2.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2.draw(new Line2D.Float(bx + a, by + a, bx + b, by + b));
        g2.draw(new Line2D.Float(bx + b, by + a, bx + a, by + b));
    }
}
