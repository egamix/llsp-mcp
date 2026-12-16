package com.luciadmcp.knowledge.cli.embed;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

/** A run that would embed most of the SDK again stops unless it is told to (an empty --out folder, 2026-12-16). */
class EmbeddingRunLargeRunTest {
    @Test void aRunOverTheLimitStopsWithoutTheFlag() {
        var e = assertThrows(IllegalStateException.class, () -> EmbeddingRun.refuseLargeRun(126_381, 126_575, false));
        assertTrue(e.getMessage().startsWith("TEXT_VECTORS_LARGE_RUN: this run would embed 126381 of 126575 passages"), e.getMessage());
        assertTrue(e.getMessage().contains("--new-text-vectors") && e.getMessage().contains(".vectors"), e.getMessage());
    }

    @Test void smallRunsAndFlaggedRunsGoAhead() {
        assertDoesNotThrow(() -> EmbeddingRun.refuseLargeRun(1_253, 126_575, false));
        assertDoesNotThrow(() -> EmbeddingRun.refuseLargeRun(EmbeddingRun.LARGE_RUN, 126_575, false));
        assertDoesNotThrow(() -> EmbeddingRun.refuseLargeRun(126_381, 126_575, true));
        assertDoesNotThrow(() -> EmbeddingRun.refuseLargeRun(0, 0, false));
    }
}
