"""Real upstream connectors. Each normalizer is a pure function (unit-tested
with recorded-shape fixtures); fetching uses httpx and is mockable via
httpx.MockTransport. No connector fabricates data: upstream errors raise."""
import httpx
from .config import get_settings
from .schemas import NormalizedVuln


class ConnectorError(RuntimeError):
    pass


def _client(transport=None) -> httpx.AsyncClient:
    import os
    s = get_settings()
    # trust_env=False + explicit proxy: some hosts export a NO_PROXY with
    # bracketed IPv6 entries that httpx's URL parser rejects outright.
    proxy = os.getenv("HTTPS_PROXY") or os.getenv("https_proxy") or None
    import ssl
    # System CA store (not certifi): honours corporate/proxy CAs installed on the host.
    return httpx.AsyncClient(timeout=s.http_timeout_seconds, transport=transport,
                             verify=ssl.create_default_context(),
                             proxy=proxy if transport is None else None, trust_env=False,
                             headers={"User-Agent": s.user_agent, "Accept": "application/json"},
                             follow_redirects=True)


def _sev(score):
    if score is None:
        return None
    return ("critical" if score >= 9 else "high" if score >= 7 else
            "medium" if score >= 4 else "low" if score > 0 else "none")


def _f(v):
    try:
        return float(v)
    except (TypeError, ValueError):
        return None


# ---------------- normalizers (pure) ----------------

def norm_osv(r: dict) -> NormalizedVuln:
    affected, refs = [], [x.get("url") for x in r.get("references", []) if x.get("url")]
    for a in r.get("affected", []):
        pkg = a.get("package", {})
        affected.append({"ecosystem": pkg.get("ecosystem"), "package": pkg.get("name"),
                         "versions": a.get("versions", []),
                         "ranges": a.get("ranges", [])})
    score = None
    for sev in r.get("severity", []):
        score = score or _f(sev.get("score"))  # often a CVSS vector string -> None
    db = r.get("database_specific", {})
    return NormalizedVuln(id=r["id"], aliases=r.get("aliases", []),
        title=r.get("summary", ""), description=r.get("details", ""),
        severity=(db.get("severity") or _sev(score) or None),
        cvss_score=score, published=r.get("published"), modified=r.get("modified"),
        cwes=db.get("cwe_ids", []), references=refs, affected=affected, source="osv")


def norm_kev(r: dict) -> NormalizedVuln:
    return NormalizedVuln(id=r["cveID"], title=r.get("vulnerabilityName", ""),
        description=r.get("shortDescription", ""), kev=True,
        kev_date_added=r.get("dateAdded"), published=r.get("dateAdded"),
        references=[r["notes"]] if r.get("notes") else [],
        affected=[{"vendor": r.get("vendorProject"), "product": r.get("product")}],
        source="cisa-kev")


def norm_epss(r: dict) -> NormalizedVuln:
    return NormalizedVuln(id=r["cve"], epss=_f(r.get("epss")),
                          epss_percentile=_f(r.get("percentile")), source="first-epss")


def norm_nvd(item: dict) -> NormalizedVuln:
    c = item.get("cve", item)
    desc = next((d["value"] for d in c.get("descriptions", []) if d.get("lang") == "en"), "")
    score = vector = severity = None
    for key in ("cvssMetricV40", "cvssMetricV31", "cvssMetricV30", "cvssMetricV2"):
        ms = c.get("metrics", {}).get(key) or []
        if ms:
            d = ms[0].get("cvssData", {})
            score, vector = _f(d.get("baseScore")), d.get("vectorString")
            severity = (d.get("baseSeverity") or ms[0].get("baseSeverity") or "").lower() or _sev(score)
            break
    cwes = [d["value"] for w in c.get("weaknesses", []) for d in w.get("description", [])
            if d.get("value", "").startswith("CWE-")]
    affected = []
    for cfg in c.get("configurations", []):
        for node in cfg.get("nodes", []):
            for m in node.get("cpeMatch", []):
                parts = (m.get("criteria") or "").split(":")
                if len(parts) > 5:
                    affected.append({"vendor": parts[3], "product": parts[4],
                                     "version": parts[5] if parts[5] not in ("*", "-") else None,
                                     "cpe": m.get("criteria")})
    return NormalizedVuln(id=c["id"], title=desc[:200], description=desc,
        severity=severity, cvss_score=score, cvss_vector=vector,
        published=c.get("published"), modified=c.get("lastModified"), cwes=cwes,
        references=[r["url"] for r in c.get("references", []) if r.get("url")],
        affected=affected, source="nvd")


