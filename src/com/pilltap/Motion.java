package com.pilltap;

import android.animation.*;
import android.view.*;
import android.view.animation.*;
import java.util.*;

/** How the panel comes and goes. */
final class Motion {
    static final Map<String, String[]> KINDS = new LinkedHashMap<>();
    static {
        KINDS.put("slide", new String[]{"Выезд снизу", "Slide up"});
        KINDS.put("spring", new String[]{"Пружина", "Spring"});
        KINDS.put("grow", new String[]{"Рост от полоски", "Grow from the pill"});
        KINDS.put("unfold", new String[]{"Раскрытие", "Unfold"});
        KINDS.put("cascade", new String[]{"Плитки по очереди", "Tiles one by one"});
        KINDS.put("fade", new String[]{"Проявление", "Fade in"});
        KINDS.put("none", new String[]{"Без анимации", "No animation"});
    }
    /** Fast start and a long soft stop; the way out is the opposite. */
    private static final TimeInterpolator IN = new PathInterpolator(.05f, .7f, .1f, 1), OUT = new PathInterpolator(.3f, 0, .8f, .15f);
    /** One visible overshoot, then rest. */
    private static final TimeInterpolator SPRING = t -> (float) (1 - Math.exp(-6.5 * t) * Math.cos(9.5 * t));

    /** Milliseconds; speed is in percent, 100 is usual. */
    static long time(Look k, boolean in) {
        int base = !in ? 220 : k.motion.equals("spring") ? 620 : k.motion.equals("cascade") ? 420 : k.motion.equals("fade") ? 260 : 380;
        return base * 100L / k.speed;
    }
    private static boolean off(Look k) { return k.motion.equals("none") || !ValueAnimator.areAnimatorsEnabled(); }

    /** @param below how far the panel has to travel to leave the screen */
    static void in(Panel p, Look k, float below) {
        stop(p); if (off(k)) return; long ms = time(k, true); start(p, k.motion, below);
        ViewPropertyAnimator a = p.animate().translationY(0).scaleX(1).scaleY(1).alpha(1).setStartDelay(0).setDuration(ms).setInterpolator(k.motion.equals("spring") ? SPRING : IN);
        if (k.motion.equals("cascade")) {
            float d = p.getResources().getDisplayMetrics().density; List<View> all = parts(p);
            for (int i = 0; i < all.size(); i++) { View v = all.get(i); v.setAlpha(0); v.setTranslationY(28 * d); v.animate().alpha(1).translationY(0).setStartDelay((long) (ms * .12 + ms * .5 * i / all.size())).setDuration(ms * 7 / 10).setInterpolator(IN); }
        }
        a.start();
    }
    /** From wherever the panel is now: it may already be pulled down by a finger. */
    static void out(Panel p, Look k, float below, boolean pulled, Runnable end) {
        p.animate().cancel(); if (off(k) && !pulled) { end.run(); return; }
        ViewPropertyAnimator a = p.animate().setStartDelay(0).setDuration(time(k, false)).setInterpolator(pulled ? new DecelerateInterpolator() : OUT);
        String m = pulled || k.motion.equals("spring") || k.motion.equals("cascade") ? "slide" : k.motion;
        switch (m) {
            case "grow": a.scaleX(.4f).scaleY(.4f).alpha(0); break;
            case "unfold": a.scaleX(.35f).scaleY(.04f).alpha(0); break;
            case "fade": a.alpha(0); break;
            default: a.translationY(below);
        }
        a.withEndAction(end).start();
    }
    static void back(Panel p) { p.animate().translationY(0).setStartDelay(0).setDuration(260).setInterpolator(IN).start(); }

    private static void start(Panel p, String m, float below) {
        p.setPivotX(p.getWidth() / 2f); p.setPivotY(p.getHeight());
        switch (m) {
            case "grow": p.setScaleX(.4f); p.setScaleY(.4f); p.setAlpha(0); break;
            case "unfold": p.setScaleX(.35f); p.setScaleY(.04f); break;
            case "fade": p.setAlpha(0); break;
            default: p.setTranslationY(below);
        }
    }
    static void stop(Panel p) {
        p.animate().cancel(); p.setTranslationY(0); p.setScaleX(1); p.setScaleY(1); p.setAlpha(1);
        for (View v : parts(p)) { v.animate().cancel(); v.setAlpha(1); v.setTranslationY(0); }
    }
    private static List<View> parts(Panel p) { List<View> r = new ArrayList<>(); for (int i = 0; i < p.grid.getChildCount(); i++) r.add(p.grid.getChildAt(i)); return r; }
}
