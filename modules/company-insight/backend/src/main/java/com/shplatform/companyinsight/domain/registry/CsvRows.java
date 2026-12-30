package com.shplatform.companyinsight.domain.registry;

import java.io.Closeable;
import java.io.IOException;
import java.io.Reader;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;

/**
 * RFC4180 스타일 CSV를 스트리밍으로 읽어 헤더 기준 맵으로 반환한다.
 */
public final class CsvRows implements Iterator<Map<String, String>>, Closeable {

    private final Reader in;
    private final String[] header;
    private String[] pending;
    private boolean loaded;

    CsvRows(Reader reader) throws IOException {
        this.in = reader instanceof java.io.PushbackReader pr ? pr : new java.io.PushbackReader(reader, 1);
        this.header = readRecord();
    }

    String[] header() {
        return header;
    }

    @Override
    public boolean hasNext() {
        if (!loaded) {
            try {
                pending = readRecord();
            } catch (IOException ex) {
                throw new IllegalStateException("CSV를 읽을 수 없습니다", ex);
            }
            loaded = true;
        }
        return pending != null;
    }

    @Override
    public Map<String, String> next() {
        if (!hasNext()) {
            throw new NoSuchElementException();
        }
        String[] values = pending;
        pending = null;
        loaded = false;
        Map<String, String> row = new LinkedHashMap<>();
        for (int i = 0; i < header.length; i++) {
            row.put(header[i], i < values.length ? values[i] : "");
        }
        return row;
    }

    @Override
    public void close() throws IOException {
        in.close();
    }

    private String[] readRecord() throws IOException {
        java.io.PushbackReader pr = (java.io.PushbackReader) in;
        List<String> fields = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        boolean inQuotes = false;
        boolean any = false;
        int c;
        while ((c = pr.read()) != -1) {
            any = true;
            if (inQuotes) {
                if (c == '"') {
                    int n = pr.read();
                    if (n == '"') {
                        cur.append('"');
                    } else {
                        inQuotes = false;
                        if (n != -1) pr.unread(n);
                    }
                } else {
                    cur.append((char) c);
                }
            } else if (c == '"' && cur.length() == 0) {
                inQuotes = true;
            } else if (c == ',') {
                fields.add(cur.toString());
                cur.setLength(0);
            } else if (c == '\r') {
                int n = pr.read();
                if (n != '\n' && n != -1) pr.unread(n);
                fields.add(cur.toString());
                return fields.toArray(String[]::new);
            } else if (c == '\n') {
                fields.add(cur.toString());
                return fields.toArray(String[]::new);
            } else {
                cur.append((char) c);
            }
        }
        if (!any && fields.isEmpty() && cur.length() == 0) {
            return null;
        }
        fields.add(cur.toString());
        return fields.toArray(String[]::new);
    }
}
