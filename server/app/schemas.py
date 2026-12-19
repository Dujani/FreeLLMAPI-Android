from pydantic import BaseModel, Field


class NormalizedVuln(BaseModel):
    """Common shape every connector normalizer must produce."""
    id: str
    aliases: list[str] = []
    title: str = ""
    description: str = ""
    severity: str | None = None
    cvss_score: float | None = None
    cvss_vector: str | None = None
    epss: float | None = None
    epss_percentile: float | None = None
    kev: bool = False
    kev_date_added: str | None = None
    published: str | None = None
    modified: str | None = None
    cwes: list[str] = []
    references: list[str] = []
    affected: list[dict] = []
    source: str


class PackageIn(BaseModel):
    ecosystem: str | None = None
    name: str
    version: str | None = None


class DeviceIn(BaseModel):
    name: str
    vendor: str | None = None
    model: str | None = None
    firmware: str | None = None
    os: str | None = None
    packages: list[PackageIn] = Field(default_factory=list, max_length=500)
    identifiers: dict = {}


class CorrelateIn(BaseModel):
    device_id: str | None = None
    vendor: str | None = None
    product: str | None = None
    packages: list[PackageIn] = Field(default_factory=list, max_length=500)
    min_cvss: float | None = Field(default=None, ge=0, le=10)
    only_kev: bool = False
    limit: int = Field(default=100, ge=1, le=500)


class AssessmentIn(BaseModel):
    device_id: str | None = None
    status: str = "open"
    summary: str = ""


class EvidenceIn(BaseModel):
    vulnerability_id: str | None = None
    kind: str = "note"
    detail: dict = {}


class SyncIn(BaseModel):
    limit: int = Field(default=100, ge=1, le=2000)
    params: dict = {}


class AckIn(BaseModel):
    client_id: str = Field(min_length=1, max_length=128)
    cursor: int = Field(ge=0)
