ADMIN = {"X-Admin-Token": "test-admin-token"}


def test_health(client):
    assert client.get("/api/v1/health/live").json() == {"status": "live"}
    r = client.get("/api/v1/health/ready")
    assert r.status_code == 200 and r.json()["vulnerabilities"] == 2


def test_sources_catalog_honest(client):
    body = client.get("/api/v1/sources").json()
    assert body["total"] >= 40
    classes = {s["access"] for s in body["items"]}
    assert {"PUBLIC", "CREDENTIAL_REQUIRED", "LICENSED", "MANUAL_ONLY",
            "UNAVAILABLE", "DEPRECATED"} <= classes
    impl = {s["id"] for s in body["items"] if s["implemented"]}
    assert impl == {"osv", "cisa-kev", "first-epss", "nvd", "github-advisory", "circl", "enisa-euvd"}
    assert client.get("/api/v1/sources", params={"access": "LICENSED"}).json()["total"] >= 5


def test_source_health_not_implemented(client):
    r = client.get("/api/v1/sources/snyk/health").json()
    assert r["implemented"] is False and r["status"] == "not_implemented"
    assert client.get("/api/v1/sources/nope/health").status_code == 404
    assert client.get("/api/v1/sources/snyk/health", params={"probe": True}).status_code == 501


def test_admin_auth_and_unimplemented_sync(client):
    assert client.post("/api/v1/admin/sources/nvd/sync", json={}).status_code == 401
    assert client.post("/api/v1/admin/sources/nvd/sync", json={},
                       headers={"X-Admin-Token": "wrong"}).status_code == 401
    assert client.post("/api/v1/admin/sources/snyk/sync", json={}, headers=ADMIN).status_code == 501


def test_admin_sync_mocked(client, monkeypatch):
    from app import connectors
    from app.schemas import NormalizedVuln

    async def fake_fetch(source_id, limit=100, params=None, transport=None):
        return [NormalizedVuln(id="CVE-2099-0001", title="Mocked", source=source_id)]

    monkeypatch.setattr(connectors, "fetch", fake_fetch)
    r = client.post("/api/v1/admin/sources/nvd/sync", json={"limit": 5}, headers=ADMIN)
    assert r.status_code == 200 and r.json()["status"] == "ok" and r.json()["upserted"] == 1
    jobs = client.get("/api/v1/sync-jobs").json()
    assert jobs["total"] == 1
    assert client.get(f"/api/v1/sync-jobs/{jobs['items'][0]['id']}").status_code == 200
    assert client.get("/api/v1/vulnerabilities/CVE-2099-0001").status_code == 200


def test_admin_sync_error_recorded_not_faked(client, monkeypatch):
    from app import connectors

    async def boom(source_id, limit=100, params=None, transport=None):
        raise connectors.ConnectorError("upstream HTTP 503")

    monkeypatch.setattr(connectors, "fetch", boom)
    r = client.post("/api/v1/admin/sources/nvd/sync", json={}, headers=ADMIN)
    assert r.json()["status"] == "error" and "503" in r.json()["error"]


def test_vulnerabilities_list_detail_pagination(client):
    body = client.get("/api/v1/vulnerabilities", params={"kev": True}).json()
    assert body["total"] == 1 and body["items"][0]["id"] == "CVE-2021-44228"
    assert client.get("/api/v1/vulnerabilities", params={"limit": 1}).json()["items"].__len__() == 1
    assert client.get("/api/v1/vulnerabilities/GHSA-jfh8-c2jp-5v3q").json()["id"] == "CVE-2021-44228"
    assert client.get("/api/v1/vulnerabilities/CVE-0000-0000").status_code == 404
    assert client.get("/api/v1/vulnerabilities", params={"min_cvss": 9}).json()["total"] == 1


def test_device_correlate_assessment_evidence(client):
    d = client.post("/api/v1/devices", json={
        "name": "srv-1", "vendor": "apache", "model": "log4j",
        "packages": [{"ecosystem": "Maven", "name": "log4j-core", "version": "2.14.1"}]})
    assert d.status_code == 201
    device_id = d.json()["id"]
    assert client.get("/api/v1/devices").json()["total"] == 1
    assert client.get(f"/api/v1/devices/{device_id}").status_code == 200

    r = client.post("/api/v1/correlate", json={"device_id": device_id}).json()
    assert r["total"] == 1 and r["items"][0]["confidence"] == "confirmed"
    r2 = client.post("/api/v1/correlate", json={"vendor": "apache"}).json()
    assert r2["items"][0]["confidence"] == "possible"
    assert client.post("/api/v1/correlate", json={}).status_code == 422

    a = client.post("/api/v1/assessments", json={"device_id": device_id, "summary": "check"})
    assert a.status_code == 201
    aid = a.json()["id"]
    e = client.post(f"/api/v1/assessments/{aid}/evidence",
                    json={"vulnerability_id": "CVE-2021-44228", "kind": "correlate",
                          "detail": {"confidence": "confirmed"}})
    assert e.status_code == 201
    assert client.get(f"/api/v1/assessments/{aid}").json()["evidence"][0]["kind"] == "correlate"
    assert client.get(f"/api/v1/assessments/{aid}/evidence").json()["total"] == 1
    assert client.get("/api/v1/assessments").json()["total"] == 1


def test_sync_manifest_delta_ack_statistics(client):
    m = client.get("/api/v1/sync/manifest").json()
    assert m["total"] == 2 and m["cursor"] >= 2 and len(m["sha256"]) == 64
    delta = client.get("/api/v1/sync/delta", params={"since_cursor": 0, "limit": 1}).json()
    assert len(delta["items"]) == 1 and delta["has_more"] is True
    delta2 = client.get("/api/v1/sync/delta",
                        params={"since_cursor": delta["next_cursor"]}).json()
    assert len(delta2["items"]) == 1
    ack = client.post("/api/v1/sync/ack", json={"client_id": "phone-1", "cursor": delta2["next_cursor"]})
    assert ack.json()["cursor"] == delta2["next_cursor"]
    stats = client.get("/api/v1/statistics").json()
    assert stats["total_vulnerabilities"] == 2 and stats["kev"] == 1
    assert stats["by_severity"]["critical"] == 1 and stats["sources_implemented"] == 7
