package org.endeavourhealth.transform.medicus.transforms;

import com.google.common.base.Strings;
import org.endeavourhealth.common.fhir.FhirCodeUri;
import org.endeavourhealth.common.fhir.ReferenceHelper;
import org.endeavourhealth.common.fhir.schema.ImmunizationStatus;
import org.endeavourhealth.common.fhir.schema.ProblemSignificance;
import org.endeavourhealth.transform.common.*;
import org.endeavourhealth.transform.common.resourceBuilders.*;
import org.endeavourhealth.transform.medicus.MedicusCsvHelper;
import org.endeavourhealth.transform.medicus.schema.CodedEntry;
import org.hl7.fhir.instance.model.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Date;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * coded-entry -> AllergyIntolerance / Immunization / Condition (problem) / Procedure / Observation,
 * by entity_type.
 *
 * One care record can give several rows (id = {care_record_id}-{name}): an immunisation has
 * its code and its product, an allergy its code and its substance. The FHIR resource is keyed
 * by care_record_id (problems and referrals refer to that), made from the primary row; the
 * secondary (product / substance) rows are not mapped yet and are counted in the log.
 *
 * Rows for prescriptions, medication statements and outbound referrals are skipped: the
 * prescription, prescription-issue and outbound-referral files carry those records in full.
 */
public class CodedEntryTransformer {

    private static final Logger LOG = LoggerFactory.getLogger(CodedEntryTransformer.class);

    public static final String SNOMED_SYSTOLIC = "72313002";
    public static final String SNOMED_SYSTOLIC_TERM = "Systolic arterial pressure";
    public static final String SNOMED_DIASTOLIC = "1091811000000102";
    public static final String SNOMED_DIASTOLIC_TERM = "Diastolic arterial pressure";

    public enum Target {
        ALLERGY, IMMUNISATION, PROBLEM, PROCEDURE, OBSERVATION, SKIP_OTHER_FILE
    }

    public static void transform(Map<Class, AbstractCsvParser> parsers,
                                 FhirResourceFiler fhirResourceFiler,
                                 MedicusCsvHelper csvHelper) throws Exception {

        CodedEntry parser = (CodedEntry) parsers.get(CodedEntry.class);
        if (parser != null) {
            Set<String> careRecordsDone = new HashSet<>();
            while (parser.nextRecord()) {
                try {
                    createResource(parser, fhirResourceFiler, csvHelper, careRecordsDone);
                } catch (Exception ex) {
                    fhirResourceFiler.logTransformRecordError(ex, parser.getCurrentState());
                }
            }
        }
        fhirResourceFiler.failIfAnyErrors();
    }

    public static Target mapEntityType(String entityType) {
        switch (Strings.nullToEmpty(entityType).toLowerCase()) {
            case "allergy-intolerance":
                return Target.ALLERGY;
            case "immunisation":
                return Target.IMMUNISATION;
            case "problem":
                return Target.PROBLEM;
            case "procedure":
                return Target.PROCEDURE;
            case "prescription":
            case "medication-statement":
            case "outbound-referral":
                return Target.SKIP_OTHER_FILE;
            default:
                //observation, investigation-result, investigation-group, consultation-topic, note,
                //communication, document, fit-note and anything new
                return Target.OBSERVATION;
        }
    }

    /**
     * true for the extra rows of a care record (immunisation product, allergy substance).
     * Only the immunisationProduct name is documented; "substance" is a guess to confirm with Medicus.
     */
    public static boolean isSecondaryRow(String rowId, String careRecordId) {
        if (Strings.isNullOrEmpty(rowId) || Strings.isNullOrEmpty(careRecordId)
                || !rowId.startsWith(careRecordId + "-")) {
            return false;
        }
        String name = rowId.substring(careRecordId.length() + 1).toLowerCase();
        return name.contains("product") || name.contains("substance");
    }

