package org.voror.common.dsm;

import java.sql.Connection;
import java.sql.SQLException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.voror.common.db.SqlExecutor;
import org.voror.common.util.ExpiringCache;

public class OrganisationCache {

    private static final Logger log = LoggerFactory.getLogger(
        OrganisationCache.class
    );

    // Cache DPA results for 5 minutes to avoid repeated DB hits per poll cycle
    private static final ExpiringCache<String, Boolean> dpaCache =
        new ExpiringCache<>(ExpiringCache.Duration.FiveMinutes);

    // Map type IDs from map_type table:
    // 8 = Published (Organisation), 5 = Data Processing Agreement
    private static final int MAP_TYPE_ORGANISATION = 8;
    private static final int MAP_TYPE_DPA = 5;

    // DSA status: 0 = Active, 1 = Inactive
    private static final int DSA_STATUS_ACTIVE = 0;

    /**
     * Normalises an organisation identifier for DPA lookup.
     * Strips surrounding curly braces and extracts the parent ODS code
     * from parent-child identifiers (e.g. "YDDH3_09A" -> "YDDH3").
     */
    static String normaliseOrgIdentifier(String orgIdentifier) {
        String normalised = orgIdentifier.replaceAll("[{}]", "");
        int underscore = normalised.indexOf('_');
        if (underscore != -1) {
            normalised = normalised.substring(0, underscore);
        }
        return normalised;
    }

    private static final String DPA_SQL = """
        SELECT 1 FROM organisation o
        JOIN master_mapping mm ON o.uuid = mm.child_uuid
            AND mm.child_map_type_id = ?
        JOIN data_processing_agreement dpa ON mm.parent_uuid = dpa.uuid
            AND mm.parent_map_type_id = ?
        WHERE (o.ods_code = ? OR o.uuid = ?)
          AND o.active = 1
          AND dpa.dsa_status_id = ?
        AND (dpa.start_date IS NULL OR dpa.start_date <= NOW())
        AND (dpa.end_date IS NULL OR dpa.end_date >= NOW())
        LIMIT 1
        """;

    /**
     * Checks whether an organisation has an active, valid Data Processing Agreement.
     * <p>
     * Accepts either an ODS code (e.g., "R84062") or a UUID (e.g., "0E8362CE-1859-4B81-B185-9E328B566FB5").
     * Parent-child identifiers are resolved to the parent (e.g., "YDDH3_09A" -> "YDDH3").
     * Surrounding curly braces are stripped.
     * <p>
     * An active DPA requires:
     * - Organisation exists in DSM and is marked active
     * - A data processing agreement is linked to the organisation via master_mapping
     * - The DPA status is Active (dsa_status_id = 0)
     * - The DPA date range covers today (start_date <= NOW AND end_date >= NOW or NULL)
     * <p>
     * On any error (DSM connection unavailable, SQL failure), returns {@code false}
     * (fail-closed) so that data is not accepted without a confirmed DPA.
     *
     * @param orgIdentifier ODS code or UUID of the organisation to check
     * @return true if an active, valid DPA exists for this organisation
     */
    public static boolean doesOrganisationHaveDPA(String orgIdentifier) {
        try {
            return checkDpa(orgIdentifier, true);
        } catch (SQLException e) {
            return false;
        }
    }

    /**
     * Like {@link #doesOrganisationHaveDPA(String)} but throws on database errors.
     * Use this when the caller needs to distinguish "no DPA" from "DSM unavailable"
     * (e.g. to implement a fail-open policy).
     *
     * @param orgIdentifier ODS code or UUID of the organisation to check
     * @return true if an active, valid DPA exists for this organisation
     * @throws SQLException if database access fails
     */
    public static boolean doesOrganisationHaveDPAOrThrow(String orgIdentifier)
        throws SQLException {
        return checkDpa(orgIdentifier, false);
    }

    private static boolean checkDpa(String orgIdentifier, boolean failClosed) throws SQLException {
        String normalised = normaliseOrgIdentifier(orgIdentifier);
        Boolean cached = dpaCache.get(normalised);
        if (cached != null) {
            log.trace("DPA cache hit for: {} (normalised: {})", orgIdentifier, normalised);
            return cached;
        }

        log.debug(
            "Checking DPA status for organisation identifier: {} (normalised: {})",
            orgIdentifier,
            normalised
        );

        try (Connection conn = DsmConnectionManager.getConnection()) {
            SqlExecutor executor = new SqlExecutor(conn);
            boolean hasDpa = !executor
                .query(
                    DPA_SQL,
                    rs -> true,
                    MAP_TYPE_ORGANISATION,
                    MAP_TYPE_DPA,
                    normalised,
                    normalised,
                    DSA_STATUS_ACTIVE
                )
                .isEmpty();

            dpaCache.put(normalised, hasDpa);
            log.info("DPA check for {} (normalised: {}) -> {}",
                orgIdentifier, normalised, hasDpa);
            return hasDpa;
        } catch (SQLException e) {
            log.error("Failed to check DPA status for: {} (normalised: {})", orgIdentifier, normalised, e);
            if (failClosed) {
                return false;
            }
            throw e;
        } catch (Exception e) {
            log.error("Failed to check DPA status for: {} (normalised: {})", orgIdentifier, normalised, e);
            if (failClosed) {
                return false;
            }
            throw new SQLException(
                "DPA check failed for: " + orgIdentifier + " (normalised: " + normalised + ")", e);
        }
    }

    /**
     * Clears the DPA cache. Useful when DSM data has been updated externally.
     */
    public static void clearCache() {
        dpaCache.clear();
        log.info("DPA cache cleared");
    }
}
