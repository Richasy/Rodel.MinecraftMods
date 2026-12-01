package dev.richasy.terravista.terrain;

import java.util.Locale;

public final class TerrainBenchmark {
    public static void main(String[] args) {
        for (TerrainProfile profile : TerrainProfile.values()) {
            TerrainKernel kernel = new TerrainKernel(12345, profile);
            for (int pass = 0; pass < 3; pass++) {
                TerrainKernel.Cursor cursor = kernel.cursor();
                long start = System.nanoTime();
                double checksum = 0;
                for (int z = 2048; z < 2304; z += 4) {
                    for (int x = 2048; x < 2304; x += 4) {
                        for (TerrainKernel.Channel channel : TerrainKernel.Channel.values()) {
                            checksum += cursor.sample(channel, x, z);
                        }
                    }
                }
                double milliseconds = (System.nanoTime() - start) / 1_000_000.0;
                System.out.printf(Locale.ROOT,
                        "%s pass=%d columns=4096 channels=6 ms=%.2f tiles=%d cached_MiB=%.2f checksum=%.5f%n",
                        profile.id, pass, milliseconds, kernel.generatedTiles(),
                        kernel.cachedBytes() / 1048576.0, checksum);
            }
        }
    }
}
