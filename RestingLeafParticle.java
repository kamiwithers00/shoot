package dev.fallenleaves;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A leaf that has landed. It is an ordinary vanilla particle (same sprite, tint and render layer
 * as the falling leaf it replaces), so it is drawn by the stock particle pipeline. That is what
 * keeps it compatible with Vulkan and with Sodium-style renderers: this mod never issues draw
 * calls of its own.
 *
 * Behaviour: lies flat, can be shoved by entities, flutters if kicked hard, floats at the water
 * surface with low friction, falls again if its support disappears.
 */
public class RestingLeafParticle extends SingleQuadParticle {
	private static int live = 0;

	public static boolean hasRoom() {
		return live < LeafConfig.MAX_RESTING;
	}

	private final Layer layer;
	private final float baseSize;
	private final float phase;

	private float yaw;
	private float oYaw;
	private float spin;

	private int restAge;
	private int restLife;
	private boolean released;

	private boolean inWater;
	private boolean hasSurface;
	private boolean buried;
	private double surfaceY;

	public RestingLeafParticle(ClientLevel level, double x, double y, double z,
			TextureAtlasSprite sprite, Layer layer, float r, float g, float b, float size) {
		super(level, x, y, z, sprite);
		live++;
		this.layer = layer;
		this.rCol = r;
		this.gCol = g;
		this.bCol = b;
		this.quadSize = size;
		this.baseSize = size;
		this.xd = 0;
		this.yd = 0;
		this.zd = 0;
		this.phase = this.random.nextFloat() * Mth.TWO_PI;
		this.yaw = this.random.nextFloat() * Mth.TWO_PI;
		this.oYaw = this.yaw;

		boolean wet = level.getFluidState(BlockPos.containing(x, y, z)).is(FluidTags.WATER);
		int min = wet ? LeafConfig.WATER_LIFE_MIN : LeafConfig.GROUND_LIFE_MIN;
		int max = wet ? LeafConfig.WATER_LIFE_MAX : LeafConfig.GROUND_LIFE_MAX;
		this.restLife = min + this.random.nextInt(Math.max(1, max - min));
	}

	@Override
	public Layer getLayer() {
		return this.layer;
	}

	/** Lay the quad flat (normal pointing up) instead of facing the camera, with a yaw spin. */
	@Override
	public FacingCameraMode getFacingCameraMode() {
		return (quaternion, camera, partialTick) -> {
			float a = Mth.lerp(partialTick, this.oYaw, this.yaw);
			quaternion.rotationX(-Mth.HALF_PI).rotateZ(a);
		};
	}

	@Override
	public void remove() {
		if (!this.released) {
			this.released = true;
			live--;
		}
		super.remove();
	}

	@Override
	public void tick() {
		this.xo = this.x;
		this.yo = this.y;
		this.zo = this.z;
		this.oYaw = this.yaw;

		this.restAge++;
		if (this.restAge >= this.restLife) {
			this.remove();
			return;
		}

		Minecraft mc = Minecraft.getInstance();
		if (mc.player != null && mc.player.distanceToSqr(this.x, this.y, this.z) > LeafConfig.CULL_DIST_SQ) {
			this.remove();
			return;
		}

		this.findSurface();
		if (this.buried) {
			this.remove();
			return;
		}

		if ((this.restAge & 1) == 0) {
			this.pushFromEntities();
		}

		double restY = this.inWater
				? this.surfaceY - 0.03
				: this.surfaceY + LeafConfig.REST_OFFSET;
		boolean grounded = this.hasSurface && this.yd <= 0.0 && this.y <= restY + 0.03;

		double[] wind = new double[2];
		LeafWind.sample(this.level, this.x, this.z, wind);

		double friction;
		if (grounded) {
			this.yd = 0.0;
			if (this.inWater) {
				double bob = 0.010 * Math.sin(this.restAge * 0.12 + this.phase);
				this.y += (restY + bob - this.y) * 0.35;
				// Wind skims leaves across the water surface.
				this.xd += wind[0] * 0.35;
				this.zd += wind[1] * 0.35;
				this.spin += (this.random.nextFloat() - 0.5F) * 0.004F;
				friction = LeafConfig.WATER_FRICTION;
			} else {
				this.y = restY;
				friction = LeafConfig.GROUND_FRICTION;
			}
		} else {
			// Kicked up or unsupported: flutter down slowly, drifting with the wind.
			this.yd = Math.max(this.yd - 0.003, -0.045);
			this.xd += wind[0] * 0.5;
			this.zd += wind[1] * 0.5;
			this.spin += (this.random.nextFloat() - 0.5F) * 0.02F;
			friction = 0.90;
			this.y += this.yd;
			if (this.hasSurface && this.y < restY) {
				this.y = restY;
				this.yd = 0.0;
			}
		}

		this.xd *= friction;
		this.zd *= friction;
		if (Math.abs(this.xd) < 1.0E-4) this.xd = 0.0;
		if (Math.abs(this.zd) < 1.0E-4) this.zd = 0.0;

		double nx = this.x + this.xd;
		if (this.blocked(nx, this.z)) {
			this.xd = 0.0;
		} else {
			this.x = nx;
		}
		double nz = this.z + this.zd;
		if (this.blocked(this.x, nz)) {
			this.zd = 0.0;
		} else {
			this.z = nz;
		}

		this.yaw += this.spin;
		this.spin *= 0.9F;

		float left = this.restLife - this.restAge;
		this.quadSize = this.baseSize * Math.min(1.0F, left / LeafConfig.FADE_TICKS);

		this.setPos(this.x, this.y, this.z);
	}

