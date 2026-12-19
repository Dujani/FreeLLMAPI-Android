import hashlib
import secrets
from datetime import datetime, timezone

from fastapi import Depends, FastAPI, Header, HTTPException, Query
from sqlalchemy import func, select, text
from sqlalchemy.orm import Session

from . import catalog, connectors, models, services
from .config import get_settings
from .db import Base, engine, get_db
from .schemas import AckIn, AssessmentIn, CorrelateIn, DeviceIn, EvidenceIn, SyncIn

from contextlib import asynccontextmanager


@asynccontextmanager
async def lifespan(_app):
    Base.metadata.create_all(engine)  # Alembic is the production path; this keeps dev/tests zero-setup
    yield


app = FastAPI(title="GLOBAL CVE", version="0.1.0", lifespan=lifespan,
              description="Multi-source vulnerability aggregation, correlation and offline sync.")
API = "/api/v1"


def page(limit: int, offset: int):
    limit = max(1, min(limit, get_settings().max_page_size))
    return limit, max(0, offset)


def require_admin(x_admin_token: str | None = Header(default=None)):
    token = get_settings().admin_token
    if not token:
        raise HTTPException(503, "admin disabled: ADMIN_TOKEN not configured")
    if not x_admin_token or not secrets.compare_digest(x_admin_token, token):
        raise HTTPException(401, "invalid admin token")


def _source_or_404(source_id: str):
    s = catalog.BY_ID.get(source_id)
    if not s:
        raise HTTPException(404, f"unknown source '{source_id}'")
    return s


# ---- health ----
@app.get(f"{API}/health/live")
def live():
    return {"status": "live"}


@app.get(f"{API}/health/ready")
def ready(db: Session = Depends(get_db)):
    try:
        db.execute(text("SELECT 1"))
    except Exception as e:  # noqa: BLE001
        raise HTTPException(503, f"database not ready: {e}") from e
    return {"status": "ready", "vulnerabilities": db.scalar(select(func.count()).select_from(models.Vulnerability))}


# ---- sources ----
@app.get(f"{API}/sources")
def sources(access: str | None = None, implemented: bool | None = None):
    rows = catalog.SOURCES
    if access:
        rows = [s for s in rows if s.access.value == access.upper()]
    if implemented is not None:
        rows = [s for s in rows if s.implemented == implemented]
    return {"total": len(rows), "items": [s.model_dump(mode="json") for s in rows]}


@app.get(f"{API}/sources/{{source_id}}/health")
async def source_health(source_id: str, probe: bool = False, db: Session = Depends(get_db)):
    s = _source_or_404(source_id)
    h = db.get(models.SourceHealth, source_id)
    out = {"source_id": source_id, "access": s.access.value, "implemented": s.implemented,
           "status": (h.status if h else "unknown" if s.implemented else "not_implemented"),
           "last_checked": h.last_checked if h else None,
           "last_success": h.last_success if h else None,
           "last_error": h.last_error if h else None,
           "records_synced": h.records_synced if h else 0}
    if probe:
        if not s.implemented:
            raise HTTPException(501, f"source '{source_id}' catalogued as {s.access.value}; no connector implemented")
        try:
            out.update(await connectors.probe(source_id))
        except Exception as e:  # noqa: BLE001
            out.update(status="error", last_error=str(e))
    return out


@app.post(f"{API}/admin/sources/{{source_id}}/sync", dependencies=[Depends(require_admin)])
async def admin_sync(source_id: str, body: SyncIn, db: Session = Depends(get_db)):
    s = _source_or_404(source_id)
    if not s.implemented:
        raise HTTPException(501, f"source '{source_id}' catalogued as {s.access.value}; no connector implemented")
    job = models.SyncJob(source_id=source_id, params={"limit": body.limit, **body.params})
    db.add(job); db.commit(); db.refresh(job)
    health = db.get(models.SourceHealth, source_id) or models.SourceHealth(source_id=source_id)
    db.add(health)
    try:
        rows = await connectors.fetch(source_id, limit=body.limit, params=body.params)
        for v in rows:
            services.upsert(db, v)
        job.status, job.fetched, job.upserted = "ok", len(rows), len(rows)
        health.status, health.last_success, health.last_error = "ok", datetime.now(timezone.utc), None
        health.records_synced = (health.records_synced or 0) + len(rows)
    except Exception as e:  # noqa: BLE001 - recorded on the job, never faked as ok
        db.rollback(); db.add(job); db.add(health)
        job.status, job.error = "error", str(e)
        health.status, health.last_error = "error", str(e)
    job.finished_at = health.last_checked = datetime.now(timezone.utc)
    db.commit(); db.refresh(job)
    return _job_dict(job)


def _job_dict(j):
    return {c.name: getattr(j, c.name) for c in j.__table__.columns}


