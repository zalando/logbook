package org.zalando.logbook.json;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.google.common.io.Resources;
import com.jayway.jsonpath.Configuration;
import com.jayway.jsonpath.Configuration.Defaults;
import com.jayway.jsonpath.Option;
import com.jayway.jsonpath.spi.json.JacksonJsonProvider;
import com.jayway.jsonpath.spi.json.JsonProvider;
import com.jayway.jsonpath.spi.mapper.JacksonMappingProvider;
import com.jayway.jsonpath.spi.mapper.MappingProvider;
import lombok.SneakyThrows;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.zalando.logbook.BodyFilter;

import java.io.IOException;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

import static ch.qos.logback.classic.Level.TRACE;
import static com.google.common.io.Resources.getResource;
import static com.jayway.jsonassert.JsonAssert.with;
import static java.nio.charset.StandardCharsets.UTF_8;
import static java.util.Objects.requireNonNull;
import static java.util.regex.Pattern.compile;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.zalando.logbook.json.JsonBodyFiltersJackson2.accessToken;
import static org.zalando.logbook.json.JsonPathBodyFiltersJackson2.jsonPath;

class JsonPathBodyFiltersJackson2Test {

    private final String type = "application/json";
    private final String student;

    @SneakyThrows
    JsonPathBodyFiltersJackson2Test() {
        this.student = Resources.toString(getResource("student.json"), UTF_8);
    }

    @BeforeAll
    static void beforeAll() {
        Configuration.setDefaults(new Defaults() {

            @Override
            public Set<Option> options() {
                return EnumSet.noneOf(Option.class);
            }

            @Override
            public MappingProvider mappingProvider() {
                return new JacksonMappingProvider();
            }

            @Override
            public JsonProvider jsonProvider() {
                return new JacksonJsonProvider();
            }
        });
    }

    @Test
    void deletesNumberAndString() {
        final BodyFilter unit = jsonPath("$.id").delete()
                .tryMerge(jsonPath("$.name").delete());

        with(requireNonNull(unit).filter(type, student))
                .assertNotDefined("id")
                .assertNotDefined("name");
    }

    @Test
    void deletesArray() {
        final BodyFilter unit = jsonPath("$.friends").delete();

        with(unit.filter(type, student))
                .assertNotDefined("friends");
    }

    @Test
    void deletesObject() {
        final BodyFilter unit = jsonPath("$.grades").delete();

        with(unit.filter(type, student))
                .assertNotDefined("grades");
    }

    @Test
    void replacesArrayWithString() {
        final BodyFilter unit = jsonPath("$.friends").replace("XXX");

        with(unit.filter(type, student))
                .assertEquals("friends", "XXX");
    }

    @Test
    void replacesNumberWithString() {
        final BodyFilter unit = jsonPath("$.id").replace("XXX");

        with(unit.filter(type, student))
                .assertEquals("id", "XXX");
    }

    @Test
    void replacesArrayWithNumber() {
        final BodyFilter unit = jsonPath("$.friends").replace(0.0);

        with(unit.filter(type, student))
                .assertEquals("friends", 0.0);
    }

    @Test
    void replacesNumberWithNumbers() {
        final BodyFilter unit = jsonPath("$.grades.English").replace(1.0);

        with(unit.filter(type, student))
                .assertEquals("grades.English", 1.0);
    }

    @Test
    void replacesArrayWithBoolean() {
        final BodyFilter unit = jsonPath("$.friends").replace(false);

        with(unit.filter(type, student))
                .assertEquals("friends", false);
    }

    @Test
    void replacesNumberWithBoolean() {
        final BodyFilter unit = jsonPath("$.id").replace(true);

        with(unit.filter(type, student))
                .assertEquals("id", true);
    }

    @Test
    void replacesStringDynamically() {
        final BodyFilter unit = jsonPath("$.name").replace(compile("^(\\w).+"), "$1.");

        with(unit.filter(type, student))
                .assertEquals("name", "A.");
    }

    @Test
    void replacesArrayDynamically() {
        final BodyFilter unit = jsonPath("$.friends.*.name").replace(compile("^(\\w).+"), "$1.");

        with(unit.filter(type, student))
                .assertEquals("friends[0].name", "B.")
                .assertEquals("friends[1].name", "C.");
    }

    @Test
    void fallsBackTorReplaceArrayAsString() {
        final BodyFilter unit = jsonPath("$.friends").replace(compile("([A-Z])[a-z]+"), "$1.");

        with(unit.filter(type, student))
                .assertEquals("friends", "[{\"id\":2,\"name\":\"B.\"},{\"id\":3,\"name\":\"C.\"}]");
    }

