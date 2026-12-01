package org.voror.common.util;

import java.io.IOException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

public class Resources {

    public static String getResourceAsString(String resourceName) throws IOException {
        URL url = getResourceAsURLObject(resourceName);
        try (var is = url.openStream()) {
            return new String(is.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    public static byte[] getResourceAsBytes(String resourceName) throws IOException {
        URL url = getResourceAsURLObject(resourceName);
        try (var is = url.openStream()) {
            return is.readAllBytes();
        }
    }

    public static URL getResourceAsURLObject(String resourceName) throws IOException {
        URL url = Thread.currentThread().getContextClassLoader().getResource(resourceName);
        if (url == null) {
            throw new IOException("Resource not found: " + resourceName);
        }
        return url;
    }
}
