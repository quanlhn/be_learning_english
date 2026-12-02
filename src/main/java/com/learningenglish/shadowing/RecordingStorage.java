package com.learningenglish.shadowing;

import java.util.UUID;

/** Binary storage boundary. Metadata and access control stay in the shadowing module. */
public interface RecordingStorage {
    void write(UUID mediaId, byte[] bytes);
    byte[] read(UUID mediaId);
    void remove(UUID mediaId);
}
