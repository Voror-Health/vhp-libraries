package org.endeavourhealth.transform.medicus.schema;

import org.endeavourhealth.transform.common.CsvCell;

import java.util.UUID;

/**
 * Medicus bulk extract file <code>{odsCode}-encounter.csv</code>.
 * Columns as published at https://build.medicus.health/bulk-data-extracts/schema/ (read 2026-12-07).
 * Generated; edit the column list and getters together.
 */
public class Encounter extends MedicusCsvParser {

    public static final String TABLE_NAME = "encounter";

    private static final String[] COLUMNS = {
            "id",
            "patient_id",
            "start_date",
            "start_time",
            "end_date_time",
            "actual_duration_seconds",
            "encounter_type_code",
            "encounter_type_description",
            "responsible_practitioner_name",
            "responsible_practitioner_identifier_type",
            "responsible_practitioner_identifier_value",
            "location_name",
            "location_identifier_type",
            "location_identifier_value"
    };

    public Encounter(UUID serviceId, UUID systemId, UUID exchangeId, String version, String filePath) {
        super(serviceId, systemId, exchangeId, version, filePath);
    }

    @Override
    public String[] getColumns() {
        return COLUMNS.clone();
    }

    public CsvCell getId() {
        return super.getCell("id");
    }

    public CsvCell getPatientId() {
        return super.getCell("patient_id");
    }

    public CsvCell getStartDate() {
        return super.getCell("start_date");
    }

    public CsvCell getStartTime() {
        return super.getCell("start_time");
    }

    public CsvCell getEndDateTime() {
        return super.getCell("end_date_time");
    }

    public CsvCell getActualDurationSeconds() {
        return super.getCell("actual_duration_seconds");
    }

    public CsvCell getEncounterTypeCode() {
        return super.getCell("encounter_type_code");
    }

    public CsvCell getEncounterTypeDescription() {
        return super.getCell("encounter_type_description");
    }

    public CsvCell getResponsiblePractitionerName() {
        return super.getCell("responsible_practitioner_name");
    }

    public CsvCell getResponsiblePractitionerIdentifierType() {
        return super.getCell("responsible_practitioner_identifier_type");
    }

    public CsvCell getResponsiblePractitionerIdentifierValue() {
        return super.getCell("responsible_practitioner_identifier_value");
    }

    public CsvCell getLocationName() {
        return super.getCell("location_name");
    }

    public CsvCell getLocationIdentifierType() {
        return super.getCell("location_identifier_type");
    }

    public CsvCell getLocationIdentifierValue() {
        return super.getCell("location_identifier_value");
    }
}
