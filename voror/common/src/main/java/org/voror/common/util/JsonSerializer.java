package org.voror.common.util;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;

public class JsonSerializer {
    private static final ObjectMapper MAPPER = new ObjectMapper();

    public static String serialize(Object source) {
        try {
            return MAPPER.writeValueAsString(source);
        } catch (JsonProcessingException e) {
            throw new RuntimeException("Failed to serialize object", e);
        }
    }

    public static byte[] serializeAsBytes(Object source) {
        return serialize(source).getBytes(StandardCharsets.UTF_8);
    }

    public static <T> T deserialize(String value, Class<T> classOfT) {
        try {
            return MAPPER.readValue(value, classOfT);
        } catch (JsonProcessingException e) {
            throw new RuntimeException("Failed to deserialize JSON", e);
        }
    }
}
