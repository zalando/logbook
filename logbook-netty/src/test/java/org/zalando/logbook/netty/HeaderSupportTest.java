package org.zalando.logbook.netty;

import io.netty.handler.codec.http.DefaultHttpHeaders;
import io.netty.handler.codec.http.HttpHeaders;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.entry;

class HeaderSupportTest {

    private final HeaderSupport unit = new HeaderSupport() {
    };

    @Test
    void shouldMergeHeadersCaseInsensitively() {
        final HttpHeaders headers = new DefaultHttpHeaders()
                .add("Prefer", "handling=strict")
                .add("Host", "localhost")
                .add("prefer", "respond-async");

        assertThat(unit.copyOf(headers)).containsExactly(
                entry("Host", List.of("localhost")),
                entry("Prefer", List.of("handling=strict", "respond-async")));
    }

}
