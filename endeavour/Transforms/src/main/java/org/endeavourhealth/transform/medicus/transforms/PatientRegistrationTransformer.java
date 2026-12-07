package org.endeavourhealth.transform.medicus.transforms;

import org.endeavourhealth.common.fhir.schema.RegistrationType;
import org.endeavourhealth.transform.common.AbstractCsvParser;
import org.endeavourhealth.transform.common.CsvCell;
import org.endeavourhealth.transform.common.FhirResourceFiler;
import org.endeavourhealth.transform.common.resourceBuilders.EpisodeOfCareBuilder;
import org.endeavourhealth.transform.medicus.MedicusCsvHelper;
import org.endeavourhealth.transform.medicus.schema.PatientRegistration;

import java.util.Map;

/**
 * patient-registration -> EpisodeOfCare
 */
public class PatientRegistrationTransformer {

    public static void transform(Map<Class, AbstractCsvParser> parsers,
                                 FhirResourceFiler fhirResourceFiler,
                                 MedicusCsvHelper csvHelper) throws Exception {

        PatientRegistration parser = (PatientRegistration) parsers.get(PatientRegistration.class);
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

    private static void createResource(PatientRegistration parser, FhirResourceFiler fhirResourceFiler, MedicusCsvHelper csvHelper) throws Exception {

        CsvCell idCell = parser.getId();
        CsvCell patientIdCell = parser.getPatientId();

        EpisodeOfCareBuilder builder = new EpisodeOfCareBuilder();
        builder.setId(idCell.getString(), idCell);
        builder.setPatient(MedicusCsvHelper.createPatientReference(patientIdCell), patientIdCell);

        if (parser.isRemoved()) {
            builder.setDeletedAudit(parser.getChangeType());
            fhirResourceFiler.deletePatientResource(parser.getCurrentState(), builder);
            return;
        }

        builder.setManagingOrganisation(csvHelper.createPracticeOrganisationReference());

        CsvCell startCell = parser.getStartDate();
        if (!startCell.isEmpty()) {
            builder.setRegistrationStartDate(startCell.getDate(), startCell);
        }

        //setting the end date (even null) also sets the status
        CsvCell endCell = parser.getEndDate();
        builder.setRegistrationEndDate(endCell.isEmpty() ? null : endCell.getDate(), endCell);

        CsvCell typeCell = parser.getRegistrationType();
        builder.setRegistrationType(mapRegistrationType(typeCell), typeCell);

        //prescriptions_dispensed_by_practice and care_home_resident: no EpisodeOfCare field; not mapped yet

        fhirResourceFiler.savePatientResource(parser.getCurrentState(), builder);
    }

    /**
     * the values are customisable per organisation; the three standard ones are mapped and
     * anything else is OTHER
     */
    public static RegistrationType mapRegistrationType(CsvCell cell) {
        if (cell.isEmpty()) {
            return null;
        }
        switch (cell.getString().toLowerCase()) {
            case "permanent":
                return RegistrationType.REGULAR_GMS;
            case "temporary":
                return RegistrationType.TEMPORARY;
            case "immediate-necessary-treatment":
            case "immediately-necessary-treatment":
                return RegistrationType.IMMEDIATELY_NECESSARY;
            default:
                return RegistrationType.OTHER;
        }
    }
}
