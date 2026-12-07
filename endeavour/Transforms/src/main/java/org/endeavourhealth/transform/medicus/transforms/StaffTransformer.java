package org.endeavourhealth.transform.medicus.transforms;

import org.endeavourhealth.transform.common.AbstractCsvParser;
import org.endeavourhealth.transform.common.CsvCell;
import org.endeavourhealth.transform.common.FhirResourceFiler;
import org.endeavourhealth.transform.common.resourceBuilders.IdentifierBuilder;
import org.endeavourhealth.transform.common.resourceBuilders.NameBuilder;
import org.endeavourhealth.transform.common.resourceBuilders.PractitionerBuilder;
import org.endeavourhealth.transform.medicus.MedicusCsvHelper;
import org.endeavourhealth.transform.medicus.MedicusCsvToFhirTransformer;
import org.endeavourhealth.transform.medicus.schema.Staff;
import org.hl7.fhir.instance.model.HumanName;
import org.hl7.fhir.instance.model.Identifier;

import java.util.Map;

/**
 * staff (+ staff-professional-identifier) -> Practitioner. Other files point at these with
 * identifier type medicus-staff-id.
 */
public class StaffTransformer {

    public static void transform(Map<Class, AbstractCsvParser> parsers,
                                 FhirResourceFiler fhirResourceFiler,
                                 MedicusCsvHelper csvHelper) throws Exception {

        Staff parser = (Staff) parsers.get(Staff.class);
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

    private static void createResource(Staff parser, FhirResourceFiler fhirResourceFiler, MedicusCsvHelper csvHelper) throws Exception {

        CsvCell idCell = parser.getId();
        PractitionerBuilder builder = new PractitionerBuilder();
        builder.setId(idCell.getString(), idCell);

        if (parser.isRemoved()) {
            builder.setDeletedAudit(parser.getChangeType());
            fhirResourceFiler.deleteAdminResource(parser.getCurrentState(), builder);
            return;
        }

        CsvCell nameCell = parser.getName();
        if (!nameCell.isEmpty()) {
            //"prefix, first name and surname" in one column, so kept whole as the display name
            NameBuilder nameBuilder = new NameBuilder(builder);
            nameBuilder.setUse(HumanName.NameUse.OFFICIAL);
            nameBuilder.setText(nameCell.getString(), nameCell);
        }

        CsvCell statusCell = parser.getStatus();
        builder.setActive(!statusCell.getString().equalsIgnoreCase("archived"), statusCell);

        IdentifierBuilder staffId = new IdentifierBuilder(builder);
        staffId.setUse(Identifier.IdentifierUse.SECONDARY);
        staffId.setSystem(MedicusCsvToFhirTransformer.IDENTIFIER_SYSTEM_MEDICUS_STAFF_ID);
        staffId.setValue(idCell.getString(), idCell);

        for (MedicusCsvHelper.StaffIdentifier identifier : csvHelper.getStaffIdentifiers(idCell.getString())) {
            IdentifierBuilder identifierBuilder = new IdentifierBuilder(builder);
            identifierBuilder.setUse(Identifier.IdentifierUse.OFFICIAL);
            identifierBuilder.setSystem(MedicusCsvHelper.practitionerIdentifierSystem(identifier.type.getString()));
            identifierBuilder.setValue(identifier.value.getString(), identifier.type, identifier.value);
        }

        //gender is in the file but DSTU2 Practitioner gender isn't exposed by PractitionerBuilder; not mapped yet
        fhirResourceFiler.saveAdminResource(parser.getCurrentState(), builder);
    }
}
