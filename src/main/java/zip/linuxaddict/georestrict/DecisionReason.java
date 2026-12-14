package zip.linuxaddict.georestrict;

public enum DecisionReason {
    ALLOWED("Allowed"),
    COUNTRY_BLOCKED("Blocked by country"),
    COUNTRY_NOT_ALLOWLISTED("Country not allowlisted"),
    ASN_BLOCKED("Blocked by ASN"),
    ASN_NOT_ALLOWLISTED("ASN not allowlisted"),
    VPN_FLAGGED("VPN/proxy/hosting flagged"),
    LOCAL_BLOCKED("Local connection blocked"),
    OWN_HOST_BLOCKED("Blocked: server's own host"),
    LOOKUP_FAILED("Geo lookup failed"),
    BYPASS("Bypass"),
    UNKNOWN("Unknown");

    private final String label;

    DecisionReason(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
