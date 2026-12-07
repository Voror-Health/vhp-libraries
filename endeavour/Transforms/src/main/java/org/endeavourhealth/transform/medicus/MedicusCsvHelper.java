package org.endeavourhealth.transform.medicus;

import com.google.common.base.Strings;
import org.endeavourhealth.common.fhir.FhirCodeUri;
import org.endeavourhealth.common.fhir.FhirIdentifierUri;
import org.endeavourhealth.common.fhir.ReferenceHelper;
import org.endeavourhealth.common.fhir.schema.OrganisationType;
import org.endeavourhealth.core.exceptions.TransformException;
import org.endeavourhealth.transform.common.*;
import org.endeavourhealth.transform.common.resourceBuilders.*;
import org.hl7.fhir.instance.model.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Per-exchange state and shared mapping code for the MEDICUSCSV transform.
 *
 * Medicus ids are UUIDs, unique across the whole extract, so they are used as the local
 * resource ids directly (EMIS needs patient GUID + record GUID because its GUIDs are only unique
 * within a patient). The practice Organization's local id is its ODS code.
 */
public class MedicusCsvHelper implements HasServiceSystemAndExchangeIdI {

    private static final Logger LOG = LoggerFactory.getLogger(MedicusCsvHelper.class);

    //Medicus identifier types (schema page "Identifier types")
    public static final String ID_TYPE_MEDICUS_STAFF = "medicus-staff-id";
    public static final String ID_TYPE_MEDICUS_SITE = "medicus-site-id";
    public static final String ID_TYPE_GMC = "gb-gmc-number";
    public static final String ID_TYPE_NMC = "gb-nmc-pin";
    public static final String ID_TYPE_DOCTOR_INDEX = "gb-nhs-doctor-index-number";
    public static final String ID_TYPE_ODS = "nhs-england-ods-code";

    private final UUID serviceId;
    private final UUID systemId;
    private final UUID exchangeId;
    private final String odsCode;

    //practitioners and organisations outside the practice's own staff list, created as first referenced
    private final Set<String> externalPractitionersSaved = ConcurrentHashMap.newKeySet();
    private final Set<String> externalOrganisationsSaved = ConcurrentHashMap.newKeySet();

    //from the staff-professional-identifier file: staff id -> identifier rows
    private final Map<String, List<StaffIdentifier>> staffIdentifiers = new HashMap<>();

    //from the appointment files
    private final Map<String, CsvCell> appointmentTypeNames = new HashMap<>();
    private final Map<String, List<PractitionerInContainer>> containerPractitioners = new HashMap<>();
    private final Map<String, CsvCell> encounterToAppointment = new HashMap<>();

    //counts of rows deliberately not transformed, logged once at the end
    private final Map<String, AtomicInteger> skippedCounts = new TreeMap<>();

    public MedicusCsvHelper(UUID serviceId, UUID systemId, UUID exchangeId, String odsCode) {
        this.serviceId = serviceId;
        this.systemId = systemId;
        this.exchangeId = exchangeId;
        this.odsCode = odsCode;
    }

    @Override
    public UUID getServiceId() {
        return serviceId;
    }

    @Override
    public UUID getSystemId() {
        return systemId;
    }

    @Override
    public UUID getExchangeId() {
        return exchangeId;
    }

    public String getOdsCode() {
        return odsCode;
    }

    // ---------------------------------------------------------------- references

    public static Reference createPatientReference(CsvCell patientIdCell) {
        return ReferenceHelper.createReference(ResourceType.Patient, patientIdCell.getString());
    }

    public static Reference createEncounterReference(CsvCell encounterIdCell) {
        return ReferenceHelper.createReference(ResourceType.Encounter, encounterIdCell.getString());
    }

    public static Reference createLocationReference(String siteId) {
        return ReferenceHelper.createReference(ResourceType.Location, siteId);
    }

    public Reference createPracticeOrganisationReference() {
        return ReferenceHelper.createReference(ResourceType.Organization, odsCode);
    }

