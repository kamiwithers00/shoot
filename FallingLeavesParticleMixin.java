package dev.fallenleaves.mixin;

import com.mojang.logging.LogUtils;
import dev.fallenleaves.LeafWind;
import dev.fallenleaves.RestingLeafParticle;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.FallingLeavesParticle;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import org.slf4j.Logger;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Hooks the vanilla falling-leaf particle (the one spawned by leaf blocks since 1.21.5):
 * - while it is in the air, it is nudged by the soft wind;
 * - when it touches the ground or water, it is swapped for a {@link RestingLeafParticle}.
 *
 * Extending SingleQuadParticle lets us read the inherited fields (x, y, z, onGround, sprite, ...)
 * directly, with no @Shadow needed, so a rename shows up as a compile error instead of a crash.
 */
@Mixin(FallingLeavesParticle.class)
public abstract class FallingLeavesParticleMixin extends SingleQuadParticle {
	@Unique
	private static final Logger FALLENLEAVES_LOG = LogUtils.getLogger();

	@Unique
	private boolean fallenleaves$handled;

	@Unique
	private static boolean fallenleaves$warned;

	// Required by javac only; Mixin never calls this.
	protected FallingLeavesParticleMixin(ClientLevel level, double x, double y, double z, TextureAtlasSprite sprite) {
		super(level, x, y, z, sprite);
	}

	@Inject(method = "tick", at = @At("RETURN"), require = 0)
	private void fallenleaves$afterTick(CallbackInfo ci) {
		if (this.fallenleaves$handled) {
			return;
		}
		try {
			boolean water = this.level.getFluidState(BlockPos.containing(this.x, this.y, this.z)).is(FluidTags.WATER);
			if (this.onGround || water) {
				this.fallenleaves$handled = true;
				if (RestingLeafParticle.hasRoom()) {
					RestingLeafParticle resting = new RestingLeafParticle(
							this.level, this.x, this.y, this.z,
							this.sprite, this.getLayer(),
							this.rCol, this.gCol, this.bCol,
							this.getQuadSize(1.0F));
					Minecraft.getInstance().particleEngine.add(resting);
				}
				this.remove();
				return;
			}

			// Soft wind while airborne. Skip the push if it would shove the leaf into a block.
			double[] wind = new double[2];
			LeafWind.sample(this.level, this.x, this.z, wind);
			double nx = this.x + wind[0];
			double nz = this.z + wind[1];
			BlockPos target = BlockPos.containing(nx, this.y, nz);
			if (this.level.getBlockState(target).getCollisionShape(this.level, target).isEmpty()) {
				this.setPos(nx, this.y, nz);
			}
		} catch (Throwable t) {
			// Never let a cosmetic mod take the game down; fall back to vanilla behaviour.
			this.fallenleaves$handled = true;
			if (!fallenleaves$warned) {
				fallenleaves$warned = true;
				FALLENLEAVES_LOG.warn("[fallenleaves] leaf hook failed, using vanilla behaviour", t);
			}
		}
	}
}
