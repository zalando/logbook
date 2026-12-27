package org.zalando.logbook;

import java.util.List;

interface UpdateHttpHeaders extends HttpHeaders {

    @Override
    default HttpHeaders update(
            final String name,
            final String... values) {

        return update(name, List.of(values));
    }

}
