package net.montoyo.wd.fabric.client;

import net.fabricmc.loader.api.FabricLoader;
import net.montoyo.wd.fabric.Device;
import net.montoyo.wd.fabric.Urls;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;

/** Keeps device browsers alive between openings and remembers the last page. */
public final class Sessions {
    private static final Map<String, Object> BROWSERS = new HashMap<>();

    private Sessions() {
    }

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("webdisplays-devices.properties");
    }

    private static Properties load() {
        Properties props = new Properties();
        if (Files.exists(file())) {
            try (Reader in = Files.newBufferedReader(file(), StandardCharsets.UTF_8)) {
                props.load(in);
            } catch (IOException | IllegalArgumentException e) {
                System.err.println("[wddevices] Could not read saved pages: " + e);
            }
        }
        return props;
    }

    /** May return null if the browser engine refuses to create a browser. */
    public static Object get(Device device, String key) {
        Object browser = BROWSERS.get(key);
        if (browser == null) {
            browser = Engine.create(load().getProperty(key, Urls.HOME), device.width, device.height);
            if (browser != null)
                BROWSERS.put(key, browser);
        }
        return browser;
    }

    public static void remember(String key) {
        if (!(Engine.call(BROWSERS.get(key), "getURL") instanceof String url) || url.isEmpty())
            return;
        Properties props = load();
        props.setProperty(key, url);
        try (Writer out = Files.newBufferedWriter(file(), StandardCharsets.UTF_8)) {
            props.store(out, "WebDisplays devices");
        } catch (IOException e) {
            System.err.println("[wddevices] Could not save pages: " + e);
        }
    }

    public static void close(String key) {
        remember(key);
        Object browser = BROWSERS.remove(key);
        if (browser != null)
            Engine.call(browser, "close", true);
    }

    public static void closeAll() {
        for (String key : BROWSERS.keySet().toArray(new String[0]))
            close(key);
    }
}
