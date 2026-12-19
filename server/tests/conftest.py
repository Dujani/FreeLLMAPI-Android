import os
import sys
sys.path.insert(0, os.path.join(os.path.dirname(__file__), ".."))
os.environ.setdefault("DATABASE_URL", "sqlite://")
os.environ.setdefault("ADMIN_TOKEN", "test-admin-token")

import pytest
from fastapi.testclient import TestClient
from sqlalchemy import create_engine
from sqlalchemy.orm import sessionmaker
from sqlalchemy.pool import StaticPool

from app import models, services
from app.db import Base, get_db
from app.main import app
from app.schemas import NormalizedVuln

engine = create_engine("sqlite://", connect_args={"check_same_thread": False}, poolclass=StaticPool)
TestingSession = sessionmaker(bind=engine, autoflush=False, expire_on_commit=False)


@pytest.fixture()
def db():
    Base.metadata.drop_all(engine)
    Base.metadata.create_all(engine)
    s = TestingSession()
    services.upsert(s, NormalizedVuln(
        id="CVE-2021-44228", aliases=["GHSA-jfh8-c2jp-5v3q"], title="Log4Shell",
        description="RCE in Log4j", severity="critical", cvss_score=10.0, kev=True,
        epss=0.97, cwes=["CWE-502"], references=["https://example.invalid/1"],
        affected=[{"ecosystem": "Maven", "package": "log4j-core", "versions": ["2.14.1"]},
                  {"vendor": "apache", "product": "log4j"}],
        source="nvd"))
    services.upsert(s, NormalizedVuln(id="CVE-2024-0001", title="Minor", severity="low",
                                      cvss_score=2.0, source="osv"))
    s.commit()
    yield s
    s.close()


@pytest.fixture()
def client(db):
    def override():
        yield db
    app.dependency_overrides[get_db] = override
    with TestClient(app) as c:
        yield c
    app.dependency_overrides.clear()
