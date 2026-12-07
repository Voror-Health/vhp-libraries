package org.endeavourhealth.transform.medicus;

import org.endeavourhealth.common.fhir.schema.MedicationAuthorisationType;
import org.endeavourhealth.common.fhir.schema.ProblemSignificance;
import org.endeavourhealth.common.fhir.schema.RegistrationType;
import org.endeavourhealth.core.exceptions.TransformException;
import org.endeavourhealth.transform.common.CsvCell;
import org.endeavourhealth.transform.medicus.schema.*;
import org.endeavourhealth.transform.medicus.transforms.*;
import org.hl7.fhir.instance.model.DateTimeType;
import org.hl7.fhir.instance.model.Enumerations;
import org.hl7.fhir.instance.model.Quantity;
import org.hl7.fhir.instance.model.ReferralRequest;
import org.hl7.fhir.instance.model.TemporalPrecisionEnum;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.text.SimpleDateFormat;
import java.util.*;

import static org.junit.Assert.*;

/**
 * MEDICUSCSV tests that need no database: file naming, FULL/DELTA detection, the column lists,
 * reading real CSV text (quotes, \ escapes, change_type) and the value mappings.
 * The FHIR filing itself needs the EDS databases and is not covered here.
 */
public class MedicusCsvToFhirTransformerTest {

    @Rule
    public TemporaryFolder tmp = new TemporaryFolder();

    // ------------------------------------------------------------ file names

    @Test
    public void parsesOdsCodeAndTableFromFileName() {
        assertArrayEquals(new String[]{"YGMYW", "patient"}, MedicusCsvToFhirTransformer.parseFileName("/x/y/YGMYW-patient.csv"));
        assertArrayEquals(new String[]{"YGMYW", "staff-professional-identifier"}, MedicusCsvToFhirTransformer.parseFileName("YGMYW-staff-professional-identifier.csv"));
        assertArrayEquals(new String[]{"A12345", "coded-entry"}, MedicusCsvToFhirTransformer.parseFileName("C:\\data\\A12345-Coded-Entry.CSV"));
        assertNull(MedicusCsvToFhirTransformer.parseFileName("full-YGMYW-medicus-test-extract-2026-01-15.zip"));
        assertNull(MedicusCsvToFhirTransformer.parseFileName("patient.csv"));
        assertNull(MedicusCsvToFhirTransformer.parseFileName("YGMYW-.csv"));
    }

    @Test
    public void mapsFilesToTablesForOneOdsCode() throws Exception {
        Map<String, String> map = new HashMap<>();
        String ods = MedicusCsvToFhirTransformer.mapFilesToTables(new String[]{"d/YGMYW-patient.csv", "d/YGMYW-encounter.csv", null}, map, null);
        assertEquals("YGMYW", ods);
        assertEquals("d/YGMYW-patient.csv", map.get("patient"));
        assertEquals("d/YGMYW-encounter.csv", map.get("encounter"));
    }

    @Test(expected = TransformException.class)
    public void refusesFilesForTwoOdsCodes() throws Exception {
        MedicusCsvToFhirTransformer.mapFilesToTables(new String[]{"YGMYW-patient.csv", "A12345-encounter.csv"}, new HashMap<>(), null);
    }

    @Test(expected = TransformException.class)
    public void refusesAnExtractWithNoMedicusFiles() throws Exception {
        MedicusCsvToFhirTransformer.mapFilesToTables(new String[]{"readme.txt"}, new HashMap<>(), null);
    }

    // ------------------------------------------------------------ schema

    @Test
    public void columnCountsMatchThePublishedSchema() {
        //counted from https://build.medicus.health/bulk-data-extracts/schema/ on 2026-12-07
        assertEquals(25, new Patient(null, null, null, null, "f").getColumns().length);
        assertEquals(7, new PatientRegistration(null, null, null, null, "f").getColumns().length);
        assertEquals(42, new CodedEntry(null, null, null, null, "f").getColumns().length);
        assertEquals(20, new Prescription(null, null, null, null, "f").getColumns().length);
        assertEquals(20, new PrescriptionIssue(null, null, null, null, "f").getColumns().length);
        assertEquals(21, new OutboundReferral(null, null, null, null, "f").getColumns().length);
        assertEquals(15, new Appointment(null, null, null, null, "f").getColumns().length);
        assertEquals(5, new AppointmentPractitioner(null, null, null, null, "f").getColumns().length);
        assertEquals(3, new AppointmentType(null, null, null, null, "f").getColumns().length);
        assertEquals(14, new Encounter(null, null, null, null, "f").getColumns().length);
        assertEquals(4, new Staff(null, null, null, null, "f").getColumns().length);
        assertEquals(4, new StaffProfessionalIdentifier(null, null, null, null, "f").getColumns().length);
        assertEquals(2, new Site(null, null, null, null, "f").getColumns().length);
    }

