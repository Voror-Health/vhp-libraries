package org.endeavourhealth.transform.medicus.schema;

import org.endeavourhealth.transform.common.CsvCell;

import java.util.UUID;

/**
 * Medicus bulk extract file <code>{odsCode}-patient-registration.csv</code>.
 * Columns as published at https://build.medicus.health/bulk-data-extracts/schema/ (read 2026-12-07).
 * Generated; edit the column list and getters together.
 */
public class PatientRegistration extends MedicusCsvParser {

    public static final String TABLE_NAME = "patient-registration";

    private static final String[] COLUMNS = {
            "id",
            "patient_id",
            "start_date",
            "end_date",
            "registration_type",
            "prescriptions_dispensed_by_practice",
            "care_home_resident"
    };

    public PatientRegistration(UUID serviceId, UUID systemId, UUID exchangeId, String version, String filePath) {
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

    public CsvCell getEndDate() {
        return super.getCell("end_date");
    }

    public CsvCell getRegistrationType() {
        return super.getCell("registration_type");
    }

    public CsvCell getPrescriptionsDispensedByPractice() {
        return super.getCell("prescriptions_dispensed_by_practice");
    }

    public CsvCell getCareHomeResident() {
        return super.getCell("care_home_resident");
    }
}
