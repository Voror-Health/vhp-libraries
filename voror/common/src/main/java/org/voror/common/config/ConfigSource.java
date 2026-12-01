package org.voror.common.config;

import java.util.Map;

public interface ConfigSource {
    Map<String, String> load();
    String getType();
}
