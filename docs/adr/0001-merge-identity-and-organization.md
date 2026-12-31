# 0001. Merge identity and organization into one service

Status: Accepted (SRS DEC-01)

## Decision

One Identity & Organization Service with internal modules.

## Reason

Both own the tenant and user model; splitting them needs a distributed registration transaction.
