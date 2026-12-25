package net.montoyo.wd.client.devices;

import com.cinemamod.mcef.MCEFBrowser;
import net.minecraftforge.fml.loading.FMLPaths;
import net.montoyo.wd.WebDisplays;
import net.montoyo.wd.devices.Device;
import net.montoyo.wd.devices.Urls;
import net.montoyo.wd.utilities.browser.WDBrowser;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.world.level.storage.LevelResource;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;

/**
 * Keeps device browsers alive between openings and remembers the last page.
 * Keys with '@' belong to placed blocks, the others to handheld items.
 */
public final class DeviceSessions {
    /** A running browser and the name it is saved under. */
    private record Open(MCEFBrowser browser, String store) {
    }

    private static final Map<String, Open> BROWSERS = new LinkedHashMap<>();
    private static final String OFF = "off:";
    private static Properties saved;

    private DeviceSessions() {
    }

    private static Path file() {
        return FMLPaths.CONFIGDIR.get().resolve("webdisplays-devices.properties");
    }

    private static Properties saved() {
        if (saved == null) {
            saved = new Properties();
            if (Files.exists(file())) {
                try (Reader in = Files.newBufferedReader(file(), StandardCharsets.UTF_8)) {
                    saved.load(in);
                } catch (IOException | IllegalArgumentException e) {
                    System.err.println("[webdisplays-devices] Could not read saved pages: " + e);
                }
            }
        }
        return saved;
    }

    private static void write() {
        try (Writer out = Files.newBufferedWriter(file(), StandardCharsets.UTF_8)) {
            saved().store(out, "WebDisplays devices");
        } catch (IOException e) {
            System.err.println("[webdisplays-devices] Could not save pages: " + e);
        }
    }

    public static boolean isBlock(String key) {
        return key.indexOf('@') >= 0;
    }

    /** Two worlds can have a device at the same place, so block pages are saved per world. */
    private static String worldPrefix() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.getSingleplayerServer() != null)
            return mc.getSingleplayerServer().getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize() + "|";
        ServerData server = mc.getCurrentServer();
        return (server == null ? "" : server.ip) + "|";
    }

    /** Only call once MCEF has finished initializing. */
    public static MCEFBrowser get(Device device, String key) {
        Open open = BROWSERS.get(key);
        if (open == null) {
            String store = isBlock(key) ? worldPrefix() + key : key;
            String url = saved().getProperty(store, Urls.HOME);
            MCEFBrowser browser = (MCEFBrowser) WDBrowser.createBrowser(WebDisplays.applyBlacklist(url), false);
            browser.resize(device.width, device.height);
            open = new Open(browser, store);
            BROWSERS.put(key, open);
            if (saved().remove(OFF + store) != null)
                write();
        }
        return open.browser();
    }

    /** The running browser, or null. */
    public static MCEFBrowser peek(String key) {
        Open open = BROWSERS.get(key);
        return open == null ? null : open.browser();
    }

    public static List<String> openKeys() {
        return new ArrayList<>(BROWSERS.keySet());
    }

    /** Blocks of the current world whose screens were left on. */
    public static List<String> savedScreens() {
        String prefix = worldPrefix();
        List<String> keys = new ArrayList<>();
        for (String name : saved().stringPropertyNames()) {
            if (name.startsWith(prefix) && isBlock(name) && !saved().containsKey(OFF + name))
                keys.add(name.substring(prefix.length()));
        }
        return keys;
    }

    public static void remember(String key) {
        Open open = BROWSERS.get(key);
        if (open == null)
            return;
        String url = open.browser().getURL();
        if (url == null || url.isEmpty() || url.equals("about:blank") || url.equals(saved().getProperty(open.store())))
            return;
        saved().setProperty(open.store(), url);
        write();
    }

    /** Stops the browser. A block screen stays "on" and comes back when the player is near. */
    public static void close(String key) {
        remember(key);
        Open open = BROWSERS.remove(key);
        if (open != null)
            open.browser().close(true);
    }

    /** The X button: the screen stays dark until the device is opened again. */
    public static void powerOff(String key) {
        Open open = BROWSERS.get(key);
        close(key);
        if (open != null && isBlock(key)) {
            saved().setProperty(OFF + open.store(), "true");
            write();
        }
    }

    /** The block is gone: stop the browser and drop its page. */
    public static void forget(String key) {
        Open open = BROWSERS.remove(key);
        if (open == null)
            return;
        open.browser().close(true);
        saved().remove(open.store());
        saved().remove(OFF + open.store());
        write();
    }

    public static void closeAll() {
        for (String key : openKeys())
            close(key);
    }
}
