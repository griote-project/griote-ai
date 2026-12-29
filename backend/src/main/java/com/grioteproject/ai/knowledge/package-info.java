/**
 * The knowledge base (dossier, sections 5 and 9): ingestion of the works, chunking, embeddings,
 * indexing in the kb schema, and hybrid search. Only this module writes the index; the rest of
 * Griote AI reads it through {@link com.grioteproject.ai.knowledge.KnowledgeSearch}. It knows
 * the sources through the integration contract only.
 */
package com.grioteproject.ai.knowledge;
