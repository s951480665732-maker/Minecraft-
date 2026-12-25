package net.montoyo.wd.devices;

/** Rainbow devices. Width and height are the size of the web page in browser pixels. */
public enum Device {
    PHONE(360, 640),
    TABLET(1024, 640),
    LAPTOP(1280, 720),
    PC(1600, 900),
    TV(1920, 1080);

    public final int width;
    public final int height;

    Device(int width, int height) {
        this.width = width;
        this.height = height;
    }
}
