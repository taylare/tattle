package com.tattle.scoring;

import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Supplier;
import org.springframework.stereotype.Component;

/**
 * Makes transactions for the same card take turns, while different cards can still run side by side.
 *
 * <p>A fixed set of locks is shared between cards, so memory stays flat however many cards there are.
 * This works within one running copy of the app. Several copies would need to split the cards between
 * them, for example with a partitioned queue.
 */
@Component
class CardLocks {

    private final ReentrantLock[] locks = new ReentrantLock[32];

    CardLocks() {
        for (int i = 0; i < locks.length; i++) {
            locks[i] = new ReentrantLock();
        }
    }

    <T> T withLock(String cardId, Supplier<T> work) {
        // floorMod because hash codes can be negative
        ReentrantLock lock = locks[Math.floorMod(cardId.hashCode(), locks.length)];
        lock.lock();
        try {
            return work.get();
        } finally {
            lock.unlock();
        }
    }
}