    private static void createResource(CodedEntry parser, FhirResourceFiler fhirResourceFiler,
                                       MedicusCsvHelper csvHelper, Set<String> careRecordsDone) throws Exception {

        CsvCell rowIdCell = parser.getId();
        CsvCell careRecordIdCell = parser.getCareRecordId();
        CsvCell entityTypeCell = parser.getEntityType();

        Target target = mapEntityType(entityTypeCell.getString());
        if (target == Target.SKIP_OTHER_FILE) {
            csvHelper.countSkipped("coded-entry " + entityTypeCell.getString() + " (from its own file)");
            return;
        }
        if (isSecondaryRow(rowIdCell.getString(), careRecordIdCell.getString())) {
            csvHelper.countSkipped("coded-entry secondary row (" + entityTypeCell.getString() + ")");
            return;
        }

        //resource id: the care record, unless a second primary row for it turns up
        CsvCell resourceIdCell = careRecordIdCell.isEmpty() ? rowIdCell : careRecordIdCell;
        if (!careRecordsDone.add(resourceIdCell.getString())) {
            TransformWarnings.log(LOG, fhirResourceFiler, "Medicus coded-entry care record {} has more than one primary row; {} filed under its row id",
                    careRecordIdCell.getString(), rowIdCell.getString());
            resourceIdCell = rowIdCell;
        }

        switch (target) {
            case ALLERGY:
                createAllergy(parser, resourceIdCell, fhirResourceFiler, csvHelper);
                break;
            case IMMUNISATION:
                createImmunisation(parser, resourceIdCell, fhirResourceFiler, csvHelper);
                break;
            case PROBLEM:
                createProblem(parser, resourceIdCell, fhirResourceFiler, csvHelper);
                break;
            case PROCEDURE:
                createProcedure(parser, resourceIdCell, fhirResourceFiler, csvHelper);
                break;
            default:
                createObservation(parser, resourceIdCell, fhirResourceFiler, csvHelper);
        }
    }

    private static Reference practitioner(CodedEntry parser, FhirResourceFiler fhirResourceFiler, MedicusCsvHelper csvHelper) throws Exception {
        return csvHelper.createPractitionerReference(parser.getPractitionerName(), parser.getPractitionerIdentifierType(),
                parser.getPractitionerIdentifierValue(), parser.getCurrentState(), fhirResourceFiler);
    }

    private static Date recordedDate(CodedEntry parser) throws Exception {
        CsvCell created = parser.getCreatedDateTime();
        return created.isEmpty() ? null : created.getDateTime();
    }

    // ---------------------------------------------------------------- allergy

    private static void createAllergy(CodedEntry parser, CsvCell idCell, FhirResourceFiler filer, MedicusCsvHelper csvHelper) throws Exception {
        CsvCell patientIdCell = parser.getPatientId();
        AllergyIntoleranceBuilder builder = new AllergyIntoleranceBuilder();
        builder.setId(idCell.getString(), idCell);
        builder.setPatient(MedicusCsvHelper.createPatientReference(patientIdCell), patientIdCell);

        if (parser.isRemoved()) {
            builder.setDeletedAudit(parser.getChangeType());
            filer.deletePatientResource(parser.getCurrentState(), builder);
            return;
        }

        MedicusCsvHelper.addSnomedCode(builder, CodeableConceptBuilder.Tag.Allergy_Intolerance_Main_Code, parser.getCode(), parser.getCodeDescription());

        DateTimeType onset = MedicusCsvHelper.createDateTimeType(parser.getClinicallyRelevantDate(), parser.getClinicallyRelevantTime());
        if (onset != null) {
            builder.setOnsetDate(onset, parser.getClinicallyRelevantDate(), parser.getClinicallyRelevantTime());
        }

        CsvCell status = parser.getStatus();
        CsvCell endDate = parser.getEndDate();
        if (status.getString().equalsIgnoreCase("Ended") || !endDate.isEmpty()) {
            builder.setStatus(AllergyIntolerance.AllergyIntoleranceStatus.RESOLVED, status);
        } else {
            builder.setStatus(AllergyIntolerance.AllergyIntoleranceStatus.ACTIVE, status);
        }
        if (!endDate.isEmpty()) {
            builder.setEndDate(endDate.getDate(), endDate);
        }

        Reference clinician = practitioner(parser, filer, csvHelper);
        if (clinician != null) {
            builder.setClinician(clinician, parser.getPractitionerIdentifierValue());
        }
        Date recorded = recordedDate(parser);
        if (recorded != null) {
            builder.setRecordedDate(recorded, parser.getCreatedDateTime());
        }
        CsvCell encounterId = parser.getEncounterId();
        if (!encounterId.isEmpty()) {
            builder.setEncounter(MedicusCsvHelper.createEncounterReference(encounterId), encounterId);
        }

        filer.savePatientResource(parser.getCurrentState(), builder);
    }

