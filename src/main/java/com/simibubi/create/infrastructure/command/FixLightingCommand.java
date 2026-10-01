package com.simibubi.create.infrastructure.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.builder.ArgumentBuilder;

import net.minecraft.client.Minecraft;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

import net.neoforged.neoforge.client.config.NeoForgeClientConfig;

public class FixLightingCommand {
	static ArgumentBuilder<CommandSourceStack, ?> register() {
		return Commands.literal("fixLighting")
			.requires(Commands.hasPermission(Commands.LEVEL_ALL))
			.executes(ctx -> {
				// PORT(26.1): the experimental light pipeline option is NeoForge's client enhancedLighting setting now.
				NeoForgeClientConfig.INSTANCE.enhancedLighting.set(true);
				Minecraft.getInstance().levelRenderer.allChanged();

				ctx.getSource().sendSuccess(() -> Component.literal("NeoForge's experimental block rendering pipeline is now enabled."), true);
				return Command.SINGLE_SUCCESS;
			});
	}
}
