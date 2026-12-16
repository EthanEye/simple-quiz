package quizapp;

import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Insets;
import java.awt.LayoutManager;
import javax.swing.JPanel;

/**
 * Stacks its children vertically. Every child gets the full width (optionally capped and
 * centered) and exactly the height it needs at that width, so wrapped text always fits.
 */
class Column extends JPanel implements HeightForWidth {

    private final int gap;
    private int maxContentWidth = Integer.MAX_VALUE;
    private boolean centerVertically;

    Column(int gap) {
        this.gap = gap;
        setOpaque(false);
        setLayout(new ColumnLayout());
    }

    /** Caps how wide the children get; extra space is split evenly on both sides. */
    Column maxContentWidth(int width) {
        maxContentWidth = width;
        return this;
    }

    /** When there's spare height, moves the children down to sit a little above center. */
    Column centerVertically(boolean center) {
        centerVertically = center;
        return this;
    }

    private int contentWidth(int width) {
        Insets in = getInsets();
        return Math.max(0, Math.min(width - in.left - in.right, maxContentWidth));
    }

    @Override
    public int heightForWidth(int width) {
        Insets in = getInsets();
        int w = contentWidth(width);
        int height = 0;
        boolean first = true;
        for (Component c : getComponents()) {
            if (!c.isVisible()) {
                continue;
            }
            if (!first) {
                height += gap;
            }
            first = false;
            height += HeightForWidth.of(c, w);
        }
        return in.top + height + in.bottom;
    }

    private final class ColumnLayout implements LayoutManager {
        @Override
        public void addLayoutComponent(String name, Component comp) {
        }

        @Override
        public void removeLayoutComponent(Component comp) {
        }

        @Override
        public Dimension preferredLayoutSize(Container parent) {
            Insets in = getInsets();
            int width = getWidth() > 0 ? getWidth() : Math.min(maxContentWidth, 640) + in.left + in.right;
            return new Dimension(width, heightForWidth(width));
        }

        @Override
        public Dimension minimumLayoutSize(Container parent) {
            return new Dimension(0, 0);
        }

        @Override
        public void layoutContainer(Container parent) {
            Insets in = getInsets();
            int available = getWidth() - in.left - in.right;
            int w = contentWidth(getWidth());
            int x = in.left + Math.max(0, (available - w) / 2);
            int y = in.top;
            if (centerVertically) {
                int spare = getHeight() - heightForWidth(getWidth());
                if (spare > 0) {
                    y += spare * 2 / 5;
                }
            }
            for (Component c : getComponents()) {
                if (!c.isVisible()) {
                    continue;
                }
                int h = HeightForWidth.of(c, w);
                c.setBounds(x, y, w, h);
                y += h + gap;
            }
        }
    }
}
