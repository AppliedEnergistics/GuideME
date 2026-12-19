package guideme.fabric.util;

import java.util.Objects;
import java.util.function.Supplier;
import org.jetbrains.annotations.Nullable;

/**
 * A value computed on first use and kept until {@link #invalidate()}. The Fabric counterpart of NeoForge's
 * {@code net.neoforged.neoforge.common.util.Lazy}, which the navigation tree uses for its item icons (same methods and
 * behavior: thread-safe, the supplier must not return null).
 */
public final class Lazy<T> implements Supplier<T> {
    private final Supplier<T> delegate;
    @Nullable
    private volatile T cachedValue;

    private Lazy(Supplier<T> delegate) {
        this.delegate = Objects.requireNonNull(delegate, "delegate");
    }

    public static <T> Lazy<T> of(Supplier<T> supplier) {
        return new Lazy<>(supplier);
    }

    @Override
    public T get() {
        T value = cachedValue;
        if (value == null) {
            synchronized (this) {
                value = cachedValue;
                if (value == null) {
                    value = delegate.get();
                    if (value == null) {
                        throw new IllegalStateException("Lazy value cannot be null, but supplier returned null: "
                                + delegate);
                    }
                    cachedValue = value;
                }
            }
        }
        return value;
    }

    /**
     * Drops the cached value: the next {@link #get()} calls the supplier again.
     */
    public synchronized void invalidate() {
        cachedValue = null;
    }
}
