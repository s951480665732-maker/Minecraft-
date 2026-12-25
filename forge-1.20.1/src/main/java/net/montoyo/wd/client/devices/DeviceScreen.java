package net.montoyo.wd.client.devices;

import com.cinemamod.mcef.MCEFBrowser;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.montoyo.wd.WebDisplays;
import net.montoyo.wd.devices.Device;
import net.montoyo.wd.devices.DeviceColor;
import net.montoyo.wd.devices.Urls;
import org.joml.Matrix4f;
import org.lwjgl.glfw.GLFW;

public class DeviceScreen extends Screen {
    private static final int BEZEL = 8;

    private final Device device;
    private final DeviceColor color;
    private final String key;
    private MCEFBrowser browser;
    private EditBox address;
    private int viewX, viewY, viewW, viewH;

    public DeviceScreen(Device device, DeviceColor color, String key) {
        super(Component.translatable("webdisplays.device." + device.name().toLowerCase(java.util.Locale.ROOT)));
        this.device = device;
        this.color = color;
        this.key = key;
    }

    String key() {
        return key;
    }

    @Override
    protected void init() {
        browser = DeviceSessions.get(device, key);

        // Fit the page under the toolbar, keeping the aspect ratio of the device
        int top = 30 + BEZEL;
        int maxW = width - 2 * BEZEL - 16;
        int maxH = height - top - BEZEL - 22;
        double aspect = (double) device.width / device.height;
        viewW = maxW;
        viewH = (int) (viewW / aspect);
        if (viewH > maxH) {
            viewH = maxH;
            viewW = (int) (viewH * aspect);
        }
        viewX = (width - viewW) / 2;
        viewY = top + (maxH - viewH) / 2;

        addRenderableWidget(Button.builder(Component.literal("<"), b -> browser.goBack()).bounds(4, 4, 20, 20).build());
        addRenderableWidget(Button.builder(Component.literal(">"), b -> browser.goForward()).bounds(26, 4, 20, 20).build());
        addRenderableWidget(Button.builder(Component.literal("R"), b -> browser.reload()).bounds(48, 4, 20, 20).build());
        addRenderableWidget(Button.builder(Component.literal("H"), b -> navigate(Urls.HOME)).bounds(70, 4, 20, 20).build());
        addRenderableWidget(Button.builder(Component.literal("X"), b -> {
            DeviceSessions.powerOff(key);
            browser = null;
            onClose();
        }).bounds(width - 24, 4, 20, 20).build());

        address = new EditBox(font, 94, 4, width - 122, 20, Component.translatable("webdisplays.device.address"));
        address.setMaxLength(2048);
        address.setValue(currentUrl());
        address.moveCursorToStart();
        addRenderableWidget(address);
    }

    private String currentUrl() {
        String url = browser == null ? null : browser.getURL();
        return url == null ? "" : url;
    }

    private void navigate(String text) {
        browser.loadURL(WebDisplays.applyBlacklist(Urls.normalize(text)));
        setFocused(null);
    }