    /**
     * a reference for a practitioner given as name + identifier type + identifier value.
     * Practice staff (medicus-staff-id) point at the Practitioner made from the staff file. Anyone
     * else (GP2GP and migrated records, other organisations) gets a Practitioner keyed by
     * type|value, saved the first time it is referenced in the exchange. Null if there is no identifier.
     */
    public Reference createPractitionerReference(CsvCell nameCell, CsvCell typeCell, CsvCell valueCell,
                                                 CsvCurrentState parserState, FhirResourceFiler fhirResourceFiler) throws Exception {
        if (valueCell == null || valueCell.isEmpty()) {
            return null;
        }

        String type = typeCell == null || typeCell.isEmpty() ? "unknown-identifier-type" : typeCell.getString();
        if (type.equalsIgnoreCase(ID_TYPE_MEDICUS_STAFF)) {
            return ReferenceHelper.createReference(ResourceType.Practitioner, valueCell.getString());
        }

        String localId = type + "|" + valueCell.getString();
        if (externalPractitionersSaved.add(localId)) {
            PractitionerBuilder builder = new PractitionerBuilder();
            builder.setId(localId, valueCell);

            if (nameCell != null && !nameCell.isEmpty()) {
                NameBuilder nameBuilder = new NameBuilder(builder);
                nameBuilder.setUse(HumanName.NameUse.OFFICIAL);
                nameBuilder.setText(nameCell.getString(), nameCell);
            }

            IdentifierBuilder identifierBuilder = new IdentifierBuilder(builder);
            identifierBuilder.setUse(Identifier.IdentifierUse.OFFICIAL);
            identifierBuilder.setSystem(practitionerIdentifierSystem(type));
            identifierBuilder.setValue(valueCell.getString(), valueCell);

            fhirResourceFiler.saveAdminResource(parserState, builder);
        }
        return ReferenceHelper.createReference(ResourceType.Practitioner, localId);
    }

    /**
     * a reference for an organisation given as name + identifier type + value. Organisations
     * identified by ODS code share the practice's id scheme (the ODS code). Null if there is no identifier.
     */
    public Reference createOrganisationReference(CsvCell nameCell, CsvCell typeCell, CsvCell valueCell,
                                                 CsvCurrentState parserState, FhirResourceFiler fhirResourceFiler) throws Exception {
        if (valueCell == null || valueCell.isEmpty()) {
            return null;
        }

        String type = typeCell == null || typeCell.isEmpty() ? "unknown-identifier-type" : typeCell.getString();
        boolean isOds = type.equalsIgnoreCase(ID_TYPE_ODS);
        String localId = isOds ? valueCell.getString() : type + "|" + valueCell.getString();

        //never overwrite the practice's own Organization with what another file calls it
        if (isOds && localId.equalsIgnoreCase(odsCode)) {
            return createPracticeOrganisationReference();
        }

        if (externalOrganisationsSaved.add(localId)) {
            OrganizationBuilder builder = new OrganizationBuilder();
            builder.setId(localId, valueCell);
            if (isOds) {
                builder.setOdsCode(valueCell.getString(), valueCell);
            } else {
                IdentifierBuilder identifierBuilder = new IdentifierBuilder(builder);
                identifierBuilder.setUse(Identifier.IdentifierUse.SECONDARY);
                identifierBuilder.setSystem(MedicusCsvToFhirTransformer.IDENTIFIER_SYSTEM_MEDICUS_PREFIX + type);
                identifierBuilder.setValue(valueCell.getString(), valueCell);
            }
            if (nameCell != null && !nameCell.isEmpty()) {
                builder.setName(nameCell.getString(), nameCell);
            }
            fhirResourceFiler.saveAdminResource(parserState, builder);
        }
        return ReferenceHelper.createReference(ResourceType.Organization, localId);
    }

