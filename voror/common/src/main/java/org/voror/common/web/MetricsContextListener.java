package org.voror.common.web;

import jakarta.servlet.ServletContextEvent;
import jakarta.servlet.ServletContextListener;
import jakarta.servlet.annotation.WebListener;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.voror.common.config.ConfigManager;
import org.voror.common.metrics.CollectdMetrics;
import org.voror.common.metrics.MetricRegistry;

@WebListener
public class MetricsContextListener implements ServletContextListener {

    private static final Logger log = LoggerFactory.getLogger(MetricsContextListener.class);
    private CollectdMetrics metricsWriter;
    private MetricRegistry metrics;

    @Override
    public void contextInitialized(ServletContextEvent sce) {
        log.info("MetricsContextListener: initializing metrics");

        try {
            ConfigManager cm = ConfigManager.getInstance();
            boolean enabled = cm.getBooleanProperty("metrics.enabled", true);
            if (!enabled) {
                log.info("Metrics disabled");
                return;
            }

            String mode = cm.getOptionalProperty("metrics.collectd.mode").orElse("udp");
            if ("unix-socket".equals(mode)) {
                metricsWriter = new CollectdMetrics(cm.getRequiredProperty("metrics.collectd.socket-path"));
            } else {
                metricsWriter = new CollectdMetrics(
                    cm.getOptionalProperty("metrics.collectd.host").orElse("localhost"),
                    cm.getIntProperty("metrics.collectd.port", 25826)
                );
            }
            String prefix = cm.getOptionalProperty("metrics.collectd.prefix")
                .orElse("voror.vhp-api");
            metrics = new MetricRegistry(metricsWriter, prefix);

            sce.getServletContext().setAttribute("metrics", metrics);
            log.info("Metrics initialized with prefix={}", prefix);
        } catch (Exception e) {
            log.error("Failed to initialize metrics", e);
        }
    }

    @Override
    public void contextDestroyed(ServletContextEvent sce) {
        if (metrics != null) {
            metrics.flush();
        }
        if (metricsWriter != null) {
            metricsWriter.close();
        }
        log.info("MetricsContextListener: metrics shut down");
    }
}
