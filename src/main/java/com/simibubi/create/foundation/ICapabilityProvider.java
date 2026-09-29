package com.simibubi.create.foundation;

import java.util.function.Supplier;
import java.util.function.Function;

import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.Nullable;

import net.neoforged.neoforge.capabilities.BlockCapabilityCache;

public interface ICapabilityProvider<T> {
	@Nullable
	T getCapability();

	/**
	 * PORT(26.1): capabilities now yield {@code ResourceHandler}s while Create's transfer code consumes the legacy
	 * handlers; {@code provider.map(CreateCapabilities::legacyFluids)} keeps caching and invalidation intact.
	 */
	default <R> ICapabilityProvider<R> map(Function<? super T, ? extends @Nullable R> mapper) {
		ICapabilityProvider<T> self = this;
		return () -> {
			T capability = self.getCapability();
			return capability == null ? null : mapper.apply(capability);
		};
	}

	static <T, C> ICapabilityProvider<T> of(Function<Runnable, BlockCapabilityCache<T, C>> cacheFactory) {
		return new BlockCapabilityCacheProvider<>(cacheFactory);
	}

	static <T> ICapabilityProvider<T> of(Supplier<T> supplier) {
		return new SupplierProvider<>(supplier);
	}

	static <T> ICapabilityProvider<T> of(T cap) {
		return new SimpleProvider<>(cap);
	}

	@ApiStatus.Internal
	class BlockCapabilityCacheProvider<T, C> implements ICapabilityProvider<T> {
		private final BlockCapabilityCache<T, C> inner;
		private volatile boolean invalid;

		private BlockCapabilityCacheProvider(Function<Runnable, BlockCapabilityCache<T, C>> cacheFactory) {
			this.invalid = false;
			this.inner = cacheFactory == null ? null :
				cacheFactory.apply(() -> this.invalid = true);
		}

		@Override
		public @Nullable T getCapability() {
			return inner == null || invalid ? null : inner.getCapability();
		}
	}

	class SupplierProvider<T> implements ICapabilityProvider<T> {
		private final Supplier<T> inner;

		private SupplierProvider(Supplier<T> inner) {
			this.inner = inner;
		}

		@Override
		public @Nullable T getCapability() {
			return inner == null ? null : inner.get();
		}
	}

	@ApiStatus.Internal
	class SimpleProvider<T> implements ICapabilityProvider<T> {
		private final T inner;

		private SimpleProvider(T inner) {
			this.inner = inner;
		}

		@Override
		public @Nullable T getCapability() {
			return inner;
		}
	}
}
