package com.simibubi.create.content.contraptions.minecart;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.vehicle.minecart.AbstractMinecart;
import net.minecraft.world.entity.vehicle.minecart.OldMinecartBehavior;
import net.minecraft.world.phys.Vec3;

/**
 * Rail geometry queries Create's cart simulation and coupling code make on a minecart.
 *
 * <p>PORT(26.1): {@code AbstractMinecart#getPos/getPosOffs} moved into {@link OldMinecartBehavior}, and NeoForge
 * dropped its minecart/rail extension methods ({@code getSlopeAdjustment}, {@code getRailMaxSpeed}). Carts running
 * the experimental new behaviour have no such rail projection; the callers already treat {@code null} as "not on a
 * rail".
 */
public final class MinecartTrack {

	/** NeoForge's default {@code IAbstractMinecartExtension#getSlopeAdjustment()}. */
	public static final double SLOPE_ADJUSTMENT = 0.0078125D;

	/** NeoForge's default {@code IBaseRailBlockExtension#getRailMaxSpeed(...)}. */
	public static final float RAIL_MAX_SPEED = 0.4F;

	/** NeoForge's default {@code IAbstractMinecartExtension#getMaxCartSpeedOnRail()}. */
	public static final float MAX_CART_SPEED_ON_RAIL = 1.2F;

	private MinecartTrack() {
	}

	/**
	 * NeoForge's old {@code getMaxSpeedWithRail()} for carts on ordinary rails: the rail's speed limit capped by the
	 * cart's, or the vanilla off-rail limit (halved in water) when not on a rail.
	 */
	public static double maxSpeedWithRail(AbstractMinecart cart) {
		BlockPos pos = cart.getCurrentBlockPosOrRailBelow();
		if (!cart.level()
			.getBlockState(pos)
			.is(BlockTags.RAILS))
			return (cart.isInWater() ? 4.0D : 8.0D) / 20.0D;
		return Math.min(RAIL_MAX_SPEED, MAX_CART_SPEED_ON_RAIL);
	}

	/** NeoForge's old default {@code moveMinecartOnRail(pos)}: move along the rail, clamped to the rail speed. */
	public static void moveMinecartOnRail(AbstractMinecart cart) {
		double drag = cart.isVehicle() ? 0.75D : 1.0D;
		double max = maxSpeedWithRail(cart);
		Vec3 motion = cart.getDeltaMovement();
		cart.move(MoverType.SELF, new Vec3(Mth.clamp(drag * motion.x, -max, max), 0.0D, Mth.clamp(drag * motion.z, -max, max)));
	}

	public static @Nullable Vec3 getPos(AbstractMinecart cart, double x, double y, double z) {
		return cart.getBehavior() instanceof OldMinecartBehavior behavior ? behavior.getPos(x, y, z) : null;
	}

	public static @Nullable Vec3 getPosOffs(AbstractMinecart cart, double x, double y, double z, double offs) {
		return cart.getBehavior() instanceof OldMinecartBehavior behavior ? behavior.getPosOffs(x, y, z, offs) : null;
	}
}
