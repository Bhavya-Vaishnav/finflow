# 0012. Password length limited to 72 bytes

Status: Accepted (D3, approved 31 December 2026)

## Decision

Passwords are at least 12 characters and at most 72 UTF-8 bytes.

## Reason

BCrypt reads only 72 bytes and patched Spring Security rejects longer input. Amends FR-IDENTITY-003.