@app.get(f"{API}/sync-jobs")
def sync_jobs(limit: int = Query(50, ge=1), offset: int = Query(0, ge=0), db: Session = Depends(get_db)):
    limit, offset = page(limit, offset)
    total = db.scalar(select(func.count()).select_from(models.SyncJob))
    rows = db.scalars(select(models.SyncJob).order_by(models.SyncJob.started_at.desc())
                      .limit(limit).offset(offset)).all()
    return {"total": total, "limit": limit, "offset": offset, "items": [_job_dict(r) for r in rows]}


@app.get(f"{API}/sync-jobs/{{job_id}}")
def sync_job(job_id: str, db: Session = Depends(get_db)):
    j = db.get(models.SyncJob, job_id)
    if not j:
        raise HTTPException(404, "sync job not found")
    return _job_dict(j)


# ---- vulnerabilities ----
@app.get(f"{API}/vulnerabilities")
def vulnerabilities(q: str | None = None, severity: str | None = None, kev: bool | None = None,
                    min_cvss: float | None = Query(None, ge=0, le=10), source: str | None = None,
                    limit: int = Query(50, ge=1), offset: int = Query(0, ge=0),
                    db: Session = Depends(get_db)):
    limit, offset = page(limit, offset)
    stmt = select(models.Vulnerability)
    if q:
        like = f"%{q}%"
        stmt = stmt.where(models.Vulnerability.id.ilike(like) | models.Vulnerability.title.ilike(like)
                          | models.Vulnerability.description.ilike(like))
    if severity:
        stmt = stmt.where(models.Vulnerability.severity == severity.lower())
    if kev is not None:
        stmt = stmt.where(models.Vulnerability.kev.is_(kev))
    if min_cvss is not None:
        stmt = stmt.where(models.Vulnerability.cvss_score >= min_cvss)
    rows = db.scalars(stmt.order_by(models.Vulnerability.seq.desc())).all()
    if source:  # JSON list membership, portable across PG/SQLite
        rows = [r for r in rows if source in (r.sources or [])]
    return {"total": len(rows), "limit": limit, "offset": offset,
            "items": [services.vuln_dict(r) for r in rows[offset:offset + limit]]}


@app.get(f"{API}/vulnerabilities/{{vuln_id}}")
def vulnerability(vuln_id: str, db: Session = Depends(get_db)):
    r = db.scalar(select(models.Vulnerability).where(models.Vulnerability.id == vuln_id))
    if r is None:  # alias lookup
        r = next((x for x in db.scalars(select(models.Vulnerability))
                  if vuln_id in (x.aliases or [])), None)
    if r is None:
        raise HTTPException(404, "vulnerability not found")
    return services.vuln_dict(r)


@app.post(f"{API}/correlate")
def correlate(body: CorrelateIn, db: Session = Depends(get_db)):
    vendor, product, packages = body.vendor, body.product, list(body.packages)
    if body.device_id:
        d = db.get(models.Device, body.device_id)
        if not d:
            raise HTTPException(404, "device not found")
        vendor, product = vendor or d.vendor, product or d.model
        from .schemas import PackageIn
        packages += [PackageIn(**p) for p in d.packages or []]
    if not (vendor or product or packages):
        raise HTTPException(422, "provide device_id, vendor/product, or packages")
    items = services.correlate(db, vendor, product, packages, body.min_cvss, body.only_kev, body.limit)
    return {"total": len(items), "items": items}


# ---- devices / inventory ----
@app.post(f"{API}/devices", status_code=201)
def create_device(body: DeviceIn, db: Session = Depends(get_db)):
    d = models.Device(**{**body.model_dump(), "packages": [p.model_dump() for p in body.packages]})
    db.add(d); db.commit(); db.refresh(d)
    return {c.name: getattr(d, c.name) for c in d.__table__.columns}


@app.get(f"{API}/devices")
def devices(limit: int = Query(50, ge=1), offset: int = Query(0, ge=0), db: Session = Depends(get_db)):
    limit, offset = page(limit, offset)
    rows = db.scalars(select(models.Device).limit(limit).offset(offset)).all()
    return {"total": db.scalar(select(func.count()).select_from(models.Device)),
            "limit": limit, "offset": offset,
            "items": [{c.name: getattr(r, c.name) for c in r.__table__.columns} for r in rows]}


@app.get(f"{API}/devices/{{device_id}}")
def device(device_id: str, db: Session = Depends(get_db)):
    d = db.get(models.Device, device_id)
    if not d:
        raise HTTPException(404, "device not found")
    return {c.name: getattr(d, c.name) for c in d.__table__.columns}


# ---- assessments + evidence ----
@app.post(f"{API}/assessments", status_code=201)
def create_assessment(body: AssessmentIn, db: Session = Depends(get_db)):
    if body.device_id and not db.get(models.Device, body.device_id):
        raise HTTPException(404, "device not found")
    a = models.Assessment(**body.model_dump())
    db.add(a); db.commit(); db.refresh(a)
    return _assessment_dict(a)


