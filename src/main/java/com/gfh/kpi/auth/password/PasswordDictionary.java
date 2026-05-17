package com.gfh.kpi.auth.password;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Set;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

/** In-memory set of the ~10k most common passwords, loaded once at startup. */
@Component
public class PasswordDictionary {

    private final Set<String> blacklist;

    public PasswordDictionary() {
        this("security/top-10000-passwords.txt");
    }

    PasswordDictionary(String classpathLocation) {
        this.blacklist = load(classpathLocation);
    }

    /** True if the password is among the common-password blacklist (case-insensitive). */
    public boolean isCommon(String password) {
        return password != null && blacklist.contains(password.toLowerCase());
    }

    public int size() {
        return blacklist.size();
    }

    private static Set<String> load(String location) {
        Set<String> set = new HashSet<>(16384);
        ClassPathResource resource = new ClassPathResource(location);
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(resource.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                String trimmed = line.trim().toLowerCase();
                if (!trimmed.isEmpty()) {
                    set.add(trimmed);
                }
            }
        } catch (IOException ex) {
            throw new UncheckedIOException("Cannot load password dictionary: " + location, ex);
        }
        return set;
    }
}
