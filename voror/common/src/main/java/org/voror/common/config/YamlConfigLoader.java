package org.voror.common.config;

import com.fasterxml.jackson.dataformat.yaml.YAMLMapper;

import java.io.File;
import java.util.HashMap;
import java.util.Map;

public class YamlConfigLoader implements ConfigSource {

    private final String filePath;

    public YamlConfigLoader(String filePath) {
        this.filePath = filePath;
    }

    @Override
    @SuppressWarnings("unchecked")
    public Map<String, String> load() {
        Map<String, String> result = new HashMap<>();
        try {
            YAMLMapper mapper = new YAMLMapper();
            Object node = mapper.readValue(new File(filePath), Object.class);
            flatten("", node, result);
        } catch (Exception e) {
            throw new RuntimeException("Failed to load YAML config: " + filePath, e);
        }
        return result;
    }

    private void flatten(String prefix, Object node, Map<String, String> result) {
        if (node instanceof Map<?, ?> map) {
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                String key = prefix.isEmpty() ? String.valueOf(entry.getKey())
                        : prefix + "." + entry.getKey();
                flatten(key, entry.getValue(), result);
            }
        } else {
            result.put(prefix, String.valueOf(node));
        }
    }

    @Override
    public String getType() { return "yaml"; }
}