	/** Works out what the leaf is resting on: water surface, block top, or nothing. */
	private void findSurface() {
		this.hasSurface = false;
		this.inWater = false;
		this.buried = false;

		BlockPos bp = BlockPos.containing(this.x, this.y, this.z);

		// Inside water: climb to the top of the column.
		FluidState here = this.level.getFluidState(bp);
		if (here.is(FluidTags.WATER)) {
			BlockPos top = bp;
			for (int i = 0; i < 8 && this.level.getFluidState(top.above()).is(FluidTags.WATER); i++) {
				top = top.above();
			}
			this.surfaceY = top.getY() + this.level.getFluidState(top).getHeight(this.level, top);
			this.inWater = true;
			this.hasSurface = true;
			return;
		}

		for (int dy = 0; dy >= -1; dy--) {
			BlockPos p = bp.offset(0, dy, 0);

			FluidState f = this.level.getFluidState(p);
			if (f.is(FluidTags.WATER)) {
				this.surfaceY = p.getY() + f.getHeight(this.level, p);
				this.inWater = true;
				this.hasSurface = true;
				return;
			}

			BlockState state = this.level.getBlockState(p);
			VoxelShape shape = state.getCollisionShape(this.level, p);
			if (!shape.isEmpty()) {
				double top = p.getY() + shape.max(Direction.Axis.Y);
				if (dy == 0 && top - this.y > 0.6) {
					// A block was placed on top of the leaf.
					this.buried = true;
					return;
				}
				this.surfaceY = top;
				this.hasSurface = true;
				return;
			}
		}
	}

	/** True if moving to (bx, bz) would run into something taller than a small step. */
	private boolean blocked(double bx, double bz) {
		BlockPos p = BlockPos.containing(bx, this.y + 0.02, bz);
		BlockState state = this.level.getBlockState(p);
		VoxelShape shape = state.getCollisionShape(this.level, p);
		if (shape.isEmpty()) {
			return false;
		}
		double top = p.getY() + shape.max(Direction.Axis.Y);
		return top - this.y > 0.6;
	}

	/** Shoves the leaf away from, and along with, any entity touching it. */
	private void pushFromEntities() {
		AABB box = new AABB(this.x - 0.1, this.y - 0.06, this.z - 0.1,
				this.x + 0.1, this.y + 0.14, this.z + 0.1);
		for (Entity e : this.level.getEntities((Entity) null, box)) {
			if (e.isSpectator()) {
				continue;
			}
			Vec3 m = e.getDeltaMovement();
			double speed = Math.sqrt(m.x * m.x + m.z * m.z);

			double ax = this.x - e.getX();
			double az = this.z - e.getZ();
			double ad = Math.sqrt(ax * ax + az * az);
			if (ad < 1.0E-3) {
				double ang = this.random.nextDouble() * Math.PI * 2.0;
				ax = Math.cos(ang);
				az = Math.sin(ang);
			} else {
				ax /= ad;
				az /= ad;
			}

			double strength = Math.min(LeafConfig.PUSH_MAX,
					LeafConfig.PUSH_BASE + speed * LeafConfig.PUSH_PER_SPEED);

			// Still entities nudge leaves outward; moving ones sweep them along their path.
			double dx = ax * 0.5;
			double dz = az * 0.5;
			if (speed > 1.0E-3) {
				dx += m.x / speed * 0.5;
				dz += m.z / speed * 0.5;
			}
			this.xd += dx * strength;
			this.zd += dz * strength;
			this.spin += (this.random.nextFloat() - 0.5F) * (float) strength * 1.5F;

			if (strength > 0.09) {
				this.yd = 0.02 + strength * 0.2;
			}
		}
	}
}
