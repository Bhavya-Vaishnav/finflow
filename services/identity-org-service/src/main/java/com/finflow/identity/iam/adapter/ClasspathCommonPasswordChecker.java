package com.finflow.identity.iam.adapter;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

import com.finflow.identity.iam.service.CommonPasswordChecker;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * Checks passwords against /security/common-passwords.txt when bundled on the classpath.
 * If absent, logs an explicit warning rather than claiming FR-IDENTITY-003 is satisfied.
 */
@Slf4j
@Component
public class ClasspathCommonPasswordChecker implements CommonPasswordChecker {

    public static final String RESOURCE_PATH = "/security/common-passwords.txt";

    private final Set<String> commonPasswords;

    public ClasspathCommonPasswordChecker() {
        this(loadFromClasspath(RESOURCE_PATH));
    }

    ClasspathCommonPasswordChecker(Set<String> commonPasswords) {
        this.commonPasswords = Collections.unmodifiableSet(commonPasswords);
    }

    @Override
    public boolean isCommon(String password) {
        if (password == null || commonPasswords.isEmpty()) {
            return false;
        }
        return commonPasswords.contains(password.toLowerCase(Locale.ROOT));
    }

    private static Set<String> loadFromClasspath(String resourcePath) {
        try (InputStream stream = ClasspathCommonPasswordChecker.class.getResourceAsStream(resourcePath)) {
            if (stream == null) {
                log.warn("Common-password dictionary {} is not bundled; FR-IDENTITY-003 common-password check is inactive",
                        resourcePath);
                return Set.of();
            }
            Set<String> loaded = new HashSet<>();
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    String trimmed = line.trim();
                    if (!trimmed.isEmpty() && !trimmed.startsWith("#")) {
                        loaded.add(trimmed.toLowerCase(Locale.ROOT));
                    }
                }
            }
            if (loaded.size() < 10_000) {
                log.warn("Common-password dictionary {} loaded {} entries (SRS FR-IDENTITY-003 requires >= 10,000)",
                        resourcePath, loaded.size());
            } else {
                log.info("Loaded {} entries from common-password dictionary {}", loaded.size(), resourcePath);
            }
            return loaded;
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to read common-password dictionary " + resourcePath, ex);
        }
    }
}
