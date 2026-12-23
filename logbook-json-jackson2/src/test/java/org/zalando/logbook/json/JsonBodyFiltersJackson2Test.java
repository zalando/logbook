package org.zalando.logbook.json;

import org.junit.jupiter.api.Test;
import org.zalando.logbook.BodyFilter;

import static java.util.Collections.singleton;
import static org.assertj.core.api.Assertions.assertThat;
import static org.zalando.logbook.json.JsonBodyFiltersJackson2.replaceJsonStringProperty;

class JsonBodyFiltersJackson2Test {

    private final String contentType = "application/json";

    @Test
    void shouldReturnSameBodyInstanceWhenNoPropertyMatches() {
        final BodyFilter unit = replaceJsonStringProperty(
                singleton("password"), "XXX");
        final String body = "{\"id\":\"1\", \"name\":\"Bob\"}";

        assertThat(unit.filter(contentType, body)).isSameAs(body);
    }

    @Test
    void shouldPreserveNonMatchingPropertiesAroundReplacements() {
        final BodyFilter unit = replaceJsonStringProperty(
                singleton("password"), "XXX");

        final String actual = unit.filter(contentType,
                "{\"a\":\"$1\", \"password\" : \"one\", \"b\":\"\\\\\", \"password\":\"two\", \"c\":\"3\"}");

        assertThat(actual).isEqualTo(
                "{\"a\":\"$1\", \"password\" : \"XXX\", \"b\":\"\\\\\", \"password\":\"XXX\", \"c\":\"3\"}");
    }
}
