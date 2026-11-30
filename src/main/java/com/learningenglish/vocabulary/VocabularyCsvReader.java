package com.learningenglish.vocabulary;

import java.io.IOException;
import java.io.PushbackReader;
import java.io.Reader;
import java.util.ArrayList;
import java.util.List;

/** Headerless CSV, including escaped quotes, embedded newlines and trailing empty fields. */
public final class VocabularyCsvReader {
    private static final int MAX_RECORDS = 100_000;
    private static final int MAX_FIELD_LENGTH = 65_536;

    public List<List<String>> read(Reader input) throws IOException {
        var reader = new PushbackReader(input, 1);
        var records = new ArrayList<List<String>>();
        var fields = new ArrayList<String>();
        var value = new StringBuilder();
        boolean quoted = false, closedQuote = false, started = false;
        int next = reader.read();
        if (next == '\uFEFF') { next = reader.read(); }
        while (next != -1) {
            char c = (char) next;
            if (quoted) {
                if (c == '"') {
                    int after = reader.read();
                    if (after == '"') { value.append('"'); }
                    else {
                        quoted = false;
                        closedQuote = true;
                        if (after != -1) { reader.unread(after); }
                    }
                } else { value.append(c); }
            } else if (c == ',') {
                fields.add(value.toString());
                value.setLength(0);
                closedQuote = false;
                started = true;
            } else if (c == '\r' || c == '\n') {
                if (c == '\r') {
                    int after = reader.read();
                    if (after != '\n' && after != -1) { reader.unread(after); }
                }
                if (started || closedQuote || !value.isEmpty() || !fields.isEmpty()) { fields.add(value.toString()); }
                records.add(List.copyOf(fields));
                if (records.size() > MAX_RECORDS) { throw invalid(records.size(), "too many records"); }
                fields.clear();
                value.setLength(0);
                started = false;
                closedQuote = false;
            } else if (c == '"') {
                if (!value.isEmpty() || closedQuote) { throw invalid(records.size() + 1, "unexpected quote"); }
                quoted = true;
                started = true;
            } else {
                if (closedQuote) { throw invalid(records.size() + 1, "characters after closing quote"); }
                value.append(c);
                started = true;
            }
            if (value.length() > MAX_FIELD_LENGTH || fields.size() > 50) {
                throw invalid(records.size() + 1, "record exceeds supported size");
            }
            next = reader.read();
        }
        if (quoted) { throw invalid(records.size() + 1, "unterminated quoted field"); }
        if (started || closedQuote || !value.isEmpty() || !fields.isEmpty()) {
            fields.add(value.toString());
            records.add(List.copyOf(fields));
        }
        if (records.size() > MAX_RECORDS) { throw invalid(records.size(), "too many records"); }
        return List.copyOf(records);
    }

    private IOException invalid(int record, String reason) {
        return new IOException("Invalid CSV record " + record + ": " + reason + ".");
    }
}
