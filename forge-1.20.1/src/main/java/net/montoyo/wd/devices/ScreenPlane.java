package net.montoyo.wd.devices;

/** Where the screen of a placed device is, in block units. Pure math, no Minecraft classes. */
public final class ScreenPlane {
    private ScreenPlane() {
    }

    /**
     * Corners of the screen as the viewer sees them: top left, bottom left, bottom right, top right.
     *
     * @param quarterTurns 0 = the screen faces north, then clockwise: east, south, west
     * @param fitPage      true to keep the shape of the page inside the screen
     * @param lift         distance in front of the block model, to avoid flickering
     */
    public static float[][] corners(Device device, int quarterTurns, boolean fitPage, float lift) {
        // The screen faces of the block models (north variant), in pixels
        float x0, x1, y0, y1, z;
        switch (device) {
            case LAPTOP -> {
                x0 = 1; x1 = 15; y0 = 1; y1 = 11; z = 12.5F;
            }
            case PC -> {
                x0 = 1; x1 = 15; y0 = 4; y1 = 14; z = 8;
            }
            case TV -> {
                x0 = 0; x1 = 16; y0 = 2; y1 = 12; z = 7;
            }
            default -> throw new IllegalArgumentException("Not a block: " + device);
        }

        // Leave the colored border of the screen texture visible
        float borderX = (x1 - x0) / 16, borderY = (y1 - y0) / 16;
        x0 += borderX; x1 -= borderX; y0 += borderY; y1 -= borderY;

        if (fitPage) {
            float page = (float) device.width / device.height;
            float w = x1 - x0, h = y1 - y0;
            if (w / h > page) {
                x0 += (w - h * page) / 2;
                x1 = x0 + h * page;
            } else {
                y0 += (h - w / page) / 2;
                y1 = y0 + w / page;
            }
        }

        float front = z / 16 - lift;
        // Looking at a north face, the viewer's left is towards +x
        return new float[][]{
                turn(x1 / 16, y1 / 16, front, quarterTurns),
                turn(x1 / 16, y0 / 16, front, quarterTurns),
                turn(x0 / 16, y0 / 16, front, quarterTurns),
                turn(x0 / 16, y1 / 16, front, quarterTurns)
        };
    }

    private static float[] turn(float x, float y, float z, int quarterTurns) {
        return switch (quarterTurns & 3) {
            case 1 -> new float[]{1 - z, y, x};
            case 2 -> new float[]{1 - x, y, 1 - z};
            case 3 -> new float[]{z, y, 1 - x};
            default -> new float[]{x, y, z};
        };
    }
}
