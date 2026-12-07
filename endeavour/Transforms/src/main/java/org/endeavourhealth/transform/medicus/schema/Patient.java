package org.endeavourhealth.transform.medicus.schema;

import org.endeavourhealth.transform.common.CsvCell;

import java.util.UUID;

/**
 * Medicus bulk extract file <code>{odsCode}-patient.csv</code>.
 * Columns as published at https://build.medicus.health/bulk-data-extracts/schema/ (read 2026-12-07).
 * Generated; edit the column list and getters together.
 */
public class Patient extends MedicusCsvParser {

    public static final String TABLE_NAME = "patient";

    private static final String[] COLUMNS = {
            "id",
            "nhs_number",
            "date_of_birth",
            "official_name_prefix",
            "official_given_name",
            "official_family_name",
            "preferred_given_name",
            "clinical_sex",
            "deceased",
            "is_test_patient",
            "named_gp_name",
            "named_gp_identifier_type",
            "named_gp_identifier_value",
            "home_address_line_1",
            "home_address_line_2",
            "home_address_line_3",
            "home_address_locality",
            "home_address_administrative_area",
            "home_address_postal_code",
            "home_address_country",
            "date_of_death",
            "communication_email_address",
            "communication_home_phone_number",
            "communication_mobile_phone_number",
            "guernsey_social_insurance_number"
    };

    public Patient(UUID serviceId, UUID systemId, UUID exchangeId, String version, String filePath) {
        super(serviceId, systemId, exchangeId, version, filePath);
    }

    @Override
    public String[] getColumns() {
        return COLUMNS.clone();
    }

    public CsvCell getId() {
        return super.getCell("id");
    }

    public CsvCell getNhsNumber() {
        return super.getCell("nhs_number");
    }

    public CsvCell getDateOfBirth() {
        return super.getCell("date_of_birth");
    }

    public CsvCell getOfficialNamePrefix() {
        return super.getCell("official_name_prefix");
    }

    public CsvCell getOfficialGivenName() {
        return super.getCell("official_given_name");
    }

    public CsvCell getOfficialFamilyName() {
        return super.getCell("official_family_name");
    }

    public CsvCell getPreferredGivenName() {
        return super.getCell("preferred_given_name");
    }

    public CsvCell getClinicalSex() {
        return super.getCell("clinical_sex");
    }

    public CsvCell getDeceased() {
        return super.getCell("deceased");
    }

    public CsvCell getIsTestPatient() {
        return super.getCell("is_test_patient");
    }

    public CsvCell getNamedGpName() {
        return super.getCell("named_gp_name");
    }

    public CsvCell getNamedGpIdentifierType() {
        return super.getCell("named_gp_identifier_type");
    }

    public CsvCell getNamedGpIdentifierValue() {
        return super.getCell("named_gp_identifier_value");
    }

    public CsvCell getHomeAddressLine1() {
        return super.getCell("home_address_line_1");
    }

    public CsvCell getHomeAddressLine2() {
        return super.getCell("home_address_line_2");
    }

    public CsvCell getHomeAddressLine3() {
        return super.getCell("home_address_line_3");
    }

    public CsvCell getHomeAddressLocality() {
        return super.getCell("home_address_locality");
    }

    public CsvCell getHomeAddressAdministrativeArea() {
        return super.getCell("home_address_administrative_area");
    }

    public CsvCell getHomeAddressPostalCode() {
        return super.getCell("home_address_postal_code");
    }

    public CsvCell getHomeAddressCountry() {
        return super.getCell("home_address_country");
    }

    public CsvCell getDateOfDeath() {
        return super.getCell("date_of_death");
    }

    public CsvCell getCommunicationEmailAddress() {
        return super.getCell("communication_email_address");
    }

    public CsvCell getCommunicationHomePhoneNumber() {
        return super.getCell("communication_home_phone_number");
    }

    public CsvCell getCommunicationMobilePhoneNumber() {
        return super.getCell("communication_mobile_phone_number");
    }

    public CsvCell getGuernseySocialInsuranceNumber() {
        return super.getCell("guernsey_social_insurance_number");
    }
}
