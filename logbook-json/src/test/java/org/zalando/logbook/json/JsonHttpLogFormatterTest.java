package org.zalando.logbook.json;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.zalando.logbook.HttpLogFormatter;
import org.zalando.logbook.HttpRequest;
import org.zalando.logbook.test.MockHttpRequest;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.JsonNodeType;

import java.io.IOException;
import java.util.List;

import static java.time.Clock.systemUTC;
import static org.assertj.core.api.Assertions.assertThat;

final class JsonHttpLogFormatterTest {

    private final JsonMapper mapper = new JsonMapper();

    static List<HttpLogFormatter> validatingUnits() {
        return List.of(
                new JsonHttpLogFormatter(new JsonMapper(), true),
                new FastJsonHttpLogFormatter(new JsonMapper(), true)
        );
    }

    @ParameterizedTest
    @MethodSource("validatingUnits")
    void shouldNotEmbedMultipleJsonValuesRequestBodyWhenValidationEnabled(final HttpLogFormatter unit) throws IOException {
        final HttpRequest request = MockHttpRequest.create()
                .withContentType("application/json")
                .withBodyAsString("{\"a\":1}{\"b\":2}");

        final String json = unit.format(new FastJsonHttpLogFormatterTest.SimplePrecorrelation("", systemUTC()), request);

        final JsonNode body = mapper.readTree(json).get("body");
        assertThat(body.getNodeType()).isEqualTo(JsonNodeType.STRING);
        assertThat(body.asString()).isEqualTo("{\"a\":1}{\"b\":2}");
    }

    @ParameterizedTest
    @MethodSource("validatingUnits")
    void shouldEmbedValidJsonRequestBodyWhenValidationEnabled(final HttpLogFormatter unit) throws IOException {
        final HttpRequest request = MockHttpRequest.create()
                .withContentType("application/json")
                .withBodyAsString("{\"a\":1}");

        final String json = unit.format(new FastJsonHttpLogFormatterTest.SimplePrecorrelation("", systemUTC()), request);

        final JsonNode body = mapper.readTree(json).get("body");
        assertThat(body.getNodeType()).isEqualTo(JsonNodeType.OBJECT);
        assertThat(body.get("a").asInt()).isEqualTo(1);
    }
}
