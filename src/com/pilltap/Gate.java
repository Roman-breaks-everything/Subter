package com.pilltap;
/** Entry point from the service the launcher starts. */
public final class Gate {
    public static void doubleTap(android.content.Context c) {
        if (Actions.doubleTap(c).equals("menu") && Menu.hideOpen()) return; // the second time closes it
        Actions.run(c, Actions.doubleTap(c));
    }
}
