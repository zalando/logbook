package org.zalando.logbook.autoconfigure;

import org.springframework.boot.autoconfigure.condition.ConditionMessage;
import org.springframework.boot.autoconfigure.condition.ConditionOutcome;
import org.springframework.boot.autoconfigure.condition.SpringBootCondition;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.context.annotation.ConditionContext;
import org.springframework.core.type.AnnotatedTypeMetadata;

final class ChunkingSinkCondition extends SpringBootCondition {

    private static final String PROPERTY = "logbook.write.chunk-size";

    @Override
    public ConditionOutcome getMatchOutcome(final ConditionContext context, final AnnotatedTypeMetadata metadata) {
        final int chunkSize = Binder.get(context.getEnvironment())
                .bind(PROPERTY, Integer.class)
                .orElse(0);

        final ConditionMessage message = ConditionMessage.forCondition("Logbook chunking sink")
                .because(PROPERTY + " is " + chunkSize);

        return chunkSize > 0 ? ConditionOutcome.match(message) : ConditionOutcome.noMatch(message);
    }

}
