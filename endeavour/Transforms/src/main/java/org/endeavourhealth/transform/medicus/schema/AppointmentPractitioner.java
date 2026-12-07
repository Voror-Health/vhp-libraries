package org.endeavourhealth.transform.medicus.schema;

import org.endeavourhealth.transform.common.CsvCell;

import java.util.UUID;

/**
 * Medicus bulk extract file <code>{odsCode}-appointment-practitioner.csv</code>.
 * Columns as published at https://build.medicus.health/bulk-data-extracts/schema/ (read 2026-12-07).
 * Generated; edit the column list and getters together.
 */
public class AppointmentPractitioner extends MedicusCsvParser {

    public static final String TABLE_NAME = "appointment-practitioner";

    private static final String[] COLUMNS = {
            "id",
            "practitioner_name",
            "practitioner_identifier_type",
            "practitioner_identifier_value",
            "appointment_container_id"
    };

    public AppointmentPractitioner(UUID serviceId, UUID systemId, UUID exchangeId, String version, String filePath) {
        super(serviceId, systemId, exchangeId, version, filePath);
    }

    @Override
    public String[] getColumns() {
        return COLUMNS.clone();
    }

    public CsvCell getId() {
        return super.getCell("id");
    }

    public CsvCell getPractitionerName() {
        return super.getCell("practitioner_name");
    }

    public CsvCell getPractitionerIdentifierType() {
        return super.getCell("practitioner_identifier_type");
    }

    public CsvCell getPractitionerIdentifierValue() {
        return super.getCell("practitioner_identifier_value");
    }

    public CsvCell getAppointmentContainerId() {
        return super.getCell("appointment_container_id");
    }
}