    public static String practitionerIdentifierSystem(String medicusType) {
        if (medicusType.equalsIgnoreCase(ID_TYPE_GMC)) {
            return FhirIdentifierUri.IDENTIFIER_SYSTEM_GMC_NUMBER;
        } else if (medicusType.equalsIgnoreCase(ID_TYPE_NMC)) {
            return FhirIdentifierUri.IDENTIFIER_SYSTEM_NMC_NUMBER;
        } else if (medicusType.equalsIgnoreCase(ID_TYPE_DOCTOR_INDEX)) {
            return FhirIdentifierUri.IDENTIFIER_SYSTEM_DOCTOR_INDEX_NUMBER;
        } else if (medicusType.equalsIgnoreCase(ID_TYPE_MEDICUS_STAFF)) {
            return MedicusCsvToFhirTransformer.IDENTIFIER_SYSTEM_MEDICUS_STAFF_ID;
        } else {
            return MedicusCsvToFhirTransformer.IDENTIFIER_SYSTEM_MEDICUS_PREFIX + medicusType.toLowerCase();
        }
    }

    // ---------------------------------------------------------------- codes, dates, values

    /**
     * adds a SNOMED CT coding (Medicus codes everything in SNOMED CT; drug products are dm+d,
     * which are SNOMED CT ids too). Returns null if there is neither code nor description.
     */
    public static CodeableConceptBuilder addSnomedCode(HasCodeableConceptI parent, CodeableConceptBuilder.Tag tag,
                                                       CsvCell codeCell, CsvCell descriptionCell) {
        boolean hasCode = codeCell != null && !codeCell.isEmpty();
        boolean hasTerm = descriptionCell != null && !descriptionCell.isEmpty();
        if (!hasCode && !hasTerm) {
            return null;
        }

        CodeableConceptBuilder builder = new CodeableConceptBuilder(parent, tag);
        if (hasCode) {
            builder.addCoding(FhirCodeUri.CODE_SYSTEM_SNOMED_CT);
            builder.setCodingCode(codeCell.getString(), codeCell);
            if (hasTerm) {
                builder.setCodingDisplay(descriptionCell.getString(), descriptionCell);
            }
        }
        if (hasTerm) {
            builder.setText(descriptionCell.getString(), descriptionCell);
        }
        return builder;
    }

    /**
     * date, plus time if there is one, at the matching precision. Null if no date
     */
    public static DateTimeType createDateTimeType(CsvCell dateCell, CsvCell timeCell) throws Exception {
        if (dateCell == null || dateCell.isEmpty()) {
            return null;
        }
        if (timeCell == null || timeCell.isEmpty()) {
            return new DateTimeType(dateCell.getDate(), TemporalPrecisionEnum.DAY);
        }
        //parsed as one string, not with CsvCell.getDateTimeFromTwoCells: that adds the time's millis
        //since 1 Jan 1970, which in Europe/London (BST all year in 1970) comes out an hour early
        String s = dateCell.getString() + " " + timeCell.getString();
        try {
            SimpleDateFormat sdf = new SimpleDateFormat(MedicusCsvToFhirTransformer.DATE_FORMAT + " " + MedicusCsvToFhirTransformer.TIME_FORMAT);
            sdf.setLenient(false);
            return new DateTimeType(sdf.parse(s), TemporalPrecisionEnum.SECOND);
        } catch (ParseException ex) {
            throw new TransformException("Invalid date and time [" + s + "]", ex);
        }
    }

    public static DateTimeType createDateTimeType(CsvCell dateTimeCell) throws Exception {
        if (dateTimeCell == null || dateTimeCell.isEmpty()) {
            return null;
        }
        return new DateTimeType(dateTimeCell.getDateTime(), TemporalPrecisionEnum.SECOND);
    }

    /**
     * Medicus booleans: the schema says "Boolean" without the literal values, so accept the usual spellings
     */
    public static Boolean parseBoolean(CsvCell cell) throws TransformException {
        if (cell == null || cell.isEmpty()) {
            return null;
        }
        String s = cell.getString().trim().toLowerCase();
        switch (s) {
            case "true": case "t": case "1": case "yes": case "y":
                return Boolean.TRUE;
            case "false": case "f": case "0": case "no": case "n":
                return Boolean.FALSE;
            default:
                throw new TransformException("Unexpected boolean value [" + cell.getString() + "]");
        }
    }

