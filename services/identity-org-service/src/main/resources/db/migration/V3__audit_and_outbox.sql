-- Append-only audit log (FR-AUDIT-002, 004) and transactional outbox (FR-PLATFORM-003, 004).

CREATE TABLE audit_log (
    id              uuid PRIMARY KEY,
    occurred_at     timestamptz NOT NULL DEFAULT now(),
    organization_id uuid,
    actor_user_id   uuid,
    actor_roles     text[],
    actor_component varchar(50),
    client_ip       inet,
    user_agent      varchar(500),
    action          varchar(60) NOT NULL,
    entity_type     varchar(40),
    entity_id       uuid,
    outcome         varchar(7) NOT NULL CHECK (outcome IN ('SUCCESS', 'DENIED', 'FAILED')),
    before_values   jsonb,
    after_values    jsonb,
    correlation_id  varchar(64) NOT NULL,
    reason          varchar(500),
    service_name    varchar(50) NOT NULL,
    -- ADR 0013: only a sign-in with an unknown email has no tenant.
    CHECK (organization_id IS NOT NULL
        OR (action = 'SIGN_IN_FAILED' AND outcome = 'FAILED' AND actor_user_id IS NULL))
);
CREATE INDEX audit_log_time ON audit_log (organization_id, occurred_at, id);
CREATE INDEX audit_log_entity ON audit_log (organization_id, entity_type, entity_id, occurred_at);

CREATE FUNCTION reject_change() RETURNS trigger
    LANGUAGE plpgsql
AS $$
BEGIN
    RAISE EXCEPTION '% is append-only', TG_TABLE_NAME USING ERRCODE = 'restrict_violation';
END
$$;

CREATE TRIGGER audit_log_no_change BEFORE UPDATE OR DELETE ON audit_log
    FOR EACH ROW EXECUTE FUNCTION reject_change();
CREATE TRIGGER audit_log_no_truncate BEFORE TRUNCATE ON audit_log
    FOR EACH STATEMENT EXECUTE FUNCTION reject_change();

CREATE TABLE outbox_event (
    id              uuid PRIMARY KEY,
    organization_id uuid NOT NULL,
    aggregate_type  varchar(40) NOT NULL,
    aggregate_id    uuid NOT NULL,
    event_type      varchar(60) NOT NULL,
    event_version   integer NOT NULL CHECK (event_version > 0),
    payload         jsonb NOT NULL,
    correlation_id  varchar(64) NOT NULL,
    causation_id    varchar(64),
    occurred_at     timestamptz NOT NULL DEFAULT now(),
    attempts        integer NOT NULL DEFAULT 0,
    next_attempt_at timestamptz NOT NULL DEFAULT now(),
    sent_at         timestamptz
);
CREATE INDEX outbox_event_unsent ON outbox_event (next_attempt_at, occurred_at) WHERE sent_at IS NULL;

ALTER TABLE audit_log ENABLE ROW LEVEL SECURITY;
ALTER TABLE outbox_event ENABLE ROW LEVEL SECURITY;

CREATE POLICY tenant_read ON audit_log FOR SELECT USING (organization_id = current_org());
CREATE POLICY tenant_append ON audit_log FOR INSERT
    WITH CHECK (organization_id = current_org() OR organization_id IS NULL);
CREATE POLICY tenant ON outbox_event USING (organization_id = current_org());

-- No UPDATE on the outbox: the relay, added with Kafka, gets its own narrow access.
GRANT SELECT, INSERT ON audit_log, outbox_event TO identity_app;
