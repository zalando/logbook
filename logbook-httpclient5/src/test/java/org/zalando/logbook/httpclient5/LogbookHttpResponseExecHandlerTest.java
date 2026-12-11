package org.zalando.logbook.httpclient5;

import com.github.tomakehurst.wiremock.WireMockServer;
import jakarta.annotation.Nullable;
import org.apache.hc.client5.http.auth.AuthScope;
import org.apache.hc.client5.http.auth.UsernamePasswordCredentials;
import org.apache.hc.client5.http.classic.methods.HttpGet;
import org.apache.hc.client5.http.classic.methods.HttpPost;
import org.apache.hc.client5.http.impl.DefaultHttpRequestRetryStrategy;
import org.apache.hc.client5.http.impl.auth.BasicCredentialsProvider;
import org.apache.hc.client5.http.impl.classic.CloseableHttpClient;
import org.apache.hc.client5.http.impl.classic.HttpClientBuilder;
import org.apache.hc.client5.http.protocol.HttpClientContext;
import org.apache.hc.core5.http.ClassicHttpResponse;
import org.apache.hc.core5.http.HttpException;
import org.apache.hc.core5.http.ParseException;
import org.apache.hc.core5.http.io.entity.EntityUtils;
import org.apache.hc.core5.http.io.entity.StringEntity;
import org.apache.hc.core5.http.message.BasicHeader;
import org.apache.hc.core5.http.message.BasicHttpRequest;
import org.apache.hc.core5.util.TimeValue;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.zalando.logbook.Correlation;
import org.zalando.logbook.HttpLogWriter;
import org.zalando.logbook.Logbook;
import org.zalando.logbook.Precorrelation;
import org.zalando.logbook.core.DefaultHttpLogFormatter;
import org.zalando.logbook.core.DefaultSink;
import org.zalando.logbook.test.TestStrategy;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import java.util.zip.DeflaterOutputStream;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.stubbing.Scenario.STARTED;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.apache.hc.core5.http.ContentType.APPLICATION_JSON;
import static org.apache.hc.core5.http.ContentType.TEXT_PLAIN;
import static org.apache.hc.core5.http.HttpHeaders.AUTHORIZATION;
import static org.apache.hc.core5.http.HttpHeaders.CONTENT_TYPE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.zalando.logbook.httpclient5.RemoteResponseTest.compress;

class LogbookHttpResponseExecHandlerTest extends AbstractHttpTest {

    private final CloseableHttpClient client = clientBuilder(logbook).build();

    private static HttpClientBuilder clientBuilder(final Logbook logbook) {
        return HttpClientBuilder.create()
                .setDefaultHeaders(List.of(new BasicHeader("X-Default", "default-value")))
                .setUserAgent("logbook-test-agent")
                .addRequestInterceptorFirst((request, entity, context) -> request.addHeader("X-First", "first-value"))
                .addRequestInterceptorLast(new LogbookHttpRequestInterceptor(logbook))
                .addExecInterceptorFirst("Logbook", new LogbookHttpResponseExecHandler());
    }

    @AfterEach
    void stop() throws IOException {
        client.close();
    }

    @Override
    @SuppressWarnings("deprecation")
    protected ClassicHttpResponse sendAndReceive(final WireMockServer server, @Nullable final String body) throws IOException {
        if (body == null) {
            return client.execute(new HttpGet(server.baseUrl()));
        }

        final HttpPost post = new HttpPost(server.baseUrl());
        post.setEntity(new StringEntity(body));
        post.setHeader(CONTENT_TYPE, TEXT_PLAIN.toString());
        return client.execute(post);
    }

    @Test
    @SuppressWarnings("deprecation")
    void shouldLogTransportReadyRequest() throws IOException {
        server.stubFor(post("/headers").willReturn(aResponse().withStatus(204)));

        final HttpPost request = new HttpPost(server.baseUrl() + "/headers");
        request.setEntity(new StringEntity("payload", TEXT_PLAIN));

        try (ClassicHttpResponse ignored = client.execute(request)) {
            final ArgumentCaptor<String> message = ArgumentCaptor.forClass(String.class);
            verify(writer).write(any(Precorrelation.class), message.capture());

            assertThat(message.getValue())
                    .contains(
                            "X-Default: default-value",
                            "User-Agent: logbook-test-agent",
                            "X-First: first-value",
                            "Content-Length: 7",
                            "Host: localhost:",
                            "Accept-Encoding:");
        }
    }

