package com.simibubi.create.foundation.gui.menu;

import net.createmod.catnip.api.platform.CatnipServices;
import com.simibubi.create.foundation.networking.CreateNetwork;

public interface IClearableMenu {

	default void sendClearPacket() {
		CreateNetwork.sendToServer(ClearMenuPacket.INSTANCE);
	}

	void clearContents();

}
