package org.endeavourhealth.transform.medicus.schema;

import org.endeavourhealth.transform.common.CsvCell;

import java.util.UUID;

/**
 * Medicus bulk extract file <code>{odsCode}-prescription.csv</code>.
 * Columns as published at https://build.medicus.health/bulk-data-extracts/schema/ (read 2026-12-07).
 * Generated; edit the column list and getters together.
 */
public class Prescription extends MedicusCsvParser {

    public static final String TABLE_NAME = "prescription";

    private static final String[] COLUMNS = {
            "id",
            "patient_id",
            "type",
            "status",
            "product_code",
            "product_description",
            "dosage_instruction",
            "start_date",
            "expected_end_date",
            "authorised_date",
            "authorised_by_practitioner_name",
            "authorised_by_practitioner_identifier_type",
            "authorised_by_practitioner_identifier_value",
            "last_issue_date",
            "discontinued_date",
            "review_date",
            "created_date_time",
            "created_in_original_system_date_time",
            "encounter_id",
            "clinical_case_id"
    };

    public Prescription(UUID serviceId, UUID systemId, UUID exchangeId, String version, String filePath) {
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

    public CsvCell getType() {
        return super.getCell("type");
    }

    public CsvCell getStatus() {
        return super.getCell("status");
    }

    public CsvCell getProductCode() {
        return super.getCell("product_code");
    }

    public CsvCell getProductDescription() {
        return super.getCell("product_description");
    }

    public CsvCell getDosageInstruction() {
        return super.getCell("dosage_instruction");
    }

    public CsvCell getStartDate() {
        return super.getCell("start_date");
    }

    public CsvCell getExpectedEndDate() {
        return super.getCell("expected_end_date");
    }

    public CsvCell getAuthorisedDate() {
        return super.getCell("authorised_date");
    }

    public CsvCell getAuthorisedByPractitionerName() {
        return super.getCell("authorised_by_practitioner_name");
    }

    public CsvCell getAuthorisedByPractitionerIdentifierType() {
        return super.getCell("authorised_by_practitioner_identifier_type");
    }

    public CsvCell getAuthorisedByPractitionerIdentifierValue() {
        return super.getCell("authorised_by_practitioner_identifier_value");
    }

    public CsvCell getLastIssueDate() {
        return super.getCell("last_issue_date");
    }

    public CsvCell getDiscontinuedDate() {
        return super.getCell("discontinued_date");
    }

    public CsvCell getReviewDate() {
        return super.getCell("review_date");
    }

    public CsvCell getCreatedDateTime() {
        return super.getCell("created_date_time");
    }

    public CsvCell getCreatedInOriginalSystemDateTime() {
        return super.getCell("created_in_original_system_date_time");
    }

    public CsvCell getEncounterId() {
        return super.getCell("encounter_id");
    }

    public CsvCell getClinicalCaseId() {
        return super.getCell("clinical_case_id");
    }
}
