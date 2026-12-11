package org.zalando.logbook.httpclient5;

import com.github.tomakehurst.wiremock.WireMockServer;
import org.apache.hc.client5.http.classic.methods.HttpGet;
import org.apache.hc.client5.http.classic.methods.HttpPost;
import org.apache.hc.client5.http.impl.classic.CloseableHttpClient;
import org.apache.hc.client5.http.impl.classic.HttpClientBuilder;
import org.apache.hc.core5.http.ClassicHttpResponse;
import org.apache.hc.core5.http.io.entity.StringEntity;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.zalando.logbook.Correlation;
import org.zalando.logbook.Precorrelation;

import jakarta.annotation.Nullable;
import java.io.IOException;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static org.apache.hc.core5.http.ContentType.TEXT_PLAIN;
import static org.apache.hc.core5.http.HttpHeaders.CONTENT_TYPE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

public final class LogbookHttpInterceptorsTest extends AbstractHttpTest {

    private final CloseableHttpClient client = HttpClientBuilder.create()
            .addRequestInterceptorLast(new LogbookHttpRequestInterceptor(logbook))
            .addResponseInterceptorLast(new LogbookHttpResponseInterceptor(true))
            .build();

    @AfterEach
    void stop() throws IOException {
        client.close();
    }

    @Override
    @SuppressWarnings("deprecation")
    protected ClassicHttpResponse sendAndReceive(final WireMockServer server, @Nullable final String body) throws IOException {
        if (body == null) {
            return client.execute(new HttpGet(server.baseUrl()));
        } else {
            final HttpPost post = new HttpPost(server.baseUrl());
            post.setEntity(new StringEntity(body));
            post.setHeader(CONTENT_TYPE, TEXT_PLAIN.toString());
            return client.execute(post);
        }
    }

    @Test
    @SuppressWarnings("deprecation")
    void shouldLogEachPhysicalRedirectExchange() throws IOException {
        server.stubFor(get("/redirect").willReturn(aResponse()
                .withStatus(302)
                .withHeader("Location", "/target")));
        server.stubFor(get("/target").willReturn(aResponse().withStatus(204)));

        try (ClassicHttpResponse response = client.execute(new HttpGet(server.baseUrl() + "/redirect"))) {
            assertThat(response.getCode()).isEqualTo(204);
        }

        verify(writer, times(2)).write(any(Precorrelation.class), any());
        verify(writer, times(2)).write(any(Correlation.class), any());
    }

}
