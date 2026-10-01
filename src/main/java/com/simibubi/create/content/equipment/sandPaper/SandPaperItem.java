package com.simibubi.create.content.equipment.sandPaper;

import com.simibubi.create.foundation.item.ItemHelper;
import javax.annotation.ParametersAreNonnullByDefault;

import com.simibubi.create.AllDataComponents;
import com.simibubi.create.AllSoundEvents;
import com.simibubi.create.foundation.mixin.accessor.LivingEntityAccessor;

import net.createmod.catnip.api.math.VecHelper;
import net.minecraft.world.item.ItemInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.ItemAbility;

@ParametersAreNonnullByDefault
public class SandPaperItem extends Item {

	public SandPaperItem(Properties properties) {
		super(properties.durability(8));
	}

	@Override
	public InteractionResult use(Level worldIn, Player playerIn, InteractionHand handIn) {
		ItemStack itemstack = playerIn.getItemInHand(handIn);
		InteractionResult FAIL = InteractionResult.FAIL;

		if (itemstack.has(AllDataComponents.SAND_PAPER_POLISHING)) {
			playerIn.startUsingItem(handIn);
			return InteractionResult.PASS;
		}

		InteractionHand otherHand =
			handIn == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
		ItemStack itemInOtherHand = playerIn.getItemInHand(otherHand);
		if (SandPaperPolishingRecipe.canPolish(worldIn, itemInOtherHand)) {
			ItemStack item = itemInOtherHand.copy();
			ItemStack toPolish = item.split(1);
			playerIn.startUsingItem(handIn);
			itemstack.set(AllDataComponents.SAND_PAPER_POLISHING, new SandPaperItemComponent(toPolish));
			playerIn.setItemInHand(otherHand, item);
			return InteractionResult.SUCCESS.heldItemTransformedTo(itemstack);
		}

		BlockHitResult raytraceresult = getPlayerPOVHitResult(worldIn, playerIn, ClipContext.Fluid.NONE);
		Vec3 hitVec = raytraceresult.getLocation();

		AABB bb = new AABB(hitVec, hitVec).inflate(1f);
		ItemEntity pickUp = null;
		for (ItemEntity itemEntity : worldIn.getEntitiesOfClass(ItemEntity.class, bb)) {
			if (!itemEntity.isAlive())
				continue;
			if (itemEntity.position()
				.distanceTo(playerIn.position()) > 3)
				continue;
			ItemStack stack = itemEntity.getItem();
			if (!SandPaperPolishingRecipe.canPolish(worldIn, stack))
				continue;
			pickUp = itemEntity;
			break;
		}

		if (pickUp == null)
			return FAIL;

		ItemStack item = pickUp.getItem()
			.copy();
		ItemStack toPolish = item.split(1);

		playerIn.startUsingItem(handIn);

		if (!worldIn.isClientSide()) {
			itemstack.set(AllDataComponents.SAND_PAPER_POLISHING, new SandPaperItemComponent(toPolish));
			if (item.isEmpty())
				pickUp.discard();
			else
				pickUp.setItem(item);
		}

		return InteractionResult.SUCCESS.heldItemTransformedTo(itemstack);
	}

