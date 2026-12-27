package org.zalando.logbook;

import jakarta.annotation.Nullable;
import lombok.AllArgsConstructor;
import lombok.With;
import lombok.experimental.Delegate;

import java.util.AbstractMap;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.function.BiFunction;

import static lombok.AccessLevel.PRIVATE;

@SuppressWarnings("deprecation") // needed because of @Delegate and @Deprecated
@AllArgsConstructor(access = PRIVATE)
final class DefaultHttpHeaders
        // gives us a meaningful equals, hashCode and toString
        extends AbstractMap<String, List<String>>
        implements UpdateHttpHeaders, ApplyHttpHeaders, DeleteHttpHeaders {

    static final HttpHeaders EMPTY = new DefaultHttpHeaders();

    @With
    private final TreeMap<String, List<String>> headers;

    private DefaultHttpHeaders() {
        this(new TreeMap<>(String.CASE_INSENSITIVE_ORDER));
    }

    @Delegate
    @SuppressWarnings("unused")
    private Map<String, List<String>> delegate() {
        return headers;
    }

    @Override
    public HttpHeaders update(
            final String name,
            final Collection<String> values) {

        final Builder builder = new Builder();
        builder.update(name, values);
        return builder.build();
    }

    @Override
    public HttpHeaders update(final Map<String, List<String>> headers) {
        final Builder builder = new Builder();
        headers.forEach(builder::update);
        return builder.build();
    }

    @Override
    public HttpHeaders apply(
            final Collection<String> names,
            final BiFunction<String, List<String>, Collection<String>> operator) {

        final Builder builder = new Builder();
        for (final String name : names) {
            builder.replace(name, operator.apply(name, get(name)));
        }
        return builder.build();
    }

    @Override
    public HttpHeaders apply(
            final BiFunction<String, List<String>, Collection<String>> operator) {

        final Builder builder = new Builder();
        headers.forEach((name, previous) ->
                builder.replace(name, operator.apply(name, previous)));
        return builder.build();
    }

    @Override
    public HttpHeaders delete(final Collection<String> names) {
        final Builder builder = new Builder();
        names.forEach(builder::delete);
        return builder.build();
    }

    /**
     * Applies any number of changes to a single copy of the headers, created only when something actually changes.
     */
    private final class Builder {

        private TreeMap<String, List<String>> updated = headers;

        void update(final String name, final Collection<String> values) {
            if (!Objects.equals(updated.get(name), values)) {
                ensureCopied();
                updated.put(name, immutableCopy(values));
            }
        }

        void delete(final String name) {
            if (updated.containsKey(name)) {
                ensureCopied();
                updated.remove(name);
            }
        }

        void replace(final String name, @Nullable final Collection<String> values) {
            if (values == null) {
                delete(name);
            } else {
                update(name, values);
            }
        }

        HttpHeaders build() {
            return withHeaders(updated);
        }

        private List<String> immutableCopy(final Collection<String> values) {
            // saves allocations for the most common case, a single value
            return values.size() == 1 ?
                    Collections.singletonList(values.iterator().next()) :
                    Collections.unmodifiableList(new ArrayList<>(values));
        }

        private void ensureCopied() {
            if (updated == headers) {
                updated = new TreeMap<>(headers);
            }
        }

    }

}
