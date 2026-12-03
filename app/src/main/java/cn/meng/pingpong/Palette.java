package cn.meng.pingpong;

import android.content.Context;
import android.graphics.Color;
import android.os.Build;
import java.util.Arrays;

/** Material 3 color roles. Android 12+ supplies wallpaper-derived tonal palettes. */
final class Palette {
    static final int DYNAMIC = 0, MINT = 1, RED_BLUE = 2, ORANGE_PURPLE = 3, BLUE_GOLD = 4;
    static final String[] NAMES = {"动态配色", "薄荷绿", "红蓝对决", "橙紫碰撞", "蓝金经典"};
    final int background, surface, surfaceHigh, text, muted, line, primary, primaryContainer,
            onPrimaryContainer, secondaryContainer, onSecondaryContainer, onPrimary, error;
    final boolean dark;
    private final int[] roles;

    Palette(Context context, boolean dark, int scheme) {
        this.dark = dark;
        int[] colors = null;
        if (scheme == DYNAMIC && Build.VERSION.SDK_INT >= 31) {
            try { colors = dynamic(context, dark); }
            catch (android.content.res.Resources.NotFoundException ignored) { /* Vendor fallback. */ }
        }
        if (colors == null) colors = fixed(dark, scheme);
        roles = colors;
        background = colors[0]; surface = colors[1]; surfaceHigh = colors[2];
        text = colors[3]; muted = colors[4]; line = colors[5]; primary = colors[6];
        primaryContainer = colors[7]; onPrimaryContainer = colors[8];
        secondaryContainer = colors[9]; onSecondaryContainer = colors[10];
        onPrimary = colors[11]; error = colors[12];
    }

    boolean sameColors(Palette other) { return dark == other.dark && Arrays.equals(roles, other.roles); }

    private static int[] dynamic(Context context, boolean dark) {
        return new int[]{
                color(context, dark ? android.R.color.system_neutral1_900 : android.R.color.system_neutral1_10),
                dark ? mix(color(context, android.R.color.system_neutral1_900), color(context, android.R.color.system_neutral1_800), .25f)
                        : color(context, android.R.color.system_neutral1_50),
                color(context, dark ? android.R.color.system_neutral1_800 : android.R.color.system_neutral1_100),
                color(context, dark ? android.R.color.system_neutral1_100 : android.R.color.system_neutral1_900),
                color(context, dark ? android.R.color.system_neutral2_200 : android.R.color.system_neutral2_700),
                color(context, dark ? android.R.color.system_neutral2_700 : android.R.color.system_neutral2_200),
                color(context, dark ? android.R.color.system_accent1_200 : android.R.color.system_accent1_600),
                color(context, dark ? android.R.color.system_accent1_700 : android.R.color.system_accent1_100),
                color(context, dark ? android.R.color.system_accent1_100 : android.R.color.system_accent1_900),
                color(context, dark ? android.R.color.system_accent3_700 : android.R.color.system_accent3_100),
                color(context, dark ? android.R.color.system_accent3_100 : android.R.color.system_accent3_900),
                color(context, dark ? android.R.color.system_accent1_800 : android.R.color.system_accent1_0),
                c(dark ? "FFB4AB" : "BA1A1A")
        };
    }

    private static int[] fixed(boolean dark, int scheme) {
        String[] values;
        switch (scheme) {
            case RED_BLUE:
                values = dark ? new String[]{"1A1110", "241918", "352725", "F1DEDB", "D8C2BE", "53433F", "FFB4AB", "73342D", "FFDAD6", "294675", "D6E3FF", "561E18", "FFB4AB"}
                        : new String[]{"FFF8F7", "F8EEEC", "F0E3E0", "241917", "76645F", "D9C3BD", "A13B32", "FFDAD6", "410002", "D6E3FF", "001B3D", "FFFFFF", "BA1A1A"};
                break;
            case ORANGE_PURPLE:
                values = dark ? new String[]{"19120D", "231B15", "342A22", "F0E0D4", "D2C3B8", "51453B", "FFB77B", "6C3908", "FFDCBF", "51356D", "EBDDFF", "4D2600", "FFB4AB"}
                        : new String[]{"FFF8F4", "F7EFE7", "EEE4D9", "251A12", "75665A", "D8C8BA", "8E4E15", "FFDCBF", "301400", "EBDDFF", "281047", "FFFFFF", "BA1A1A"};
                break;
            case BLUE_GOLD:
                values = dark ? new String[]{"10141B", "191E27", "282E38", "E0E2EC", "C0C6D2", "424754", "A9C7FF", "164779", "D6E3FF", "574500", "FFE083", "003062", "FFB4AB"}
                        : new String[]{"F8F9FF", "EDF1FA", "E3E8F2", "191C22", "626B7A", "C3CAD7", "245EA7", "D6E3FF", "001B3D", "FFE083", "261900", "FFFFFF", "BA1A1A"};
                break;
            default:
                values = dark ? new String[]{"101511", "1B211C", "29312A", "E0E5DC", "B5BFB4", "414B42", "A5D4B4", "264E38", "C9EED4", "303D4B", "D4E4F7", "103823", "FFB4AB"}
                        : new String[]{"F7FAF4", "EDF2EA", "E3E9E0", "19211B", "69756B", "D4DDD2", "386A50", "D3EBD9", "193D29", "DFE9F5", "2B4663", "FFFFFF", "9B4141"};
        }
        int[] colors = new int[values.length];
        for (int i = 0; i < values.length; i++) colors[i] = c(values[i]);
        return colors;
    }

    private static int color(Context context, int id) { return context.getColor(id); }
    private static int mix(int a, int b, float amount) {
        return Color.rgb(Math.round(Color.red(a) * (1 - amount) + Color.red(b) * amount),
                Math.round(Color.green(a) * (1 - amount) + Color.green(b) * amount),
                Math.round(Color.blue(a) * (1 - amount) + Color.blue(b) * amount));
    }
    static int c(String hex) { return Color.parseColor("#" + hex); }
}
