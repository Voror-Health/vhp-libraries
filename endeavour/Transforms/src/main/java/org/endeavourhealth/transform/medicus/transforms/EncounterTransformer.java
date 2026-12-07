package org.endeavourhealth.transform.medicus.transforms;

import org.endeavourhealth.common.fhir.ReferenceHelper;
import org.endeavourhealth.common.fhir.schema.EncounterParticipantType;
import org.endeavourhealth.transform.common.AbstractCsvParser;
import org.endeavourhealth.transform.common.CsvCell;
import org.endeavourhealth.transform.common.FhirResourceFiler;
import org.endeavourhealth.transform.common.resourceBuilders.CodeableConceptBuilder;
import org.endeavourhealth.transform.common.resourceBuilders.EncounterBuilder;
import org.endeavourhealth.transform.medicus.MedicusCsvHelper;
import org.endeavourhealth.transform.medicus.schema.Encounter;
import org.hl7.fhir.instance.model.DateTimeType;
import org.hl7.fhir.instance.model.Reference;
import org.hl7.fhir.instance.model.ResourceType;

import java.util.Map;

/**
 * encounter -> Encounter (EMIS "consultation"). The SNOMED encounter type (face to face, phone,
 * video, home visit...) is the encounter source, as EMIS's consultation source.
 */
public class EncounterTransformer {

    public static void transform(Map<Class, AbstractCsvParser> parsers,
                                 FhirResourceFiler fhirResourceFiler,
                                 MedicusCsvHelper csvHelper) throws Exception {

        Encounter parser = (Encounter) parsers.get(Encounter.class);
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

    private static void createResource(Encounter parser, FhirResourceFiler fhirResourceFiler, MedicusCsvHelper csvHelper) throws Exception {

        CsvCell idCell = parser.getId();
        CsvCell patientIdCell = parser.getPatientId();

        EncounterBuilder builder = new EncounterBuilder();
        builder.setId(idCell.getString(), idCell);
        builder.setPatient(MedicusCsvHelper.createPatientReference(patientIdCell), patientIdCell);

        if (parser.isRemoved()) {
            builder.setDeletedAudit(parser.getChangeType());
            fhirResourceFiler.deletePatientResource(parser.getCurrentState(), builder);
            return;
        }

        builder.setStatus(org.hl7.fhir.instance.model.Encounter.EncounterState.FINISHED);

        CsvCell startDate = parser.getStartDate();
        CsvCell startTime = parser.getStartTime();
        DateTimeType start = MedicusCsvHelper.createDateTimeType(startDate, startTime);
        if (start != null) {
            builder.setPeriodStart(start, startDate, startTime);
        }

        CsvCell endCell = parser.getEndDateTime();
        DateTimeType end = MedicusCsvHelper.createDateTimeType(endCell);
        if (end != null) {
            builder.setPeriodEnd(end, endCell);
        }

        builder.setServiceProvider(csvHelper.createPracticeOrganisationReference());

        Reference practitioner = csvHelper.createPractitionerReference(parser.getResponsiblePractitionerName(),
                parser.getResponsiblePractitionerIdentifierType(), parser.getResponsiblePractitionerIdentifierValue(),
                parser.getCurrentState(), fhirResourceFiler);
        if (practitioner != null) {
            builder.addParticipant(practitioner, EncounterParticipantType.PRIMARY_PERFORMER, parser.getResponsiblePractitionerIdentifierValue());
        }

        CsvCell locationType = parser.getLocationIdentifierType();
        CsvCell locationValue = parser.getLocationIdentifierValue();
        if (!locationValue.isEmpty() && locationType.getString().equalsIgnoreCase(MedicusCsvHelper.ID_TYPE_MEDICUS_SITE)) {
            builder.addLocation(MedicusCsvHelper.createLocationReference(locationValue.getString()), locationValue);
        }
        //other location types (and location_name alone) have no Location resource to point at; not mapped yet

        MedicusCsvHelper.addSnomedCode(builder, CodeableConceptBuilder.Tag.Encounter_Source,
                parser.getEncounterTypeCode(), parser.getEncounterTypeDescription());

        CsvCell appointmentId = csvHelper.findAppointmentForEncounter(idCell);
        if (appointmentId != null) {
            builder.setAppointment(ReferenceHelper.createReference(ResourceType.Appointment, appointmentId.getString()), appointmentId);
        }

        fhirResourceFiler.savePatientResource(parser.getCurrentState(), builder);
    }
}
