package org.endeavourhealth.transform.medicus;

import com.google.common.base.Strings;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.io.FilenameUtils;
import org.endeavourhealth.core.exceptions.TransformException;
import org.endeavourhealth.transform.common.*;
import org.endeavourhealth.transform.medicus.schema.*;
import org.endeavourhealth.transform.medicus.transforms.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.lang.reflect.Constructor;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * MEDICUSCSV: transforms a Medicus IM1 bulk data extract (one CSV per query, named
 * <code>{odsCode}-{table}.csv</code>) into FHIR, in the same way as the EMISCSV and TPPCSV transforms.
 *
 * Schema: https://build.medicus.health/bulk-data-extracts/schema/ (read 2026-12-07). First
 * version: what is mapped and the known gaps are in the VHP workspace, docs/medicus-csv-transform.md.
 *
 * The exchange body is the usual list of files (the SFTP Reader unpacks the ZIP). The first
 * extract for a practice is FULL (no change_type column); later ones are DELTA, with change_type
 * added / updated / removed as the first column. Every Medicus row carries all its columns,
 * so added and updated rows simply rebuild the FHIR resource.
 */
public abstract class MedicusCsvToFhirTransformer {

    private static final Logger LOG = LoggerFactory.getLogger(MedicusCsvToFhirTransformer.class);

    public static final String IM_PROVIDER_CONCEPT_ID = "CM_Org_Medicus";
    public static final String IM_SYSTEM_CONCEPT_ID = "CM_Sys_Medicus";

    public static final String DATE_FORMAT = "yyyy-MM-dd";
    public static final String TIME_FORMAT = "HH:mm:ss";

    //comma separated, " encloses, \ escapes, header row (schema page "File format")
    public static final CSVFormat CSV_FORMAT = CSVFormat.DEFAULT
            .withHeader()
            .withQuote('"')
            .withEscape('\\');

    //not stated by Medicus; assumed UTF-8 until confirmed
    public static final Charset ENCODING = StandardCharsets.UTF_8;

    public static final String VERSION_FULL = "FULL";
    public static final String VERSION_DELTA = "DELTA";

    //identifier systems for Medicus' own ids (placeholders, like the EMIS and TPP ones in FhirIdentifierUri)
    public static final String IDENTIFIER_SYSTEM_MEDICUS_PATIENT_ID = "http://medicus.health/identifier/patient-id";
    public static final String IDENTIFIER_SYSTEM_MEDICUS_STAFF_ID = "http://medicus.health/identifier/staff-id";
    public static final String IDENTIFIER_SYSTEM_GUERNSEY_SOCIAL_INSURANCE = "http://medicus.health/identifier/gy-social-insurance-number";
    public static final String IDENTIFIER_SYSTEM_MEDICUS_PREFIX = "http://medicus.health/identifier/";

    /**
     * the files we transform, keyed by the table part of the file name
     */
    private static final Map<String, Class<? extends MedicusCsvParser>> PARSERS = new LinkedHashMap<>();
    static {
        PARSERS.put(Patient.TABLE_NAME, Patient.class);
        PARSERS.put(PatientRegistration.TABLE_NAME, PatientRegistration.class);
        PARSERS.put(CodedEntry.TABLE_NAME, CodedEntry.class);
        PARSERS.put(Prescription.TABLE_NAME, Prescription.class);
        PARSERS.put(PrescriptionIssue.TABLE_NAME, PrescriptionIssue.class);
        PARSERS.put(OutboundReferral.TABLE_NAME, OutboundReferral.class);
        PARSERS.put(Appointment.TABLE_NAME, Appointment.class);
        PARSERS.put(AppointmentPractitioner.TABLE_NAME, AppointmentPractitioner.class);
        PARSERS.put(AppointmentType.TABLE_NAME, AppointmentType.class);
        PARSERS.put(Encounter.TABLE_NAME, Encounter.class);
        PARSERS.put(Staff.TABLE_NAME, Staff.class);
        PARSERS.put(StaffProfessionalIdentifier.TABLE_NAME, StaffProfessionalIdentifier.class);
        PARSERS.put(Site.TABLE_NAME, Site.class);
    }

