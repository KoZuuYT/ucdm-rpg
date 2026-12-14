package kmod.com.ucdmrpg.util;

import java.util.Locale;

/** Números de RPG: 950, 1.2k, 15k, 3.4M, 2B, 7.1T. */
public final class Numbers {
    private static final String[] UNITS = {"", "k", "M", "B", "T", "Qa", "Qi"};

    private Numbers() {
    }

    public static String format(double value) {
        String sign = value < 0 ? "-" : "";
        double v = Math.abs(value);
        int unit = 0;
        // 999.95k vira 1M, não "1000k"
        while (v >= 999.95 && unit < UNITS.length - 1) {
            v /= 1000;
            unit++;
        }
        if (unit == 0) {
            return sign + (long) Math.floor(v + 0.001);
        }
        String text = v >= 100 ? String.format(Locale.ROOT, "%.0f", Math.floor(v))
                : String.format(Locale.ROOT, "%.1f", Math.floor(v * 10 + 0.001) / 10);
        if (text.endsWith(".0")) {
            text = text.substring(0, text.length() - 2);
        }
        return sign + text + UNITS[unit];
    }
}
