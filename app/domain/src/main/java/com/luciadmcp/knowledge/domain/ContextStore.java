package com.luciadmcp.knowledge.domain;

import java.util.List;

/** Bundle-local backend port; reads never consult original sources. */
public interface ContextStore {
    PreparationContext context();
    record Cursor(String inventoryDigest, String afterId) {}
    record Page(List<PreparationContext.Unit> units, Cursor next) { public Page { units=List.copyOf(units); } }
    Page units(Cursor cursor,int limit,int maxBytes);
    String content(PreparationContext.Evidence evidence,int maxBytes);
}
