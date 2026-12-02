package me.awabi2048.mwmplaceholder;

import static org.junit.jupiter.api.Assertions.*;
import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;

class OwnerNamesTest {
    @Test void knownOfflineOwnerNameIsCachedAcrossRepeatedRefreshes() {
        AtomicInteger reads = new AtomicInteger();
        var names = new OwnerNames(id -> { reads.incrementAndGet(); return "OfflineOwner"; }, () -> 0);
        UUID owner = UUID.randomUUID();
        for (int i = 0; i < 100; i++) assertEquals("OfflineOwner", names.name(owner));
        assertEquals(1, reads.get());
    }

    @Test void unresolvedOwnerIsCachedAndUsesExistingUuidFallback() {
        AtomicInteger reads = new AtomicInteger();
        AtomicLong now = new AtomicLong();
        var names = new OwnerNames(id -> { reads.incrementAndGet(); return null; }, now::get);
        UUID owner = UUID.randomUUID();
        for (int i = 0; i < 100; i++) assertEquals(owner.toString(), OwnerNames.display(owner, names.name(owner)));
        assertEquals(1, reads.get());
        now.set(Duration.ofMinutes(5).toNanos());
        names.prune();
        assertNull(names.name(owner));
        assertEquals(2, reads.get());
        names.remember(owner, "NewOwnerName");
        assertEquals("NewOwnerName", names.name(owner));
        names.clear();
        assertNull(names.name(owner));
    }
}
