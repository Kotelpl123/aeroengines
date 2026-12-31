package com.aeroengines.mount;

import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

/**
 * Something that is bolted down: an engine, or the stand under one. All the bolts are put in first, by hand, and
 * tightened after that, one by one; so one number says how far the work has got.
 */
public interface Bolted {
    /** How many bolts belong in it. */
    int bolts();

    /** 0: none is in; {@link #bolts}: all are in, by hand; twice as much: all are tight. */
    int work();

    void setWork(int work);

    /** What keeps anybody from working on it now; null if nothing does. */
    @Nullable
    Component obstacle(boolean loosening);

    default boolean isBolted() {
        return work() >= 2 * bolts();
    }

    default int boltsIn() {
        return Math.min(work(), bolts());
    }

    default int boltsTight() {
        return Math.max(0, work() - bolts());
    }
}
