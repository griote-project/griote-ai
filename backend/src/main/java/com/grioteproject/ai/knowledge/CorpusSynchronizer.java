package com.grioteproject.ai.knowledge;

/** Brings the index in line with the source of works: new, changed, withdrawn. */
public interface CorpusSynchronizer {

    SyncReport synchronize();
}
