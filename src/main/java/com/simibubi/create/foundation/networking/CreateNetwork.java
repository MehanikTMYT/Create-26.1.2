package com.simibubi.create.foundation.networking;

import net.createmod.catnip.api.client.network.ClientNetworkHelper;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * The one direction Catnip's common networking helper cannot serve.
 *
 * Catnip 26.1 split networking by side. {@code CatnipServices.NETWORK} - a {@code NetworkHelper} - keeps
 * every server-to-client direction ({@code sendToClient}, {@code sendToAllClients},
 * {@code sendToClientsTracking*}, {@code sendToClientsAround}) and serverbound handler registration, and
 * Create keeps using it unchanged. Sending the other way moved to {@code ClientNetworkHelper}, which
 * lives in Catnip's client source set because only a client ever sends to a server.
 *
 * Create's 61 calling sites did not have to know that, so this is the single place that does.
 *
 * The client helper is reached through a nested holder on purpose. {@code ClientNetworkHelper.INSTANCE}
 * is a static field that resolves a client-only service; touching it on a dedicated server would fail.
 * Several callers are ordinary block entities and blocks whose {@code sendToServer} sits behind a
 * {@code level.isClientSide()} guard - common classes, client-only paths. A nested class is initialised
 * on first use rather than with its enclosing class, so on a server that initialisation simply never happens.
 */
public final class CreateNetwork {

	private CreateNetwork() {
	}

	/** Sends a payload from this client to the server it is connected to. Client paths only. */
	public static void sendToServer(CustomPacketPayload payload) {
		ClientSender.send(payload);
	}

	private static final class ClientSender {
		private ClientSender() {
		}

		static void send(CustomPacketPayload payload) {
			ClientNetworkHelper.INSTANCE.sendToServer(payload);
		}
	}
}
