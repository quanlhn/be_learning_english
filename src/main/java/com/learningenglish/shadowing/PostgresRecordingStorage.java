package com.learningenglish.shadowing;

import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
public class PostgresRecordingStorage implements RecordingStorage {
    private final JdbcTemplate jdbc;
    public PostgresRecordingStorage(JdbcTemplate jdbc) { this.jdbc=jdbc; }
    @Override public void write(UUID mediaId,byte[] bytes) { jdbc.update("UPDATE shadowing_media SET payload=? WHERE id=?",bytes,mediaId); }
    @Override public byte[] read(UUID mediaId) {
        return jdbc.query("SELECT payload FROM shadowing_media WHERE id=? AND deleted_at IS NULL AND payload IS NOT NULL",
                (rs,n)->rs.getBytes(1),mediaId).stream().findFirst().orElseThrow(ShadowingProblem::missing);
    }
    @Override public void remove(UUID mediaId) { jdbc.update("UPDATE shadowing_media SET payload=NULL, deleted_at=CURRENT_TIMESTAMP WHERE id=? AND deleted_at IS NULL",mediaId); }
}
