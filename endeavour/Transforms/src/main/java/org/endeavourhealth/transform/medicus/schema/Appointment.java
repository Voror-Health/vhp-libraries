package org.endeavourhealth.transform.medicus.schema;

import org.endeavourhealth.transform.common.CsvCell;

import java.util.UUID;

/**
 * Medicus bulk extract file <code>{odsCode}-appointment.csv</code>.
 * Columns as published at https://build.medicus.health/bulk-data-extracts/schema/ (read 2026-12-07).
 * Generated; edit the column list and getters together.
 */
public class Appointment extends MedicusCsvParser {

    public static final String TABLE_NAME = "appointment";

    private static final String[] COLUMNS = {
            "id",
            "patient_id",
            "status",
            "appointment_type_id",
            "nhs_national_slot_type_category",
            "intended_start_date_time",
            "intended_end_date_time",
            "intended_duration_seconds",
            "appointment_container_id",
            "delivery_mode",
            "linked_encounter_id",
            "arrived_date_time",
            "booked_date_time",
            "cancelled_date_time",
            "rescheduled_date_time"
    };

    public Appointment(UUID serviceId, UUID systemId, UUID exchangeId, String version, String filePath) {
        super(serviceId, systemId, exchangeId, version, filePath);
    }

    @Override
    public String[] getColumns() {
        return COLUMNS.clone();
    }

    public CsvCell getId() {
        return super.getCell("id");
    }

    public CsvCell getPatientId() {
        return super.getCell("patient_id");
    }

    public CsvCell getStatus() {
        return super.getCell("status");
    }

    public CsvCell getAppointmentTypeId() {
        return super.getCell("appointment_type_id");
    }

    public CsvCell getNhsNationalSlotTypeCategory() {
        return super.getCell("nhs_national_slot_type_category");
    }

    public CsvCell getIntendedStartDateTime() {
        return super.getCell("intended_start_date_time");
    }

    public CsvCell getIntendedEndDateTime() {
        return super.getCell("intended_end_date_time");
    }

    public CsvCell getIntendedDurationSeconds() {
        return super.getCell("intended_duration_seconds");
    }

    public CsvCell getAppointmentContainerId() {
        return super.getCell("appointment_container_id");
    }

    public CsvCell getDeliveryMode() {
        return super.getCell("delivery_mode");
    }

    public CsvCell getLinkedEncounterId() {
        return super.getCell("linked_encounter_id");
    }

    public CsvCell getArrivedDateTime() {
        return super.getCell("arrived_date_time");
    }

    public CsvCell getBookedDateTime() {
        return super.getCell("booked_date_time");
    }

    public CsvCell getCancelledDateTime() {
        return super.getCell("cancelled_date_time");
    }

    public CsvCell getRescheduledDateTime() {
        return super.getCell("rescheduled_date_time");
    }
}
