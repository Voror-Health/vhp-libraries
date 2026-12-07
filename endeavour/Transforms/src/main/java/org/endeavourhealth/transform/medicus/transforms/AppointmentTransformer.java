package org.endeavourhealth.transform.medicus.transforms;

import org.endeavourhealth.core.exceptions.TransformException;
import org.endeavourhealth.transform.common.AbstractCsvParser;
import org.endeavourhealth.transform.common.CsvCell;
import org.endeavourhealth.transform.common.FhirResourceFiler;
import org.endeavourhealth.transform.common.resourceBuilders.AppointmentBuilder;
import org.endeavourhealth.transform.medicus.MedicusCsvHelper;
import org.endeavourhealth.transform.medicus.schema.Appointment;
import org.hl7.fhir.instance.model.Reference;

import java.util.Map;

/**
 * appointment -> Appointment, with the patient and the session's practitioners as participants.
 * No Slot or Schedule yet (scheduled-activity is not transformed).
 */
public class AppointmentTransformer {

    public static void transform(Map<Class, AbstractCsvParser> parsers,
                                 FhirResourceFiler fhirResourceFiler,
                                 MedicusCsvHelper csvHelper) throws Exception {

        Appointment parser = (Appointment) parsers.get(Appointment.class);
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

    private static void createResource(Appointment parser, FhirResourceFiler fhirResourceFiler, MedicusCsvHelper csvHelper) throws Exception {

        CsvCell idCell = parser.getId();
        CsvCell patientIdCell = parser.getPatientId();

        AppointmentBuilder builder = new AppointmentBuilder();
        builder.setId(idCell.getString(), idCell);
        Reference patient = MedicusCsvHelper.createPatientReference(patientIdCell);
        builder.addParticipant(patient, org.hl7.fhir.instance.model.Appointment.ParticipationStatus.ACCEPTED, patientIdCell);

        if (parser.isRemoved()) {
            builder.setDeletedAudit(parser.getChangeType());
            fhirResourceFiler.deletePatientResource(parser.getCurrentState(), builder);
            return;
        }

        CsvCell statusCell = parser.getStatus();
        builder.setStatus(mapStatus(statusCell), statusCell);

        CsvCell startCell = parser.getIntendedStartDateTime();
        if (!startCell.isEmpty()) {
            builder.setStartDateTime(startCell.getDateTime(), startCell);
        }
        CsvCell endCell = parser.getIntendedEndDateTime();
        if (!endCell.isEmpty()) {
            builder.setEndDateTime(endCell.getDateTime(), endCell);
        }

        CsvCell bookedCell = parser.getBookedDateTime();
        if (!bookedCell.isEmpty()) {
            builder.setBookedDateTime(bookedCell.getDateTime(), bookedCell);
        }
        CsvCell cancelledCell = parser.getCancelledDateTime();
        if (!cancelledCell.isEmpty()) {
            builder.setCancelledDateTime(cancelledCell.getDateTime(), cancelledCell);
        }

        //appointment type: the practice's own name if we have it, else the national slot category
        CsvCell typeName = csvHelper.getAppointmentTypeName(parser.getAppointmentTypeId());
        CsvCell category = parser.getNhsNationalSlotTypeCategory();
        if (typeName != null) {
            builder.setType(typeName.getString(), typeName);
        } else if (!category.isEmpty()) {
            builder.setType(category.getString(), category);
        }

        for (MedicusCsvHelper.PractitionerInContainer p : csvHelper.getContainerPractitioners(parser.getAppointmentContainerId())) {
            Reference practitioner = csvHelper.createPractitionerReference(p.name, p.type, p.value, p.state, fhirResourceFiler);
            if (practitioner != null) {
                builder.addParticipant(practitioner, org.hl7.fhir.instance.model.Appointment.ParticipationStatus.ACCEPTED, p.value);
            }
        }

        //delivery_mode, arrived_date_time, rescheduled_date_time, intended_duration_seconds: not mapped yet
        fhirResourceFiler.savePatientResource(parser.getCurrentState(), builder);
    }

    public static org.hl7.fhir.instance.model.Appointment.AppointmentStatus mapStatus(CsvCell cell) throws TransformException {
        if (cell.isEmpty()) {
            return null;
        }
        switch (cell.getString().toLowerCase()) {
            case "pending":
                return org.hl7.fhir.instance.model.Appointment.AppointmentStatus.BOOKED;
            case "started":
                return org.hl7.fhir.instance.model.Appointment.AppointmentStatus.ARRIVED;
            case "seen":
                return org.hl7.fhir.instance.model.Appointment.AppointmentStatus.FULFILLED;
            case "rescheduled":
            case "cancelled":
                return org.hl7.fhir.instance.model.Appointment.AppointmentStatus.CANCELLED;
            case "did-not-attend":
                return org.hl7.fhir.instance.model.Appointment.AppointmentStatus.NOSHOW;
            default:
                throw new TransformException("Unexpected appointment status [" + cell.getString() + "]");
        }
    }
}
