package net.montoyo.wd.client.devices;

import com.cinemamod.mcef.MCEF;
import com.cinemamod.mcef.MCEFBrowser;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.montoyo.wd.WebDisplays;
import net.montoyo.wd.devices.Device;
import net.montoyo.wd.devices.DeviceBlock;
import net.montoyo.wd.devices.ScreenPlane;
import org.joml.Matrix4f;

import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;

/** Shows the page of a placed device on its block, after the player has left the GUI. */
@Mod.EventBusSubscriber(modid = "webdisplays", value = Dist.CLIENT)
public final class WorldScreens {
    private static final int LOAD = 32, UNLOAD = 48, MAX_SCREENS = 4;
    private static int ticks;

    private WorldScreens() {
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.END)
            update(Minecraft.getInstance());
    }

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES || mc.level == null)
            return;
        String dimension = mc.level.dimension().location().toString();
        Vec3 camera = event.getCamera().getPosition();
        PoseStack pose = event.getPoseStack();

        for (String key : DeviceSessions.openKeys()) {
            Placed placed = DeviceSessions.isBlock(key) ? Placed.parse(key) : null;
            if (placed == null || !placed.dimension().equals(dimension) || !isLoaded(mc, placed.pos()))
                continue;
            BlockState state = deviceState(mc, placed);
            MCEFBrowser browser = DeviceSessions.peek(key);
            if (state == null || browser == null || browser.getRenderer().getTextureID() == 0)
                continue;

            pose.pushPose();
            pose.translate(placed.pos().getX() - camera.x, placed.pos().getY() - camera.y, placed.pos().getZ() - camera.z);
            RenderSystem.enableDepthTest();
            RenderSystem.disableBlend();
            RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
            RenderSystem.setShaderTexture(0, browser.getRenderer().getTextureID());
            int turns = quarterTurns(state);
            // A black background, then the page on top of it with its own shape
            quad(pose.last().pose(), ScreenPlane.corners(placed.device(), turns, false, 0.004F), 0);
            quad(pose.last().pose(), ScreenPlane.corners(placed.device(), turns, true, 0.008F), 255);
            pose.popPose();
        }
    }

    private static void quad(Matrix4f pose, float[][] c, int shade) {
        float[][] uv = {{0, 0}, {0, 1}, {1, 1}, {1, 0}};
        Tesselator t = Tesselator.getInstance();
        BufferBuilder buffer = t.getBuilder();
        buffer.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        for (int i = 0; i < 4; i++) {
            buffer.vertex(pose, c[i][0], c[i][1], c[i][2]).uv(uv[i][0], uv[i][1]).color(shade, shade, shade, 255).endVertex();
        }
        t.end();
    }

    /** Starts, saves and stops the browsers of placed devices, twice a second. */
    private static void update(Minecraft mc) {
        if (mc.level == null || mc.player == null || ++ticks % 10 != 0)
            return;

        String dimension = mc.level.dimension().location().toString();
        Set<String> keys = new LinkedHashSet<>(DeviceSessions.openKeys());
        keys.addAll(DeviceSessions.savedScreens());
        int running = (int) DeviceSessions.openKeys().stream().filter(DeviceSessions::isBlock).count();
        boolean started = false;

        for (String key : keys) {
            if (!DeviceSessions.isBlock(key))
                continue;
            boolean open = DeviceSessions.peek(key) != null;
            Placed placed = Placed.parse(key);

            if (placed == null || !placed.dimension().equals(dimension)
                    || mc.player.distanceToSqr(Vec3.atCenterOf(placed.pos())) > UNLOAD * UNLOAD) {
                if (open) {
                    closeGui(mc, key);
                    DeviceSessions.close(key);
                }
                continue;
            }
            if (!isLoaded(mc, placed.pos()))
                continue;

            if (deviceState(mc, placed) == null) {
                if (open) {
                    closeGui(mc, key);
                    DeviceSessions.forget(key);
                }
            } else if (open) {
                if (WebDisplays.isSiteBlacklisted(Objects.toString(DeviceSessions.peek(key).getURL(), "")))
                    DeviceSessions.peek(key).loadURL(WebDisplays.BLACKLIST_URL);
                DeviceSessions.remember(key);
            } else if (!started && running < MAX_SCREENS
                    && mc.player.distanceToSqr(Vec3.atCenterOf(placed.pos())) <= LOAD * LOAD) {
                if (MCEF.isInitialized()) {
                    DeviceSessions.get(placed.device(), key);
                    started = true;
                }
            }
        }
    }

    private static void closeGui(Minecraft mc, String key) {
        if (mc.screen instanceof DeviceScreen screen && screen.key().equals(key))
            mc.setScreen(null);
    }

    private static boolean isLoaded(Minecraft mc, BlockPos pos) {
        return mc.level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) != null;
    }

    /** The state of the block, or null if the device of this key is not there any more. */
    private static BlockState deviceState(Minecraft mc, Placed placed) {
        BlockState state = mc.level.getBlockState(placed.pos());
        return state.getBlock() instanceof DeviceBlock block && block.device() == placed.device() ? state : null;
    }

    private static int quarterTurns(BlockState state) {
        // get2DDataValue: south 0, west 1, north 2, east 3
        return (state.getValue(HorizontalDirectionalBlock.FACING).get2DDataValue() + 2) & 3;
    }

    private record Placed(Device device, String dimension, BlockPos pos) {
        /** Keys look like LAPTOP@dimension/position. */
        static Placed parse(String key) {
            int at = key.indexOf('@'), slash = key.lastIndexOf('/');
            if (at < 0 || slash < at)
                return null;
            try {
                return new Placed(Device.valueOf(key.substring(0, at)), key.substring(at + 1, slash),
                        BlockPos.of(Long.parseLong(key.substring(slash + 1))));
            } catch (IllegalArgumentException e) {
                return null;
            }
        }
    }
}
