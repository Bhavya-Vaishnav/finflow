# 0008. Kafka only between services

Status: Accepted (SRS DEC-08)

## Decision

Kafka carries identity and organization events. It is never used between Finance Core modules.

## Reason

Internal calls stay in-process and transactional. Publication uses a transactional outbox.
