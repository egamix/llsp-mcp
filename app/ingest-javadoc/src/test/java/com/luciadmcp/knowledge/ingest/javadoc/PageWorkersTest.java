package com.luciadmcp.knowledge.ingest.javadoc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class PageWorkersTest {
    private static final List<Integer> ITEMS = IntStream.range(0, 200).boxed().toList();

    @Test
    void resultsKeepTheInputOrderWhateverFinishesFirst() {
        assertEquals(ITEMS, PageWorkers.map(ITEMS, item -> {
            if (item % 17 == 0) pause();
            return item;
        }));
    }

    @Test
    void theEarliestFailingItemsExceptionIsThrownAsItIs() {
        var error = assertThrows(IllegalStateException.class, () -> PageWorkers.map(ITEMS, item -> {
            if (item == 20) { pause(); throw new IllegalStateException("item 20"); }
            if (item == 150) throw new IllegalArgumentException("item 150");
            return item;
        }));
        assertEquals("item 20", error.getMessage());
    }

    private static void pause() {
        try { Thread.sleep(5); } catch (InterruptedException e) { throw new IllegalStateException(e); }
    }
}
