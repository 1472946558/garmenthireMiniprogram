package com.garment.recruit.post;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

/**
 * Category-aware post validity rules.
 *
 * Recruitment posts are permanent once approved. Every other category keeps
 * the existing 30-day validity period.
 */
public final class PostValidityPolicy {
    public static final String PERMANENT_CATEGORY = "RECRUIT";
    public static final int DEFAULT_VALID_DAYS = 30;

    private PostValidityPolicy() {
    }

    public static boolean isPermanent(String categoryCode) {
        return PERMANENT_CATEGORY.equalsIgnoreCase(categoryCode);
    }

    public static Timestamp expireAt(String categoryCode) {
        if (isPermanent(categoryCode)) return null;
        return Timestamp.from(Instant.now().plus(DEFAULT_VALID_DAYS, ChronoUnit.DAYS));
    }
}
