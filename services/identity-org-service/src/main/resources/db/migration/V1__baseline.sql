-- Tenant of the current transaction, set with set_config('app.org_id', ?, true).
-- NULLIF matters: after a transaction-local set_config ends, the setting reads '' rather than NULL.
CREATE FUNCTION current_org() RETURNS uuid
    LANGUAGE sql STABLE
AS $$ SELECT NULLIF(current_setting('app.org_id', true), '')::uuid $$;
