package org.voror.common.ods;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.voror.common.fhir.schema.OrganisationType;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class OdsWebService {
    private static final Logger LOG = LoggerFactory.getLogger(OdsWebService.class);
    private static final String ODS_API_BASE = "https://api.ods.org.uk/1.0";
    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final HttpClient HTTP_CLIENT = HttpClient.newBuilder()
        .connectTimeout(java.time.Duration.ofSeconds(10))
        .build();

    private static final Map<String, OdsOrganisation> CACHE = new ConcurrentHashMap<>();
    private static volatile boolean DISABLED = false;

    public static OdsOrganisation lookupOrganisationViaRest(String odsCode) {
        if (DISABLED) {
            return null;
        }

        OdsOrganisation cached = CACHE.get(odsCode.toUpperCase());
        if (cached != null) {
            return cached;
        }

        try {
            OdsOrganisation org = fetchOrganisation(odsCode);
            if (org != null) {
                CACHE.put(odsCode.toUpperCase(), org);
            }
            return org;
        } catch (Exception e) {
            LOG.error("Failed to lookup ODS organisation {}", odsCode, e);
            return null;
        }
    }

    private static OdsOrganisation fetchOrganisation(String odsCode) throws IOException, InterruptedException {
        // Fetch organisation details
        String orgUrl = ODS_API_BASE + "/organisations/" + odsCode;
        OdsOrganisation org = fetchOrganisationDetails(orgUrl);
        if (org == null) {
            return null;
        }

        // Fetch organisation types
        fetchOrganisationTypes(org, odsCode);

        // Fetch parents
        fetchParents(org, odsCode);

        return org;
    }

    private static OdsOrganisation fetchOrganisationDetails(String url) throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder()
            .uri(URI.create(url))
            .header("Accept", "application/json")
            .GET()
            .build();

        HttpResponse<String> response = HTTP_CLIENT.send(request, HttpResponse.BodyHandlers.ofString());

        if (response.statusCode() != 200) {
            return null;
        }

        JsonNode node = MAPPER.readTree(response.body());

        OdsOrganisation org = new OdsOrganisation();
        org.setOrganisationCode(getText(node, "organisationCode"));
        org.setOrganisationName(getText(node, "organisationName"));
        org.setPostcode(getText(node, "postcode"));

        JsonNode address = node.get("address");
        if (address != null && !address.isMissingNode()) {
            org.setAddressLine1(getText(address, "addressLine1"));
            org.setAddressLine2(getText(address, "addressLine2"));
            org.setAddressLine3(getText(address, "addressLine3"));
        }

        return org;
    }

    private static void fetchOrganisationTypes(OdsOrganisation org, String odsCode) throws IOException, InterruptedException {
        try {
            String typesUrl = ODS_API_BASE + "/organisations/" + odsCode + "/organisationTypes";
            HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(typesUrl))
                .header("Accept", "application/json")
                .GET()
                .build();

            HttpResponse<String> response = HTTP_CLIENT.send(request, HttpResponse.BodyHandlers.ofString());

            if (response.statusCode() == 200) {
                JsonNode node = MAPPER.readTree(response.body());
                if (node.has("organisationTypes") && node.get("organisationTypes").isArray()) {
                    Set<OrganisationType> types = new HashSet<>();
                    for (JsonNode typeNode : node.get("organisationTypes")) {
                        String typeCode = getText(typeNode, "organisationTypeCode");
                        if (typeCode != null) {
                            types.add(OrganisationType.fromCode(typeCode));
                        }
                    }
                    org.setOrganisationTypes(types);
                }
            }
        } catch (Exception e) {
            LOG.warn("Failed to fetch organisation types for {}", odsCode, e);
        }
    }

    private static void fetchParents(OdsOrganisation org, String odsCode) throws IOException, InterruptedException {
        try {
            String parentsUrl = ODS_API_BASE + "/organisations/" + odsCode + "/hierarchy";
            HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(parentsUrl))
                .header("Accept", "application/json")
                .GET()
                .build();

            HttpResponse<String> response = HTTP_CLIENT.send(request, HttpResponse.BodyHandlers.ofString());

            if (response.statusCode() == 200) {
                JsonNode node = MAPPER.readTree(response.body());
                if (node.has("hierarchy") && node.get("hierarchy").isArray()) {
                    Map<String, OdsOrganisation> parents = new HashMap<>();
                    for (JsonNode parentNode : node.get("hierarchy")) {
                        String parentCode = getText(parentNode, "organisationCode");
                        if (parentCode != null && !parentCode.equals(odsCode)) {
                            OdsOrganisation parent = new OdsOrganisation();
                            parent.setOrganisationCode(parentCode);
                            parent.setOrganisationName(getText(parentNode, "organisationName"));

                            // Fetch parent types
                            Set<OrganisationType> parentTypes = new HashSet<>();
                            if (parentNode.has("organisationTypes") && parentNode.get("organisationTypes").isArray()) {
                                for (JsonNode typeNode : parentNode.get("organisationTypes")) {
                                    String typeCode = getText(typeNode, "organisationTypeCode");
                                    if (typeCode != null) {
                                        parentTypes.add(OrganisationType.fromCode(typeCode));
                                    }
                                }
                            }
                            parent.setOrganisationTypes(parentTypes);
                            parents.put(parentCode, parent);
                        }
                    }
                    org.setParents(parents);
                }
            }
        } catch (Exception e) {
            LOG.warn("Failed to fetch parents for {}", odsCode, e);
        }
    }

    private static String getText(JsonNode node, String field) {
        if (node != null && node.has(field) && !node.get(field).isMissingNode()) {
            return node.get(field).asText();
        }
        return null;
    }

    public static void clearCache() {
        CACHE.clear();
    }

    public static void disable() {
        DISABLED = true;
    }
}
