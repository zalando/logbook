package org.zalando.logbook.httpclient5;

import jakarta.annotation.Nullable;
import org.zalando.logbook.Logbook.ResponseProcessingStage;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

final class LogbookHttpExchange {

    private final AtomicBoolean requestClaimed = new AtomicBoolean();
    private final AtomicReference<ResponseProcessingStage> stage = new AtomicReference<>();

    boolean claimRequest() {
        return requestClaimed.compareAndSet(false, true);
    }

    void setStage(@Nullable final ResponseProcessingStage stage) {
        this.stage.set(stage);
    }

    @Nullable
    ResponseProcessingStage getStage() {
        return stage.get();
    }
}
