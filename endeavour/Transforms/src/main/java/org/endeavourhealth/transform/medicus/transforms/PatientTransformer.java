package org.endeavourhealth.transform.medicus.transforms;

import org.endeavourhealth.common.fhir.FhirIdentifierUri;
import org.endeavourhealth.core.exceptions.TransformException;
import org.endeavourhealth.transform.common.*;
import org.endeavourhealth.transform.common.resourceBuilders.*;
import org.endeavourhealth.transform.medicus.MedicusCsvHelper;
import org.endeavourhealth.transform.medicus.MedicusCsvToFhirTransformer;
import org.endeavourhealth.transform.medicus.schema.Patient;
import org.hl7.fhir.instance.model.*;

import java.util.Map;

/**
 * patient -> Patient.
 *
 * A removed patient row (deleted, or the patient became excluded: type 1 / national data
 * opt-out, no current registration, non-permanent registration) deletes the whole patient
 * record, as EMIS and TPP do. Medicus also sends every other row of that patient as removed.
 */
public class PatientTransformer {

    public static void transform(Map<Class, AbstractCsvParser> parsers,
                                 FhirResourceFiler fhirResourceFiler,
                                 MedicusCsvHelper csvHelper) throws Exception {

        Patient parser = (Patient) parsers.get(Patient.class);
        if (parser != null) {
            while (parser.nextRecord()) {
                try {
                    createResource(parser, fhirResourceFiler, csvHelper);
                } catch (Exception ex) {
                    fhirResourceFiler.logTransformRecordError(ex, parser.getCurrentState());
                }
            }
        }
        fhirResourceFiler.failIfAnyErrors();
    }

    private static void createResource(Patient parser, FhirResourceFiler fhirResourceFiler, MedicusCsvHelper csvHelper) throws Exception {

        CsvCell idCell = parser.getId();

        if (parser.isRemoved()) {
            PatientDeleteHelper.deleteAllResourcesForPatient(idCell.getString(), fhirResourceFiler, parser.getCurrentState(), parser.getChangeType());
            return;
        }

        PatientBuilder builder = new PatientBuilder();
        builder.setId(idCell.getString(), idCell);

        addIdentifier(builder, idCell, MedicusCsvToFhirTransformer.IDENTIFIER_SYSTEM_MEDICUS_PATIENT_ID, Identifier.IdentifierUse.SECONDARY);
        addIdentifier(builder, parser.getNhsNumber(), FhirIdentifierUri.IDENTIFIER_SYSTEM_NHSNUMBER, Identifier.IdentifierUse.OFFICIAL);
        addIdentifier(builder, parser.getGuernseySocialInsuranceNumber(), MedicusCsvToFhirTransformer.IDENTIFIER_SYSTEM_GUERNSEY_SOCIAL_INSURANCE, Identifier.IdentifierUse.SECONDARY);

        createNames(builder, parser);

        CsvCell dobCell = parser.getDateOfBirth();
        builder.setDateOfBirth(dobCell.isEmpty() ? null : dobCell.getDate(), dobCell);

        CsvCell dodCell = parser.getDateOfDeath();
        CsvCell deceasedCell = parser.getDeceased();
        if (!dodCell.isEmpty()) {
            builder.setDateOfDeath(dodCell.getDate(), dodCell);
        } else if (Boolean.TRUE.equals(MedicusCsvHelper.parseBoolean(deceasedCell))) {
            builder.setDateOfDeathBoolean(true, deceasedCell);
        } else {
            builder.clearDateOfDeath();
        }

        CsvCell sexCell = parser.getClinicalSex();
        builder.setGender(mapGender(sexCell), sexCell);

        CsvCell testCell = parser.getIsTestPatient();
        builder.setTestPatient(Boolean.TRUE.equals(MedicusCsvHelper.parseBoolean(testCell)), testCell);

        createAddress(builder, parser);
        addContactPoint(builder, parser.getCommunicationHomePhoneNumber(), ContactPoint.ContactPointSystem.PHONE, ContactPoint.ContactPointUse.HOME);
        addContactPoint(builder, parser.getCommunicationMobilePhoneNumber(), ContactPoint.ContactPointSystem.PHONE, ContactPoint.ContactPointUse.MOBILE);
        addContactPoint(builder, parser.getCommunicationEmailAddress(), ContactPoint.ContactPointSystem.EMAIL, ContactPoint.ContactPointUse.HOME);

        Reference practice = csvHelper.createPracticeOrganisationReference();
        builder.setManagingOrganisation(practice);
        builder.addCareProvider(practice);

        //named GP: usually identified by GMC number, so this is a Practitioner keyed by that, not the staff record
        Reference namedGp = csvHelper.createPractitionerReference(parser.getNamedGpName(), parser.getNamedGpIdentifierType(),
                parser.getNamedGpIdentifierValue(), parser.getCurrentState(), fhirResourceFiler);
        if (namedGp != null) {
            builder.addCareProvider(namedGp, parser.getNamedGpIdentifierValue());
        }

        fhirResourceFiler.savePatientResource(parser.getCurrentState(), builder);
    }

