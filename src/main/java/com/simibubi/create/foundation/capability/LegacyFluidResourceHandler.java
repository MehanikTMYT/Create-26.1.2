package com.simibubi.create.foundation.capability;

import java.util.ArrayList;
import java.util.List;

import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.TransferPreconditions;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.SnapshotJournal;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

/**
 * Exposes one of Create's legacy {@link IFluidHandler}s as a NeoForge 26.1 {@code ResourceHandler<FluidResource>}.
 *
 * <p>PORT(26.1): the fluid counterpart of {@link LegacyItemResourceHandler}. Legacy fluid handlers have no
 * per-tank fill/drain, so an indexed insert/extract acts on the whole handler (the legacy semantics); callers that
 * iterate indices still never move more than the amount they ask for. Aborted transactions are undone by the
 * inverse drain/fill.
 */
public class LegacyFluidResourceHandler implements ResourceHandler<FluidResource> {

	private final IFluidHandler handler;
	private final UndoJournal journal = new UndoJournal();

	public LegacyFluidResourceHandler(IFluidHandler handler) {
		this.handler = handler;
	}

	public IFluidHandler legacy() {
		return handler;
	}

	@Override
	public int size() {
		return handler.getTanks();
	}

	@Override
	public FluidResource getResource(int index) {
		return FluidResource.of(handler.getFluidInTank(index));
	}

	@Override
	public long getAmountAsLong(int index) {
		return handler.getFluidInTank(index).getAmount();
	}

	@Override
	public long getCapacityAsLong(int index, FluidResource resource) {
		return handler.getTankCapacity(index);
	}

	@Override
	public boolean isValid(int index, FluidResource resource) {
		return !resource.isEmpty() && handler.isFluidValid(index, resource.toStack(1));
	}

	@Override
	public int insert(int index, FluidResource resource, int amount, TransactionContext transaction) {
		return insert(resource, amount, transaction);
	}

	@Override
	public int insert(FluidResource resource, int amount, TransactionContext transaction) {
		TransferPreconditions.checkNonEmptyNonNegative(resource, amount);
		if (amount == 0)
			return 0;
		int filled = handler.fill(resource.toStack(amount), FluidAction.SIMULATE);
		if (filled <= 0)
			return 0;
		journal.updateSnapshots(transaction);
		filled = handler.fill(resource.toStack(filled), FluidAction.EXECUTE);
		journal.log.add(new Change(resource, filled, true));
		return filled;
	}

	@Override
	public int extract(int index, FluidResource resource, int amount, TransactionContext transaction) {
		return extract(resource, amount, transaction);
	}

	@Override
	public int extract(FluidResource resource, int amount, TransactionContext transaction) {
		TransferPreconditions.checkNonEmptyNonNegative(resource, amount);
		if (amount == 0)
			return 0;
		int drained = handler.drain(resource.toStack(amount), FluidAction.SIMULATE).getAmount();
		if (drained <= 0)
			return 0;
		journal.updateSnapshots(transaction);
		drained = handler.drain(resource.toStack(drained), FluidAction.EXECUTE).getAmount();
		journal.log.add(new Change(resource, drained, false));
		return drained;
	}

	private record Change(FluidResource resource, int amount, boolean filled) {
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
				FluidStack stack = change.resource().toStack(change.amount());
				if (change.filled())
					handler.drain(stack, FluidAction.EXECUTE);
				else
					handler.fill(stack, FluidAction.EXECUTE);
			}
		}

		@Override
		protected void onRootCommit(Integer originalState) {
			log.clear();
		}
	}
}
