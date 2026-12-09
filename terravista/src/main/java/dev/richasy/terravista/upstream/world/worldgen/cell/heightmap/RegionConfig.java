package dev.richasy.terravista.upstream.world.worldgen.cell.heightmap;

import dev.richasy.terravista.upstream.world.worldgen.noise.module.Noise;

public record RegionConfig(int seed, int scale, Noise warpX, Noise warpZ, float warpStrength) {
}
