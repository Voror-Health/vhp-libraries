package org.endeavourhealth.transform.medicus.transforms;

import org.endeavourhealth.core.database.dal.DalProvider;
import org.endeavourhealth.core.database.dal.admin.models.Service;
import org.endeavourhealth.transform.common.AbstractCsvParser;
import org.endeavourhealth.transform.common.FhirResourceFiler;
import org.endeavourhealth.transform.common.TransformWarnings;
import org.endeavourhealth.transform.common.resourceBuilders.OrganizationBuilder;
import org.endeavourhealth.transform.medicus.MedicusCsvHelper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Map;

/**
 * The extract has no organisation file, so the practice Organization is made from the ODS code
 * in the file names and the name of the DDS service.
 */
public class OrganisationTransformer {

    private static final Logger LOG = LoggerFactory.getLogger(OrganisationTransformer.class);

    public static void transform(Map<Class, AbstractCsvParser> parsers,
                                 FhirResourceFiler fhirResourceFiler,
                                 MedicusCsvHelper csvHelper) throws Exception {

        String name = null;
        Service service = DalProvider.factoryServiceDal().getById(fhirResourceFiler.getServiceId());
        if (service != null) {
            name = service.getName();
            String serviceOds = service.getLocalId();
            if (serviceOds != null && !serviceOds.equalsIgnoreCase(csvHelper.getOdsCode())) {
                TransformWarnings.log(LOG, fhirResourceFiler, "Medicus files are for ODS code {} but the service is {}", csvHelper.getOdsCode(), serviceOds);
            }
        }

        OrganizationBuilder builder = csvHelper.createPracticeOrganisation(name);
        fhirResourceFiler.saveAdminResource(null, builder);
    }
}
