# 0005. No separate audit service

Status: Accepted (SRS DEC-05)

## Decision

Each service writes audit rows in its own transaction.

## Reason

Audit must commit with the change it records.