    @Test
    @SuppressWarnings("deprecation")
    void shouldFilterDecodedResponseAndPreserveCallerBody() throws IOException, ParseException {
        final String body = "{\"secret\":\"sensitive\",\"message\":\"hello\"}";
        server.stubFor(get("/filtered").willReturn(aResponse()
                .withStatus(200)
                .withHeader(CONTENT_TYPE, APPLICATION_JSON.toString())
                .withHeader("Content-Encoding", "gzip")
                .withBody(compress(body.getBytes(UTF_8)))));

        final HttpLogWriter filteredWriter = mock(HttpLogWriter.class);
        when(filteredWriter.isActive()).thenReturn(true);
        final AtomicReference<String> bodySeenByFilter = new AtomicReference<>();
        final Logbook filteredLogbook = Logbook.builder()
                .strategy(new TestStrategy())
                .bodyFilter((contentType, value) -> {
                    bodySeenByFilter.set(value);
                    return value.replace("sensitive", "XXX");
                })
                .sink(new DefaultSink(new DefaultHttpLogFormatter(), filteredWriter))
                .build();

        try (CloseableHttpClient filteredClient = clientBuilder(filteredLogbook).build();
             ClassicHttpResponse response = filteredClient.execute(new HttpGet(server.baseUrl() + "/filtered"))) {
            assertThat(EntityUtils.toString(response.getEntity())).isEqualTo(body);
        }

        assertThat(bodySeenByFilter).hasValue(body);
        final ArgumentCaptor<String> message = ArgumentCaptor.forClass(String.class);
        verify(filteredWriter).write(any(Correlation.class), message.capture());
        assertThat(message.getValue())
                .contains(
                        "Content-Encoding: gzip",
                        "\"secret\":\"XXX\"",
                        "\"message\":\"hello\"")
                .doesNotContain("sensitive");
    }

    @Test
    @SuppressWarnings("deprecation")
    void shouldRelyOnApacheContentDecompression() throws IOException {
        final String body = "Content compression is disabled";
        final byte[] compressed = compress(body.getBytes(UTF_8));
        server.stubFor(get("/compressed").willReturn(aResponse()
                .withStatus(200)
                .withHeader(CONTENT_TYPE, TEXT_PLAIN.toString())
                .withHeader("Content-Encoding", "gzip")
                .withBody(compressed)));

        try (CloseableHttpClient rawClient = clientBuilder(logbook).disableContentCompression().build();
             ClassicHttpResponse response = rawClient.execute(new HttpGet(server.baseUrl() + "/compressed"))) {
            assertThat(EntityUtils.toByteArray(response.getEntity())).isEqualTo(compressed);
        }

        final ArgumentCaptor<String> message = ArgumentCaptor.forClass(String.class);
        verify(writer).write(any(Correlation.class), message.capture());
        assertThat(message.getValue())
                .contains("Content-Encoding: gzip")
                .doesNotContain(body);
    }

    @Test
    @SuppressWarnings("deprecation")
    void shouldUseApacheDeflateDecoder() throws IOException, ParseException {
        final String body = "Hello, deflated world!";
        server.stubFor(get("/deflate").willReturn(aResponse()
                .withStatus(200)
                .withHeader(CONTENT_TYPE, TEXT_PLAIN.toString())
                .withHeader("Content-Encoding", "deflate")
                .withBody(deflate(body))));

        try (ClassicHttpResponse response = client.execute(new HttpGet(server.baseUrl() + "/deflate"))) {
            assertThat(EntityUtils.toString(response.getEntity())).isEqualTo(body);
        }

        final ArgumentCaptor<String> message = ArgumentCaptor.forClass(String.class);
        verify(writer).write(any(Correlation.class), message.capture());
        assertThat(message.getValue()).contains(body);
    }

    @Test
    @SuppressWarnings("deprecation")
    void shouldLogOneLogicalPairAcrossRedirects() throws IOException, ParseException {
        server.stubFor(get("/redirect").willReturn(aResponse()
                .withStatus(302)
                .withHeader("Location", "/target")));
        server.stubFor(get("/target").willReturn(aResponse()
                .withStatus(200)
                .withBody("redirected")));

        try (ClassicHttpResponse response = client.execute(new HttpGet(server.baseUrl() + "/redirect"))) {
            assertThat(response.getCode()).isEqualTo(200);
            assertThat(EntityUtils.toString(response.getEntity())).isEqualTo("redirected");
        }

        assertSingleLogicalPair("/redirect", "HTTP/1.1 200 OK");
    }

