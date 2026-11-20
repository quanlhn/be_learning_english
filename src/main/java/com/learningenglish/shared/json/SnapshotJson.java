package com.learningenglish.shared.json;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

/** Stored practice-response snapshots; errors must never include private payloads. */
@Component
public class SnapshotJson {
    private final ObjectMapper mapper;
    public SnapshotJson(ObjectMapper mapper) { this.mapper = mapper; }
    public String write(Object value) {
        try { return mapper.writeValueAsString(value); }
        catch (JsonProcessingException exception) { throw new IllegalStateException("Cannot save practice snapshot."); }
    }
    public <T> T read(String json, Class<T> type) {
        try { return mapper.readValue(json, type); }
        catch (JsonProcessingException exception) { throw new IllegalStateException("Cannot read practice snapshot."); }
    }
    public JsonNode tree(String json) {
        try { return mapper.readTree(json); }
        catch (JsonProcessingException exception) { throw new IllegalStateException("Cannot read practice history."); }
    }
}
