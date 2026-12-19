"""Source catalog. Honest classification: `implemented=True` ONLY for the six
real connectors in app/connectors.py. Everything else is catalogued with its
real access class and is NOT synced (sync returns 501, health says so)."""
from enum import Enum
from pydantic import BaseModel


class Access(str, Enum):
    PUBLIC = "PUBLIC"
    CREDENTIAL_REQUIRED = "CREDENTIAL_REQUIRED"
    LICENSED = "LICENSED"
    MANUAL_ONLY = "MANUAL_ONLY"
    UNAVAILABLE = "UNAVAILABLE"
    DEPRECATED = "DEPRECATED"


class Source(BaseModel):
    id: str
    name: str
    category: str
    access: Access
    url: str
    implemented: bool = False
    auth_env: str | None = None
    notes: str = ""


def _s(id, name, cat, access, url, impl=False, auth=None, notes=""):
    return Source(id=id, name=name, category=cat, access=access, url=url,
                  implemented=impl, auth_env=auth, notes=notes)


P, C, L, M, U, D = (Access.PUBLIC, Access.CREDENTIAL_REQUIRED, Access.LICENSED,
                    Access.MANUAL_ONLY, Access.UNAVAILABLE, Access.DEPRECATED)

SOURCES: list[Source] = [
    # --- implemented connectors ---
    _s("osv", "OSV.dev", "aggregator", P, "https://api.osv.dev/v1/", True,
       notes="Query by package/id; no list-all endpoint exists upstream."),
    _s("cisa-kev", "CISA Known Exploited Vulnerabilities", "exploitation", P,
       "https://www.cisa.gov/sites/default/files/feeds/known_exploited_vulnerabilities.json", True),
    _s("first-epss", "FIRST EPSS", "exploitation", P, "https://api.first.org/data/v1/epss", True,
       notes="Enrichment scores, not full records."),
    _s("nvd", "NIST National Vulnerability Database (API 2.0)", "database", P,
       "https://services.nvd.nist.gov/rest/json/cves/2.0", True, "NVD_API_KEY",
       "Public without key (low rate limit); key raises limit."),
    _s("github-advisory", "GitHub Advisory Database (global advisories)", "database", P,
       "https://api.github.com/advisories", True, "GITHUB_TOKEN",
       "Public read; token raises rate limit."),
    _s("circl", "CIRCL Vulnerability-Lookup", "aggregator", P,
       "https://vulnerability.circl.lu/api/", True, notes="Rate-limited anonymously."),
    _s("enisa-euvd", "ENISA EU Vulnerability Database", "database", P,
       "https://euvdservices.enisa.europa.eu/api/", True),
    # --- public, not yet implemented ---
    _s("cve-program", "CVE Program / CVE.org (CVE JSON 5.x, cvelistV5)", "database", P, "https://www.cve.org/"),
    _s("cisa-advisories", "CISA ICS / CSAF advisories", "advisory", P, "https://www.cisa.gov/known-exploited-vulnerabilities-catalog"),
    _s("cert-cc", "CERT/CC Vulnerability Notes", "advisory", P, "https://www.kb.cert.org/vuls/"),
    _s("redhat", "Red Hat Security Data API", "vendor", P, "https://access.redhat.com/hydra/rest/securitydata/"),
    _s("ubuntu-usn", "Ubuntu Security Notices", "vendor", P, "https://ubuntu.com/security/notices"),
    _s("debian", "Debian Security Tracker", "vendor", P, "https://security-tracker.debian.org/"),
    _s("alpine-secdb", "Alpine secdb", "vendor", P, "https://secdb.alpinelinux.org/"),
    _s("arch-asa", "Arch Linux Security Advisories", "vendor", P, "https://security.archlinux.org/"),
    _s("suse", "SUSE Security (OVAL/CSAF)", "vendor", P, "https://www.suse.com/support/security/"),
    _s("google-android", "Android Security Bulletins", "vendor", P, "https://source.android.com/docs/security/bulletin"),
    _s("mozilla", "Mozilla Foundation Security Advisories", "vendor", P, "https://www.mozilla.org/en-US/security/advisories/"),
    _s("oracle-cpu", "Oracle Critical Patch Updates", "vendor", P, "https://www.oracle.com/security-alerts/"),
    _s("adobe", "Adobe Security Bulletins", "vendor", P, "https://helpx.adobe.com/security.html"),
    _s("cisco", "Cisco Security Advisories (openVuln)", "vendor", C, "https://developer.cisco.com/docs/psirt/", auth="CISCO_CLIENT_ID"),
    _s("microsoft-msrc", "Microsoft MSRC / CVRF", "vendor", P, "https://msrc.microsoft.com/update-guide"),
    _s("apple", "Apple Security Releases", "vendor", M, "https://support.apple.com/en-us/100100",
       notes="HTML only, no stable public API."),
    _s("go-vulndb", "Go Vulnerability Database", "ecosystem", P, "https://vuln.go.dev/"),
    _s("rustsec", "RustSec Advisory DB", "ecosystem", P, "https://rustsec.org/"),
    _s("pypa", "PyPA Advisory Database", "ecosystem", P, "https://github.com/pypa/advisory-database"),
    _s("rubysec", "RubySec", "ecosystem", P, "https://rubysec.com/"),
    _s("nodejs", "Node.js Security Releases", "ecosystem", P, "https://nodejs.org/en/blog/vulnerability"),
    _s("oss-fuzz", "OSS-Fuzz issues", "ecosystem", P, "https://issues.oss-fuzz.com/"),
    _s("exploit-db", "Exploit-DB", "exploitation", M, "https://www.exploit-db.com/",
       notes="Bulk use restricted by terms; manual lookup."),
    _s("packet-storm", "Packet Storm Security", "exploitation", M, "https://packetstormsecurity.com/"),
    _s("jvn", "JVN (Japan Vulnerability Notes)", "national", P, "https://jvn.jp/en/"),
    _s("bsi", "BSI (Germany) advisories", "national", P, "https://www.bsi.bund.de/"),
    _s("anssi", "ANSSI (France) CERT-FR", "national", P, "https://www.cert.ssi.gouv.fr/"),
    _s("ncsc-uk", "NCSC UK advisories", "national", P, "https://www.ncsc.gov.uk/section/keep-up-to-date/advisories"),
    _s("asd-acsc", "ASD ACSC (Australia) alerts", "national", P, "https://www.cyber.gov.au/"),
    _s("cnvd", "CNVD / CNNVD (China)", "national", M, "https://www.cnvd.org.cn/",
       notes="No documented public API for bulk sync."),
    _s("mitre-cwe", "MITRE CWE", "taxonomy", P, "https://cwe.mitre.org/"),
    _s("mitre-capec", "MITRE CAPEC", "taxonomy", P, "https://capec.mitre.org/"),
    _s("mitre-attack", "MITRE ATT&CK", "taxonomy", P, "https://attack.mitre.org/"),
    _s("cpe-dictionary", "NVD CPE Dictionary", "taxonomy", P, "https://nvd.nist.gov/products/cpe"),
    # --- credential / licensed ---
    _s("wpscan", "WPScan WordPress Vulnerability DB", "ecosystem", C, "https://wpscan.com/api/", auth="WPSCAN_TOKEN"),
    _s("snyk", "Snyk Vulnerability DB", "commercial", L, "https://snyk.io/product/vulnerability-database/"),
    _s("vulndb", "VulnDB (Risk Based Security)", "commercial", L, "https://vulndb.cyberriskanalytics.com/"),
    _s("recorded-future", "Recorded Future", "commercial", L, "https://www.recordedfuture.com/"),
    _s("tenable", "Tenable (Nessus plugins / VPR)", "commercial", L, "https://www.tenable.com/"),
    _s("qualys", "Qualys KnowledgeBase", "commercial", L, "https://www.qualys.com/"),
    _s("rapid7", "Rapid7 VulnDB / InsightVM", "commercial", L, "https://www.rapid7.com/"),
    _s("fortinet", "Fortinet PSIRT (FortiGuard)", "vendor", P, "https://www.fortiguard.com/psirt"),
    _s("paloalto", "Palo Alto Networks Security Advisories", "vendor", P, "https://security.paloaltonetworks.com/"),
    _s("vmware-broadcom", "Broadcom/VMware Security Advisories", "vendor", P, "https://support.broadcom.com/"),
    _s("sap", "SAP Security Notes", "vendor", C, "https://support.sap.com/en/my-support/knowledge-base/security-notes-news.html",
       notes="S-user login required."),
    _s("ibm", "IBM Security Bulletins", "vendor", P, "https://www.ibm.com/support/pages/bulletin/"),
    # --- deprecated / unavailable ---
    _s("nvd-feeds-11", "NVD JSON feeds 1.1", "database", D, "https://nvd.nist.gov/vuln/data-feeds",
       notes="Retired in favour of API 2.0."),
    _s("circl-cve-search-legacy", "CIRCL cve-search (cve.circl.lu legacy API)", "aggregator", D,
       "https://cve.circl.lu/", notes="Superseded by Vulnerability-Lookup."),
    _s("vulners", "Vulners", "commercial", C, "https://vulners.com/", auth="VULNERS_API_KEY"),
    _s("securityfocus-bid", "SecurityFocus Bugtraq ID", "database", U, "https://www.securityfocus.com/",
       notes="Service discontinued; historical references only."),
]

BY_ID = {s.id: s for s in SOURCES}
