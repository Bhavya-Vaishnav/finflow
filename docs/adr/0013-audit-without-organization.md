# 0013. Audit rows without an organization

Status: Accepted (D4, approved 31 December 2026)

## Decision

organization_id may be NULL only for sign-in attempts with an unknown email. Tenants cannot read those rows.

## Reason

No tenant exists for such an attempt. Amends FR-ORG-008.
