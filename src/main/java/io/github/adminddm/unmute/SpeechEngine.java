package io.github.adminddm.unmute;

/** Boundary between the Fabric mod and the lazily loaded inference runtime. */
public interface SpeechEngine extends AutoCloseable {
    default void warmup() throws Exception {}
    short[] synthesize(String text, Settings.Voice voice) throws Exception;
    @Override void close();
}
