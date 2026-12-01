package org.voror.common.metrics;

public class MetricsHelper {

    public static String getHostName() {
        try {
            return java.net.InetAddress.getLocalHost().getHostName();
        } catch (Exception e) {
            return "unknown";
        }
    }

    public static org.voror.common.util.MetricsTimer recordTime(String metricName) {
        java.io.Closeable noOp = () -> {};
        return new org.voror.common.util.MetricsTimer(noOp);
    }
}
