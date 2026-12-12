package net.xoticstudioz.omnitech.economy;

import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/**
 * Provides /xoticloan accept <id> and /xoticloan decline <id> for clickable chat
 * loan verification prompts.
 */
public class XoticLoanCommand {
    @SubscribeEvent
    public void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(
                Commands.literal("xoticloan")
                        .then(Commands.literal("accept")
                                .then(Commands.argument("loanId", StringArgumentType.word())
                                        .executes(ctx -> {
                                            ServerPlayer sp = ctx.getSource().getPlayerOrException();
                                            boolean ok = EconomyEngine.confirmLoan(sp, StringArgumentType.getString(ctx, "loanId"));
                                            if (!ok) {
                                                sp.displayClientMessage(Component.literal("Loan offer not found or already resolved."), false);
                                            }
                                            return ok ? 1 : 0;
                                        })))
                        .then(Commands.literal("decline")
                                .then(Commands.argument("loanId", StringArgumentType.word())
                                        .executes(ctx -> {
                                            ServerPlayer sp = ctx.getSource().getPlayerOrException();
                                            boolean ok = EconomyEngine.declineLoan(sp, StringArgumentType.getString(ctx, "loanId"));
                                            if (!ok) {
                                                sp.displayClientMessage(Component.literal("Loan offer not found or already resolved."), false);
                                            }
                                            return ok ? 1 : 0;
                                        })))
        );
    }
}