def _assessment_dict(a):
    return {**{c.name: getattr(a, c.name) for c in a.__table__.columns},
            "evidence": [{c.name: getattr(e, c.name) for c in e.__table__.columns} for e in a.evidence]}


@app.get(f"{API}/assessments")
def assessments(limit: int = Query(50, ge=1), offset: int = Query(0, ge=0), db: Session = Depends(get_db)):
    limit, offset = page(limit, offset)
    rows = db.scalars(select(models.Assessment).order_by(models.Assessment.created_at.desc())
                      .limit(limit).offset(offset)).all()
    return {"total": db.scalar(select(func.count()).select_from(models.Assessment)),
            "limit": limit, "offset": offset, "items": [_assessment_dict(r) for r in rows]}


@app.get(f"{API}/assessments/{{assessment_id}}")
def assessment(assessment_id: str, db: Session = Depends(get_db)):
    a = db.get(models.Assessment, assessment_id)
    if not a:
        raise HTTPException(404, "assessment not found")
    return _assessment_dict(a)


@app.post(f"{API}/assessments/{{assessment_id}}/evidence", status_code=201)
def add_evidence(assessment_id: str, body: EvidenceIn, db: Session = Depends(get_db)):
    if not db.get(models.Assessment, assessment_id):
        raise HTTPException(404, "assessment not found")
    e = models.Evidence(assessment_id=assessment_id, **body.model_dump())
    db.add(e); db.commit(); db.refresh(e)
    return {c.name: getattr(e, c.name) for c in e.__table__.columns}


@app.get(f"{API}/assessments/{{assessment_id}}/evidence")
def list_evidence(assessment_id: str, db: Session = Depends(get_db)):
    if not db.get(models.Assessment, assessment_id):
        raise HTTPException(404, "assessment not found")
    rows = db.scalars(select(models.Evidence).where(models.Evidence.assessment_id == assessment_id)).all()
    return {"total": len(rows), "items": [{c.name: getattr(r, c.name) for c in r.__table__.columns} for r in rows]}


# ---- offline sync ----
@app.get(f"{API}/sync/manifest")
def sync_manifest(db: Session = Depends(get_db)):
    rows = db.execute(select(models.Vulnerability.seq, models.Vulnerability.id,
                             models.Vulnerability.modified).order_by(models.Vulnerability.seq)).all()
    digest = hashlib.sha256("|".join(f"{s}:{i}:{m}" for s, i, m in rows).encode()).hexdigest()
    return {"generated_at": datetime.now(timezone.utc).isoformat(),
            "total": len(rows), "cursor": rows[-1][0] if rows else 0, "sha256": digest,
            "sources_implemented": [s.id for s in catalog.SOURCES if s.implemented]}


@app.get(f"{API}/sync/delta")
def sync_delta(since_cursor: int = Query(0, ge=0), limit: int = Query(100, ge=1),
               db: Session = Depends(get_db)):
    limit, _ = page(limit, 0)
    rows = db.scalars(select(models.Vulnerability).where(models.Vulnerability.seq > since_cursor)
                      .order_by(models.Vulnerability.seq).limit(limit)).all()
    return {"since_cursor": since_cursor, "next_cursor": rows[-1].seq if rows else since_cursor,
            "has_more": len(rows) == limit, "items": [services.vuln_dict(r) for r in rows]}


@app.post(f"{API}/sync/ack")
def sync_ack(body: AckIn, db: Session = Depends(get_db)):
    ack = db.get(models.SyncAck, body.client_id) or models.SyncAck(client_id=body.client_id)
    ack.cursor = max(ack.cursor or 0, body.cursor)
    ack.acked_at = datetime.now(timezone.utc)
    db.add(ack); db.commit()
    return {"client_id": ack.client_id, "cursor": ack.cursor, "acked_at": ack.acked_at}


# ---- statistics ----
@app.get(f"{API}/statistics")
def statistics(db: Session = Depends(get_db)):
    total = db.scalar(select(func.count()).select_from(models.Vulnerability))
    by_sev = dict(db.execute(select(models.Vulnerability.severity, func.count())
                             .group_by(models.Vulnerability.severity)).all())
    by_source: dict[str, int] = {}
    for (srcs,) in db.execute(select(models.Vulnerability.sources)):
        for s in srcs or []:
            by_source[s] = by_source.get(s, 0) + 1
    return {"total_vulnerabilities": total,
            "kev": db.scalar(select(func.count()).select_from(models.Vulnerability)
                             .where(models.Vulnerability.kev.is_(True))),
            "by_severity": {(k or "unknown"): v for k, v in by_sev.items()},
            "by_source": by_source,
            "sources_catalogued": len(catalog.SOURCES),
            "sources_implemented": sum(s.implemented for s in catalog.SOURCES),
            "devices": db.scalar(select(func.count()).select_from(models.Device)),
            "assessments": db.scalar(select(func.count()).select_from(models.Assessment)),
            "sync_jobs": db.scalar(select(func.count()).select_from(models.SyncJob))}
