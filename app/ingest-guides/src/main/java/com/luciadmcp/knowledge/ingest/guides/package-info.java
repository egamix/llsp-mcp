/**
 * Story 3.5 guide ingestion: reads the allowlisted guide HTML articles and converted-deck markdown under
 * {@code --guides}, splits each into cited sections ({@code GUIDE} records) and resolves the Luciad names
 * they mention against the catalog. Depends inward on {@code domain} and the engine adapter modules (AD-1).
 * No network, no model.
 */
package com.luciadmcp.knowledge.ingest.guides;
