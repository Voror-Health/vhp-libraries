package org.voror.common.util;

import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;

public class StringMemorySaver {
    private static final Charset CHARSET = StandardCharsets.UTF_8;

    private final byte[] bytes;

    public StringMemorySaver(String s) {
        this.bytes = s.getBytes(CHARSET);
    }

    @Override
    public String toString() {
        return new String(bytes, CHARSET);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof StringMemorySaver)) return false;

        StringMemorySaver other = (StringMemorySaver) o;
        if (this.bytes.length != other.bytes.length) return false;

        for (int i = 0; i < this.bytes.length; i++) {
            if (this.bytes[i] != other.bytes[i]) return false;
        }
        return true;
    }

    @Override
    public int hashCode() {
        int h = 1;
        for (byte b : bytes) {
            h = 31 * h + (b & 0xFF);
        }
        return h;
    }
}