    public static Quantity.QuantityComparator parseComparator(CsvCell cell) throws TransformException {
        if (cell == null || cell.isEmpty()) {
            return null;
        }
        switch (cell.getString().trim()) {
            case "<":
                return Quantity.QuantityComparator.LESS_THAN;
            case "<=":
                return Quantity.QuantityComparator.LESS_OR_EQUAL;
            case ">":
                return Quantity.QuantityComparator.GREATER_THAN;
            case ">=":
                return Quantity.QuantityComparator.GREATER_OR_EQUAL;
            case "=":
                return null; //plain value
            default:
                throw new TransformException("Unexpected comparator [" + cell.getString() + "]");
        }
    }

    // ---------------------------------------------------------------- practice organisation

    public OrganizationBuilder createPracticeOrganisation(String practiceName) {
        OrganizationBuilder builder = new OrganizationBuilder();
        builder.setId(odsCode);
        builder.setOdsCode(odsCode);
        builder.setType(OrganisationType.fromCode(OrganisationType.CODE_GP_PRACTICE));
        if (!Strings.isNullOrEmpty(practiceName)) {
            builder.setName(practiceName);
        }
        return builder;
    }

    // ---------------------------------------------------------------- caches

    public void addStaffIdentifier(CsvCell staffIdCell, CsvCell typeCell, CsvCell valueCell) {
        staffIdentifiers.computeIfAbsent(staffIdCell.getString(), k -> new ArrayList<>())
                .add(new StaffIdentifier(typeCell, valueCell));
    }

    public List<StaffIdentifier> getStaffIdentifiers(String staffId) {
        return staffIdentifiers.getOrDefault(staffId, Collections.emptyList());
    }

    public void addAppointmentTypeName(CsvCell idCell, CsvCell nameCell) {
        appointmentTypeNames.put(idCell.getString(), nameCell);
    }

    public CsvCell getAppointmentTypeName(CsvCell appointmentTypeIdCell) {
        if (appointmentTypeIdCell == null || appointmentTypeIdCell.isEmpty()) {
            return null;
        }
        return appointmentTypeNames.get(appointmentTypeIdCell.getString());
    }

    public void addContainerPractitioner(CsvCell containerIdCell, CsvCell nameCell, CsvCell typeCell, CsvCell valueCell, CsvCurrentState state) {
        containerPractitioners.computeIfAbsent(containerIdCell.getString(), k -> new ArrayList<>())
                .add(new PractitionerInContainer(nameCell, typeCell, valueCell, state));
    }

    public List<PractitionerInContainer> getContainerPractitioners(CsvCell containerIdCell) {
        if (containerIdCell == null || containerIdCell.isEmpty()) {
            return Collections.emptyList();
        }
        return containerPractitioners.getOrDefault(containerIdCell.getString(), Collections.emptyList());
    }

    public void addEncounterAppointment(CsvCell encounterIdCell, CsvCell appointmentIdCell) {
        encounterToAppointment.put(encounterIdCell.getString(), appointmentIdCell);
    }

    public CsvCell findAppointmentForEncounter(CsvCell encounterIdCell) {
        return encounterToAppointment.get(encounterIdCell.getString());
    }

    public void countSkipped(String reason) {
        skippedCounts.computeIfAbsent(reason, k -> new AtomicInteger()).incrementAndGet();
    }

    public Map<String, Integer> getSkippedCounts() {
        Map<String, Integer> ret = new TreeMap<>();
        for (Map.Entry<String, AtomicInteger> e : skippedCounts.entrySet()) {
            ret.put(e.getKey(), e.getValue().get());
        }
        return ret;
    }

    public void logSkippedCounts(HasServiceSystemAndExchangeIdI ids) throws Exception {
        for (Map.Entry<String, Integer> e : getSkippedCounts().entrySet()) {
            LOG.info("Medicus rows not transformed: " + e.getKey() + " = " + e.getValue());
        }
    }

    public static class StaffIdentifier {
        public final CsvCell type;
        public final CsvCell value;

        StaffIdentifier(CsvCell type, CsvCell value) {
            this.type = type;
            this.value = value;
        }
    }

    public static class PractitionerInContainer {
        public final CsvCell name;
        public final CsvCell type;
        public final CsvCell value;
        public final CsvCurrentState state;

        PractitionerInContainer(CsvCell name, CsvCell type, CsvCell value, CsvCurrentState state) {
            this.name = name;
            this.type = type;
            this.value = value;
            this.state = state;
        }
    }
}
