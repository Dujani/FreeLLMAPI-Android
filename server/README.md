# GLOBAL CVE — backend

FastAPI + Pydantic + SQLAlchemy. PostgreSQL in production
(`DATABASE_URL=postgresql+psycopg://...`), SQLite fallback for dev/tests.
No real secrets in the repo: see `.env.example`.

## Run
```bash
python3 -m venv .venv && .venv/bin/pip install -r requirements.txt
export ADMIN_TOKEN='<long random>'            # unset => admin endpoints return 503
export DATABASE_URL='postgresql+psycopg://user:pass@host/global_cve'  # optional
.venv/bin/alembic upgrade head                # production schema path
.venv/bin/uvicorn app.main:app --host 0.0.0.0 --port 8000
```
Optional upstream keys (raise rate limits, never required):
`NVD_API_KEY`, `GITHUB_TOKEN`.

## API (`/api/v1`)
| Endpoint | Notes |
|---|---|
| `GET /health/live`, `GET /health/ready` | ready checks DB |
| `GET /sources?access=&implemented=` | full classified catalog |
| `GET /sources/{id}/health?probe=true` | stored health; probe = 1 live record |
| `POST /admin/sources/{id}/sync` | `X-Admin-Token`; body `{limit, params}`; 501 if not implemented |
| `GET /sync-jobs`, `GET /sync-jobs/{id}` | errors recorded, never faked as ok |
| `GET /vulnerabilities?q=&severity=&kev=&min_cvss=&source=&limit=&offset=` | limit capped by `MAX_PAGE_SIZE` (200) |
| `GET /vulnerabilities/{id}` | also resolves aliases (e.g. GHSA → CVE) |
| `POST /correlate` | device_id or vendor/product/packages; confidence `confirmed`/`possible` with reasons. Version **ranges are not evaluated** — range-only matches stay `possible` |
| `POST/GET /devices`, `GET /devices/{id}` | inventory |
| `POST/GET /assessments`, `GET /assessments/{id}` | |
| `POST/GET /assessments/{id}/evidence` | |
| `GET /sync/manifest` | total, cursor, sha256 of `seq:id:modified` |
| `GET /sync/delta?since_cursor=&limit=` | offline sync pages, `next_cursor`/`has_more` |
| `POST /sync/ack` | `{client_id, cursor}` monotonic |
| `GET /statistics` | totals, KEV, by severity/source |

## Sources — honest status
Catalog: **57 sources** in `app/catalog.py`, mirrored in
`../config/sources.yaml` (a test asserts they match), classified
`PUBLIC / CREDENTIAL_REQUIRED / LICENSED / MANUAL_ONLY / UNAVAILABLE / DEPRECATED`.

**Implemented connectors (7)** with real fetch + normalizers:
OSV.dev (query by package/id — upstream has no list-all), CISA KEV,
FIRST EPSS (enrichment), NVD API 2.0, GitHub global advisories,
CIRCL Vulnerability-Lookup, ENISA EUVD.
All other catalogued sources return `501` on sync/probe — they are
**not** synced and never reported as healthy.

Upsert merges across sources (alias-aware; enrichment sources don't blank
richer fields; KEV flag is sticky).

## Tests
```bash
.venv/bin/pip install -r requirements-dev.txt
.venv/bin/pytest                 # mocked, offline
LIVE_TESTS=1 .venv/bin/pytest -m live   # real upstream calls (7 connectors)
```
Verified 2026-12-19: 18 mocked passed; with `LIVE_TESTS=1`, 25 passed
(all 7 live connectors returned real records). Alembic `upgrade head`
verified on SQLite; PostgreSQL not exercised in this environment.
