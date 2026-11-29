package dev.fallenleaves;

import net.minecraft.world.level.Level;

/**
 * A soft, purely visual wind field. It is deterministic from the game time and position, so it
 * needs no networking or saved state, and every leaf in the same area is pushed the same way.
 */
public final class LeafWind {
	private LeafWind() {}

	/**
	 * Samples the wind at a spot.
	 *
	 * @param out receives {x, z} drift in blocks per tick
	 */
	public static void sample(Level level, double x, double z, double[] out) {
		double t = level.getGameTime();

		// Slowly wandering direction, with a little spatial variation so gusts roll across the map.
		double dir = 0.9
				+ 0.55 * Math.sin(t * 0.0006)
				+ 0.30 * Math.sin(t * 0.0017 + 1.7)
				+ 0.25 * Math.sin(x * 0.020 + z * 0.013 + t * 0.002);

		// Gusts: a fast wave times a slow envelope, both moving through space.
		double gust = 0.5 + 0.5 * Math.sin(t * 0.011 + x * 0.045 + z * 0.031);
		gust *= 0.5 + 0.5 * Math.sin(t * 0.0037 - x * 0.017 + 2.1);

		double speed = LeafConfig.WIND_BASE + LeafConfig.WIND_GUST * gust;
		speed *= 1.0 + LeafConfig.RAIN_WIND_BONUS * level.getRainLevel(1.0F);

		out[0] = Math.cos(dir) * speed;
		out[1] = Math.sin(dir) * speed;
	}
}
