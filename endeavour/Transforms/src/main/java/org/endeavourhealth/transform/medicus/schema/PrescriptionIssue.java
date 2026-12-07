package org.endeavourhealth.transform.medicus.schema;

import org.endeavourhealth.transform.common.CsvCell;

import java.util.UUID;

/**
 * Medicus bulk extract file <code>{odsCode}-prescription-issue.csv</code>.
 * Columns as published at https://build.medicus.health/bulk-data-extracts/schema/ (read 2026-12-07).
 * Generated; edit the column list and getters together.
 */
public class PrescriptionIssue extends MedicusCsvParser {

    public static final String TABLE_NAME = "prescription-issue";

    private static final String[] COLUMNS = {
            "id",
            "patient_id",
            "prescription_id",
            "product_code",
            "product_description",
            "expected_days_supply",
            "supply_end_date",
            "quantity_value",
            "quantity_unit_code",
            "quantity_unit_description",
            "issue_date",
            "issue_method",
            "issued_by_practitioner_identifier_type",
            "issued_by_practitioner_identifier_value",
            "issued_by_practitioner_name",
            "issued_by_organisation",
            "issue_number",
            "issue_status",
            "pharmacy_ods_code",
            "created_date_time"
    };

    public PrescriptionIssue(UUID serviceId, UUID systemId, UUID exchangeId, String version, String filePath) {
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

    public CsvCell getPrescriptionId() {
        return super.getCell("prescription_id");
    }

    public CsvCell getProductCode() {
        return super.getCell("product_code");
    }

    public CsvCell getProductDescription() {
        return super.getCell("product_description");
    }

    public CsvCell getExpectedDaysSupply() {
        return super.getCell("expected_days_supply");
    }

    public CsvCell getSupplyEndDate() {
        return super.getCell("supply_end_date");
    }

    public CsvCell getQuantityValue() {
        return super.getCell("quantity_value");
    }

    public CsvCell getQuantityUnitCode() {
        return super.getCell("quantity_unit_code");
    }

    public CsvCell getQuantityUnitDescription() {
        return super.getCell("quantity_unit_description");
    }

    public CsvCell getIssueDate() {
        return super.getCell("issue_date");
    }

    public CsvCell getIssueMethod() {
        return super.getCell("issue_method");
    }

    public CsvCell getIssuedByPractitionerIdentifierType() {
        return super.getCell("issued_by_practitioner_identifier_type");
    }

    public CsvCell getIssuedByPractitionerIdentifierValue() {
        return super.getCell("issued_by_practitioner_identifier_value");
    }

    public CsvCell getIssuedByPractitionerName() {
        return super.getCell("issued_by_practitioner_name");
    }

    public CsvCell getIssuedByOrganisation() {
        return super.getCell("issued_by_organisation");
    }

    public CsvCell getIssueNumber() {
        return super.getCell("issue_number");
    }

    public CsvCell getIssueStatus() {
        return super.getCell("issue_status");
    }

    public CsvCell getPharmacyOdsCode() {
        return super.getCell("pharmacy_ods_code");
    }

    public CsvCell getCreatedDateTime() {
        return super.getCell("created_date_time");
    }
}
