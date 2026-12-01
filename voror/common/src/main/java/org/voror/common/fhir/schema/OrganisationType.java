package org.voror.common.fhir.schema;

public enum OrganisationType {
    GP("GP", "General Practice"),
    HOSPITAL("HOSPITAL", "Hospital"),
    CCG("CCG", "Clinical Commissioning Group"),
    OTHER("OTHER", "Other"),
    PRIMARY_CARE_NETWORK("PCN", "Primary Care Network"),
    PRESCRIBING_COST_CENTRE("PRESCRIBING_COST_CENTRE", "Prescribing Cost Centre"),
    STRATEGIC_PARTNERSHIP("SP", "Strategic Partnership"),
    FOUNDATION_TRUST("FT", "Foundation Trust"),
    HOSPICE("NHSHOSPICE", "NHS Hospice"),
    REGISTERED_UNDER_PART_2_CARE_STDS_ACT_2000("R2CSA2000", "Registered Under Part 2 Care Standards Act 2000"),
    LEVEL_04_PCT("PCT", "Primary Care Trust"),
    EXTENDED_ACCESS_HUB("EAHUB", "Extended Access Hub"),
    EXTENDED_ACCESS_PROVIDER("EAPROV", "Extended Access Provider"),
    NHS_TRUST_DERIVED("NHS_TRUST_DERIVED", "NHS Trust Derived"),
    MEDICINE_SUPPLIER("MEDSUP", "Medicine Supplier"),
    SPECIALISED_COMMISSIONING_HUB("SCHUB", "Specialised Commissioning Hub"),
    TREATMENT_CENTRE("TC", "Treatment Centre"),
    PCT_DERIVED("PCT_DERIVED", "PCT Derived"),
    OUT_OF_HOURS_COST_CENTRE("OHC", "Out of Hours Cost Centre"),
    SUSTAINABILITY_TRANSFORMATION_PARTNERSHIP("STP", "Sustainability and Transformation Partnership"),
    GOVERNMENT_OFFICE_REGION("GOR", "Government Office Region"),
    HEALTH_AUTHORITY("HA", "Health Authority"),
    NHS_TRUST("NHS_TRUST", "NHS Trust");

    public static final String CODE_GP_PRACTICE = "GP";
    public static final String CODE_PRIMARY_CARE_NETWORK = "PCN";
    public static final String CODE_PRESCRIBING_COST_CENTRE = "PRESCRIBING_COST_CENTRE";
    public static final String CODE_STRATEGIC_PARTNERSHIP = "SP";
    public static final String CODE_FOUNDATION_TRUST = "FT";
    public static final String CODE_HOSPICE = "NHSHOSPICE";
    public static final String CODE_REGISTERED_UNDER_PART_2_CARE_STDS_ACT_2000 = "R2CSA2000";
    public static final String CODE_LEVEL_04_PCT = "PCT";
    public static final String CODE_EXTENDED_ACCESS_HUB = "EAHUB";
    public static final String CODE_EXTENDED_ACCESS_PROVIDER = "EAPROV";
    public static final String CODE_NHS_TRUST_DERIVED = "NHS_TRUST_DERIVED";
    public static final String CODE_MEDICINE_SUPPLIER = "MEDSUP";
    public static final String CODE_SPECIALISED_COMMISSIONING_HUB = "SCHUB";
    public static final String CODE_TREATMENT_CENTRE = "TC";
    public static final String CODE_PCT_DERIVED = "PCT_DERIVED";
    public static final String CODE_OUT_OF_HOURS_COST_CENTRE = "OHC";
    public static final String CODE_COMMISSIONING_HUB = "CHUB";
    public static final String CODE_NHS_TRUST_SITE = "NHS_TRUST_SITE";
    public static final String CODE_SOCIAL_CARE_SITE = "SCS";
    public static final String CODE_COVID_VACCINATION_CENTRE = "CVCC";
    public static final String CODE_LOCAL_AUTHORITY = "LA";
    public static final String CODE_SUSTAINABILITY_TRANSFORMATION_PARTNERSHIP = "STP";
    public static final String CODE_GOVERNMENT_OFFICE_REGION = "GOR";
    public static final String CODE_HEALTH_AUTHORITY = "HA";

    private final String code;
    private final String description;

    OrganisationType(String code, String description) {
        this.code = code;
        this.description = description;
    }

    public String getCode() { return code; }
    public String getDescription() { return description; }

    public static OrganisationType fromCode(String code) {
        for (OrganisationType t : values()) {
            if (t.code.equals(code)) return t;
        }
        return OTHER;
    }

    public static OrganisationType[] getTypesList() {
        return values();
    }
}
