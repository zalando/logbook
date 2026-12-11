package org.zalando.logbook.httpclient5;

import jakarta.annotation.Nullable;
import lombok.extern.slf4j.Slf4j;
import org.apache.hc.client5.http.classic.ExecChain;
import org.apache.hc.client5.http.classic.ExecChainHandler;
import org.apache.hc.client5.http.protocol.HttpClientContext;
import org.apache.hc.core5.http.ClassicHttpRequest;
import org.apache.hc.core5.http.ClassicHttpResponse;
import org.apache.hc.core5.http.HttpException;
import org.apiguardian.api.API;
import org.zalando.logbook.Logbook.ResponseProcessingStage;

import java.io.IOException;

import static org.apiguardian.api.API.Status.EXPERIMENTAL;

/**
 * Logs one logical request/response pair around the classic request execution chain.
 * <p>
 * Register this handler first in the execution chain and pair it with a
 * {@link LogbookHttpRequestInterceptor} registered last in the protocol interceptor chain.
 * The request interceptor captures the first transport-ready request, while this handler
 * logs the final response after Apache HttpClient completes redirect, retry, and authentication
 * handling and, when content compression is enabled, response decompression.
 * <p>
 * Request processing runs after connection establishment. Failures that occur before the
 * protocol interceptor is invoked do not produce a request log, and connection setup time
 * is not included in the Logbook correlation duration. This handler and
 * {@link LogbookHttpResponseInterceptor} are alternative response integrations and should
 * not be registered on the same client.
 *
 * @see LogbookHttpRequestInterceptor
 * @see LogbookHttpExecHandler
 */
@API(status = EXPERIMENTAL)
@Slf4j
public final class LogbookHttpResponseExecHandler implements ExecChainHandler {

    /**
     * Creates a response execution handler coordinated through the request context.
     */
    public LogbookHttpResponseExecHandler() {
    }

    @Override
    public ClassicHttpResponse execute(
            final ClassicHttpRequest request,
            final ExecChain.Scope scope,
            final ExecChain execChain) throws IOException, HttpException {
        final HttpClientContext context = scope.clientContext;
        final LogbookHttpExchange exchange = new LogbookHttpExchange();
        final Object previousExchange = context.setAttribute(Attributes.EXCHANGE, exchange);
        final Object previousStage = context.removeAttribute(Attributes.STAGE);

        try {
            final ClassicHttpResponse response = execChain.proceed(request, scope);
            logResponse(exchange.getStage(), response);
            return response;
        } finally {
            restore(context, Attributes.STAGE, previousStage);
            restore(context, Attributes.EXCHANGE, previousExchange);
        }
    }

    private static void logResponse(
            @Nullable final ResponseProcessingStage stage,
            final ClassicHttpResponse response) {
        if (stage == null) {
            log.warn("Unable to log response: ResponseProcessingStage is null. Will skip the response logging step.");
            return;
        }

        try {
            stage.process(new RemoteResponse(response)).write();
        } catch (Exception e) {
            log.warn("Unable to log response. Will skip the response logging step.", e);
        }
    }

    private static void restore(
            final HttpClientContext context,
            final String attribute,
            @Nullable final Object previous) {
        if (previous == null) {
            context.removeAttribute(attribute);
        } else {
            context.setAttribute(attribute, previous);
        }
    }
}
