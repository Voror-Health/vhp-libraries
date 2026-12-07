package org.endeavourhealth.transform.medicus.schema;

import org.endeavourhealth.transform.common.CsvCell;

import java.util.UUID;

/**
 * Medicus bulk extract file <code>{odsCode}-outbound-referral.csv</code>.
 * Columns as published at https://build.medicus.health/bulk-data-extracts/schema/ (read 2026-12-07).
 * Generated; edit the column list and getters together.
 */
public class OutboundReferral extends MedicusCsvParser {

    public static final String TABLE_NAME = "outbound-referral";

    private static final String[] COLUMNS = {
            "id",
            "patient_id",
            "type",
            "status",
            "priority",
            "referral_date",
            "clinical_specialty_code",
            "clinical_specialty_description",
            "referred_to_organisation_name",
            "referred_to_organisation_identifier_type",
            "referred_to_organisation_identifier_value",
            "referred_to_service_name",
            "referred_to_service_identifier_type",
            "referred_to_service_identifier_value",
            "referred_to_practitioner_name",
            "referred_to_practitioner_identifier_type",
            "referred_to_practitioner_identifier_value",
            "unique_booking_reference_number",
            "encounter_id",
            "created_date_time",
            "created_in_original_system_date_time"
    };

    public OutboundReferral(UUID serviceId, UUID systemId, UUID exchangeId, String version, String filePath) {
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

    public CsvCell getPriority() {
        return super.getCell("priority");
    }

    public CsvCell getReferralDate() {
        return super.getCell("referral_date");
    }

    public CsvCell getClinicalSpecialtyCode() {
        return super.getCell("clinical_specialty_code");
    }

    public CsvCell getClinicalSpecialtyDescription() {
        return super.getCell("clinical_specialty_description");
    }

    public CsvCell getReferredToOrganisationName() {
        return super.getCell("referred_to_organisation_name");
    }

    public CsvCell getReferredToOrganisationIdentifierType() {
        return super.getCell("referred_to_organisation_identifier_type");
    }

    public CsvCell getReferredToOrganisationIdentifierValue() {
        return super.getCell("referred_to_organisation_identifier_value");
    }

    public CsvCell getReferredToServiceName() {
        return super.getCell("referred_to_service_name");
    }

    public CsvCell getReferredToServiceIdentifierType() {
        return super.getCell("referred_to_service_identifier_type");
    }

    public CsvCell getReferredToServiceIdentifierValue() {
        return super.getCell("referred_to_service_identifier_value");
    }

    public CsvCell getReferredToPractitionerName() {
        return super.getCell("referred_to_practitioner_name");
    }

    public CsvCell getReferredToPractitionerIdentifierType() {
        return super.getCell("referred_to_practitioner_identifier_type");
    }

    public CsvCell getReferredToPractitionerIdentifierValue() {
        return super.getCell("referred_to_practitioner_identifier_value");
    }

    public CsvCell getUniqueBookingReferenceNumber() {
        return super.getCell("unique_booking_reference_number");
    }

    public CsvCell getEncounterId() {
        return super.getCell("encounter_id");
    }

    public CsvCell getCreatedDateTime() {
        return super.getCell("created_date_time");
    }

    public CsvCell getCreatedInOriginalSystemDateTime() {
        return super.getCell("created_in_original_system_date_time");
    }
}
