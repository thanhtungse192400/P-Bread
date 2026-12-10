package com.pbread.common.util;

import java.util.Locale;
import java.util.UUID;

public final class ReferenceCodeGenerator {

    private ReferenceCodeGenerator() {
    }

    public static String generate(String prefix) {
        UUID v7 = UuidV7Generator.nextId();
        String hex = v7.toString().replace("-", "").toUpperCase(Locale.ROOT);
        // First 10 chars (timestamp) + last 6 chars (random) -> 16 hex chars + prefix (<= 20 chars, VietQR safe)
        return prefix + hex.substring(2, 10) + hex.substring(26, 32);
    }
}