    @Override
    public void tick() {
        if (browser == null)
            return;
        address.tick();
        String url = currentUrl();
        if (WebDisplays.isSiteBlacklisted(url))
            browser.loadURL(WebDisplays.BLACKLIST_URL);
        if (!address.isFocused() && !address.getValue().equals(url)) {
            address.setValue(url);
            address.moveCursorToStart();
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        drawCase(graphics);
        if (browser != null)
            drawPage(graphics);
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    private int paint(float position) {
        if (color.rgb >= 0)
            return 0xFF000000 | color.rgb;
        float time = (System.currentTimeMillis() % 4000L) / 4000.0f;
        float hue = (position + time) % 1.0f;
        return 0xFF000000 | Mth.hsvToRgb(hue, 0.85f, 1.0f);
    }

    private void drawCase(GuiGraphics g) {
        int left = viewX - BEZEL, right = viewX + viewW + BEZEL;
        int top = viewY - BEZEL, bottom = viewY + viewH + BEZEL;
        float span = (right - left) + (bottom - top);

        // Thin outline so that a black case stays visible
        g.fill(left - 1, top - 1, right + 1, bottom + 1, 0xFF8A8A8A);
        for (int x = left; x < right; x += 4)
            g.fill(x, top, Math.min(x + 4, right), bottom, paint((x - left) / span));
        g.fill(viewX - 2, viewY - 2, viewX + viewW + 2, viewY + viewH + 2, 0xFF101014);

        int mid = width / 2;
        switch (device) {
            case PHONE -> g.fill(mid - 12, top + 2, mid + 12, top + 5, 0xFF101014);
            case TABLET -> g.fill(mid - 2, top + 2, mid + 2, top + 5, 0xFF101014);
            case LAPTOP -> g.fill(left - 8, bottom, right + 8, bottom + 7, paint(0.5f));
            case PC, TV -> {
                g.fill(mid - 6, bottom, mid + 6, bottom + 8, paint(0.25f));
                g.fill(mid - 30, bottom + 8, mid + 30, bottom + 11, paint(0.75f));
            }
        }
    }

    private void drawPage(GuiGraphics g) {
        RenderSystem.disableDepthTest();
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        RenderSystem.setShaderTexture(0, browser.getRenderer().getTextureID());
        Matrix4f pose = g.pose().last().pose();
        Tesselator t = Tesselator.getInstance();
        BufferBuilder buffer = t.getBuilder();
        buffer.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        buffer.vertex(pose, viewX, viewY + viewH, 0).uv(0, 1).color(255, 255, 255, 255).endVertex();
        buffer.vertex(pose, viewX + viewW, viewY + viewH, 0).uv(1, 1).color(255, 255, 255, 255).endVertex();
        buffer.vertex(pose, viewX + viewW, viewY, 0).uv(1, 0).color(255, 255, 255, 255).endVertex();
        buffer.vertex(pose, viewX, viewY, 0).uv(0, 0).color(255, 255, 255, 255).endVertex();
        t.end();
        RenderSystem.enableDepthTest();
    }

    private boolean onPage(double x, double y) {
        return x >= viewX && x < viewX + viewW && y >= viewY && y < viewY + viewH;
    }

    private int pageX(double x) {
        return (int) ((x - viewX) * device.width / viewW);
    }

    private int pageY(double y) {
        return (int) ((y - viewY) * device.height / viewH);
    }

    @Override
    public void mouseMoved(double x, double y) {
        if (browser != null && onPage(x, y))
            browser.sendMouseMove(pageX(x), pageY(y));
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        if (browser != null && onPage(x, y)) {
            setFocused(null);
            browser.sendMousePress(pageX(x), pageY(y), button);
            browser.setFocus(true);
            return true;
        }
        return super.mouseClicked(x, y, button);
    }

    @Override
    public boolean mouseReleased(double x, double y, int button) {
        if (browser != null && onPage(x, y)) {
            browser.sendMouseRelease(pageX(x), pageY(y), button);
            return true;
        }
        return super.mouseReleased(x, y, button);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double amount) {
        if (browser != null && onPage(x, y)) {
            browser.sendMouseWheel(pageX(x), pageY(y), amount, 0);
            return true;
        }
        return super.mouseScrolled(x, y, amount);
    }

    private static boolean isEnter(int keyCode) {
        return keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            onClose();
            return true;
        }
        if (address.isFocused()) {
            if (isEnter(keyCode)) {
                navigate(address.getValue());
                return true;
            }
            return super.keyPressed(keyCode, scanCode, modifiers);
        }
        if (browser != null)
            browser.sendKeyPress(isEnter(keyCode) ? 10 : keyCode, scanCode, modifiers);
        return true;
    }

    @Override
    public boolean keyReleased(int keyCode, int scanCode, int modifiers) {
        if (!address.isFocused() && browser != null) {
            browser.sendKeyRelease(isEnter(keyCode) ? 10 : keyCode, scanCode, modifiers);
            return true;
        }
        return super.keyReleased(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean charTyped(char c, int modifiers) {
        if (!address.isFocused() && browser != null) {
            browser.sendKeyTyped(c, modifiers);
            return true;
        }
        return super.charTyped(c, modifiers);
    }

    @Override
    public void removed() {
        if (browser != null)
            DeviceSessions.remember(key);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
