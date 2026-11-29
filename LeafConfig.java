package dev.fallenleaves;

/** All tuning knobs in one place. Distances are blocks, velocities are blocks per tick. */
public final class LeafConfig {
	private LeafConfig() {}

	// ---- Wind (applied to airborne leaves, and gently to leaves floating on water) ----
	/** Constant background drift. */
	public static final double WIND_BASE = 0.006;
	/** Extra drift added at the peak of a gust. */
	public static final double WIND_GUST = 0.010;
	/** Wind is multiplied by (1 + this * rainLevel). */
	public static final double RAIN_WIND_BONUS = 1.5;

	// ---- Resting leaves ----
	/** How long a leaf stays on the ground, in ticks (random between min and max). */
	public static final int GROUND_LIFE_MIN = 20 * 45;
	public static final int GROUND_LIFE_MAX = 20 * 90;
	/** Leaves on water last a bit longer. */
	public static final int WATER_LIFE_MIN = 20 * 60;
	public static final int WATER_LIFE_MAX = 20 * 120;
	/** The leaf shrinks away over this many ticks at the end of its life. */
	public static final int FADE_TICKS = 40;
	/** Hard cap on simultaneous resting leaves (protects FPS). New landings are just dropped past this. */
	public static final int MAX_RESTING = 500;
	/** Leaves farther than this from the player are discarded (squared distance). */
	public static final double CULL_DIST_SQ = 48.0 * 48.0;

	// ---- Friction (velocity multiplier per tick; closer to 1 = more slippery) ----
	public static final double GROUND_FRICTION = 0.55;
	public static final double WATER_FRICTION = 0.94;

	// ---- Pushing by entities ----
	public static final double PUSH_BASE = 0.02;
	/** Extra push per block/tick of the entity's horizontal speed. */
	public static final double PUSH_PER_SPEED = 0.8;
	public static final double PUSH_MAX = 0.22;

	/** Keeps the flat quad just above the surface so it does not z-fight. */
	public static final double REST_OFFSET = 0.008;
}