def norm_github(r: dict) -> NormalizedVuln:
    cvss = r.get("cvss") or {}
    score = _f(cvss.get("score"))
    affected = [{"ecosystem": (v.get("package") or {}).get("ecosystem"),
                 "package": (v.get("package") or {}).get("name"),
                 "ranges": [v.get("vulnerable_version_range")],
                 "patched": v.get("first_patched_version")}
                for v in r.get("vulnerabilities", [])]
    return NormalizedVuln(id=r.get("cve_id") or r["ghsa_id"],
        aliases=[r["ghsa_id"]] if r.get("cve_id") else [],
        title=r.get("summary", ""), description=r.get("description", ""),
        severity=(r.get("severity") or _sev(score)), cvss_score=score,
        cvss_vector=cvss.get("vector_string"),
        epss=_f((r.get("epss") or {}).get("percentage")) and _f(r["epss"]["percentage"]) / 100,
        epss_percentile=_f((r.get("epss") or {}).get("percentile")) and _f(r["epss"]["percentile"]) / 100,
        published=r.get("published_at"), modified=r.get("updated_at"),
        cwes=[c["cwe_id"] for c in r.get("cwes", []) if c.get("cwe_id")],
        references=r.get("references", []), affected=affected, source="github-advisory")


def norm_circl(r: dict) -> NormalizedVuln:
    # CVE JSON 5.x shape (most common) or OSV shape
    if "cveMetadata" in r:
        meta, cna = r["cveMetadata"], (r.get("containers", {}).get("cna") or {})
        desc = next((d["value"] for d in cna.get("descriptions", []) if d.get("lang", "en").startswith("en")), "")
        score = vector = None
        for m in cna.get("metrics", []):
            for k, v in m.items():
                if k.startswith("cvss") and isinstance(v, dict):
                    score, vector = _f(v.get("baseScore")), v.get("vectorString")
        affected = [{"vendor": a.get("vendor"), "product": a.get("product"),
                     "versions": [v.get("version") for v in a.get("versions", []) if v.get("version")]}
                    for a in cna.get("affected", [])]
        return NormalizedVuln(id=meta["cveId"], title=cna.get("title", desc[:200]),
            description=desc, severity=_sev(score), cvss_score=score, cvss_vector=vector,
            published=meta.get("datePublished"), modified=meta.get("dateUpdated"),
            references=[x["url"] for x in cna.get("references", []) if x.get("url")],
            affected=affected, source="circl")
    if "id" in r and ("details" in r or "affected" in r):
        v = norm_osv(r); v.source = "circl"; return v
    raise ConnectorError(f"circl: unrecognized record shape keys={sorted(r)[:8]}")


def norm_euvd(r: dict) -> NormalizedVuln:
    aliases = [a for a in str(r.get("aliases", "")).replace(",", " ").split() if a]
    cve = next((a for a in aliases if a.upper().startswith("CVE-")), None)
    score = _f(r.get("baseScore"))
    refs = [x for x in str(r.get("references", "")).replace(",", " ").split() if x.startswith("http")]
    return NormalizedVuln(id=cve or r.get("id", ""), aliases=aliases,
        title=(r.get("description") or "")[:200], description=r.get("description", ""),
        severity=_sev(score), cvss_score=score, cvss_vector=r.get("baseScoreVector"),
        # EUVD publica EPSS en escala 0-100 (verificado en vivo 2026-12-19:
        # 90.9 = 0.909 de FIRST); normalizar a 0-1.
        epss=(_f(r.get("epss")) / 100 if (_f(r.get("epss")) or 0) > 1 else _f(r.get("epss"))),
        kev=bool(r.get("exploitedSince")),
        published=r.get("datePublished"), modified=r.get("dateUpdated"),
        references=refs, source="enisa-euvd")


# ---------------- fetchers ----------------

