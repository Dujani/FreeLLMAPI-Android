from sqlalchemy import select
from sqlalchemy.orm import Session
from . import models
from .schemas import NormalizedVuln

# Enrichment-only sources must not blank out richer fields from other sources.
_MERGE_FIELDS = ["title", "description", "severity", "cvss_score", "cvss_vector",
                 "epss", "epss_percentile", "kev_date_added", "published", "modified"]


def upsert(db: Session, v: NormalizedVuln) -> models.Vulnerability:
    row = db.scalar(select(models.Vulnerability).where(models.Vulnerability.id == v.id))
    if row is None:  # match by alias (e.g. GHSA record for a known CVE)
        for a in v.aliases:
            row = db.scalar(select(models.Vulnerability).where(models.Vulnerability.id == a))
            if row:
                break
    if row is None:
        row = models.Vulnerability(id=v.id)
        db.add(row)
    for f in _MERGE_FIELDS:
        val = getattr(v, f)
        if val not in (None, ""):
            setattr(row, f, val)
    row.kev = bool(row.kev or v.kev)
    for f in ("aliases", "cwes", "references", "affected", "sources"):
        cur = list(getattr(row, f) or [])
        incoming = [v.source] if f == "sources" else getattr(v, f)
        for item in incoming:
            if item not in cur:
                cur.append(item)
        setattr(row, f, cur)
    db.flush()
    return row


def vuln_dict(r: models.Vulnerability) -> dict:
    return {c.name: getattr(r, c.name) for c in r.__table__.columns}


def correlate(db: Session, vendor=None, product=None, packages=None,
              min_cvss=None, only_kev=False, limit=100) -> list[dict]:
    """Honest heuristic matching: exact package name (+ecosystem if given),
    version membership when upstream lists versions, vendor/product substring.
    Confidence states the reason; version ranges are NOT evaluated (no fake
    precision) — a range-only match is reported as 'possible'."""
    q = select(models.Vulnerability)
    if min_cvss is not None:
        q = q.where(models.Vulnerability.cvss_score >= min_cvss)
    if only_kev:
        q = q.where(models.Vulnerability.kev.is_(True))
    out = []
    for r in db.scalars(q.order_by(models.Vulnerability.cvss_score.desc().nullslast())):
        reasons, confidence = [], None
        for a in r.affected or []:
            for pkg in packages or []:
                if a.get("package") and a["package"].lower() == pkg.name.lower() and (
                        not pkg.ecosystem or not a.get("ecosystem")
                        or a["ecosystem"].lower() == pkg.ecosystem.lower()):
                    if pkg.version and a.get("versions"):
                        if pkg.version in a["versions"]:
                            reasons.append(f"package {pkg.name} {pkg.version} listed affected")
                            confidence = "confirmed"
                    elif a.get("ranges"):
                        reasons.append(f"package {pkg.name} has affected ranges (not evaluated)")
                        confidence = confidence or "possible"
                    else:
                        reasons.append(f"package {pkg.name} listed affected (no version data)")
                        confidence = confidence or "possible"
            for label, want, got in (("vendor", vendor, a.get("vendor")),
                                     ("product", product, a.get("product"))):
                if want and got and want.lower() in str(got).lower():
                    reasons.append(f"{label} '{got}' matches '{want}'")
                    confidence = confidence or "possible"
        if reasons:
            out.append({"vulnerability": vuln_dict(r), "confidence": confidence,
                        "reasons": sorted(set(reasons))})
            if len(out) >= limit:
                break
    return out
