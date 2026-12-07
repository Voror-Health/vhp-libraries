package org.endeavourhealth.transform.medicus.schema;

import org.endeavourhealth.transform.common.CsvCell;

import java.util.UUID;

/**
 * Medicus bulk extract file <code>{odsCode}-staff-professional-identifier.csv</code>.
 * Columns as published at https://build.medicus.health/bulk-data-extracts/schema/ (read 2026-12-07).
 * Generated; edit the column list and getters together.
 */
public class StaffProfessionalIdentifier extends MedicusCsvParser {

    public static final String TABLE_NAME = "staff-professional-identifier";

    private static final String[] COLUMNS = {
            "id",
            "staff_id",
            "type",
            "value"
    };

    public StaffProfessionalIdentifier(UUID serviceId, UUID systemId, UUID exchangeId, String version, String filePath) {
        super(serviceId, systemId, exchangeId, version, filePath);
    }

    @Override
    public String[] getColumns() {
        return COLUMNS.clone();
    }

    public CsvCell getId() {
        return super.getCell("id");
    }

    public CsvCell getStaffId() {
        return super.getCell("staff_id");
    }

    public CsvCell getType() {
        return super.getCell("type");
    }

    public CsvCell getValue() {
        return super.getCell("value");
    }
}
