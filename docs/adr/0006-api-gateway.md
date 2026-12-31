# 0006. Spring Cloud Gateway as edge component

Status: Accepted (SRS DEC-06)

## Decision

A separate gateway handles routing, JWT pre-validation, rate limits and correlation ids.

## Reason

One public entry point. It holds no business logic.