    // ---------------------------------------------------------------- immunisation

    private static void createImmunisation(CodedEntry parser, CsvCell idCell, FhirResourceFiler filer, MedicusCsvHelper csvHelper) throws Exception {
        CsvCell patientIdCell = parser.getPatientId();
        ImmunizationBuilder builder = new ImmunizationBuilder();
        builder.setId(idCell.getString(), idCell);
        builder.setPatient(MedicusCsvHelper.createPatientReference(patientIdCell), patientIdCell);

        if (parser.isRemoved()) {
            builder.setDeletedAudit(parser.getChangeType());
            filer.deletePatientResource(parser.getCurrentState(), builder);
            return;
        }

        MedicusCsvHelper.addSnomedCode(builder, CodeableConceptBuilder.Tag.Immunization_Main_Code, parser.getCode(), parser.getCodeDescription());

        builder.setStatus(ImmunizationStatus.COMPLETED.getCode());
        builder.setWasNotGiven(false);
        builder.setReported(false);

        DateTimeType performed = MedicusCsvHelper.createDateTimeType(parser.getClinicallyRelevantDate(), parser.getClinicallyRelevantTime());
        if (performed != null) {
            builder.setPerformedDate(performed, parser.getClinicallyRelevantDate(), parser.getClinicallyRelevantTime());
        }

        CsvCell batch = parser.getBatchNumber();
        if (!batch.isEmpty()) {
            builder.setLotNumber(batch.getString(), batch);
        }
        CsvCell expiry = parser.getExpiryDate();
        if (!expiry.isEmpty()) {
            builder.setExpirationDate(expiry.getDate(), expiry);
        }

        MedicusCsvHelper.addSnomedCode(builder, CodeableConceptBuilder.Tag.Immunization_Route, parser.getRouteCode(), parser.getRouteDescription());
        MedicusCsvHelper.addSnomedCode(builder, CodeableConceptBuilder.Tag.Immunization_Site, parser.getBodySiteCode(), parser.getBodySiteDescription());

        Reference performer = practitioner(parser, filer, csvHelper);
        if (performer != null) {
            builder.setPerformer(performer, parser.getPractitionerIdentifierValue());
        }
        Date recorded = recordedDate(parser);
        if (recorded != null) {
            builder.setRecordedDate(recorded, parser.getCreatedDateTime());
        }
        CsvCell encounterId = parser.getEncounterId();
        if (!encounterId.isEmpty()) {
            builder.setEncounter(MedicusCsvHelper.createEncounterReference(encounterId), encounterId);
        }

        filer.savePatientResource(parser.getCurrentState(), builder);
    }

    // ---------------------------------------------------------------- problem

