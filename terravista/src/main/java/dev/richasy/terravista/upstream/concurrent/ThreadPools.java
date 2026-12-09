package dev.richasy.terravista.upstream.concurrent;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ThreadPools {
	public static final ExecutorService WORLD_GEN = Executors.newFixedThreadPool(availableProcessors(), task -> {
		Thread thread = new Thread(task, "TerraVista-Generation");
		thread.setDaemon(true);
		return thread;
	});
	
	public static int availableProcessors() {
		return Math.max(1, Math.min(4, Runtime.getRuntime().availableProcessors()));
	}
}