    @Test
    @SuppressWarnings("deprecation")
    void shouldLogOneLogicalPairAcrossRetries() throws IOException, ParseException {
        final String scenario = "retry-once";
        server.stubFor(get("/retry")
                .inScenario(scenario)
                .whenScenarioStateIs(STARTED)
                .willSetStateTo("retried")
                .willReturn(aResponse().withStatus(503)));
        server.stubFor(get("/retry")
                .inScenario(scenario)
                .whenScenarioStateIs("retried")
                .willReturn(aResponse().withStatus(200).withBody("retried")));

        try (CloseableHttpClient retryingClient = clientBuilder(logbook)
                .setRetryStrategy(new DefaultHttpRequestRetryStrategy(1, TimeValue.ZERO_MILLISECONDS))
                .build();
             ClassicHttpResponse response = retryingClient.execute(new HttpGet(server.baseUrl() + "/retry"))) {
            assertThat(response.getCode()).isEqualTo(200);
            assertThat(EntityUtils.toString(response.getEntity())).isEqualTo("retried");
        }

        assertSingleLogicalPair("/retry", "HTTP/1.1 200 OK");
    }

    @Test
    @SuppressWarnings("deprecation")
    void shouldLogOneLogicalPairAcrossAuthenticationChallenge() throws IOException, ParseException {
        server.stubFor(get("/authenticated")
                .withHeader(AUTHORIZATION, equalTo("Basic dXNlcjpwYXNzd29yZA=="))
                .atPriority(1)
                .willReturn(aResponse().withStatus(200).withBody("authenticated")));
        server.stubFor(get("/authenticated")
                .atPriority(10)
                .willReturn(aResponse()
                        .withStatus(401)
                        .withHeader("WWW-Authenticate", "Basic realm=\"test\"")));

        final BasicCredentialsProvider credentials = new BasicCredentialsProvider();
        credentials.setCredentials(
                new AuthScope("localhost", server.port()),
                new UsernamePasswordCredentials("user", "password".toCharArray()));

        try (CloseableHttpClient authenticatedClient = clientBuilder(logbook)
                .setDefaultCredentialsProvider(credentials)
                .build();
             ClassicHttpResponse response = authenticatedClient.execute(new HttpGet(server.baseUrl() + "/authenticated"))) {
            assertThat(response.getCode()).isEqualTo(200);
            assertThat(EntityUtils.toString(response.getEntity())).isEqualTo("authenticated");
        }

        assertSingleLogicalPair("/authenticated", "HTTP/1.1 200 OK");
    }

    @Test
    @SuppressWarnings("deprecation")
    void shouldCleanExchangeStateWhenContextIsReused() throws IOException {
        server.stubFor(get("/context").willReturn(aResponse().withStatus(204)));
        final HttpClientContext context = HttpClientContext.create();

        try (ClassicHttpResponse ignored = client.execute(new HttpGet(server.baseUrl() + "/context"), context)) {
            assertThat(context.getAttribute(Attributes.EXCHANGE)).isNull();
        }
        try (ClassicHttpResponse ignored = client.execute(new HttpGet(server.baseUrl() + "/context"), context)) {
            assertThat(context.getAttribute(Attributes.EXCHANGE)).isNull();
        }

        verify(writer, times(2)).write(any(Precorrelation.class), any());
        verify(writer, times(2)).write(any(Correlation.class), any());
    }

    @Test
    @SuppressWarnings("deprecation")
    void shouldRestorePreexistingContextState() throws IOException {
        server.stubFor(get("/context").willReturn(aResponse().withStatus(204)));
        final HttpClientContext context = HttpClientContext.create();
        final Object previousExchange = new Object();
        final Logbook.ResponseProcessingStage previousStage = mock(Logbook.ResponseProcessingStage.class);
        context.setAttribute(Attributes.EXCHANGE, previousExchange);
        context.setAttribute(Attributes.STAGE, previousStage);

        try (ClassicHttpResponse ignored = client.execute(new HttpGet(server.baseUrl() + "/context"), context)) {
            assertThat(context.getAttribute(Attributes.EXCHANGE)).isSameAs(previousExchange);
            assertThat(context.getAttribute(Attributes.STAGE)).isSameAs(previousStage);
        }
    }

    @Test
    @SuppressWarnings("deprecation")
    void shouldCleanExchangeStateWhenExecutionFails() throws IOException {
        final HttpClientContext context = HttpClientContext.create();
        server.stubFor(get("/unreachable-main").willReturn(aResponse().withStatus(204)));

        try (CloseableHttpClient failingClient = clientBuilder(logbook)
                .addExecInterceptorLast("Failure", (request, scope, chain) -> {
                    throw new IOException("Failure before MainClientExec");
                })
                .build()) {
            assertThatThrownBy(() -> failingClient.execute(
                    new HttpGet(server.baseUrl() + "/unreachable-main"), context))
                    .isInstanceOf(IOException.class);
        }

        assertThat(context.getAttribute(Attributes.EXCHANGE)).isNull();
        assertThat(context.getAttribute(Attributes.STAGE)).isNull();
        verify(writer, never()).write(any(Precorrelation.class), any());
        verify(writer, never()).write(any(Correlation.class), any());
    }

