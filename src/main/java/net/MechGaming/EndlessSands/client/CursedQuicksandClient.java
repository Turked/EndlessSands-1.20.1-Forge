package net.MechGaming.EndlessSands.client;

import com.mojang.blaze3d.shaders.FogShape;
import com.mojang.blaze3d.systems.RenderSystem;
import net.MechGaming.EndlessSands.EndlessSands;
import net.MechGaming.EndlessSands.block.ModBlocks;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = EndlessSands.MOD_ID, value = Dist.CLIENT)
public final class CursedQuicksandClient {
    private static final ResourceLocation SAND =
            ResourceLocation.fromNamespaceAndPath(EndlessSands.MOD_ID, "textures/block/cursed_sand.png");

    private CursedQuicksandClient() { }

    public static boolean isSubmerged(Camera camera) {
        var minecraft = Minecraft.getInstance();
        return minecraft.level != null && camera.getEntity() != null && !camera.getEntity().isSpectator()
                && minecraft.level.getBlockState(camera.getBlockPosition()).is(ModBlocks.CURSED_QUICKSAND.get());
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void fogColor(ViewportEvent.ComputeFogColor event) {
        if (!isSubmerged(event.getCamera())) return;
        event.setRed(0.55F);
        event.setGreen(0.34F);
        event.setBlue(0.15F);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void fogDistance(ViewportEvent.RenderFog event) {
        if (!isSubmerged(event.getCamera())) return;
        event.setNearPlaneDistance(-0.2F);
        event.setFarPlaneDistance(1.15F);
        event.setFogShape(FogShape.SPHERE);
        event.setCanceled(true);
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
