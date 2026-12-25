package net.montoyo.wd.fabric.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.dimaskama.mcef.api.MCEFApi;
import net.dimaskama.mcef.api.MCEFBrowser;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.montoyo.wd.fabric.Device;
import net.montoyo.wd.fabric.DeviceBlock;
import net.montoyo.wd.fabric.ScreenPlane;

import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/** Shows the page of a placed device on its block, after the player has left the GUI. */
public final class WorldScreens {
    private static final int LOAD = 32, UNLOAD = 48, MAX_SCREENS = 4;
    private static final int FULL_BRIGHT = 0xF000F0;
    private static final Map<String, Slot> SLOTS = new HashMap<>();
    private static int ticks;

    /** A texture name under which one browser is drawn. */
    private record Slot(Identifier id, DeviceTexture texture) {
    }

    private WorldScreens() {
    }

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(WorldScreens::update);
        WorldRenderEvents.BEFORE_TRANSLUCENT.register(WorldScreens::render);
    }

    private static void render(WorldRenderContext context) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null)
            return;
        String dimension = mc.level.dimension().toString();
        Vec3 camera = context.worldState().cameraRenderState.pos;
        PoseStack pose = context.matrices();

        for (String key : Sessions.openKeys()) {
            Placed placed = Sessions.isBlock(key) ? Placed.parse(key) : null;
            if (placed == null || !placed.dimension().equals(dimension) || !isLoaded(mc, placed.pos()))
                continue;
            BlockState state = deviceState(mc, placed);
            MCEFBrowser browser = Sessions.peek(key);
            if (state == null || browser == null)
                continue;
            // Null until Chromium has painted its first frame
            GpuTexture texture = browser.getTexture();
            GpuTextureView view = browser.getTextureView();
            if (texture == null || view == null)
                continue;

            Slot slot = slot(mc, key);
            slot.texture().point(texture, view, RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));
            RenderType type = RenderTypes.text(slot.id());
            VertexConsumer buffer = context.consumers().getBuffer(type);

            pose.pushPose();
            pose.translate(placed.pos().getX() - camera.x, placed.pos().getY() - camera.y, placed.pos().getZ() - camera.z);
            int turns = quarterTurns(state);
            // A black background, then the page on top of it with its own shape
            quad(buffer, pose.last(), ScreenPlane.corners(placed.device(), turns, false, 0.004F), 0xFF000000);
            quad(buffer, pose.last(), ScreenPlane.corners(placed.device(), turns, true, 0.008F), 0xFFFFFFFF);
            pose.popPose();

            if (context.consumers() instanceof MultiBufferSource.BufferSource source)
                source.endBatch(type);
        }
    }

    private static Slot slot(Minecraft mc, String key) {
        return SLOTS.computeIfAbsent(key, k -> {
            Identifier id = Identifier.fromNamespaceAndPath("wddevices", "world_screen/" + SLOTS.size());
            DeviceTexture texture = new DeviceTexture();
            mc.getTextureManager().register(id, texture);
            return new Slot(id, texture);
        });
    }

    private static void quad(VertexConsumer buffer, PoseStack.Pose pose, float[][] c, int color) {
        float[][] uv = {{0, 0}, {0, 1}, {1, 1}, {1, 0}};
        for (int i = 0; i < 4; i++) {
            buffer.addVertex(pose, c[i][0], c[i][1], c[i][2]).setColor(color).setUv(uv[i][0], uv[i][1]).setLight(FULL_BRIGHT);
        }
    }

    /** Starts, saves and stops the browsers of placed devices, twice a second. */
    private static void update(Minecraft mc) {
        if (mc.level == null || mc.player == null || ++ticks % 10 != 0)
            return;

        String dimension = mc.level.dimension().toString();
        Set<String> keys = new LinkedHashSet<>(Sessions.openKeys());
        keys.addAll(Sessions.savedScreens());
        int running = (int) Sessions.openKeys().stream().filter(Sessions::isBlock).count();
        boolean started = false;

        for (String key : keys) {
            if (!Sessions.isBlock(key))
                continue;
            boolean open = Sessions.peek(key) != null;
            Placed placed = Placed.parse(key);

            if (placed == null || !placed.dimension().equals(dimension)
                    || mc.player.distanceToSqr(Vec3.atCenterOf(placed.pos())) > UNLOAD * UNLOAD) {
                if (open) {
                    closeGui(mc, key);
                    Sessions.close(key);
                }
                continue;
            }
            if (!isLoaded(mc, placed.pos()))
                continue;

            if (deviceState(mc, placed) == null) {
                if (open) {
                    closeGui(mc, key);
                    Sessions.forget(key);
                }
            } else if (open) {
                Sessions.remember(key);
            } else if (!started && running < MAX_SCREENS
                    && mc.player.distanceToSqr(Vec3.atCenterOf(placed.pos())) <= LOAD * LOAD) {
                MCEFApi.Initialization init = MCEFApi.initialize();
                if (init.getFuture().isDone() && !init.getFuture().isCompletedExceptionally()) {
                    Sessions.get(placed.device(), key);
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