    @Test
    @SuppressWarnings("deprecation")
    void shouldCleanExchangeStateWhenRequestLoggingFails() throws IOException {
        server.stubFor(get("/request-log-failure").willReturn(aResponse().withStatus(204)));
        final HttpLogWriter failingWriter = mock(HttpLogWriter.class);
        when(failingWriter.isActive()).thenReturn(true);
        doThrow(new IOException("Request log failure"))
                .when(failingWriter).write(any(Precorrelation.class), any());

        final HttpClientContext context = HttpClientContext.create();
        try (CloseableHttpClient failingClient = clientBuilder(logbook(failingWriter)).build();
             ClassicHttpResponse response = failingClient.execute(
                     new HttpGet(server.baseUrl() + "/request-log-failure"), context)) {
            assertThat(response.getCode()).isEqualTo(204);
        }

        assertThat(context.getAttribute(Attributes.EXCHANGE)).isNull();
        assertThat(context.getAttribute(Attributes.STAGE)).isNull();
        verify(failingWriter, never()).write(any(Correlation.class), any());
    }

    @Test
    @SuppressWarnings("deprecation")
    void shouldCleanExchangeStateWhenResponseLoggingFails() throws IOException {
        server.stubFor(get("/response-log-failure").willReturn(aResponse().withStatus(204)));
        final HttpLogWriter failingWriter = mock(HttpLogWriter.class);
        when(failingWriter.isActive()).thenReturn(true);
        doThrow(new IOException("Response log failure"))
                .when(failingWriter).write(any(Correlation.class), any());

        final HttpClientContext context = HttpClientContext.create();
        try (CloseableHttpClient failingClient = clientBuilder(logbook(failingWriter)).build();
             ClassicHttpResponse response = failingClient.execute(
                     new HttpGet(server.baseUrl() + "/response-log-failure"), context)) {
            assertThat(response.getCode()).isEqualTo(204);
        }

        assertThat(context.getAttribute(Attributes.EXCHANGE)).isNull();
        assertThat(context.getAttribute(Attributes.STAGE)).isNull();
    }

    @Test
    void shouldFallbackToStageAttributeWhenExchangeAttributeHasUnexpectedType() throws HttpException, IOException {
        final LogbookHttpRequestInterceptor interceptor = new LogbookHttpRequestInterceptor(logbook);
        final HttpClientContext context = HttpClientContext.create();
        context.setAttribute(Attributes.EXCHANGE, "not-an-exchange");

        final BasicHttpRequest request = new BasicHttpRequest("GET", "http://localhost/test");
        interceptor.process(request, null, context);

        assertThat(context.getAttribute(Attributes.STAGE)).isInstanceOf(Logbook.ResponseProcessingStage.class);
        verify(writer).write(any(Precorrelation.class), any());
    }

    private void assertSingleLogicalPair(final String requestTarget, final String responseStatus) throws IOException {
        final ArgumentCaptor<Precorrelation> precorrelation = ArgumentCaptor.forClass(Precorrelation.class);
        final ArgumentCaptor<Correlation> correlation = ArgumentCaptor.forClass(Correlation.class);
        final ArgumentCaptor<String> request = ArgumentCaptor.forClass(String.class);
        final ArgumentCaptor<String> response = ArgumentCaptor.forClass(String.class);

        verify(writer).write(precorrelation.capture(), request.capture());
        verify(writer).write(correlation.capture(), response.capture());

        assertThat(precorrelation.getValue().getId()).isEqualTo(correlation.getValue().getId());
        assertThat(request.getValue()).contains(requestTarget);
        assertThat(response.getValue()).contains(responseStatus);
    }

    private static byte[] deflate(final String value) throws IOException {
        final ByteArrayOutputStream output = new ByteArrayOutputStream();
        try (DeflaterOutputStream deflater = new DeflaterOutputStream(output)) {
            deflater.write(value.getBytes(StandardCharsets.UTF_8));
        }
        return output.toByteArray();
    }

    private static Logbook logbook(final HttpLogWriter writer) {
        return Logbook.builder()
                .strategy(new TestStrategy())
                .sink(new DefaultSink(new DefaultHttpLogFormatter(), writer))
                .build();
    }
}
