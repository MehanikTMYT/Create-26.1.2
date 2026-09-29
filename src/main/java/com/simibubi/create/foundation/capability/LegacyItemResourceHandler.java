package com.simibubi.create.foundation.capability;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.TransferPreconditions;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.SnapshotJournal;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

/**
 * Exposes one of Create's legacy {@link IItemHandler}s as a NeoForge 26.1 {@code ResourceHandler<ItemResource>}.
 *
 * <p>PORT(26.1): the reverse of {@code IItemHandler.of}. NeoForge ships no adapter in this direction, but every
 * Create block entity still stores its inventory as an {@code IItemHandler} while the item capability now has to
 * provide a resource handler. This is the registration-side half of the {@link CreateCapabilities} bridge.
 *
 * <p>Legacy handlers cannot snapshot, so transactions are honoured with an undo log: each change is applied to the
 * handler immediately and recorded; an aborted (nested or root) transaction replays the log backwards. Modifiable
 * handlers are restored exactly via {@code setStackInSlot}; others by the inverse insert/extract, which is exact for
 * every ordinary inventory and best-effort for handlers that refuse the inverse operation.
 */
public class LegacyItemResourceHandler implements ResourceHandler<ItemResource> {

	private final IItemHandler handler;
	private final UndoJournal journal = new UndoJournal();

	public LegacyItemResourceHandler(IItemHandler handler) {
		this.handler = handler;
	}

	public IItemHandler legacy() {
		return handler;
	}

	@Override
	public int size() {
		return handler.getSlots();
	}

	@Override
	public ItemResource getResource(int index) {
		return ItemResource.of(handler.getStackInSlot(index));
	}

	@Override
	public long getAmountAsLong(int index) {
		return handler.getStackInSlot(index).getCount();
	}

	@Override
	public long getCapacityAsLong(int index, ItemResource resource) {
		int limit = handler.getSlotLimit(index);
		return resource.isEmpty() ? limit : Math.min(limit, resource.toStack().getMaxStackSize());
	}

	@Override
	public boolean isValid(int index, ItemResource resource) {
		return !resource.isEmpty() && handler.isItemValid(index, resource.toStack());
	}

	@Override
	public int insert(int index, ItemResource resource, int amount, TransactionContext transaction) {
		TransferPreconditions.checkNonEmptyNonNegative(resource, amount);
		if (amount == 0)
			return 0;
		ItemStack remainder = handler.insertItem(index, resource.toStack(amount), true);
		int inserted = amount - remainder.getCount();
		if (inserted <= 0)
			return 0;
		journal.updateSnapshots(transaction);
		ItemStack before = handler.getStackInSlot(index).copy();
		remainder = handler.insertItem(index, resource.toStack(inserted), false);
		inserted -= remainder.getCount();
		journal.log.add(new Change(index, before, resource, inserted, true));
		return inserted;
	}

	@Override
	public int extract(int index, ItemResource resource, int amount, TransactionContext transaction) {
		TransferPreconditions.checkNonEmptyNonNegative(resource, amount);
		if (amount == 0 || !resource.matches(handler.getStackInSlot(index)))
			return 0;
		int extracted = handler.extractItem(index, amount, true).getCount();
		if (extracted <= 0)
			return 0;
		journal.updateSnapshots(transaction);
		ItemStack before = handler.getStackInSlot(index).copy();
		extracted = handler.extractItem(index, extracted, false).getCount();
		journal.log.add(new Change(index, before, resource, extracted, false));
		return extracted;
	}

	private record Change(int index, ItemStack before, ItemResource resource, int amount, boolean inserted) {
	}

	private class UndoJournal extends SnapshotJournal<Integer> {
		final List<Change> log = new ArrayList<>();

		@Override
		protected Integer createSnapshot() {
			return log.size();
		}

		@Override
		protected void revertToSnapshot(Integer snapshot) {
			for (int i = log.size() - 1; i >= snapshot; i--) {
				Change change = log.remove(i);
				if (handler instanceof IItemHandlerModifiable modifiable)
					modifiable.setStackInSlot(change.index(), change.before());
				else if (change.inserted())
					handler.extractItem(change.index(), change.amount(), false);
				else
					handler.insertItem(change.index(), change.resource().toStack(change.amount()), false);
			}
		}

		@Override
		protected void onRootCommit(Integer originalState) {
			log.clear();
		}
	}
}