    private static void createProblem(CodedEntry parser, CsvCell idCell, FhirResourceFiler filer, MedicusCsvHelper csvHelper) throws Exception {
        CsvCell patientIdCell = parser.getPatientId();
        ConditionBuilder builder = new ConditionBuilder();
        builder.setId(idCell.getString(), idCell);
        builder.setPatient(MedicusCsvHelper.createPatientReference(patientIdCell), patientIdCell);

        if (parser.isRemoved()) {
            builder.setDeletedAudit(parser.getChangeType());
            filer.deletePatientResource(parser.getCurrentState(), builder);
            return;
        }

        builder.setAsProblem(true);
        //same (odd) category String the EMIS transform uses for problems
        builder.setCategory("complaint", parser.getEntityType());

        CodeableConceptBuilder code = MedicusCsvHelper.addSnomedCode(builder, CodeableConceptBuilder.Tag.Condition_Main_Code, parser.getCode(), parser.getCodeDescription());

        DateTimeType onset = MedicusCsvHelper.createDateTimeType(parser.getClinicallyRelevantDate(), parser.getClinicallyRelevantTime());
        if (onset != null) {
            builder.setOnset(onset, parser.getClinicallyRelevantDate(), parser.getClinicallyRelevantTime());
        }

        CsvCell status = parser.getStatus();
        CsvCell endDate = parser.getEndDate();
        if (!endDate.isEmpty()) {
            builder.setEndDateOrBoolean(new DateType(endDate.getDate()), endDate);
        } else if (status.getString().equalsIgnoreCase("Ended")) {
            builder.setEndDateOrBoolean(new BooleanType(true), status);
        }

        CsvCell episode = parser.getEpisode();
        if (!episode.isEmpty()) {
            builder.setEpisodicity(episode.getString(), episode);
        }

        CsvCell significance = parser.getSignificance();
        ProblemSignificance fhirSignificance = mapSignificance(significance);
        if (fhirSignificance != null) {
            builder.setProblemSignificance(fhirSignificance, significance);
        }

        CsvCell parentProblem = parser.getParentProblemId();
        if (!parentProblem.isEmpty()) {
            builder.setParentProblem(ReferenceHelper.createReference(ResourceType.Condition, parentProblem.getString()), parentProblem);
        }

        Reference clinician = practitioner(parser, filer, csvHelper);
        if (clinician != null) {
            builder.setClinician(clinician, parser.getPractitionerIdentifierValue());
        }
        Date recorded = recordedDate(parser);
        if (recorded != null) {
            builder.setRecordedDate(recorded, parser.getCreatedDateTime());
        }
        CsvCell encounterId = parser.getEncounterId();
        if (!encounterId.isEmpty()) {
            builder.setEncounter(MedicusCsvHelper.createEncounterReference(encounterId), encounterId);
        }

        filer.savePatientResource(parser.getCurrentState(), builder);
    }

    public static ProblemSignificance mapSignificance(CsvCell cell) {
        if (cell == null || cell.isEmpty()) {
            return null;
        }
        switch (cell.getString().toLowerCase()) {
            case "major":
                return ProblemSignificance.SIGNIFICANT;
            case "minor":
                return ProblemSignificance.NOT_SIGNIFICANT;
            default:
                return ProblemSignificance.UNSPECIIED;
        }
    }

    // ---------------------------------------------------------------- procedure

    private static void createProcedure(CodedEntry parser, CsvCell idCell, FhirResourceFiler filer, MedicusCsvHelper csvHelper) throws Exception {
        CsvCell patientIdCell = parser.getPatientId();
        ProcedureBuilder builder = new ProcedureBuilder();
        builder.setId(idCell.getString(), idCell);
        builder.setPatient(MedicusCsvHelper.createPatientReference(patientIdCell), patientIdCell);

        if (parser.isRemoved()) {
            builder.setDeletedAudit(parser.getChangeType());
            filer.deletePatientResource(parser.getCurrentState(), builder);
            return;
        }

        MedicusCsvHelper.addSnomedCode(builder, CodeableConceptBuilder.Tag.Procedure_Main_Code, parser.getCode(), parser.getCodeDescription());
        builder.setStatus(Procedure.ProcedureStatus.COMPLETED);

        DateTimeType performed = MedicusCsvHelper.createDateTimeType(parser.getClinicallyRelevantDate(), parser.getClinicallyRelevantTime());
        if (performed != null) {
            builder.setPerformed(performed, parser.getClinicallyRelevantDate(), parser.getClinicallyRelevantTime());
        }
        CsvCell endDate = parser.getEndDate();
        if (!endDate.isEmpty()) {
            builder.setEnded(new DateTimeType(endDate.getDate(), TemporalPrecisionEnum.DAY), endDate);
        }

        Reference performer = practitioner(parser, filer, csvHelper);
        if (performer != null) {
            builder.addPerformer(performer, parser.getPractitionerIdentifierValue());
        }
        Date recorded = recordedDate(parser);
        if (recorded != null) {
            builder.setRecordedDate(recorded, parser.getCreatedDateTime());
        }
        CsvCell encounterId = parser.getEncounterId();
        if (!encounterId.isEmpty()) {
            builder.setEncounter(MedicusCsvHelper.createEncounterReference(encounterId), encounterId);
        }

        filer.savePatientResource(parser.getCurrentState(), builder);
    }

    // ---------------------------------------------------------------- observation

