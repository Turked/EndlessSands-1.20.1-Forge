package net.MechGaming.EndlessSands.glyph;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;

public class GlyphUnlocks {
    public static void grant(Player player, Glyph glyph){
        CompoundTag data = player.getPersistentData();
        CompoundTag saved = data.getCompound(Player.PERSISTED_NBT_TAG);

        saved.putBoolean(keyFor(glyph), true);
        data.put(Player.PERSISTED_NBT_TAG, saved);
    }

    public static  boolean has(Player player, Glyph glyph){
        CompoundTag saved = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        return  saved.getBoolean(keyFor(glyph));
    }

    private static String keyFor(Glyph glyph){
        return "endlesssands_glyph_" + glyph.name();
    }
}
