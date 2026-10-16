package com.simibubi.create.foundation.utility;

import org.jspecify.annotations.Nullable;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/**
 * Client-only accessors that hand out common types.
 *
 * <p>PORT(26.1): {@code @OnlyIn} no longer strips members. Client logic that still lives in common classes used
 * {@code LocalPlayer player = mc.player} / {@code ClientLevel world = mc.level} and then passed them on as
 * {@code Player}/{@code Level}; the verifier checks that subtype relation when the common class is linked, loading
 * {@code LocalPlayer}/{@code ClientLevel} on a dedicated server. These accessors do that widening here, in a class that
 * is only ever resolved when client code runs.
 */
public final class CreateClientAccess {
	private CreateClientAccess() {
	}

	public static @Nullable Player player() {
		return CreateClientAccess.player();
	}

	public static @Nullable Level level() {
		return CreateClientAccess.level();
	}

	/** Players listed by the client's connection (old {@code localPlayer.connection.getOnlinePlayers().size()}). */
	public static int onlinePlayerCount() {
		var connection = Minecraft.getInstance().getConnection();
		return connection == null ? 0 : connection.getOnlinePlayers().size();
	}

	/** The camera entity if it is the local player (old {@code getCameraEntity() instanceof LocalPlayer}). */
	public static @Nullable Player cameraPlayer() {
		Minecraft mc = Minecraft.getInstance();
		return mc.getCameraEntity() == mc.player ? mc.player : null;
	}
}