    @Test
    void replacesObjectDynamically() {
        final BodyFilter unit = jsonPath("$.grades.*").replace("XXX");

        with(unit.filter(type, student))
                .assertEquals("grades.Math", "XXX")
                .assertEquals("grades.English", "XXX")
                .assertEquals("grades.Science", "XXX")
                .assertEquals("grades.PE", "XXX");
    }

    @Test
    void replacesValuesDynamically() {
        final BodyFilter unit = jsonPath("$.name").replace(String::toUpperCase);

        with(unit.filter(type, student))
                .assertEquals("name", "ALICE");
    }

    @Test
    void replacesValuesDynamicallyWithNullValue() {
        final BodyFilter unit = jsonPath("$.nickname").replace(String::toUpperCase);

        with(unit.filter(type, student))
                .assertEquals("nickname", null);
    }

    @Test
    void replacesValueWithNullWhenReplacementFunctionReturnsNull() {
        final Map<String, String> aliases = Map.of();
        final BodyFilter unit = jsonPath("$.secret").replace(aliases::get);

        final String actual = unit.filter(type, "{\"secret\":\"top-secret\",\"other\":1}");

        assertThat(actual).isEqualTo("{\"secret\":null,\"other\":1}");
    }

    @Test
    void replacesRemainingArrayValuesWhenReplacementFunctionReturnsNullForOne() {
        final Map<String, String> aliases = Map.of("a", "MASKED", "c", "MASKED");
        final BodyFilter unit = jsonPath("$.tokens.*").replace(aliases::get);

        final String actual = unit.filter(type, "{\"tokens\":[\"a\",\"b\",\"c\"]}");

        assertThat(actual).isEqualTo("{\"tokens\":[\"MASKED\",null,\"MASKED\"]}");
    }

    @Test
    void replacesValuesWhenMergedReplacementFunctionReturnsNull() {
        final Map<String, String> aliases = Map.of("a", "MASKED");
        final BodyFilter tokens = jsonPath("$.tokens.*").replace(aliases::get);
        final BodyFilter password = jsonPath("$.password").replace("XXX");
        final BodyFilter unit = BodyFilter.merge(tokens, password);

        final String actual = unit.filter(type, "{\"password\":\"p@ss\",\"tokens\":[\"a\",\"b\"]}");

        assertThat(actual).isEqualTo("{\"password\":\"XXX\",\"tokens\":[\"MASKED\",null]}");
    }

    @Test
    void replacesArrayValuesDynamically() {
        final BodyFilter unit = jsonPath("$.friends.*.name").replace(String::toUpperCase);

        with(unit.filter(type, student))
                .assertEquals("friends[0].name", "BOB")
                .assertEquals("friends[1].name", "CHARLIE");
    }

    @Test
    void fallsBackTorReplaceObjectAsString() {
        final BodyFilter unit = jsonPath("$.grades").replace(compile("(\\d+)\\.\\d+"), "$1.X");

        with(unit.filter(type, student))
                .assertEquals("grades", "{\"Math\":1.X,\"English\":2.X,\"Science\":1.X,\"PE\":4.X}");
    }

    @Test
    void leavesNonMatchingNumberInPlace() {
        final BodyFilter unit = jsonPath("$.id").replace(compile("\\s+"), "XXX");

        with(unit.filter(type, student))
                .assertEquals("id", 1);
    }

    @Test
    void leavesNonMatchingStringInPlace() {
        final BodyFilter unit = jsonPath("$.name").replace(compile("\\s+"), "XXX");

        with(unit.filter(type, student))
                .assertEquals("name", "Alice");
    }

    @Test
    void filtersJsonOnly() {
        final BodyFilter unit = jsonPath("$.test").replace("XXX");

        assertThat(unit.filter("application/xml", student))
                .isEqualTo(student);
    }

    @Test
    void mergesOnlyWithJsonPathBodyFilter() {
        final BodyFilter unit = jsonPath("$.test").replace("XXX");

        assertNull(unit.tryMerge(accessToken()));
    }

    @Test
    void doesNotFailOnMissingPath() {
        final BodyFilter unit = jsonPath("$.friends.missing").delete();

        with(unit.filter(type, student))
                .assertEquals("name", "Alice")
                .assertNotDefined("friends.missing");
    }

    @Test
    void replaceStringDoesNotFailOnMissingPath() {
        final BodyFilter unit = jsonPath("$.missing").replace("****");

        final String filtered = unit.filter(type, student);
        assertThat(filtered).isNotEqualTo(student);

        with(filtered)
                .assertEquals("name", "Alice")
                .assertNotDefined("missing");
    }