async def _get(client, url, **kw):
    resp = await client.get(url, **kw)
    if resp.status_code >= 400:
        raise ConnectorError(f"GET {url} -> HTTP {resp.status_code}")
    return resp.json()


async def fetch(source_id: str, limit: int = 100, params: dict | None = None,
                transport=None) -> list[NormalizedVuln]:
    p, s = params or {}, get_settings()
    async with _client(transport) as c:
        if source_id == "cisa-kev":
            data = await _get(c, "https://www.cisa.gov/sites/default/files/feeds/known_exploited_vulnerabilities.json")
            return [norm_kev(r) for r in data.get("vulnerabilities", [])[:limit]]
        if source_id == "first-epss":
            q = {"cve": p["cves"]} if p.get("cves") else {"order": "!epss"}
            data = await _get(c, "https://api.first.org/data/v1/epss", params={**q, "limit": limit})
            return [norm_epss(r) for r in data.get("data", [])]
        if source_id == "nvd":
            headers = {"apiKey": s.nvd_api_key} if s.nvd_api_key else {}
            q = {"resultsPerPage": min(limit, 2000)}
            if p.get("cve_id"): q["cveId"] = p["cve_id"]
            if p.get("keyword"): q["keywordSearch"] = p["keyword"]
            data = await _get(c, "https://services.nvd.nist.gov/rest/json/cves/2.0", params=q, headers=headers)
            return [norm_nvd(i) for i in data.get("vulnerabilities", [])]
        if source_id == "github-advisory":
            headers = {"Accept": "application/vnd.github+json"}
            if s.github_token: headers["Authorization"] = f"Bearer {s.github_token}"
            q = {"per_page": min(limit, 100)}
            if p.get("ecosystem"): q["ecosystem"] = p["ecosystem"]
            if p.get("cve_id"): q["cve_id"] = p["cve_id"]
            data = await _get(c, "https://api.github.com/advisories", params=q, headers=headers)
            return [norm_github(r) for r in data]
        if source_id == "osv":
            if p.get("id"):
                return [norm_osv(await _get(c, f"https://api.osv.dev/v1/vulns/{p['id']}"))]
            if not p.get("package"):
                raise ConnectorError("osv: params.package (+ecosystem/version) or params.id required; OSV has no list-all endpoint")
            body = {"package": {"name": p["package"], "ecosystem": p.get("ecosystem", "")}}
            if p.get("version"): body["version"] = p["version"]
            resp = await c.post("https://api.osv.dev/v1/query", json=body)
            if resp.status_code >= 400:
                raise ConnectorError(f"OSV query -> HTTP {resp.status_code}")
            return [norm_osv(r) for r in resp.json().get("vulns", [])[:limit]]
        if source_id == "circl":
            if p.get("id"):
                r = await _get(c, f"https://vulnerability.circl.lu/api/vulnerability/{p['id']}")
                return [norm_circl(r)] if r else []
            data = await _get(c, f"https://vulnerability.circl.lu/api/last/{min(limit, 100)}")
            out = []
            for r in data if isinstance(data, list) else []:
                try: out.append(norm_circl(r))
                except ConnectorError: continue  # mixed schemas upstream; skip unknown, don't invent
            return out
        if source_id == "enisa-euvd":
            if p.get("id"):
                data = await _get(c, "https://euvdservices.enisa.europa.eu/api/enisaid", params={"id": p["id"]})
                rows = data if isinstance(data, list) else [data]
            else:
                data = await _get(c, "https://euvdservices.enisa.europa.eu/api/search",
                                  params={"page": 0, "size": min(limit, 100)})
                rows = data.get("items", data) if isinstance(data, dict) else data
            return [norm_euvd(r) for r in rows if isinstance(r, dict) and (r.get("id") or r.get("aliases"))]
    raise ConnectorError(f"no connector implemented for source '{source_id}'")


async def probe(source_id: str, transport=None) -> dict:
    """Lightweight live health check (1 record). Raises on failure."""
    params = {"package": "requests", "ecosystem": "PyPI"} if source_id == "osv" else {}
    rows = await fetch(source_id, limit=1, params=params, transport=transport)
    return {"status": "ok", "sample_records": len(rows)}
