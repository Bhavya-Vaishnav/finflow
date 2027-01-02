package com.finflow.identity.iam.service;

public interface TokenGenerator {

    SecureToken generate();

    byte[] hash(String rawToken);
}
