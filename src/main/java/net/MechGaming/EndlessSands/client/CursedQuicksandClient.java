package net.MechGaming.EndlessSands.client;

import com.mojang.blaze3d.systems.RenderSystem;
import net.MechGaming.EndlessSands.EndlessSands;
import net.MechGaming.EndlessSands.block.ModBlocks;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = EndlessSands.MOD_ID, value = Dist.CLIENT)
public final class CursedQuicksandClient {
    static final ResourceLocation SAND =
            ResourceLocation.fromNamespaceAndPath(EndlessSands.MOD_ID, "textures/block/cursed_sand.png");
    static final float FOG_RED = 0.55F;
    static final float FOG_GREEN = 0.34F;
    static final float FOG_BLUE = 0.15F;
    static final float FOG_END = 1.25F;
    static final float FOG_MIN_OPACITY = 0.96F;

    private CursedQuicksandClient() { }

    public static boolean isSubmerged(Camera camera) {
        var minecraft = Minecraft.getInstance();
        return minecraft.level != null && camera.getEntity() != null && !camera.getEntity().isSpectator()
                && minecraft.level.getBlockState(camera.getBlockPosition()).is(ModBlocks.CURSED_QUICKSAND.get());
    }

    public static boolean hasQuicksandFog(Camera camera) {
        if (isSubmerged(camera)) return true;
        var level = Minecraft.getInstance().level;
        if (level == null || !camera.isInitialized() || camera.getEntity() == null
                || camera.getEntity().isSpectator()) return false;

        // Powder snow also checks the near plane, so fog starts when the camera clips into sand.
        var near = camera.getNearPlane();
        var eye = camera.getPosition();
        for (var offset : new Vec3[]{near.getPointOnPlane(0, 0), near.getTopLeft(),
                near.getTopRight(), near.getBottomLeft(), near.getBottomRight()}) {
            if (level.getBlockState(BlockPos.containing(eye.add(offset))).is(ModBlocks.CURSED_QUICKSAND.get())) {
                return true;
            }
        }
        return false;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void fogColor(ViewportEvent.ComputeFogColor event) {
        if (!hasQuicksandFog(event.getCamera())) return;
        event.setRed(FOG_RED);
        event.setGreen(FOG_GREEN);
        event.setBlue(FOG_BLUE);
    }

    @SubscribeEvent
    public static void sandOverlay(RenderGuiOverlayEvent.Pre event) {
        if (event.getOverlay() != VanillaGuiOverlay.FROSTBITE.type()
                || !isSubmerged(Minecraft.getInstance().gameRenderer.getMainCamera())) return;
        event.setCanceled(true);
        var graphics = event.getGuiGraphics();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        graphics.setColor(0.9F, 0.78F, 0.58F, 0.42F);
        graphics.blit(SAND, 0, 0, graphics.guiWidth(), graphics.guiHeight(), 0F, 0F, 16, 16, 16, 16);
        graphics.setColor(1F, 1F, 1F, 1F);
        RenderSystem.disableBlend();
    }
}
