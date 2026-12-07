package org.endeavourhealth.transform.medicus.schema;

import org.endeavourhealth.transform.common.AbstractCsvParser;
import org.endeavourhealth.transform.common.CsvCell;
import org.endeavourhealth.transform.medicus.MedicusCsvToFhirTransformer;

import java.util.UUID;

/**
 * Base class for the Medicus IM1 bulk extract files.
 *
 * Every file comes in two shapes: the first (initial) extract is a FULL one, with just the
 * columns of the query; every later extract is a DELTA, with a leading change_type column
 * (added / updated / removed). The shape is detected per file from its header row (see
 * {@link MedicusCsvToFhirTransformer#calculateVersionForFiles}), so the version passed in
 * here is {@link MedicusCsvToFhirTransformer#VERSION_FULL} or {@link MedicusCsvToFhirTransformer#VERSION_DELTA}.
 */
public abstract class MedicusCsvParser extends AbstractCsvParser {

    public static final String CHANGE_TYPE = "change_type";

    public static final String CHANGE_ADDED = "added";
    public static final String CHANGE_UPDATED = "updated";
    public static final String CHANGE_REMOVED = "removed";

    public MedicusCsvParser(UUID serviceId, UUID systemId, UUID exchangeId, String version, String filePath) {
        super(serviceId, systemId, exchangeId, version, filePath,
                MedicusCsvToFhirTransformer.CSV_FORMAT,
                MedicusCsvToFhirTransformer.DATE_FORMAT,
                MedicusCsvToFhirTransformer.TIME_FORMAT,
                MedicusCsvToFhirTransformer.ENCODING);
    }

    /**
     * the columns of the query, in the order the schema publishes them, without change_type
     */
    public abstract String[] getColumns();

    @Override
    protected String[] getCsvHeaders(String version) {
        return headersFor(getColumns(), version);
    }

    public static String[] headersFor(String[] columns, String version) {
        if (MedicusCsvToFhirTransformer.VERSION_DELTA.equals(version)) {
            String[] ret = new String[columns.length + 1];
            ret[0] = CHANGE_TYPE;
            System.arraycopy(columns, 0, ret, 1, columns.length);
            return ret;

        } else if (MedicusCsvToFhirTransformer.VERSION_FULL.equals(version)) {
            return columns.clone();

        } else {
            //thrown as IllegalArgumentException so testForValidVersions treats it as "not this version"
            throw new IllegalArgumentException("Unknown Medicus file version [" + version + "]");
        }
    }

    @Override
    protected boolean isFileAudited() {
        return true;
    }

    /**
     * null for a FULL extract file, which has no change_type column
     */
    public CsvCell getChangeType() {
        return super.getCell(CHANGE_TYPE);
    }

    /**
     * true if the current row of a delta file says the record was removed (deleted at source,
     * or the patient became excluded from the extract)
     */
    public boolean isRemoved() {
        return isRemoved(getChangeType());
    }

    public static boolean isRemoved(CsvCell changeTypeCell) {
        return changeTypeCell != null
                && !changeTypeCell.isEmpty()
                && changeTypeCell.getString().equalsIgnoreCase(CHANGE_REMOVED);
    }
}
