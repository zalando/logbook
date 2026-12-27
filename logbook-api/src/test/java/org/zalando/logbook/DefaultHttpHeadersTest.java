package org.zalando.logbook;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.zalando.logbook.DefaultHttpHeaders.EMPTY;

class DefaultHttpHeadersTest {

    private final List<String> lst1 = Arrays.asList("v1", "v2");
    private final List<String> lst2 = Arrays.asList("v3", "v4", "v5");
    private final List<String> lst3 = Arrays.asList("v6", "v7");
    private final HttpHeaders headers = EMPTY
            .update("UPPERCASE", lst1)
            .update("lowercase", lst2)
            .update("MixedCase", lst3);

    @Test
    void checkEmptyHeadersSize() {
        assertThat(EMPTY).hasSize(0);
    }

    @Test
    void checkUpdateHeadersWorksAndIsCaseInsensitive() {
        final List<String> lst4 = Arrays.asList("v8", "v9");
        final List<String> lst5 = Arrays.asList("v10", "v11");
        HttpHeaders newHeaders = headers
                .update("uppercase", lst4)
                .update("snake-case", lst5);


        Map<String, List<String>> expectedMap = new LinkedHashMap<>();
        // Entries must be inserted in the alphabetical order (case-insensitive)
        expectedMap.put("lowercase", lst2);
        expectedMap.put("MixedCase", lst3);
        expectedMap.put("snake-case", lst5);
        expectedMap.put("UPPERCASE", lst4);

        assertThat(newHeaders).containsExactlyEntriesOf(expectedMap);
    }

    @Test
    void checkUpdateHeadersIsImmutable() {
        List<String> lst = new ArrayList<>();
        lst.add("v1");
        lst.add("v2");

        HttpHeaders newHeaders = EMPTY.update("H1", lst);

        // Change list after the fact
        lst.add("v3");

        Map<String, List<String>> expectedMap = new LinkedHashMap<>();
        expectedMap.put("H1", Arrays.asList("v1", "v2"));

        assertThat(newHeaders).containsExactlyEntriesOf(expectedMap);
    }

    @Test
    void checkDeleteHeadersWorksAndIsCaseInsensitive() {
        HttpHeaders newHeaders = headers.delete(Arrays.asList("uppercase", "LOWERCASE"));

        Map<String, List<String>> expectedMap = new LinkedHashMap<>();
        expectedMap.put("MixedCase", lst3);

        assertThat(newHeaders).containsExactlyEntriesOf(expectedMap);
    }

    @Test
    void uselessOperationsPreserveOriginalInstance() {
        HttpHeaders newHeaders = headers
                .update("uppercase", lst1)
                .update("UPPERCASE", lst1)
                .delete("Non-Existent-Key");

        assertThat(newHeaders).isSameAs(headers);
    }

    @Test
    void bulkUpdateMergesNamesCaseInsensitively() {
        final Map<String, List<String>> update = new LinkedHashMap<>();
        update.put("New", lst1);
        update.put("NEW", lst2);
        update.put("uppercase", lst3);

        final HttpHeaders actual = headers.update(update);

        final Map<String, List<String>> expected = new LinkedHashMap<>();
        expected.put("lowercase", lst2);
        expected.put("MixedCase", lst3);
        expected.put("New", lst2);
        expected.put("UPPERCASE", lst3);

        assertThat(actual).containsExactlyEntriesOf(expected);
    }

    @Test
    void bulkOperationsDoNotModifyOriginal() {
        final Map<String, List<String>> before = new LinkedHashMap<>(headers);

        headers.update(Map.of("uppercase", lst3, "new", lst1));
        headers.apply((name, previous) -> lst1);
        headers.delete((name, previous) -> true);

        assertThat(headers).containsExactlyEntriesOf(before);
    }

    @Test
    void bulkUpdateCopiesValues() {
        final List<String> values = new ArrayList<>(lst1);
        final HttpHeaders actual = HttpHeaders.of(Map.of("H1", values));

        values.add("v3");

        assertThat(actual).containsEntry("H1", lst1);
    }

    @Test
    void updateCopiesSingleValue() {
        final List<String> values = new ArrayList<>(List.of("v1"));
        final HttpHeaders actual = HttpHeaders.of(Map.of("H1", values));

        values.set(0, "v2");

        assertThat(actual).containsEntry("H1", List.of("v1"));
        assertThatThrownBy(() -> actual.get("H1").add("v3"))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void uselessBulkOperationsPreserveOriginalInstance() {
        assertThat(headers.update(Map.of("uppercase", lst1, "lowercase", lst2))).isSameAs(headers);
        assertThat(headers.update(Map.of())).isSameAs(headers);
        assertThat(headers.apply(List.of("uppercase", "absent"), (name, previous) -> previous)).isSameAs(headers);
        assertThat(headers.delete((name, previous) -> false)).isSameAs(headers);
    }

}
