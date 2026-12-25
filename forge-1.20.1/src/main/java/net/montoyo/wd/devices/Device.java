package net.montoyo.wd.devices;

/** Devices. Width and height are the size of the web page in browser pixels. */
public enum Device {
    PHONE(360, 640, false),
    TABLET(1024, 640, false),
    LAPTOP(1280, 720, true),
    PC(1600, 900, true),
    TV(1920, 1080, true);

    public final int width;
    public final int height;
    /** True for blocks, false for handheld items. */
    public final boolean placeable;

    Device(int width, int height, boolean placeable) {
        this.width = width;
        this.height = height;
        this.placeable = placeable;
    }
}
