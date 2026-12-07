package org.endeavourhealth.transform.medicus.transforms;

import org.endeavourhealth.common.fhir.schema.MedicationAuthorisationType;
import org.endeavourhealth.core.exceptions.TransformException;
import org.endeavourhealth.transform.common.AbstractCsvParser;
import org.endeavourhealth.transform.common.CsvCell;
import org.endeavourhealth.transform.common.FhirResourceFiler;
import org.endeavourhealth.transform.common.resourceBuilders.CodeableConceptBuilder;
import org.endeavourhealth.transform.common.resourceBuilders.MedicationStatementBuilder;
import org.endeavourhealth.transform.medicus.MedicusCsvHelper;
import org.endeavourhealth.transform.medicus.schema.Prescription;
import org.hl7.fhir.instance.model.DateTimeType;
import org.hl7.fhir.instance.model.DateType;
import org.hl7.fhir.instance.model.MedicationStatement;
import org.hl7.fhir.instance.model.Reference;

import java.util.Map;

/**
 * prescription (the authorisation) -> MedicationStatement, as EMIS DrugRecord
 */
public class PrescriptionTransformer {

    public static void transform(Map<Class, AbstractCsvParser> parsers,
                                 FhirResourceFiler fhirResourceFiler,
                                 MedicusCsvHelper csvHelper) throws Exception {

        Prescription parser = (Prescription) parsers.get(Prescription.class);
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

    private static void createResource(Prescription parser, FhirResourceFiler fhirResourceFiler, MedicusCsvHelper csvHelper) throws Exception {

        CsvCell idCell = parser.getId();
        CsvCell patientIdCell = parser.getPatientId();

        MedicationStatementBuilder builder = new MedicationStatementBuilder();
        builder.setId(idCell.getString(), idCell);
        builder.setPatient(MedicusCsvHelper.createPatientReference(patientIdCell), patientIdCell);

        if (parser.isRemoved()) {
            builder.setDeletedAudit(parser.getChangeType());
            fhirResourceFiler.deletePatientResource(parser.getCurrentState(), builder);
            return;
        }

        MedicusCsvHelper.addSnomedCode(builder, CodeableConceptBuilder.Tag.Medication_Statement_Drug_Code,
                parser.getProductCode(), parser.getProductDescription());

        CsvCell authorisedDate = parser.getAuthorisedDate();
        CsvCell startDate = parser.getStartDate();
        CsvCell assertedCell = !authorisedDate.isEmpty() ? authorisedDate : startDate;
        if (!assertedCell.isEmpty()) {
            builder.setAssertedDate(new DateTimeType(assertedCell.getDate()), assertedCell);
        }

        CsvCell statusCell = parser.getStatus();
        CsvCell discontinuedCell = parser.getDiscontinuedDate();
        boolean discontinued = statusCell.getString().equalsIgnoreCase("discontinued");
        builder.setStatus(discontinued ? MedicationStatement.MedicationStatementStatus.COMPLETED
                : MedicationStatement.MedicationStatementStatus.ACTIVE, statusCell);
        if (!discontinuedCell.isEmpty()) {
            builder.setCancellationDate(discontinuedCell.getDate(), discontinuedCell);
        }

        CsvCell typeCell = parser.getType();
        builder.setAuthorisationType(mapAuthorisationType(typeCell), typeCell);

        CsvCell doseCell = parser.getDosageInstruction();
        if (!doseCell.isEmpty()) {
            builder.setDose(doseCell.getString(), doseCell);
        }

        CsvCell lastIssueCell = parser.getLastIssueDate();
        if (!lastIssueCell.isEmpty()) {
            builder.setLastIssueDate(new DateType(lastIssueCell.getDate()), lastIssueCell);
        }

        Reference authoriser = csvHelper.createPractitionerReference(parser.getAuthorisedByPractitionerName(),
                parser.getAuthorisedByPractitionerIdentifierType(), parser.getAuthorisedByPractitionerIdentifierValue(),
                parser.getCurrentState(), fhirResourceFiler);
        if (authoriser != null) {
            builder.setInformationSource(authoriser, parser.getAuthorisedByPractitionerIdentifierValue());
        }

        CsvCell createdCell = parser.getCreatedDateTime();
        if (!createdCell.isEmpty()) {
            builder.setRecordedDate(createdCell.getDateTime(), createdCell);
        }

        CsvCell encounterIdCell = parser.getEncounterId();
        if (!encounterIdCell.isEmpty()) {
            builder.setEncounter(MedicusCsvHelper.createEncounterReference(encounterIdCell), encounterIdCell);
        }

        //expected_end_date, review_date, created_in_original_system_date_time, clinical_case_id: not mapped yet
        fhirResourceFiler.savePatientResource(parser.getCurrentState(), builder);
    }

    public static MedicationAuthorisationType mapAuthorisationType(CsvCell cell) throws TransformException {
        if (cell.isEmpty()) {
            return null;
        }
        switch (cell.getString().toLowerCase()) {
            case "acute":
                return MedicationAuthorisationType.ACUTE;
            case "repeat-prescribing":
            case "variable-repeat":
                return MedicationAuthorisationType.REPEAT;
            case "repeat-dispensing":
                return MedicationAuthorisationType.REPEAT_DISPENSING;
            default:
                throw new TransformException("Unexpected prescription type [" + cell.getString() + "]");
        }
    }
}