    @Test
    public void deltaHeadersLeadWithChangeType() {
        String[] cols = {"id", "name"};
        assertArrayEquals(new String[]{"change_type", "id", "name"}, MedicusCsvParser.headersFor(cols, MedicusCsvToFhirTransformer.VERSION_DELTA));
        assertArrayEquals(cols, MedicusCsvParser.headersFor(cols, MedicusCsvToFhirTransformer.VERSION_FULL));
        assertEquals(MedicusCsvToFhirTransformer.VERSION_DELTA, MedicusCsvToFhirTransformer.determineVersion(Arrays.asList("change_type", "id", "name"), cols));
        assertEquals(MedicusCsvToFhirTransformer.VERSION_FULL, MedicusCsvToFhirTransformer.determineVersion(Arrays.asList("id", "name"), cols));
        assertNull(MedicusCsvToFhirTransformer.determineVersion(Arrays.asList("name", "id"), cols));
    }

    // ------------------------------------------------------------ reading real files

    @Test
    public void readsAFullFile() throws Exception {
        File f = write("YGMYW-site.csv", "id,name\n"
                + "ac552fad-8100-4044-90b9-e39930ac7d85,\"Main Surgery, \\\"East\\\"\"\n");

        Site probe = new Site(null, null, null, null, f.getPath());
        assertEquals(Collections.singletonList(MedicusCsvToFhirTransformer.VERSION_FULL),
                probe.testForValidVersions(Arrays.asList(MedicusCsvToFhirTransformer.VERSION_DELTA, MedicusCsvToFhirTransformer.VERSION_FULL)));

        Site parser = new Site(null, null, null, MedicusCsvToFhirTransformer.VERSION_FULL, f.getPath());
        assertTrue(parser.nextRecord());
        assertEquals("ac552fad-8100-4044-90b9-e39930ac7d85", parser.getId().getString());
        assertEquals("Main Surgery, \"East\"", parser.getName().getString());
        assertNull(parser.getChangeType());
        assertFalse(parser.isRemoved());
        assertFalse(parser.nextRecord());
    }

    @Test
    public void readsADeltaFile() throws Exception {
        String header = "change_type," + String.join(",", new Encounter(null, null, null, null, "f").getColumns());
        File f = write("YGMYW-encounter.csv", header + "\n"
                + "updated,e1,p1,2026-01-15,09:30:00,2026-01-15 09:45:10,910,386472008,Phone,Dr A,medicus-staff-id,s1,Main,medicus-site-id,site1\n"
                + "removed,e2,p1,2026-01-14,,,,,,,,,,,\n");

        Encounter probe = new Encounter(null, null, null, null, f.getPath());
        assertEquals(Collections.singletonList(MedicusCsvToFhirTransformer.VERSION_DELTA),
                probe.testForValidVersions(Arrays.asList(MedicusCsvToFhirTransformer.VERSION_DELTA, MedicusCsvToFhirTransformer.VERSION_FULL)));

        Encounter parser = new Encounter(null, null, null, MedicusCsvToFhirTransformer.VERSION_DELTA, f.getPath());
        assertTrue(parser.nextRecord());
        assertFalse(parser.isRemoved());
        assertEquals("e1", parser.getId().getString());

        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
        DateTimeType start = MedicusCsvHelper.createDateTimeType(parser.getStartDate(), parser.getStartTime());
        assertEquals(sdf.parse("2026-01-15 09:30:00"), start.getValue());
        assertEquals(TemporalPrecisionEnum.SECOND, start.getPrecision());
        assertEquals(sdf.parse("2026-01-15 09:45:10"), MedicusCsvHelper.createDateTimeType(parser.getEndDateTime()).getValue());

        assertTrue(parser.nextRecord());
        assertTrue(parser.isRemoved());
        assertEquals(TemporalPrecisionEnum.DAY, MedicusCsvHelper.createDateTimeType(parser.getStartDate(), parser.getStartTime()).getPrecision());
        assertFalse(parser.nextRecord());
    }

    @Test
    public void rejectsAFileWithUnexpectedColumns() throws Exception {
        File f = write("YGMYW-site.csv", "id,name,extra\nx,y,z\n");
        Site probe = new Site(null, null, null, null, f.getPath());
        assertTrue(probe.testForValidVersions(Arrays.asList(MedicusCsvToFhirTransformer.VERSION_DELTA, MedicusCsvToFhirTransformer.VERSION_FULL)).isEmpty());
    }

    // ------------------------------------------------------------ mappings

