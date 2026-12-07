package org.endeavourhealth.transform.medicus.transforms;

import org.endeavourhealth.common.fhir.ReferenceHelper;
import org.endeavourhealth.transform.common.AbstractCsvParser;
import org.endeavourhealth.transform.common.CsvCell;
import org.endeavourhealth.transform.common.FhirResourceFiler;
import org.endeavourhealth.transform.common.resourceBuilders.CodeableConceptBuilder;
import org.endeavourhealth.transform.common.resourceBuilders.MedicationOrderBuilder;
import org.endeavourhealth.transform.medicus.MedicusCsvHelper;
import org.endeavourhealth.transform.medicus.schema.PrescriptionIssue;
import org.hl7.fhir.instance.model.DateTimeType;
import org.hl7.fhir.instance.model.Reference;
import org.hl7.fhir.instance.model.ResourceType;

import java.util.Map;

/**
 * prescription-issue -> MedicationOrder, as EMIS IssueRecord. Issues with issue_status
 * not-issued are not prescriptions, so they are deleted rather than saved.
 */
public class PrescriptionIssueTransformer {

    public static void transform(Map<Class, AbstractCsvParser> parsers,
                                 FhirResourceFiler fhirResourceFiler,
                                 MedicusCsvHelper csvHelper) throws Exception {

        PrescriptionIssue parser = (PrescriptionIssue) parsers.get(PrescriptionIssue.class);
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

    private static void createResource(PrescriptionIssue parser, FhirResourceFiler fhirResourceFiler, MedicusCsvHelper csvHelper) throws Exception {

        CsvCell idCell = parser.getId();
        CsvCell patientIdCell = parser.getPatientId();

        MedicationOrderBuilder builder = new MedicationOrderBuilder();
        builder.setId(idCell.getString(), idCell);
        builder.setPatient(MedicusCsvHelper.createPatientReference(patientIdCell), patientIdCell);

        CsvCell issueStatus = parser.getIssueStatus();
        if (parser.isRemoved() || issueStatus.getString().equalsIgnoreCase("not-issued")) {
            builder.setDeletedAudit(parser.isRemoved() ? parser.getChangeType() : issueStatus);
            fhirResourceFiler.deletePatientResource(parser.getCurrentState(), builder);
            return;
        }

        MedicusCsvHelper.addSnomedCode(builder, CodeableConceptBuilder.Tag.Medication_Order_Drug_Code,
                parser.getProductCode(), parser.getProductDescription());

        CsvCell issueDate = parser.getIssueDate();
        if (!issueDate.isEmpty()) {
            builder.setDateWritten(new DateTimeType(issueDate.getDate()), issueDate);
        }

        CsvCell quantity = parser.getQuantityValue();
        if (!quantity.isEmpty()) {
            builder.setQuantityValue(quantity.getDouble(), quantity);
        }
        CsvCell unit = parser.getQuantityUnitDescription();
        if (!unit.isEmpty()) {
            builder.setQuantityUnit(unit.getString(), unit);
        }

        CsvCell days = parser.getExpectedDaysSupply();
        if (!days.isEmpty()) {
            builder.setDurationDays(days.getInt(), days);
        }

        CsvCell prescriptionId = parser.getPrescriptionId();
        if (!prescriptionId.isEmpty()) {
            builder.setMedicationStatementReference(ReferenceHelper.createReference(ResourceType.MedicationStatement, prescriptionId.getString()), prescriptionId);
        }

        Reference prescriber = csvHelper.createPractitionerReference(parser.getIssuedByPractitionerName(),
                parser.getIssuedByPractitionerIdentifierType(), parser.getIssuedByPractitionerIdentifierValue(),
                parser.getCurrentState(), fhirResourceFiler);
        if (prescriber != null) {
            builder.setPrescriber(prescriber, parser.getIssuedByPractitionerIdentifierValue());
        }

        CsvCell createdCell = parser.getCreatedDateTime();
        if (!createdCell.isEmpty()) {
            builder.setRecordedDate(createdCell.getDateTime(), createdCell);
        }

        //issue_method, issue_number, pharmacy_ods_code, supply_end_date, issued_by_organisation: not mapped yet
        fhirResourceFiler.savePatientResource(parser.getCurrentState(), builder);
    }
}
