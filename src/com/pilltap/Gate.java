package com.pilltap;
/** Entry point from the service the launcher starts. */
public final class Gate {
    /** The report shows which gestures of the system reach the app. */
    public static void called(android.content.Intent i) {
        if (i != null) Report.note("system call: key " + i.getStringExtra("voice_assist_start_from_key") + ", type " + i.getStringExtra("triggerType"));
    }
    public static void doubleTap(android.content.Context c) {
        if (Actions.doubleTap(c).equals("menu") && Menu.hideOpen()) return; // the second time closes it
        Actions.run(c, Actions.doubleTap(c));
    }
}
