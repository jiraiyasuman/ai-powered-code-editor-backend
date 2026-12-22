package com.ai_powered_code_editor.enums;

import java.util.concurrent.ThreadLocalRandom;

public enum CachePolicy {
    STANDARD(60, 300, 30),
    STATUS(5, 20, 5),
    RESULTS(120, 600, 60);

    private final long softSeconds, hardSeconds, jitterSeconds;
    CachePolicy(long soft, long hard, long jitter) {
        softSeconds = soft; hardSeconds = hard; jitterSeconds = jitter;
    }
    public long softSeconds() {
        return softSeconds + ThreadLocalRandom.current().nextLong(jitterSeconds + 1);
    }
    public long hardSeconds() {
        return hardSeconds + ThreadLocalRandom.current().nextLong(jitterSeconds + 1);
    }
}
