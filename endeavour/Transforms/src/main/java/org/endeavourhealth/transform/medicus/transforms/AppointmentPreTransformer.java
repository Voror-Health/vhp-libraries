package org.endeavourhealth.transform.medicus.transforms;

import org.endeavourhealth.transform.common.AbstractCsvParser;
import org.endeavourhealth.transform.common.FhirResourceFiler;
import org.endeavourhealth.transform.medicus.MedicusCsvHelper;
import org.endeavourhealth.transform.medicus.schema.Appointment;
import org.endeavourhealth.transform.medicus.schema.AppointmentPractitioner;
import org.endeavourhealth.transform.medicus.schema.AppointmentType;

import java.util.Map;

/**
 * caches what the appointment and encounter transforms need from other files:
 * appointment type names, the practitioners of each session (appointment container), and
 * which appointment each encounter came from. Only rows in this extract are known, so in a
 * delta an appointment whose session didn't change gets no practitioners (see README).
 */
public class AppointmentPreTransformer {

    public static void transform(Map<Class, AbstractCsvParser> parsers,
                                 FhirResourceFiler fhirResourceFiler,
                                 MedicusCsvHelper csvHelper) throws Exception {

        AppointmentType types = (AppointmentType) parsers.get(AppointmentType.class);
        if (types != null) {
            while (types.nextRecord()) {
                try {
                    if (!types.isRemoved() && !types.getName().isEmpty()) {
                        csvHelper.addAppointmentTypeName(types.getId(), types.getName());
                    }
                } catch (Exception ex) {
                    fhirResourceFiler.logTransformRecordError(ex, types.getCurrentState());
                }
            }
        }

        AppointmentPractitioner practitioners = (AppointmentPractitioner) parsers.get(AppointmentPractitioner.class);
        if (practitioners != null) {
            while (practitioners.nextRecord()) {
                try {
                    if (!practitioners.isRemoved() && !practitioners.getAppointmentContainerId().isEmpty()) {
                        csvHelper.addContainerPractitioner(practitioners.getAppointmentContainerId(),
                                practitioners.getPractitionerName(), practitioners.getPractitionerIdentifierType(),
                                practitioners.getPractitionerIdentifierValue(), practitioners.getCurrentState());
                    }
                } catch (Exception ex) {
                    fhirResourceFiler.logTransformRecordError(ex, practitioners.getCurrentState());
                }
            }
        }

        //the appointment file is read twice: here for the encounter links, then by AppointmentTransformer
        Appointment appointments = (Appointment) parsers.get(Appointment.class);
        if (appointments != null) {
            while (appointments.nextRecord()) {
                try {
                    if (!appointments.isRemoved() && !appointments.getLinkedEncounterId().isEmpty()) {
                        csvHelper.addEncounterAppointment(appointments.getLinkedEncounterId(), appointments.getId());
                    }
                } catch (Exception ex) {
                    fhirResourceFiler.logTransformRecordError(ex, appointments.getCurrentState());
                }
            }
        }

        fhirResourceFiler.failIfAnyErrors();
    }
}