	@Override
	public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entityLiving) {
		if (!(entityLiving instanceof Player player))
			return stack;
		if (stack.has(AllDataComponents.SAND_PAPER_POLISHING)) {
			ItemStack toPolish = stack.get(AllDataComponents.SAND_PAPER_POLISHING).item();
			//noinspection DataFlowIssue - toPolish won't be null as we do call .has before calling .get
			ItemStack polished =
				SandPaperPolishingRecipe.applyPolish(level, entityLiving.position(), toPolish, stack);

			if (level.isClientSide()) {
				spawnParticles(entityLiving.getEyePosition(1)
					.add(entityLiving.getLookAngle().scale(.5f)), toPolish, level);
				return stack;
			}

			Inventory playerInv = player.getInventory();
			if (!polished.isEmpty()) {
				playerInv.placeItemBackInInventory(polished);
			}

			if (ItemHelper.hasCraftingRemainder(toPolish)) {
				playerInv.placeItemBackInInventory(ItemHelper.craftingRemainder(toPolish));
			}

			stack.remove(AllDataComponents.SAND_PAPER_POLISHING);
			stack.hurtAndBreak(1, entityLiving, entityLiving.getUsedItemHand().asEquipmentSlot());
		}

		return stack;
	}

	public static void spawnParticles(Vec3 location, ItemStack polishedStack, Level world) {
		for (int i = 0; i < 20; i++) {
			Vec3 motion = VecHelper.offsetRandomly(Vec3.ZERO, world.getRandom(), 1 / 8f);
			world.addParticle(ItemHelper.itemParticle(polishedStack), location.x, location.y,
				location.z, motion.x, motion.y, motion.z);
		}
	}

	// PORT(26.1): the result only gates after-use component side effects, which these items do not have.
	@Override
	public boolean releaseUsing(ItemStack stack, Level worldIn, LivingEntity entityLiving, int timeLeft) {
		if (!(entityLiving instanceof Player player))
			return false;
		if (stack.has(AllDataComponents.SAND_PAPER_POLISHING)) {
			ItemStack toPolish = stack.get(AllDataComponents.SAND_PAPER_POLISHING).item();
			//noinspection DataFlowIssue - toPolish won't be null as we do call .has before calling .get
			player.getInventory()
				.placeItemBackInInventory(toPolish);
			stack.remove(AllDataComponents.SAND_PAPER_POLISHING);
		}
		return false;
	}

	@Override
	public InteractionResult useOn(UseOnContext context) {
		Player player = context.getPlayer();
		ItemStack stack = context.getItemInHand();
		Level level = context.getLevel();
		BlockPos pos = context.getClickedPos();
		BlockState state = level.getBlockState(pos);

		BlockState newState = state.getToolModifiedState(context, ItemAbilities.AXE_SCRAPE, false);
		if (newState != null) {
			AllSoundEvents.SANDING_LONG.play(level, player, pos, 1, 1 + (level.getRandom().nextFloat() * 0.5f - 1f) / 5f);
			level.levelEvent(player, LevelEvent.PARTICLES_SCRAPE, pos, 0); // Spawn particles
		} else {
			newState = state.getToolModifiedState(context, ItemAbilities.AXE_WAX_OFF, false);
			if (newState != null) {
				AllSoundEvents.SANDING_LONG.play(level, player, pos, 1,
					1 + (level.getRandom().nextFloat() * 0.5f - 1f) / 5f);
				level.levelEvent(player, LevelEvent.PARTICLES_WAX_OFF, pos, 0); // Spawn particles
			}
		}

		if (newState != null) {
			level.setBlockAndUpdate(pos, newState);
			if (player != null)
				stack.hurtAndBreak(1, player, player.getUsedItemHand().asEquipmentSlot());
			return InteractionResult.SUCCESS;
		}

		return InteractionResult.PASS;
	}

	@Override
	public boolean canPerformAction(ItemInstance stack, ItemAbility itemAbility) {
		return itemAbility == ItemAbilities.AXE_SCRAPE || itemAbility == ItemAbilities.AXE_WAX_OFF;
	}

	// PORT(26.1): LivingEntity#shouldTriggerItemUseEffects/triggerItemUseEffects are gone; per-tick use effects
	// are Item#onUseTick (vanilla's own eating effects now come from the CONSUMABLE component, which sand paper
	// does not have, so there is nothing to suppress). 1.21.1 forced the effects on every tick; so does this.
	@Override
	public void onUseTick(Level level, LivingEntity livingEntity, ItemStack stack, int ticksRemaining) {
		triggerUseEffects(stack, livingEntity, livingEntity.getRandom());
	}

	private void triggerUseEffects(ItemStack stack, LivingEntity entity, RandomSource random) {
		if (stack.has(AllDataComponents.SAND_PAPER_POLISHING)) {
			ItemStack polishing = stack.get(AllDataComponents.SAND_PAPER_POLISHING).item();
			if (!polishing.isEmpty())
				((LivingEntityAccessor) entity).create$callSpawnItemParticles(polishing, 1);
		}

		// After 6 ticks play the sound every 7th
		if ((entity.getTicksUsingItem() - 6) % 7 == 0)
			entity.playSound(AllSoundEvents.SANDING_SHORT.getMainEvent(), 0.9F + 0.2F * random.nextFloat(),
				random.nextFloat() * 0.2F + 0.9F);
	}

	// PORT(26.1): Item#getEatingSound is gone (eating sounds belong to the consumable component); the sanding
	// sound is played directly in triggerUseEffects above.

	@Override
	public ItemUseAnimation getUseAnimation(ItemStack stack) {
		return ItemUseAnimation.EAT;
	}

	@Override
	public int getUseDuration(ItemStack stack, LivingEntity entity) {
		return 32;
	}

	// PORT(26.1): enchantability is the ENCHANTABLE component, set in AllItems (Item.Properties#enchantable(1)).
}
