package org.zalando.logbook.json;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonToken;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Internal utility for JSON body validation.
 * Used by JsonHttpLogFormatterJackson2 and FastJsonHttpLogFormatterJackson2.
 * Intentionally lightweight — uses streaming parser, no in-memory tree.
 */
final class JsonUtilJackson2 {

    private JsonUtilJackson2() {}

    /**
     * Fast check: looks at first and last non-whitespace character.
     */
    static boolean looksLikeJson(final String body) {
        if (body == null || body.isEmpty()) {
            return false;
        }
        final String trimmed = body.trim();
        if (trimmed.isEmpty()) {
            return false;
        }
        final char first = trimmed.charAt(0);
        final char last = trimmed.charAt(trimmed.length() - 1);

        // Valid JSON starts with: { [ " digit - t(rue) f(alse) n(ull)
        final boolean validStart = first == '{' || first == '['
                || first == '"'
                || (first >= '0' && first <= '9') || first == '-'
                || first == 't' || first == 'f' || first == 'n';

        // Valid JSON ends with: } ] " digit e(true/false) l(null) n
        final boolean validEnd = last == '}' || last == ']'
                || last == '"'
                || (last >= '0' && last <= '9')
                || last == 'e' || last == 'l' || last == 'n';

        return validStart && validEnd;
    }

    /**
     * Full streaming validation — only called if looksLikeJson() passes.
     * Validates that the body contains a single root JSON value without building an in-memory tree.
     */
    static boolean isValidJson(final String body, final ObjectMapper mapper) {
        try (JsonParser parser = mapper.createParser(body)) {
            if (parser.nextToken() == null) {
                return false;
            }
            // skipChildren() reads every nested token, so syntax errors throw
            parser.skipChildren();
            // a single root value must be followed by the end of input
            return parser.nextToken() == null;
        } catch (final Exception e) {
            return false;
        }
    }
}
