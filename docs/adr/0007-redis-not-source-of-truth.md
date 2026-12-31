# 0007. Redis is never a source of truth

Status: Accepted (SRS DEC-07)

## Decision

Redis is limited to rate limits and short-lived revocation data.

## Reason

Financial state and idempotency stay in PostgreSQL.
