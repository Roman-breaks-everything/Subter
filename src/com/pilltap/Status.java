package com.pilltap;

import android.content.Context;
import android.os.PowerManager;
import android.os.SystemClock;
import java.io.*;
import java.util.ArrayList;
import java.util.List;

/** What an ordinary app may still learn about the processor and the heat. Android closed /proc/stat to apps; what is left differs by phone. */
final class Status {
    private static final String CPU = "/sys/devices/system/cpu/cpu";
    private static long idleAt = -1, stampAt; private static int coresAt;

    /** Share of time the cores were busy since the last call, 0..1, from how long each core slept. -1 on the first call and where the phone keeps it. */
    static float load() {
        long idle = 0; int cores = 0;
        for (int i = 0; i < 16; i++) {
            long one = 0; boolean any = false;
            for (int s = 0; s < 8; s++) { long t = number(CPU + i + "/cpuidle/state" + s + "/time"); if (t < 0) break; one += t; any = true; } // microseconds
            if (any) { idle += one; cores++; } else if (i == 0) break;
        }
        long now = SystemClock.uptimeMillis(), was = idleAt, then = stampAt; int before = coresAt; idleAt = cores == 0 ? -1 : idle; stampAt = now; coresAt = cores;
        if (cores == 0 || was < 0 || before != cores || now - then < 200) return -1;
        return Math.max(0, Math.min(1, 1 - (idle - was) / 1000f / ((now - then) * cores)));
    }
    /** The phone tells how long its cores sleep, so a load will come with the next look. */
    static boolean counting() { return coresAt > 0; }
    /** A rough stand-in for the load where the sleep times are closed: how far the cores are from their lowest speed, 0..1, or -1. */
    static float pace() {
        float sum = 0; int n = 0;
        for (int i = 0; i < 16; i++) {
            long f = number(CPU + i + "/cpufreq/scaling_cur_freq"), lo = number(CPU + i + "/cpufreq/cpuinfo_min_freq"), hi = number(CPU + i + "/cpufreq/cpuinfo_max_freq");
            if (f < 0) { if (i == 0) return -1; continue; }
            if (f >= 100000 && hi > lo && lo > 0) { sum += Math.max(0, Math.min(1, (f - lo) / (float) (hi - lo))); n++; } // kHz; an emulator answers with a stub of 1
        }
        return n == 0 ? -1 : sum / n;
    }
    private static List<String> zones;
    /** The hottest processor sensor in degrees, or NaN where the phone keeps its sensors from apps. */
    static float heat() {
        if (zones == null) {
            zones = new ArrayList<>();
            for (int i = 0; i < 200; i++) {
                String type = line("/sys/class/thermal/thermal_zone" + i + "/type"); if (type == null) { if (i > 3) break; continue; }
                if (processor(type)) zones.add("/sys/class/thermal/thermal_zone" + i + "/temp");
            }
        }
        float top = Float.NaN;
        for (String z : zones) { long t = number(z); float d = t > 1000 ? t / 1000f : t; if (d > 0 && d < 130 && !(d <= top)) top = d; }
        return top;
    }
    /** Sensors on the cores are named cpu-1-0-0, cpuss-2, cpu0-thermal, mtktscpu; cpu_therm is a sensor on the board next to the chip. */
    static boolean processor(String type) { String t = type.toLowerCase(java.util.Locale.ROOT); return t.contains("cpu") && !t.endsWith("_therm"); }

    private static String line(String file) { try (BufferedReader r = new BufferedReader(new FileReader(file))) { return r.readLine(); } catch (IOException | RuntimeException e) { return null; } }
    private static long number(String file) { String s = line(file); try { return s == null ? -1 : Long.parseLong(s.trim()); } catch (NumberFormatException e) { return -1; } }
    /** The system itself says the phone is hot enough to slow down. */
    static boolean hot(Context c) {
        try { return c.getSystemService(PowerManager.class).getCurrentThermalStatus() >= PowerManager.THERMAL_STATUS_MODERATE; } catch (RuntimeException e) { return false; }
    }
}