    @Test
    void replaceStringDoesNotFailOnMissingPathInMergedFilter() {
        final BodyFilter unit = BodyFilter.merge(
                jsonPath("$.name").replace("XXX"),
                jsonPath("$.missing").replace("****"));

        final ListAppender<ILoggingEvent> appender = attachTraceAppender(JsonPathBodyFiltersJackson2.class);
        try {
            with(requireNonNull(unit).filter(type, student))
                    .assertEquals("name", "XXX")
                    .assertEquals("id", 1)
                    .assertNotDefined("missing");

            assertThat(appender.list)
                    .extracting(ILoggingEvent::getFormattedMessage)
                    .noneMatch(message -> message.contains("ClassCastException"));
        } finally {
            detachAppender(JsonPathBodyFiltersJackson2.class, appender);
        }
    }

    @Test
    void replaceTypedValuesDoNotFailOnMissingPathInMergedFilter() {
        final BodyFilter unit = BodyFilter.merge(
                jsonPath("$.name").replace("XXX"),
                jsonPath("$.missingBool").replace(true));
        final BodyFilter merged = BodyFilter.merge(unit, jsonPath("$.missingNumber").replace(1.0));

        final ListAppender<ILoggingEvent> appender = attachTraceAppender(JsonPathBodyFiltersJackson2.class);
        try {
            with(requireNonNull(merged).filter(type, student))
                    .assertEquals("name", "XXX")
                    .assertNotDefined("missingBool")
                    .assertNotDefined("missingNumber");

            assertThat(appender.list)
                    .extracting(ILoggingEvent::getFormattedMessage)
                    .noneMatch(message -> message.contains("ClassCastException"));
        } finally {
            detachAppender(JsonPathBodyFiltersJackson2.class, appender);
        }
    }

    private static ListAppender<ILoggingEvent> attachTraceAppender(final Class<?> type) {
        final Logger logger = (Logger) LoggerFactory.getLogger(type);
        logger.setLevel(TRACE);
        final ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        return appender;
    }

    private static void detachAppender(final Class<?> type, final ListAppender<ILoggingEvent> appender) {
        final Logger logger = (Logger) LoggerFactory.getLogger(type);
        logger.detachAppender(appender);
        appender.stop();
    }

    @Test
    void doesNotFailWhenBodyIsUnwrappedArray() throws IOException {
        String cars = Resources.toString(getResource("cars-unwrapped-array.json"), UTF_8);

        final BodyFilter unit = jsonPath("$.name").replace(String::toUpperCase);

        unit.filter(type, cars);
    }

    @Test
    void doesNotFailWhenBodyIsEmpty() {
        final BodyFilter unit = jsonPath("$.id").replace(compile("\\s+"), "XXX");

        String actual = unit.filter(type, "");

        assertThat(actual).isEmpty();
    }

    @Test
    void shouldReturnSameBodyWhenBodyIsInvalidJson() {
        String invalidBody = "{\"id\": 1, \"name\": \"Alice\",}";
        final BodyFilter unit = jsonPath("$.id").replace(compile("\\s+"), "XXX");

        String actual = unit.filter(type, invalidBody);

        assertThat(actual).isEqualTo(invalidBody);
    }

    @Test
    void shouldNotFailWhenThereAreNullNodes() {
        String invalidBody = "{\"name\":null}";
        final BodyFilter unit = jsonPath("$.name").replace(compile("\\s+"), "XXX");

        String actual = unit.filter(type, invalidBody);

        assertThat(actual).isEqualTo(invalidBody);
    }

    @Test
    void shouldNotFailWhenOneOfTheFiltersInCompositeThrowsException() {
        final BodyFilter nameFilter = jsonPath("$.name").replace("XXX");
        final BodyFilter nonExistingFieldFilter = jsonPath("$[0].thisFieldDoesntExist").delete();
        final BodyFilter anotherNonExistingFieldFilter = jsonPath("$.nonExistingArray[0].thisFieldDoesntExist").delete();
        final BodyFilter addressFilter = jsonPath("$.address").replace( "XXX");
        final BodyFilter unit = nameFilter
                .tryMerge(nonExistingFieldFilter)
                .tryMerge(anotherNonExistingFieldFilter)
                .tryMerge(addressFilter);

        with(requireNonNull(unit).filter(type, student))
                .assertEquals("$.name", "XXX")
                .assertEquals("$.address", "XXX");
    }
}
