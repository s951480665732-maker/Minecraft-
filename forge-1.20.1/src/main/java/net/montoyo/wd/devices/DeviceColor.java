package net.montoyo.wd.devices;

import java.util.Locale;

/** Case colors: the 16 dye colors and the animated rainbow. */
public enum DeviceColor {
    RAINBOW(-1),
    WHITE(0xF9FFFE),
    ORANGE(0xF9801D),
    MAGENTA(0xC74EBD),
    LIGHT_BLUE(0x3AB3DA),
    YELLOW(0xFED83D),
    LIME(0x80C71F),
    PINK(0xF38BAA),
    GRAY(0x474F52),
    LIGHT_GRAY(0x9D9D97),
    CYAN(0x169C9C),
    PURPLE(0x8932B8),
    BLUE(0x3C44AA),
    BROWN(0x835432),
    GREEN(0x5E7C16),
    RED(0xB02E26),
    BLACK(0x1D1D21);

    /** RGB of the case, or -1 for the rainbow. */
    public final int rgb;

    DeviceColor(int rgb) {
        this.rgb = rgb;
    }

    /** Registry name of a device in this color, for example red_phone. */
    public String id(Device device) {
        return name().toLowerCase(Locale.ROOT) + "_" + device.name().toLowerCase(Locale.ROOT);
    }
}
