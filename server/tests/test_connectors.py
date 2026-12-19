import os
import httpx
import pytest
from app import connectors as C


def transport(handler):
    return httpx.MockTransport(handler)


async def test_osv_query_mock():
    def h(req):
        assert req.url.path == "/v1/query"
        return httpx.Response(200, json={"vulns": [{
            "id": "GHSA-x", "aliases": ["CVE-2021-44228"], "summary": "s", "details": "d",
            "database_specific": {"severity": "CRITICAL", "cwe_ids": ["CWE-502"]},
            "affected": [{"package": {"ecosystem": "Maven", "name": "log4j-core"},
                          "versions": ["2.14.1"]}],
            "references": [{"url": "https://example.invalid"}]}]})
    rows = await C.fetch("osv", params={"package": "log4j-core", "ecosystem": "Maven"},
                         transport=transport(h))
    assert rows[0].id == "GHSA-x" and rows[0].affected[0]["package"] == "log4j-core"


async def test_osv_requires_query():
    with pytest.raises(C.ConnectorError):
        await C.fetch("osv", transport=transport(lambda r: httpx.Response(200, json={})))


async def test_kev_and_epss_mock():
    kev = transport(lambda r: httpx.Response(200, json={"vulnerabilities": [{
        "cveID": "CVE-2021-44228", "vendorProject": "Apache", "product": "Log4j",
        "vulnerabilityName": "Log4Shell", "dateAdded": "2021-12-10",
        "shortDescription": "RCE", "notes": "https://example.invalid"}]}))
    rows = await C.fetch("cisa-kev", transport=kev)
    assert rows[0].kev is True and rows[0].affected[0]["vendor"] == "Apache"

    epss = transport(lambda r: httpx.Response(200, json={"data": [
        {"cve": "CVE-2021-44228", "epss": "0.97", "percentile": "0.999"}]}))
    rows = await C.fetch("first-epss", params={"cves": "CVE-2021-44228"}, transport=epss)
    assert rows[0].epss == 0.97


async def test_nvd_mock():
    payload = {"vulnerabilities": [{"cve": {
        "id": "CVE-2021-44228", "published": "2021-12-10", "lastModified": "2023-01-01",
        "descriptions": [{"lang": "en", "value": "Log4Shell RCE"}],
        "metrics": {"cvssMetricV31": [{"cvssData": {"baseScore": 10.0,
                      "vectorString": "CVSS:3.1/AV:N", "baseSeverity": "CRITICAL"}}]},
        "weaknesses": [{"description": [{"value": "CWE-502"}]}],
        "references": [{"url": "https://example.invalid"}],
        "configurations": [{"nodes": [{"cpeMatch": [
            {"criteria": "cpe:2.3:a:apache:log4j:2.14.1:*:*:*:*:*:*:*"}]}]}]}}]}
    rows = await C.fetch("nvd", transport=transport(lambda r: httpx.Response(200, json=payload)))
    assert rows[0].cvss_score == 10.0 and rows[0].affected[0]["product"] == "log4j"


async def test_github_mock():
    payload = [{"ghsa_id": "GHSA-jfh8-c2jp-5v3q", "cve_id": "CVE-2021-44228",
                "summary": "Log4Shell", "description": "RCE", "severity": "critical",
                "cvss": {"score": 10.0, "vector_string": "CVSS:3.1/AV:N"},
                "epss": {"percentage": 97.0, "percentile": 99.9},
                "cwes": [{"cwe_id": "CWE-502"}], "references": ["https://example.invalid"],
                "vulnerabilities": [{"package": {"ecosystem": "maven", "name": "log4j-core"},
                                     "vulnerable_version_range": "< 2.15.0",
                                     "first_patched_version": "2.15.0"}]}]
    rows = await C.fetch("github-advisory", transport=transport(lambda r: httpx.Response(200, json=payload)))
    assert rows[0].id == "CVE-2021-44228" and rows[0].aliases == ["GHSA-jfh8-c2jp-5v3q"]
    assert rows[0].epss == pytest.approx(0.97)


async def test_circl_mock_cve5():
    payload = {"cveMetadata": {"cveId": "CVE-2021-44228", "datePublished": "2021-12-10"},
               "containers": {"cna": {"title": "Log4Shell",
                   "descriptions": [{"lang": "en", "value": "RCE"}],
                   "metrics": [{"cvssV3_1": {"baseScore": 10.0, "vectorString": "CVSS:3.1/AV:N"}}],
                   "affected": [{"vendor": "Apache", "product": "Log4j",
                                 "versions": [{"version": "2.14.1"}]}],
                   "references": [{"url": "https://example.invalid"}]}}}
    rows = await C.fetch("circl", params={"id": "CVE-2021-44228"},
                         transport=transport(lambda r: httpx.Response(200, json=payload)))
    assert rows[0].cvss_score == 10.0 and rows[0].severity == "critical"


async def test_euvd_mock():
    payload = {"items": [{"id": "EUVD-2021-1", "aliases": "CVE-2021-44228 GHSA-x",
                          "description": "Log4Shell", "baseScore": 10.0, "epss": 0.97,
                          "exploitedSince": "2021-12-10", "references": "https://example.invalid"}]}
    rows = await C.fetch("enisa-euvd", transport=transport(lambda r: httpx.Response(200, json=payload)))
    assert rows[0].id == "CVE-2021-44228" and rows[0].kev is True


async def test_upstream_error_raises():
    with pytest.raises(C.ConnectorError):
        await C.fetch("nvd", transport=transport(lambda r: httpx.Response(503, json={})))


def test_sources_yaml_matches_catalog():
    import pathlib
    import yaml
    from app import catalog
    p = pathlib.Path(__file__).resolve().parents[2] / "config" / "sources.yaml"
    data = yaml.safe_load(p.read_text())
    assert {s["id"] for s in data["sources"]} == {s.id for s in catalog.SOURCES}
    assert {s["id"] for s in data["sources"] if s["implemented"]} == \
           {s.id for s in catalog.SOURCES if s.implemented}


@pytest.mark.live
@pytest.mark.skipif(os.getenv("LIVE_TESTS") != "1", reason="set LIVE_TESTS=1")
@pytest.mark.parametrize("source_id,params", [
    ("cisa-kev", {}), ("first-epss", {"cves": "CVE-2021-44228"}),
    ("nvd", {"cve_id": "CVE-2021-44228"}), ("github-advisory", {"cve_id": "CVE-2021-44228"}),
    ("osv", {"id": "GHSA-jfh8-c2jp-5v3q"}), ("circl", {"id": "CVE-2021-44228"}),
    ("enisa-euvd", {"id": "CVE-2021-44228"}),
])
async def test_live_connector(source_id, params):
    rows = await C.fetch(source_id, limit=5, params=params)
    assert rows and rows[0].id
