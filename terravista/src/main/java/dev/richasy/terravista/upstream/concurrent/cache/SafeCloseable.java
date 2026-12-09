package dev.richasy.terravista.upstream.concurrent.cache;

public interface SafeCloseable extends AutoCloseable {
    void close();
}
