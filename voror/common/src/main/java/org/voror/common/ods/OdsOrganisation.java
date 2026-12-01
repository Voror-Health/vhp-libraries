package org.voror.common.ods;

import org.voror.common.fhir.schema.OrganisationType;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class OdsOrganisation {
    private String organisationCode;
    private String organisationName;
    private String addressLine1;
    private String addressLine2;
    private String addressLine3;
    private String postcode;
    private Set<OrganisationType> organisationTypes;
    private Map<String, OdsOrganisation> parents;

    public String getOrganisationCode() { return organisationCode; }
    public void setOrganisationCode(String v) { this.organisationCode = v; }
    public String getOdsCode() { return organisationCode; }
    public String getOrganisationName() { return organisationName; }
    public void setOrganisationName(String v) { this.organisationName = v; }
    public String getAddressLine1() { return addressLine1; }
    public void setAddressLine1(String v) { this.addressLine1 = v; }
    public String getAddressLine2() { return addressLine2; }
    public void setAddressLine2(String v) { this.addressLine2 = v; }
    public String getAddressLine3() { return addressLine3; }
    public void setAddressLine3(String v) { this.addressLine3 = v; }
    public String getPostcode() { return postcode; }
    public void setPostcode(String v) { this.postcode = v; }
    public Set<OrganisationType> getOrganisationTypes() { return organisationTypes != null ? organisationTypes : Collections.emptySet(); }
    public void setOrganisationTypes(Set<OrganisationType> v) { this.organisationTypes = v; }
    public Map<String, OdsOrganisation> getParents() { return parents != null ? parents : Collections.emptyMap(); }
    public void setParents(Map<String, OdsOrganisation> v) { this.parents = v; }
}
