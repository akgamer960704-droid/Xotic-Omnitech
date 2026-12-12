package net.xoticstudioz.omnitech.item;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Universal vanilla & modded Mob DNA Bottle extracted from knocked-out Apex Cage creatures.
 */
public class MobDnaBottleItem extends Item {
    public static final String TAG_ENTITY_ID = "EntityId";
    public static final String TAG_ENTITY_NAME = "EntityName";
    public static final String TAG_PURITY = "Purity";
    public static final String TAG_TINT = "TintColor";

    public MobDnaBottleItem(Properties properties) {
        super(properties);
    }

    public static ItemStack createForEntity(ItemStack baseStack, Entity entity) {
        ResourceLocation key = ForgeRegistries.ENTITY_TYPES.getKey(entity.getType());
        String entityId = key != null ? key.toString() : "minecraft:unknown";
        String name = entity.getType().getDescription().getString();
        CompoundTag tag = baseStack.getOrCreateTag();
        tag.putString(TAG_ENTITY_ID, entityId);
        tag.putString(TAG_ENTITY_NAME, name);
        tag.putInt(TAG_PURITY, 100);
        // Deterministic vivid cyan-bio tint derived from entity registry ID
        int hash = entityId.hashCode();
        int r = 60 + Math.abs(hash % 150);
        int g = 140 + Math.abs((hash >> 8) % 100);
        int b = 170 + Math.abs((hash >> 16) % 80);
        tag.putInt(TAG_TINT, (r << 16) | (g << 8) | b);
        return baseStack;
    }

    public static int getTintColor(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return (tag != null && tag.contains(TAG_TINT)) ? tag.getInt(TAG_TINT) : 0x38D9F5;
    }

    @Override
    public Component getName(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        if (tag != null && tag.contains(TAG_ENTITY_NAME) && !tag.getString(TAG_ENTITY_NAME).isEmpty()) {
            return Component.literal(tag.getString(TAG_ENTITY_NAME) + " DNA Bottle").withStyle(ChatFormatting.AQUA);
        }
        return super.getName(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        CompoundTag tag = stack.getTag();
        if (tag != null && tag.contains(TAG_ENTITY_ID)) {
            tooltip.add(Component.literal("Specimen ID: " + tag.getString(TAG_ENTITY_ID)).withStyle(ChatFormatting.GRAY));
            tooltip.add(Component.literal("Purity: " + tag.getInt(TAG_PURITY) + "% (Apex Sample)").withStyle(ChatFormatting.DARK_AQUA));
        } else {
            tooltip.add(Component.literal("Empty DNA Specimen Container").withStyle(ChatFormatting.DARK_GRAY));
            tooltip.add(Component.literal("Right-click a knocked-out Apex creature with a Glass Bottle.").withStyle(ChatFormatting.GRAY));
        }
    }
}
