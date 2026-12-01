package org.voror.common.util;

import java.io.Closeable;
import java.io.IOException;

public record MetricsTimer(Closeable context) implements Closeable {
    @Override
    public void close() throws IOException {
        context.close();
    }
}
