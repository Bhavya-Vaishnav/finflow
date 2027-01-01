-- ADR 0014. Sign-in, token refresh and emailed links arrive before the tenant is known.
-- These functions run as their owner, so they see all rows, but return identifiers only.
-- The caller then sets app.org_id and reads the row under row-level security.

CREATE FUNCTION find_user_by_email(p_email text)
    RETURNS TABLE (organization_id uuid, user_id uuid)
    LANGUAGE sql STABLE SECURITY DEFINER SET search_path = pg_catalog, public, pg_temp
AS $$ SELECT u.organization_id, u.id FROM public.app_user u WHERE lower(u.email) = lower(p_email) $$;

CREATE FUNCTION find_user_by_refresh_token(p_token_hash bytea)
    RETURNS TABLE (organization_id uuid, user_id uuid)
    LANGUAGE sql STABLE SECURITY DEFINER SET search_path = pg_catalog, public, pg_temp
AS $$ SELECT t.organization_id, t.user_id FROM public.refresh_token t WHERE t.token_hash = p_token_hash $$;

CREATE FUNCTION find_user_by_one_time_token(p_token_hash bytea)
    RETURNS TABLE (organization_id uuid, user_id uuid)
    LANGUAGE sql STABLE SECURITY DEFINER SET search_path = pg_catalog, public, pg_temp
AS $$ SELECT t.organization_id, t.user_id FROM public.one_time_token t WHERE t.token_hash = p_token_hash $$;

REVOKE ALL ON FUNCTION find_user_by_email(text), find_user_by_refresh_token(bytea),
    find_user_by_one_time_token(bytea) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION find_user_by_email(text), find_user_by_refresh_token(bytea),
    find_user_by_one_time_token(bytea) TO identity_app;
