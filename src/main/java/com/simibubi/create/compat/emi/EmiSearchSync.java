package com.simibubi.create.compat.emi;

import dev.emi.emi.api.EmiApi;

/**
 * The recipe viewer's search box, for the Stock Keeper's search sync. Only touched when EMI is loaded
 * ({@code Mods.EMI}), so the screen itself never links against EMI.
 */
public final class EmiSearchSync {
	private EmiSearchSync() {}

	public static boolean isSearchFocused() {
		return EmiApi.isSearchFocused();
	}

	public static String getSearchText() {
		return EmiApi.getSearchText();
	}

	public static void setSearchText(String text) {
		EmiApi.setSearchText(text);
	}
}
