# 0014. Finding the tenant before sign-in

Status: Proposed (approve by merging)

## Decision

Three `SECURITY DEFINER` functions map an email address, refresh token hash or one-time token hash
to an organization id and user id. They return nothing else, and only `identity_app` may call them.
The service then sets `app.org_id` and reads under row-level security.

## Reason

Sign-in, refresh and emailed links arrive without a token, so the tenant is unknown (FR-ORG-007).

## Rejected

- No row-level security on users and tokens: one missing filter would expose every tenant.
- A second datasource with `BYPASSRLS`: gives application code unrestricted reads.

## Consequence

Do not add `FORCE ROW LEVEL SECURITY` to these tables: the functions would stop returning rows.