    /**
     * files in the published schema that this first version does not transform yet. They are
     * accepted (with a transform warning if they have rows) rather than failing the exchange
     */
    public static final Set<String> KNOWN_UNTRANSFORMED_TABLES = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            "appointment-service",
            "room",
            "clinical-case",
            "clinical-case-type",
            "job-role",
            "job-role-assignment",
            "team",
            "team-membership",
            "commissioned-service",
            "scheduled-activity"
    )));

    public static void transform(String exchangeBody, FhirResourceFiler fhirResourceFiler, String version) throws Exception {

        String[] files = ExchangeHelper.parseExchangeBodyOldWay(exchangeBody);
        LOG.info("Invoking Medicus CSV transformer for " + files.length + " files and service " + fhirResourceFiler.getServiceId());

        if (files.length == 0) {
            LOG.info("No files in exchange, so returning out");
            return;
        }

        //work out which file is which, and which ODS code the extract is for
        Map<String, String> tableToFile = new HashMap<>();
        String odsCode = mapFilesToTables(files, tableToFile, fhirResourceFiler);

        //the version passed in (from the SFTP Reader configuration) is ignored: FULL or DELTA is decided per file from its headers
        Map<Class, AbstractCsvParser> parsers = new HashMap<>();
        try {
            createParsers(fhirResourceFiler, tableToFile, parsers);

            MedicusCsvHelper csvHelper = new MedicusCsvHelper(fhirResourceFiler.getServiceId(),
                    fhirResourceFiler.getSystemId(), fhirResourceFiler.getExchangeId(), odsCode);

            transformParsers(parsers, fhirResourceFiler, csvHelper);

        } finally {
            closeParsers(parsers.values());
        }
    }

    /**
     * splits {odsCode}-{table}.csv. ODS codes have no hyphens, table names do, so the ODS code
     * is everything before the first hyphen. Returns null for anything that isn't such a file.
     */
    public static String[] parseFileName(String filePath) {
        String name = FilenameUtils.getName(filePath);
        if (!FilenameUtils.getExtension(name).equalsIgnoreCase("csv")) {
            return null;
        }
        String baseName = FilenameUtils.getBaseName(name);
        int hyphen = baseName.indexOf('-');
        if (hyphen <= 0 || hyphen == baseName.length() - 1) {
            return null;
        }
        String ods = baseName.substring(0, hyphen);
        String table = baseName.substring(hyphen + 1).toLowerCase();
        return new String[]{ods, table};
    }

    /**
     * fills tableToFile and returns the ODS code the files are for. Fails if the files are for
     * more than one ODS code or a table appears twice
     */
    public static String mapFilesToTables(String[] files, Map<String, String> tableToFile,
                                          HasServiceSystemAndExchangeIdI ids) throws Exception {
        String odsCode = null;

        for (String filePath : files) {
            if (filePath == null) {
                continue;
            }

            String[] toks = parseFileName(filePath);
            if (toks == null) {
                if (ids != null) {
                    TransformWarnings.log(LOG, ids, "Medicus extract file {} is not an {odsCode}-{table}.csv file and is ignored", FilenameUtils.getName(filePath));
                }
                continue;
            }

            String ods = toks[0];
            String table = toks[1];

            if (odsCode == null) {
                odsCode = ods;
            } else if (!odsCode.equalsIgnoreCase(ods)) {
                throw new TransformException("Medicus extract has files for more than one ODS code (" + odsCode + " and " + ods + ")");
            }

            if (tableToFile.containsKey(table)) {
                throw new TransformException("Medicus extract has more than one " + table + " file: " + tableToFile.get(table) + " and " + filePath);
            }
            tableToFile.put(table, filePath);
        }

        if (Strings.isNullOrEmpty(odsCode)) {
            throw new TransformException("No {odsCode}-{table}.csv files found in Medicus extract");
        }
        return odsCode;
    }

    /**
     * FULL or DELTA from a header row: DELTA if it is change_type followed by the expected
     * columns, FULL if it is just the expected columns, else null
     */
    public static String determineVersion(List<String> headers, String[] columns) {
        if (Arrays.equals(headers.toArray(new String[0]), MedicusCsvParser.headersFor(columns, VERSION_DELTA))) {
            return VERSION_DELTA;
        }
        if (Arrays.equals(headers.toArray(new String[0]), MedicusCsvParser.headersFor(columns, VERSION_FULL))) {
            return VERSION_FULL;
        }
        return null;
    }

    private static void createParsers(FhirResourceFiler fhirResourceFiler,
                                      Map<String, String> tableToFile,
                                      Map<Class, AbstractCsvParser> parsers) throws Exception {

        List<String> versionFailures = new ArrayList<>();
        List<String> possibleVersions = Arrays.asList(VERSION_DELTA, VERSION_FULL);

        for (Map.Entry<String, String> entry : tableToFile.entrySet()) {
            String table = entry.getKey();
            String filePath = entry.getValue();

            Class<? extends MedicusCsvParser> cls = PARSERS.get(table);
            if (cls == null) {
                if (KNOWN_UNTRANSFORMED_TABLES.contains(table)) {
                    LOG.debug("Medicus file " + filePath + " is not transformed yet");
                } else {
                    TransformWarnings.log(LOG, fhirResourceFiler, "Medicus extract file {} is for an unknown query ({}) and is ignored", FilenameUtils.getName(filePath), table);
                }
                continue;
            }

            //create with a null version just to test the headers
            MedicusCsvParser probe = newParser(cls, null, null, null, null, filePath);
            List<String> versions = probe.testForValidVersions(possibleVersions);
            if (versions.isEmpty()) {
                versionFailures.add(filePath);
                continue;
            }

            MedicusCsvParser parser = newParser(cls, fhirResourceFiler.getServiceId(), fhirResourceFiler.getSystemId(),
                    fhirResourceFiler.getExchangeId(), versions.get(0), filePath);
            parsers.put(cls, parser);
        }

        if (!versionFailures.isEmpty()) {
            throw new TransformException("Medicus file headers don't match the schema for [" + String.join(", ", versionFailures) + "]");
        }
    }

    private static MedicusCsvParser newParser(Class<? extends MedicusCsvParser> cls, UUID serviceId, UUID systemId,
                                              UUID exchangeId, String version, String filePath) throws Exception {
        Constructor<? extends MedicusCsvParser> constructor = cls.getConstructor(UUID.class, UUID.class, UUID.class, String.class, String.class);
        return constructor.newInstance(serviceId, systemId, exchangeId, version, filePath);
    }

    private static void transformParsers(Map<Class, AbstractCsvParser> parsers,
                                         FhirResourceFiler fhirResourceFiler,
                                         MedicusCsvHelper csvHelper) throws Exception {

        //admin data first: the practice, its sites and staff
        OrganisationTransformer.transform(parsers, fhirResourceFiler, csvHelper);
        SiteTransformer.transform(parsers, fhirResourceFiler, csvHelper);
        StaffProfessionalIdentifierPreTransformer.transform(parsers, fhirResourceFiler, csvHelper);
        StaffTransformer.transform(parsers, fhirResourceFiler, csvHelper);

        //caches used by later transforms
        AppointmentPreTransformer.transform(parsers, fhirResourceFiler, csvHelper);

        fhirResourceFiler.waitUntilEverythingIsSaved();

        //patients before anything that references them
        PatientTransformer.transform(parsers, fhirResourceFiler, csvHelper);
        PatientRegistrationTransformer.transform(parsers, fhirResourceFiler, csvHelper);

        fhirResourceFiler.waitUntilEverythingIsSaved();

        EncounterTransformer.transform(parsers, fhirResourceFiler, csvHelper);
        PrescriptionTransformer.transform(parsers, fhirResourceFiler, csvHelper);
        OutboundReferralTransformer.transform(parsers, fhirResourceFiler, csvHelper);
        AppointmentTransformer.transform(parsers, fhirResourceFiler, csvHelper);

        fhirResourceFiler.waitUntilEverythingIsSaved();

        //these reference encounters, problems and authorisations
        CodedEntryTransformer.transform(parsers, fhirResourceFiler, csvHelper);
        PrescriptionIssueTransformer.transform(parsers, fhirResourceFiler, csvHelper);

        csvHelper.logSkippedCounts(fhirResourceFiler);
    }

    private static void closeParsers(Collection<AbstractCsvParser> parsers) {
        for (AbstractCsvParser parser : parsers) {
            try {
                parser.close();
            } catch (IOException ex) {
                //don't worry if this fails, as we're done anyway
            }
        }
    }
}
