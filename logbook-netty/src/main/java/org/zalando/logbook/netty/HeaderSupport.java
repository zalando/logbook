package org.zalando.logbook.netty;

import org.zalando.logbook.HttpHeaders;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.TreeMap;

interface HeaderSupport {

    default HttpHeaders copyOf(final Iterable<Entry<String, String>> entries) {
        final Map<String, List<String>> headers = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);

        for (final Entry<String, String> entry : entries) {
            headers.computeIfAbsent(entry.getKey(), name -> new ArrayList<>()).add(entry.getValue());
        }

        return HttpHeaders.of(headers);
    }

}