    private static void createObservation(CodedEntry parser, CsvCell idCell, FhirResourceFiler filer, MedicusCsvHelper csvHelper) throws Exception {
        CsvCell patientIdCell = parser.getPatientId();
        ObservationBuilder builder = new ObservationBuilder();
        builder.setId(idCell.getString(), idCell);
        builder.setPatient(MedicusCsvHelper.createPatientReference(patientIdCell), patientIdCell);

        if (parser.isRemoved()) {
            builder.setDeletedAudit(parser.getChangeType());
            filer.deletePatientResource(parser.getCurrentState(), builder);
            return;
        }

        MedicusCsvHelper.addSnomedCode(builder, CodeableConceptBuilder.Tag.Observation_Main_Code, parser.getCode(), parser.getCodeDescription());
        builder.setStatus(Observation.ObservationStatus.FINAL);

        DateTimeType effective = MedicusCsvHelper.createDateTimeType(parser.getClinicallyRelevantDate(), parser.getClinicallyRelevantTime());
        if (effective != null) {
            builder.setEffectiveDate(effective, parser.getClinicallyRelevantDate(), parser.getClinicallyRelevantTime());
        }

        CsvCell value1 = parser.getValue1();
        CsvCell unit1 = parser.getValue1UnitDescription();
        CsvCell value2 = parser.getValue2();
        CsvCell unit2 = parser.getValue2UnitDescription();

        if (!value2.isEmpty()) {
            //blood pressure: value_1 systolic, value_2 diastolic, as components (as the EMIS transform does)
            addBpComponent(builder, value1, unit1, SNOMED_SYSTOLIC, SNOMED_SYSTOLIC_TERM);
            addBpComponent(builder, value2, unit2, SNOMED_DIASTOLIC, SNOMED_DIASTOLIC_TERM);

        } else if (!value1.isEmpty()) {
            builder.setValueNumber(value1.getDouble(), value1);
            if (!unit1.isEmpty()) {
                builder.setValueNumberUnits(unit1.getString(), unit1);
            }
            CsvCell comparator = parser.getValue1Comparator();
            Quantity.QuantityComparator fhirComparator = MedicusCsvHelper.parseComparator(comparator);
            if (fhirComparator != null) {
                builder.setValueNumberComparator(fhirComparator, comparator);
            }
        }

        String units = unit1.isEmpty() ? null : unit1.getString();
        CsvCell low = parser.getReferenceRangeLowerLimit();
        if (!low.isEmpty()) {
            builder.setRecommendedRangeLow(low.getDouble(), units, Quantity.QuantityComparator.GREATER_OR_EQUAL, low);
        }
        CsvCell high = parser.getReferenceRangeUpperLimit();
        if (!high.isEmpty()) {
            builder.setRecommendedRangeHigh(high.getDouble(), units, Quantity.QuantityComparator.LESS_OR_EQUAL, high);
        }

        Reference clinician = practitioner(parser, filer, csvHelper);
        if (clinician != null) {
            builder.setClinician(clinician, parser.getPractitionerIdentifierValue());
        }
        Date recorded = recordedDate(parser);
        if (recorded != null) {
            builder.setRecordedDate(recorded, parser.getCreatedDateTime());
        }
        CsvCell encounterId = parser.getEncounterId();
        if (!encounterId.isEmpty()) {
            builder.setEncounter(MedicusCsvHelper.createEncounterReference(encounterId), encounterId);
        }

        filer.savePatientResource(parser.getCurrentState(), builder);
    }

    private static void addBpComponent(ObservationBuilder builder, CsvCell value, CsvCell unit, String code, String term) {
        if (value.isEmpty()) {
            return;
        }
        builder.addComponent();
        builder.setComponentValue(value.getDouble(), value);
        if (!unit.isEmpty()) {
            builder.setComponentUnit(unit.getString(), unit);
        }
        CodeableConceptBuilder codeBuilder = new CodeableConceptBuilder(builder, CodeableConceptBuilder.Tag.Observation_Component_Code);
        codeBuilder.addCoding(FhirCodeUri.CODE_SYSTEM_SNOMED_CT);
        codeBuilder.setCodingCode(code);
        codeBuilder.setCodingDisplay(term);
    }
}
