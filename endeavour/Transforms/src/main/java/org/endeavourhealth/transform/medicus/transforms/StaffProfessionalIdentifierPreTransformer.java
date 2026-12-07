package org.endeavourhealth.transform.medicus.transforms;

import org.endeavourhealth.transform.common.AbstractCsvParser;
import org.endeavourhealth.transform.common.FhirResourceFiler;
import org.endeavourhealth.transform.medicus.MedicusCsvHelper;
import org.endeavourhealth.transform.medicus.schema.StaffProfessionalIdentifier;

import java.util.Map;

/**
 * caches the GMC / NMC / ... registrations per staff member, for StaffTransformer
 */
public class StaffProfessionalIdentifierPreTransformer {

    public static void transform(Map<Class, AbstractCsvParser> parsers,
                                 FhirResourceFiler fhirResourceFiler,
                                 MedicusCsvHelper csvHelper) throws Exception {

        StaffProfessionalIdentifier parser = (StaffProfessionalIdentifier) parsers.get(StaffProfessionalIdentifier.class);
        if (parser != null) {
            while (parser.nextRecord()) {
                try {
                    if (parser.isRemoved()) {
                        continue; //the staff row is rebuilt without it
                    }
                    if (parser.getStaffId().isEmpty() || parser.getValue().isEmpty()) {
                        continue;
                    }
                    csvHelper.addStaffIdentifier(parser.getStaffId(), parser.getType(), parser.getValue());
                } catch (Exception ex) {
                    fhirResourceFiler.logTransformRecordError(ex, parser.getCurrentState());
                }
            }
        }
        fhirResourceFiler.failIfAnyErrors();
    }
}