    private static void addIdentifier(PatientBuilder builder, CsvCell cell, String system, Identifier.IdentifierUse use) {
        if (cell.isEmpty()) {
            return;
        }
        IdentifierBuilder identifierBuilder = new IdentifierBuilder(builder);
        identifierBuilder.setUse(use);
        identifierBuilder.setSystem(system);
        identifierBuilder.setValue(cell.getString().replace(" ", ""), cell);
    }

    private static void createNames(PatientBuilder builder, Patient parser) {
        CsvCell prefix = parser.getOfficialNamePrefix();
        CsvCell given = parser.getOfficialGivenName();
        CsvCell family = parser.getOfficialFamilyName();
        if (!prefix.isEmpty() || !given.isEmpty() || !family.isEmpty()) {
            NameBuilder nameBuilder = new NameBuilder(builder);
            nameBuilder.setUse(HumanName.NameUse.OFFICIAL);
            if (!prefix.isEmpty()) {
                nameBuilder.addPrefix(prefix.getString(), prefix);
            }
            if (!given.isEmpty()) {
                nameBuilder.addGiven(given.getString(), given);
            }
            if (!family.isEmpty()) {
                nameBuilder.addFamily(family.getString(), family);
            }
        }

        CsvCell preferred = parser.getPreferredGivenName();
        if (!preferred.isEmpty()) {
            NameBuilder nameBuilder = new NameBuilder(builder);
            nameBuilder.setUse(HumanName.NameUse.USUAL);
            nameBuilder.addGiven(preferred.getString(), preferred);
            if (!family.isEmpty()) {
                nameBuilder.addFamily(family.getString(), family);
            }
        }
    }

    private static void createAddress(PatientBuilder builder, Patient parser) {
        CsvCell line1 = parser.getHomeAddressLine1();
        CsvCell line2 = parser.getHomeAddressLine2();
        CsvCell line3 = parser.getHomeAddressLine3();
        CsvCell locality = parser.getHomeAddressLocality();
        CsvCell area = parser.getHomeAddressAdministrativeArea();
        CsvCell postcode = parser.getHomeAddressPostalCode();

        if (line1.isEmpty() && line2.isEmpty() && line3.isEmpty() && locality.isEmpty() && area.isEmpty() && postcode.isEmpty()) {
            return;
        }

        AddressBuilder addressBuilder = new AddressBuilder(builder);
        addressBuilder.setUse(Address.AddressUse.HOME);
        for (CsvCell line : new CsvCell[]{line1, line2, line3}) {
            if (!line.isEmpty()) {
                addressBuilder.addLine(line.getString(), line);
            }
        }
        if (!locality.isEmpty()) {
            addressBuilder.setCity(locality.getString(), locality);
        }
        if (!area.isEmpty()) {
            addressBuilder.setDistrict(area.getString(), area);
        }
        if (!postcode.isEmpty()) {
            addressBuilder.setPostcode(postcode.getString(), postcode);
        }
        //home_address_country: AddressBuilder has no country setter; not mapped (UK practices)
    }

    private static void addContactPoint(PatientBuilder builder, CsvCell cell, ContactPoint.ContactPointSystem system, ContactPoint.ContactPointUse use) {
        if (cell.isEmpty()) {
            return;
        }
        ContactPointBuilder contactPointBuilder = new ContactPointBuilder(builder);
        contactPointBuilder.setSystem(system);
        contactPointBuilder.setUse(use);
        contactPointBuilder.setValue(cell.getString(), cell);
    }

    public static Enumerations.AdministrativeGender mapGender(CsvCell cell) throws TransformException {
        if (cell.isEmpty()) {
            return null;
        }
        switch (cell.getString().toLowerCase()) {
            case "male":
                return Enumerations.AdministrativeGender.MALE;
            case "female":
                return Enumerations.AdministrativeGender.FEMALE;
            case "unknown":
                return Enumerations.AdministrativeGender.UNKNOWN;
            case "indeterminate":
            case "other":
                return Enumerations.AdministrativeGender.OTHER;
            default:
                throw new TransformException("Unexpected clinical_sex [" + cell.getString() + "]");
        }
    }
}
