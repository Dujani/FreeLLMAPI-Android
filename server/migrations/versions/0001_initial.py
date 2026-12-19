"""initial schema (mirrors app/models.py)"""
import sqlalchemy as sa
from alembic import op

revision = "0001_initial"
down_revision = None


def upgrade():
    op.create_table("vulnerabilities",
        sa.Column("seq", sa.Integer, primary_key=True, autoincrement=True),
        sa.Column("id", sa.String(128), nullable=False, unique=True),
        sa.Column("aliases", sa.JSON), sa.Column("title", sa.Text), sa.Column("description", sa.Text),
        sa.Column("severity", sa.String(32)), sa.Column("cvss_score", sa.Float),
        sa.Column("cvss_vector", sa.String(256)), sa.Column("epss", sa.Float),
        sa.Column("epss_percentile", sa.Float), sa.Column("kev", sa.Boolean),
        sa.Column("kev_date_added", sa.String(32)), sa.Column("published", sa.String(64)),
        sa.Column("modified", sa.String(64)), sa.Column("cwes", sa.JSON),
        sa.Column("references", sa.JSON), sa.Column("affected", sa.JSON), sa.Column("sources", sa.JSON),
        sa.Column("created_at", sa.DateTime(timezone=True)), sa.Column("updated_at", sa.DateTime(timezone=True)))
    op.create_index("ix_vulnerabilities_id", "vulnerabilities", ["id"])
    op.create_table("source_health",
        sa.Column("source_id", sa.String(64), primary_key=True), sa.Column("status", sa.String(32)),
        sa.Column("last_checked", sa.DateTime(timezone=True)), sa.Column("last_success", sa.DateTime(timezone=True)),
        sa.Column("last_error", sa.Text), sa.Column("records_synced", sa.Integer))
    op.create_table("sync_jobs",
        sa.Column("id", sa.String(36), primary_key=True), sa.Column("source_id", sa.String(64)),
        sa.Column("status", sa.String(32)), sa.Column("params", sa.JSON), sa.Column("fetched", sa.Integer),
        sa.Column("upserted", sa.Integer), sa.Column("error", sa.Text),
        sa.Column("started_at", sa.DateTime(timezone=True)), sa.Column("finished_at", sa.DateTime(timezone=True)))
    op.create_table("devices",
        sa.Column("id", sa.String(36), primary_key=True), sa.Column("name", sa.String(256), nullable=False),
        sa.Column("vendor", sa.String(256)), sa.Column("model", sa.String(256)),
        sa.Column("firmware", sa.String(128)), sa.Column("os", sa.String(256)),
        sa.Column("packages", sa.JSON), sa.Column("identifiers", sa.JSON),
        sa.Column("created_at", sa.DateTime(timezone=True)))
    op.create_table("assessments",
        sa.Column("id", sa.String(36), primary_key=True),
        sa.Column("device_id", sa.String(36), sa.ForeignKey("devices.id")),
        sa.Column("status", sa.String(32)), sa.Column("summary", sa.Text),
        sa.Column("created_at", sa.DateTime(timezone=True)))
    op.create_table("evidence",
        sa.Column("id", sa.String(36), primary_key=True),
        sa.Column("assessment_id", sa.String(36), sa.ForeignKey("assessments.id")),
        sa.Column("vulnerability_id", sa.String(128)), sa.Column("kind", sa.String(64)),
        sa.Column("detail", sa.JSON), sa.Column("created_at", sa.DateTime(timezone=True)))
    op.create_table("sync_acks",
        sa.Column("client_id", sa.String(128), primary_key=True), sa.Column("cursor", sa.Integer),
        sa.Column("acked_at", sa.DateTime(timezone=True)))


def downgrade():
    for t in ("sync_acks", "evidence", "assessments", "devices", "sync_jobs",
              "source_health", "vulnerabilities"):
        op.drop_table(t)
