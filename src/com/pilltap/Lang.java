package com.pilltap;

import android.content.Context;

/** Russian or English, as the system or the user says. */
final class Lang {
    static boolean english(Context c) {
        String v = Actions.prefs(c).getString("lang", "auto");
        return v.equals("auto") ? !c.getResources().getConfiguration().getLocales().get(0).getLanguage().equals("ru") : v.equals("en");
    }
    static String t(Context c, String ru, String en) { return english(c) ? en : ru; }
}
