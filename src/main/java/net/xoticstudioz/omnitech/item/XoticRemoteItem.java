package net.xoticstudioz.omnitech.item;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.xoticstudioz.omnitech.block.XoticComputerBlock;
import net.xoticstudioz.omnitech.client.ClientScreenHooks;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * The Remote (xotic_remote) — universal 3D wrench & optional Nexus Connect World Linker.
 * Shift + Right-Click any block to store its world coordinate; Right-Click a Xotic Computer
 * to register it as a World Link inside your 20-block Nexus account limit.
 * Normal Right-Click rotates directional blocks cleanly.
 */
public class XoticRemoteItem extends Item {
    public static final String TAG_LINKED_POS = "LinkedPos";
    public static final String TAG_LINKED_DIM = "LinkedDim";
    public static final String TAG_LINKED_NAME = "LinkedName";

    public XoticRemoteItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Level level = ctx.getLevel();
        BlockPos pos = ctx.getClickedPos();
        Player player = ctx.getPlayer();
        ItemStack stack = ctx.getItemInHand();
        BlockState state = level.getBlockState(pos);

        if (player == null) return InteractionResult.PASS;

        // Right-clicking an Xotic Computer with a stored link binds it via Part 5 Nexus handler
        if (state.getBlock() instanceof XoticComputerBlock && stack.hasTag() && stack.getTag().contains(TAG_LINKED_POS)) {
            if (!level.isClientSide && ClientScreenHooks.onRemoteWorldLink != null) {
                ClientScreenHooks.onRemoteWorldLink.accept(player, pos);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        // Shift + Right-Click stores any world block for optional Nexus World Linking
        if (player.isShiftKeyDown()) {
            if (!level.isClientSide) {
                CompoundTag tag = stack.getOrCreateTag();
                tag.putLong(TAG_LINKED_POS, pos.asLong());
                tag.putString(TAG_LINKED_DIM, level.dimension().location().toString());
                tag.putString(TAG_LINKED_NAME, state.getBlock().getName().getString());
                player.displayClientMessage(Component.literal("The Remote linked to " + state.getBlock().getName().getString()
                        + " [" + pos.getX() + ", " + pos.getY() + ", " + pos.getZ() + "]").withStyle(ChatFormatting.AQUA), true);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        // Universal Wrench rotation on normal Right-Click
        BlockState rotated = state.rotate(level, pos, Rotation.CLOCKWISE_90);
        if (rotated != state) {
            if (!level.isClientSide) {
                level.setBlock(pos, rotated, 3);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        return InteractionResult.PASS;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.literal("Universal 3D Wrench & Nexus World Linker").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.literal("Right-Click: Rotate directional blocks").withStyle(ChatFormatting.DARK_GRAY));
        tooltip.add(Component.literal("Shift + Right-Click: Capture world block -> Right-Click Computer").withStyle(ChatFormatting.AQUA));
        CompoundTag tag = stack.getTag();
        if (tag != null && tag.contains(TAG_LINKED_POS)) {
            BlockPos p = BlockPos.of(tag.getLong(TAG_LINKED_POS));
            tooltip.add(Component.literal("Linked: " + tag.getString(TAG_LINKED_NAME)
                    + " (" + p.getX() + ", " + p.getY() + ", " + p.getZ() + ")").withStyle(ChatFormatting.YELLOW));
        }
    }
}
