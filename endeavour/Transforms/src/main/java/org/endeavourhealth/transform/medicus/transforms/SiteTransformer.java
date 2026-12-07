package org.endeavourhealth.transform.medicus.transforms;

import org.endeavourhealth.transform.common.AbstractCsvParser;
import org.endeavourhealth.transform.common.CsvCell;
import org.endeavourhealth.transform.common.FhirResourceFiler;
import org.endeavourhealth.transform.common.resourceBuilders.LocationBuilder;
import org.endeavourhealth.transform.medicus.MedicusCsvHelper;
import org.endeavourhealth.transform.medicus.schema.Site;
import org.hl7.fhir.instance.model.Location;

import java.util.Map;

/**
 * site -> Location, managed by the practice
 */
public class SiteTransformer {

    public static void transform(Map<Class, AbstractCsvParser> parsers,
                                 FhirResourceFiler fhirResourceFiler,
                                 MedicusCsvHelper csvHelper) throws Exception {

        Site parser = (Site) parsers.get(Site.class);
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

    private static void createResource(Site parser, FhirResourceFiler fhirResourceFiler, MedicusCsvHelper csvHelper) throws Exception {

        CsvCell idCell = parser.getId();
        LocationBuilder builder = new LocationBuilder();
        builder.setId(idCell.getString(), idCell);

        if (parser.isRemoved()) {
            builder.setDeletedAudit(parser.getChangeType());
            fhirResourceFiler.deleteAdminResource(parser.getCurrentState(), builder);
            return;
        }

        CsvCell nameCell = parser.getName();
        if (!nameCell.isEmpty()) {
            builder.setName(nameCell.getString(), nameCell);
        }
        builder.setStatus(Location.LocationStatus.ACTIVE);
        builder.setManagingOrganisation(csvHelper.createPracticeOrganisationReference());

        fhirResourceFiler.saveAdminResource(parser.getCurrentState(), builder);
    }
}
