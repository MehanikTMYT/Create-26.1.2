package com.simibubi.create.content.decoration.girder;

import com.simibubi.create.foundation.data.AssetLookup;
import com.simibubi.create.foundation.data.CreateBlockStateModels;
import com.simibubi.create.foundation.data.CreateOrientation.Rotation;
import com.tterrag.registrate.providers.DataGenContext;
import com.tterrag.registrate.providers.generators.RegistrateBlockModelGenerator;

import net.createmod.catnip.api.data.Iterate;
import net.minecraft.client.data.models.blockstates.ConditionBuilder;
import net.minecraft.client.data.models.blockstates.MultiPartGenerator;
import net.minecraft.core.Direction.Axis;
import net.minecraft.world.level.block.Block;

/**
 * Girders, as a multipart: each case applies its own model when its conditions hold.
 *
 * <p>The old builder chained {@code .condition(...)} calls that were implicitly ANDed and finished with
 * {@code .end()}. 26.1.2 says the same thing with a {@link ConditionBuilder} whose {@code term} calls AND in the
 * same way, and {@link MultiPartGenerator#with} instead of the part/end pair. Nothing about which model applies
 * under which conditions changes here, and the frozen resources are what proves that.
 */
public class GirderBlockStateGenerator {

	public static void blockStateWithShaft(DataGenContext<Block, GirderEncasedShaftBlock> c,
		RegistrateBlockModelGenerator p) {
		p.blockStateOutput.accept(MultiPartGenerator.multiPart(c.get())
			.with(new ConditionBuilder().term(GirderEncasedShaftBlock.HORIZONTAL_AXIS, Axis.Z),
				AssetLookup.partialBaseModel(c, p))
			.with(new ConditionBuilder().term(GirderEncasedShaftBlock.HORIZONTAL_AXIS, Axis.X),
				AssetLookup.partialBaseModel(c, p)
					.with(CreateBlockStateModels.rotate(new Rotation(0, 90))))
			.with(new ConditionBuilder().term(GirderEncasedShaftBlock.TOP, true),
				AssetLookup.partialBaseModel(c, p, "top"))
			.with(new ConditionBuilder().term(GirderEncasedShaftBlock.BOTTOM, true),
				AssetLookup.partialBaseModel(c, p, "bottom")));
	}

	public static void blockState(DataGenContext<Block, GirderBlock> c, RegistrateBlockModelGenerator p) {
		MultiPartGenerator builder = MultiPartGenerator.multiPart(c.get())
			.with(new ConditionBuilder().term(GirderBlock.X, false)
				.term(GirderBlock.Z, false), AssetLookup.partialBaseModel(c, p, "pole"))
			.with(new ConditionBuilder().term(GirderBlock.X, true), AssetLookup.partialBaseModel(c, p, "x"))
			.with(new ConditionBuilder().term(GirderBlock.Z, true), AssetLookup.partialBaseModel(c, p, "z"));

		// The top and bottom caps exist once per orientation, so the two cases are not interchangeable and the
		// loop is not a shorthand for one of them.
		for (boolean x : Iterate.trueAndFalse) {
			builder = builder
				.with(new ConditionBuilder().term(GirderBlock.TOP, true)
					.term(GirderBlock.X, x)
					.term(GirderBlock.Z, !x), AssetLookup.partialBaseModel(c, p, "top"))
				.with(new ConditionBuilder().term(GirderBlock.BOTTOM, true)
					.term(GirderBlock.X, x)
					.term(GirderBlock.Z, !x), AssetLookup.partialBaseModel(c, p, "bottom"));
		}

		p.blockStateOutput.accept(builder
			.with(new ConditionBuilder().term(GirderBlock.X, true)
				.term(GirderBlock.Z, true), AssetLookup.partialBaseModel(c, p, "cross")));
	}

}
