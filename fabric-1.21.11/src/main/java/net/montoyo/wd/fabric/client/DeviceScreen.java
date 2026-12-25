package net.montoyo.wd.fabric.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTextureView;
import net.dimaskama.mcef.api.MCEFBrowser;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.gui.render.state.BlitRenderState;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.montoyo.wd.fabric.Device;
import net.montoyo.wd.fabric.DeviceColor;
import net.montoyo.wd.fabric.Urls;
import org.joml.Matrix3x2f;
import org.lwjgl.glfw.GLFW;

public class DeviceScreen extends Screen {
    private static final int BEZEL = 8;

    private final Device device;
    private final DeviceColor color;
    private final String key;
    private MCEFBrowser browser;
    private boolean pressedOnPage;
    private EditBox address;
    private int viewX, viewY, viewW, viewH;

    public DeviceScreen(Device device, DeviceColor color, String key) {
        super(Component.translatable("wddevices.device." + device.name().toLowerCase(java.util.Locale.ROOT)));
        this.device = device;
        this.color = color;
        this.key = key;
    }

    String key() {
        return key;
    }

    @Override
    protected void init() {
        browser = Sessions.get(device, key);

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

        addRenderableWidget(Button.builder(Component.literal("<"), b -> browser.getCefBrowser().goBack()).bounds(4, 4, 20, 20).build());
        addRenderableWidget(Button.builder(Component.literal(">"), b -> browser.getCefBrowser().goForward()).bounds(26, 4, 20, 20).build());
        addRenderableWidget(Button.builder(Component.literal("R"), b -> browser.getCefBrowser().reload()).bounds(48, 4, 20, 20).build());
        addRenderableWidget(Button.builder(Component.literal("H"), b -> navigate(Urls.HOME)).bounds(70, 4, 20, 20).build());
        addRenderableWidget(Button.builder(Component.literal("X"), b -> {
            Sessions.powerOff(key);
            browser = null;
            onClose();
        }).bounds(width - 24, 4, 20, 20).build());

        address = new EditBox(font, 94, 4, width - 122, 20, Component.translatable("wddevices.device.address"));
        address.setMaxLength(2048);
        address.setValue(currentUrl());
        address.moveCursorToStart(false);
        addRenderableWidget(address);
    }

    private String currentUrl() {
        String url = browser == null ? null : browser.getCefBrowser().getURL();
        return url == null ? "" : url;
    }

    private void navigate(String text) {
        browser.getCefBrowser().loadURL(Urls.normalize(text));
        setFocused(null);
    }

    @Override
    public void tick() {
        String url = currentUrl();
        if (!address.isFocused() && !address.getValue().equals(url)) {
            address.setValue(url);
            address.moveCursorToStart(false);
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        drawCase(graphics);
        drawPage(graphics);
        if (browser != null && onPage(mouseX, mouseY))
            graphics.requestCursor(browser.getCursorType());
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
        if (browser == null)
            return;
        // Null until Chromium has painted its first frame
        GpuTextureView texture = browser.getTextureView();
        if (texture == null)
            return;
        g.guiRenderState.submitGuiElement(new BlitRenderState(
                RenderPipelines.GUI_TEXTURED,
                TextureSetup.singleTexture(texture, RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR)),
                new Matrix3x2f(g.pose()),
                viewX, viewY, viewX + viewW, viewY + viewH,
                0.0F, 1.0F, 0.0F, 1.0F,
                0xFFFFFFFF,
                g.scissorStack.peek()));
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

    /** The same mouse event, moved from screen coordinates to page pixels. */
    private MouseButtonEvent toPage(MouseButtonEvent event) {
        return new MouseButtonEvent(pageX(event.x()), pageY(event.y()), event.buttonInfo());
    }

    @Override
    public void mouseMoved(double x, double y) {
        if (browser != null && (pressedOnPage || onPage(x, y)))
            browser.onMouseMoved(pageX(x), pageY(y));
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (browser != null && onPage(event.x(), event.y())) {
            setFocused(null);
            pressedOnPage = true;
            browser.setFocus(true);
            browser.onMouseClicked(toPage(event), doubleClick);
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (browser != null && pressedOnPage) {
            pressedOnPage = false;
            browser.onMouseReleased(toPage(event));
            return true;
        }
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        if (browser != null && onPage(x, y)) {
            browser.onMouseScrolled(pageX(x), pageY(y), scrollY);
            return true;
        }
        return super.mouseScrolled(x, y, scrollX, scrollY);
    }

    private static boolean isEnter(int keyCode) {
        return keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.key() == GLFW.GLFW_KEY_ESCAPE) {
            onClose();
            return true;
        }
        if (address.isFocused()) {
            if (isEnter(event.key())) {
                navigate(address.getValue());
                return true;
            }
            return super.keyPressed(event);
        }
        if (browser != null)
            browser.onKeyPressed(event);
        return true;
    }

    @Override
    public boolean keyReleased(KeyEvent event) {
        if (!address.isFocused() && browser != null) {
            browser.onKeyReleased(event);
            return true;
        }
        return super.keyReleased(event);
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        if (!address.isFocused() && browser != null) {
            browser.onCharTyped(event);
            return true;
        }
        return super.charTyped(event);
    }

    @Override
    public void removed() {
        if (browser != null)
            Sessions.remember(key);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
