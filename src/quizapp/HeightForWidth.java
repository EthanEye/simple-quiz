package quizapp;

import java.awt.Component;

/** A component whose height depends on the width it gets, such as wrapped text. */
interface HeightForWidth {

    int heightForWidth(int width);

    /** The height {@code c} needs at {@code width}, falling back to its preferred height. */
    static int of(Component c, int width) {
        return c instanceof HeightForWidth h ? h.heightForWidth(width) : c.getPreferredSize().height;
    }
}
