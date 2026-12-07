package org.endeavourhealth.transform.medicus.transforms;

import org.endeavourhealth.common.fhir.FhirIdentifierUri;
import org.endeavourhealth.common.fhir.schema.ReferralPriority;
import org.endeavourhealth.common.fhir.schema.ReferralRequestSendMode;
import org.endeavourhealth.core.exceptions.TransformException;
import org.endeavourhealth.transform.common.AbstractCsvParser;
import org.endeavourhealth.transform.common.CsvCell;
import org.endeavourhealth.transform.common.FhirResourceFiler;
import org.endeavourhealth.transform.common.resourceBuilders.CodeableConceptBuilder;
import org.endeavourhealth.transform.common.resourceBuilders.IdentifierBuilder;
import org.endeavourhealth.transform.common.resourceBuilders.ReferralRequestBuilder;
import org.endeavourhealth.transform.medicus.MedicusCsvHelper;
import org.endeavourhealth.transform.medicus.schema.OutboundReferral;
import org.hl7.fhir.instance.model.*;

import java.util.Map;

/**
 * outbound-referral -> ReferralRequest. Its id is also the care_record_id of the referral's
 * coded-entry row, which CodedEntryTransformer therefore skips.
 */
public class OutboundReferralTransformer {

    public static void transform(Map<Class, AbstractCsvParser> parsers,
                                 FhirResourceFiler fhirResourceFiler,
                                 MedicusCsvHelper csvHelper) throws Exception {

        OutboundReferral parser = (OutboundReferral) parsers.get(OutboundReferral.class);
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

    private static void createResource(OutboundReferral parser, FhirResourceFiler fhirResourceFiler, MedicusCsvHelper csvHelper) throws Exception {

        CsvCell idCell = parser.getId();
        CsvCell patientIdCell = parser.getPatientId();

        ReferralRequestBuilder builder = new ReferralRequestBuilder();
        builder.setId(idCell.getString(), idCell);
        builder.setPatient(MedicusCsvHelper.createPatientReference(patientIdCell), patientIdCell);

        if (parser.isRemoved()) {
            builder.setDeletedAudit(parser.getChangeType());
            fhirResourceFiler.deletePatientResource(parser.getCurrentState(), builder);
            return;
        }

        CsvCell dateCell = parser.getReferralDate();
        if (!dateCell.isEmpty()) {
            builder.setDate(new DateTimeType(dateCell.getDate(), TemporalPrecisionEnum.DAY), dateCell);
        }

        CsvCell statusCell = parser.getStatus();
        builder.setStatus(mapStatus(statusCell), statusCell);

        CsvCell priorityCell = parser.getPriority();
        if (!priorityCell.isEmpty()) {
            //as the EMIS transform: text always, plus the coded value when it maps
            CodeableConceptBuilder ccb = new CodeableConceptBuilder(builder, CodeableConceptBuilder.Tag.Referral_Request_Priority);
            ccb.setText(priorityCell.getString(), priorityCell);
            ReferralPriority priority = mapPriority(priorityCell);
            if (priority != null) {
                ccb.addCoding(priority.getSystem());
                ccb.setCodingCode(priority.getCode());
                ccb.setCodingDisplay(priority.getDescription());
            }
        }

        CsvCell typeCell = parser.getType();
        if (typeCell.getString().equalsIgnoreCase("nhs-e-referral")) {
            builder.setMode(ReferralRequestSendMode.ERS, typeCell);
        } else if (!typeCell.isEmpty()) {
            builder.setModeFreeText(typeCell.getString(), typeCell);
        }

        MedicusCsvHelper.addSnomedCode(builder, CodeableConceptBuilder.Tag.Referral_Request_Service,
                parser.getClinicalSpecialtyCode(), parser.getClinicalSpecialtyDescription());

        Reference org = csvHelper.createOrganisationReference(parser.getReferredToOrganisationName(),
                parser.getReferredToOrganisationIdentifierType(), parser.getReferredToOrganisationIdentifierValue(),
                parser.getCurrentState(), fhirResourceFiler);
        if (org != null) {
            builder.addRecipient(org, parser.getReferredToOrganisationIdentifierValue());
        }

        Reference practitioner = csvHelper.createPractitionerReference(parser.getReferredToPractitionerName(),
                parser.getReferredToPractitionerIdentifierType(), parser.getReferredToPractitionerIdentifierValue(),
                parser.getCurrentState(), fhirResourceFiler);
        if (practitioner != null) {
            builder.addRecipient(practitioner, parser.getReferredToPractitionerIdentifierValue());
        }

        CsvCell serviceName = parser.getReferredToServiceName();
        if (!serviceName.isEmpty()) {
            builder.setRecipientServiceType(serviceName.getString(), serviceName);
        }

        CsvCell ubrn = parser.getUniqueBookingReferenceNumber();
        if (!ubrn.isEmpty()) {
            IdentifierBuilder identifierBuilder = new IdentifierBuilder(builder);
            identifierBuilder.setUse(Identifier.IdentifierUse.OFFICIAL);
            identifierBuilder.setSystem(FhirIdentifierUri.IDENTIFIER_SYSTEM_UBRN);
            identifierBuilder.setValue(ubrn.getString(), ubrn);
        }

        CsvCell encounterIdCell = parser.getEncounterId();
        if (!encounterIdCell.isEmpty()) {
            builder.setEncounter(MedicusCsvHelper.createEncounterReference(encounterIdCell), encounterIdCell);
        }

        CsvCell createdCell = parser.getCreatedDateTime();
        if (!createdCell.isEmpty()) {
            builder.setRecordedDate(createdCell.getDateTime(), createdCell);
        }

        //the referrer is not in this file (it is the practitioner on the referral's coded-entry row); not mapped yet
        fhirResourceFiler.savePatientResource(parser.getCurrentState(), builder);
    }

    public static ReferralRequest.ReferralStatus mapStatus(CsvCell cell) throws TransformException {
        if (cell.isEmpty()) {
            return null;
        }
        switch (cell.getString().toLowerCase()) {
            case "active":
            case "sent":
                return ReferralRequest.ReferralStatus.ACTIVE;
            case "cancelled":
                return ReferralRequest.ReferralStatus.CANCELLED;
            default:
                throw new TransformException("Unexpected referral status [" + cell.getString() + "]");
        }
    }

    public static ReferralPriority mapPriority(CsvCell cell) {
        if (cell.isEmpty()) {
            return null;
        }
        switch (cell.getString().toLowerCase()) {
            case "routine":
                return ReferralPriority.ROUTINE;
            case "urgent":
                return ReferralPriority.URGENT;
            case "two-week-wait":
                return ReferralPriority.TWO_WEEK_WAIT;
            default:
                return null;
        }
    }
}