    @Test
    public void mapsValues() throws Exception {
        assertEquals(Enumerations.AdministrativeGender.MALE, PatientTransformer.mapGender(cell("male")));
        assertEquals(Enumerations.AdministrativeGender.UNKNOWN, PatientTransformer.mapGender(cell("unknown")));
        assertNull(PatientTransformer.mapGender(cell("")));

        assertEquals(RegistrationType.REGULAR_GMS, PatientRegistrationTransformer.mapRegistrationType(cell("permanent")));
        assertEquals(RegistrationType.IMMEDIATELY_NECESSARY, PatientRegistrationTransformer.mapRegistrationType(cell("immediate-necessary-treatment")));
        assertEquals(RegistrationType.OTHER, PatientRegistrationTransformer.mapRegistrationType(cell("practice-custom")));

        assertEquals(MedicationAuthorisationType.REPEAT_DISPENSING, PrescriptionTransformer.mapAuthorisationType(cell("repeat-dispensing")));
        assertEquals(MedicationAuthorisationType.REPEAT, PrescriptionTransformer.mapAuthorisationType(cell("variable-repeat")));

        assertEquals(ReferralRequest.ReferralStatus.ACTIVE, OutboundReferralTransformer.mapStatus(cell("sent")));
        assertEquals(ReferralRequest.ReferralStatus.CANCELLED, OutboundReferralTransformer.mapStatus(cell("cancelled")));

        assertEquals(org.hl7.fhir.instance.model.Appointment.AppointmentStatus.NOSHOW, AppointmentTransformer.mapStatus(cell("did-not-attend")));
        assertEquals(org.hl7.fhir.instance.model.Appointment.AppointmentStatus.FULFILLED, AppointmentTransformer.mapStatus(cell("seen")));

        assertEquals(ProblemSignificance.SIGNIFICANT, CodedEntryTransformer.mapSignificance(cell("major")));
        assertEquals(ProblemSignificance.UNSPECIIED, CodedEntryTransformer.mapSignificance(cell("unknown")));

        assertEquals(Boolean.TRUE, MedicusCsvHelper.parseBoolean(cell("true")));
        assertEquals(Boolean.FALSE, MedicusCsvHelper.parseBoolean(cell("F")));
        assertNull(MedicusCsvHelper.parseBoolean(cell("")));

        assertEquals(Quantity.QuantityComparator.LESS_OR_EQUAL, MedicusCsvHelper.parseComparator(cell("<=")));
        assertNull(MedicusCsvHelper.parseComparator(cell("=")));
    }

    @Test(expected = TransformException.class)
    public void unknownAppointmentStatusFailsTheRow() throws Exception {
        AppointmentTransformer.mapStatus(cell("teleported"));
    }

    @Test
    public void picksTheFhirResourceForEachEntityType() {
        assertEquals("ALLERGY", CodedEntryTransformer.mapEntityType("allergy-intolerance").name());
        assertEquals("IMMUNISATION", CodedEntryTransformer.mapEntityType("immunisation").name());
        assertEquals("PROBLEM", CodedEntryTransformer.mapEntityType("problem").name());
        assertEquals("PROCEDURE", CodedEntryTransformer.mapEntityType("procedure").name());
        assertEquals("SKIP_OTHER_FILE", CodedEntryTransformer.mapEntityType("prescription").name());
        assertEquals("SKIP_OTHER_FILE", CodedEntryTransformer.mapEntityType("outbound-referral").name());
        assertEquals("OBSERVATION", CodedEntryTransformer.mapEntityType("investigation-result").name());
        assertEquals("OBSERVATION", CodedEntryTransformer.mapEntityType("fit-note").name());
    }

    @Test
    public void spotsSecondaryCodedEntryRows() {
        String care = "ac552fad-8100-4044-90b9-e39930ac7d85";
        assertTrue(CodedEntryTransformer.isSecondaryRow(care + "-immunisationProduct", care));
        assertFalse(CodedEntryTransformer.isSecondaryRow(care + "-immunisation", care));
        assertFalse(CodedEntryTransformer.isSecondaryRow(care + "-code", care));
        assertFalse(CodedEntryTransformer.isSecondaryRow("other-immunisationProduct", care));
    }

    @Test
    public void practitionerIdentifierSystems() {
        assertEquals(org.endeavourhealth.common.fhir.FhirIdentifierUri.IDENTIFIER_SYSTEM_GMC_NUMBER, MedicusCsvHelper.practitionerIdentifierSystem("gb-gmc-number"));
        assertEquals("http://medicus.health/identifier/gb-hcpc-number", MedicusCsvHelper.practitionerIdentifierSystem("gb-hcpc-number"));
    }

    private static CsvCell cell(String value) {
        return CsvCell.factoryDummyWrapper(value);
    }

    private File write(String name, String content) throws Exception {
        File f = new File(tmp.getRoot(), name);
        Files.write(f.toPath(), content.getBytes(StandardCharsets.UTF_8));
        return f;
    }
}
