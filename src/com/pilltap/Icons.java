package com.pilltap;

import com.miui.voiceassist.R;
import java.util.*;

/** Sets of pictures for the tiles. The first one, thin lines by Tabler, is kept in Actions. */
final class Icons {
    /** Id, Russian name, English name. */
    static final String[][] SETS = {{"line", "Линии", "Lines"}, {"thin", "Тонкие", "Thin"}, {"duo", "Двухцветные", "Two-tone"}, {"solid", "Залитые", "Solid"}};
    private static final Map<String, int[]> more = new HashMap<>();
    private static void put(String id, int thin, int duo, int solid) { more.put(id, new int[]{thin, duo, solid}); }
    static {
        put("assist", R.drawable.thin_assist, R.drawable.duo_assist, R.drawable.solid_assist);
        put("autobright", R.drawable.thin_autobright, R.drawable.duo_autobright, R.drawable.solid_autobright);
        put("back", R.drawable.thin_back, R.drawable.duo_back, R.drawable.solid_back);
        put("bt", R.drawable.thin_bt, R.drawable.duo_bt, R.drawable.solid_bt);
        put("camera", R.drawable.thin_camera, R.drawable.duo_camera, R.drawable.solid_camera);
        put("clear", R.drawable.thin_clear, R.drawable.duo_clear, R.drawable.solid_clear);
        put("dnd", R.drawable.thin_dnd, R.drawable.duo_dnd, R.drawable.solid_dnd);
        put("home", R.drawable.thin_home, R.drawable.duo_home, R.drawable.solid_home);
        put("info", R.drawable.thin_info, R.drawable.duo_info, R.drawable.solid_info);
        put("keyboard", R.drawable.thin_keyboard, R.drawable.duo_keyboard, R.drawable.solid_keyboard);
        put("last", R.drawable.thin_last, R.drawable.duo_last, R.drawable.solid_last);
        put("lock", R.drawable.thin_lock, R.drawable.duo_lock, R.drawable.solid_lock);
        put("menu", R.drawable.thin_menu, R.drawable.duo_menu, R.drawable.solid_menu);
        put("net", R.drawable.thin_net, R.drawable.duo_net, R.drawable.solid_net);
        put("next", R.drawable.thin_next, R.drawable.duo_next, R.drawable.solid_next);
        put("play", R.drawable.thin_play, R.drawable.duo_play, R.drawable.solid_play);
        put("prev", R.drawable.thin_prev, R.drawable.duo_prev, R.drawable.solid_prev);
        put("qs", R.drawable.thin_qs, R.drawable.duo_qs, R.drawable.solid_qs);
        put("rotate", R.drawable.thin_rotate, R.drawable.duo_rotate, R.drawable.solid_rotate);
        put("shade", R.drawable.thin_shade, R.drawable.duo_shade, R.drawable.solid_shade);
        put("silent", R.drawable.thin_silent, R.drawable.duo_silent, R.drawable.solid_silent);
        put("timer", R.drawable.thin_timer, R.drawable.duo_timer, R.drawable.solid_timer);
        put("tempus", R.drawable.thin_timer, R.drawable.duo_timer, R.drawable.solid_timer); // shown only if the icon of Tempus itself cannot be read
        put("monitor", R.drawable.thin_monitor, R.drawable.duo_monitor, R.drawable.solid_monitor);
        put("volume", R.drawable.thin_volume, R.drawable.duo_volume, R.drawable.solid_volume);
    }
    /** Buttons beside the sliders and in the player; they are not actions, so the first set is here too. */
    private static final Map<String, Integer> lines = new HashMap<>();
    static {
        lines.put("x_sun", R.drawable.ic_x_sun); put("x_sun", R.drawable.thin_x_sun, R.drawable.duo_x_sun, R.drawable.solid_x_sun);
        lines.put("x_dark", R.drawable.ic_x_dark); put("x_dark", R.drawable.thin_x_dark, R.drawable.duo_x_dark, R.drawable.solid_x_dark);
        lines.put("x_read", R.drawable.ic_x_read); put("x_read", R.drawable.thin_x_read, R.drawable.duo_x_read, R.drawable.solid_x_read);
        lines.put("x_go", R.drawable.ic_x_go); put("x_go", R.drawable.thin_x_go, R.drawable.duo_x_go, R.drawable.solid_x_go);
        lines.put("x_pause", R.drawable.ic_player_pause); put("x_pause", R.drawable.thin_x_pause, R.drawable.duo_x_pause, R.drawable.solid_x_pause);
    }
    static boolean known(String set) { for (String[] s : SETS) if (s[0].equals(set)) return true; return false; }
    static int of(String set, String id) {
        int[] m = more.get(id); int n = set.equals("thin") ? 0 : set.equals("duo") ? 1 : set.equals("solid") ? 2 : -1;
        if (n < 0 && lines.containsKey(id)) return lines.get(id);
        return n < 0 || m == null ? Actions.ALL.get(id).icon : m[n];
    }
}
