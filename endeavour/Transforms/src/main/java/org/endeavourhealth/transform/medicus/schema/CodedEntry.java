package org.endeavourhealth.transform.medicus.schema;

import org.endeavourhealth.transform.common.CsvCell;

import java.util.UUID;

/**
 * Medicus bulk extract file <code>{odsCode}-coded-entry.csv</code>.
 * Columns as published at https://build.medicus.health/bulk-data-extracts/schema/ (read 2026-12-07).
 * Generated; edit the column list and getters together.
 */
public class CodedEntry extends MedicusCsvParser {

    public static final String TABLE_NAME = "coded-entry";

    private static final String[] COLUMNS = {
            "id",
            "care_record_id",
            "patient_id",
            "entity_type",
            "code",
            "code_description",
            "clinically_relevant_date",
            "clinically_relevant_time",
            "care_record_sorting_date_time",
            "created_in_original_system_date_time",
            "created_date_time",
            "encounter_id",
            "value_1",
            "value_1_unit_code",
            "value_1_unit_description",
            "value_2",
            "value_2_unit_code",
            "value_2_unit_description",
            "body_site_code",
            "body_site_description",
            "route_code",
            "route_description",
            "batch_number",
            "expiry_date",
            "status",
            "end_date",
            "practitioner_name",
            "practitioner_identifier_type",
            "practitioner_identifier_value",
            "organisation_identifier_type",
            "organisation_identifier_value",
            "performed_at_local_organisation",
            "organisation_name",
            "encounter_type_code",
            "encounter_type_description",
            "value_1_comparator",
            "reference_range_lower_limit",
            "reference_range_upper_limit",
            "episode",
            "significance",
            "parent_problem_id",
            "clinical_case_id"
    };

    public CodedEntry(UUID serviceId, UUID systemId, UUID exchangeId, String version, String filePath) {
        super(serviceId, systemId, exchangeId, version, filePath);
    }

    @Override
    public String[] getColumns() {
        return COLUMNS.clone();
    }

    public CsvCell getId() {
        return super.getCell("id");
    }

    public CsvCell getCareRecordId() {
        return super.getCell("care_record_id");
    }

    public CsvCell getPatientId() {
        return super.getCell("patient_id");
    }

    public CsvCell getEntityType() {
        return super.getCell("entity_type");
    }

    public CsvCell getCode() {
        return super.getCell("code");
    }

    public CsvCell getCodeDescription() {
        return super.getCell("code_description");
    }

    public CsvCell getClinicallyRelevantDate() {
        return super.getCell("clinically_relevant_date");
    }

    public CsvCell getClinicallyRelevantTime() {
        return super.getCell("clinically_relevant_time");
    }

    public CsvCell getCareRecordSortingDateTime() {
        return super.getCell("care_record_sorting_date_time");
    }

    public CsvCell getCreatedInOriginalSystemDateTime() {
        return super.getCell("created_in_original_system_date_time");
    }

    public CsvCell getCreatedDateTime() {
        return super.getCell("created_date_time");
    }

    public CsvCell getEncounterId() {
        return super.getCell("encounter_id");
    }

    public CsvCell getValue1() {
        return super.getCell("value_1");
    }

    public CsvCell getValue1UnitCode() {
        return super.getCell("value_1_unit_code");
    }

    public CsvCell getValue1UnitDescription() {
        return super.getCell("value_1_unit_description");
    }

    public CsvCell getValue2() {
        return super.getCell("value_2");
    }

    public CsvCell getValue2UnitCode() {
        return super.getCell("value_2_unit_code");
    }

    public CsvCell getValue2UnitDescription() {
        return super.getCell("value_2_unit_description");
    }

    public CsvCell getBodySiteCode() {
        return super.getCell("body_site_code");
    }

    public CsvCell getBodySiteDescription() {
        return super.getCell("body_site_description");
    }

    public CsvCell getRouteCode() {
        return super.getCell("route_code");
    }

    public CsvCell getRouteDescription() {
        return super.getCell("route_description");
    }

    public CsvCell getBatchNumber() {
        return super.getCell("batch_number");
    }

    public CsvCell getExpiryDate() {
        return super.getCell("expiry_date");
    }

    public CsvCell getStatus() {
        return super.getCell("status");
    }

    public CsvCell getEndDate() {
        return super.getCell("end_date");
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

    public CsvCell getOrganisationIdentifierType() {
        return super.getCell("organisation_identifier_type");
    }

    public CsvCell getOrganisationIdentifierValue() {
        return super.getCell("organisation_identifier_value");
    }

    public CsvCell getPerformedAtLocalOrganisation() {
        return super.getCell("performed_at_local_organisation");
    }

    public CsvCell getOrganisationName() {
        return super.getCell("organisation_name");
    }

    public CsvCell getEncounterTypeCode() {
        return super.getCell("encounter_type_code");
    }

    public CsvCell getEncounterTypeDescription() {
        return super.getCell("encounter_type_description");
    }

    public CsvCell getValue1Comparator() {
        return super.getCell("value_1_comparator");
    }

    public CsvCell getReferenceRangeLowerLimit() {
        return super.getCell("reference_range_lower_limit");
    }

    public CsvCell getReferenceRangeUpperLimit() {
        return super.getCell("reference_range_upper_limit");
    }

    public CsvCell getEpisode() {
        return super.getCell("episode");
    }

    public CsvCell getSignificance() {
        return super.getCell("significance");
    }

    public CsvCell getParentProblemId() {
        return super.getCell("parent_problem_id");
    }

    public CsvCell getClinicalCaseId() {
        return super.getCell("clinical_case_id");
    }
}
