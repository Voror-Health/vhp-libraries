package org.endeavourhealth.common.utility;

import com.fasterxml.jackson.databind.JsonNode;
import com.google.common.base.Strings;
import org.endeavourhealth.common.config.ConfigManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.InetSocketAddress;
import java.net.Proxy;
import java.net.SocketAddress;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Set;

public class InternetProxyHelper {
    private static final Logger LOG = LoggerFactory.getLogger(InternetProxyHelper.class);

    private static boolean readConfig;
    private static String cachedProxyUrl;
    private static Integer cachedProxyPort;

    public static Proxy getProxy() {
        String url = getProxyUrl();
        Integer port = getProxyPort();

        if (Strings.isNullOrEmpty(url)) {
            return Proxy.NO_PROXY;
        }

        if (port == null) {
            throw new RuntimeException("Proxy URL set in config but port missing");
        }

        SocketAddress addr = new InetSocketAddress(url, port.intValue());
        return new Proxy(Proxy.Type.HTTP, addr);
    }

    public static String getProxyUrl() {
        readConfig();
        return cachedProxyUrl;
    }

    public static Integer getProxyPort() {
        readConfig();
        return cachedProxyPort;
    }

    private static void readConfig() {
        if (readConfig) {
            return;
        }

        readConfig = true;

        JsonNode node = null;
        try {
            node = ConfigManager.getConfigurationAsJson("proxy");
        } catch (Exception ex) {
            throw new RuntimeException("Failed to read proxy config JSON", ex);
        }

        if (node == null) {
            //LOG.warn("No config record found for proxy"); //no point warning for this since it's not used
            return;
        }

        Iterator<String> it = node.fieldNames();
        while (it.hasNext()) {
            String field = it.next();
            JsonNode child = node.get(field);

            if (field.equals("url")) {
                cachedProxyUrl = child.asText();

            } else if (field.equals("port")) {
                cachedProxyPort = new Integer(child.asInt());

            } else {
                LOG.warn("Unexpected field in proxy config " + field);
            }
        }
    }

}
