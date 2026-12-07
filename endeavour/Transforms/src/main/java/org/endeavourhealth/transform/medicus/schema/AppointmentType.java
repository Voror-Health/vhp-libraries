package org.endeavourhealth.transform.medicus.schema;

import org.endeavourhealth.transform.common.CsvCell;

import java.util.UUID;

/**
 * Medicus bulk extract file <code>{odsCode}-appointment-type.csv</code>.
 * Columns as published at https://build.medicus.health/bulk-data-extracts/schema/ (read 2026-12-07).
 * Generated; edit the column list and getters together.
 */
public class AppointmentType extends MedicusCsvParser {

    public static final String TABLE_NAME = "appointment-type";

    private static final String[] COLUMNS = {
            "id",
            "name",
            "appointment_service_id"
    };

    public AppointmentType(UUID serviceId, UUID systemId, UUID exchangeId, String version, String filePath) {
        super(serviceId, systemId, exchangeId, version, filePath);
    }

    @Override
    public String[] getColumns() {
        return COLUMNS.clone();
    }

    public CsvCell getId() {
        return super.getCell("id");
    }

    public CsvCell getName() {
        return super.getCell("name");
    }

    public CsvCell getAppointmentServiceId() {
        return super.getCell("appointment_service_id");
    }
}
