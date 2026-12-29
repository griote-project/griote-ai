package com.grioteproject.ai.knowledge;

/** What one synchronisation did, in counts of works. {@code skipped}: no embedding model configured. */
public record SyncReport(int indexed, int unchanged, int deleted, int failed, boolean skipped) {

    public static SyncReport skippedRun() {
        return new SyncReport(0, 0, 0, 0, true);
    }
}
