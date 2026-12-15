package org.zalando.logbook.servlet;

import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.UnsupportedEncodingException;

import static java.nio.charset.StandardCharsets.ISO_8859_1;
import static java.nio.charset.StandardCharsets.UTF_16;
import static java.nio.charset.StandardCharsets.UTF_8;
import static java.util.Collections.emptyEnumeration;
import static java.util.Collections.enumeration;
import static java.util.Collections.singletonList;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class RemoteRequestTest {

    private final HttpServletRequest httpServletRequest = mock(HttpServletRequest.class);

    private RemoteRequest remoteRequest;

    @BeforeEach
    void setUp() {
        when(httpServletRequest.getHeaderNames()).thenReturn(emptyEnumeration());
        remoteRequest = new RemoteRequest(httpServletRequest, FormRequestMode.OFF);
    }

    @Test
    void shouldUseCharacterEncodingWhenContentTypeHasNoCharset() throws Exception {
        final RemoteRequest unit = requestWith("text/plain", "UTF-8");
        when(httpServletRequest.getInputStream()).thenReturn(
                new ServletInputStreamAdapter(new ByteArrayInputStream("café".getBytes(UTF_8))));

        unit.withBody();

        assertEquals(UTF_8, unit.getCharset());
        assertEquals("café", unit.getBodyAsString());
        assertEquals("café", unit.getReader().readLine());
    }

    @Test
    void shouldUseCharacterEncodingWhenContentTypeIsAbsent() {
        when(httpServletRequest.getCharacterEncoding()).thenReturn("UTF-8");
        final RemoteRequest unit = new RemoteRequest(httpServletRequest, FormRequestMode.OFF);

        assertEquals(UTF_8, unit.getCharset());
    }

    @Test
    void shouldPreferContentTypeCharsetOverCharacterEncoding() {
        final RemoteRequest unit = requestWith("text/plain; charset=UTF-16", "UTF-8");

        assertEquals(UTF_16, unit.getCharset());
    }

    @Test
    void shouldUseCharacterEncodingWhenContentTypeCharsetIsInvalid() {
        final RemoteRequest unit = requestWith("text/plain; charset=no-such-charset", "UTF-8");

        assertEquals(UTF_8, unit.getCharset());
    }

    @Test
    void shouldKeepUtf8ForJsonRegardlessOfCharacterEncoding() {
        final RemoteRequest unit = requestWith("application/json", "ISO-8859-1");

        assertEquals(UTF_8, unit.getCharset());
    }

    @Test
    void shouldFallBackToIsoWhenCharacterEncodingIsInvalid() {
        assertEquals(ISO_8859_1, requestWith("text/plain", "no-such-charset").getCharset());
        assertEquals(ISO_8859_1, requestWith("text/plain", "ill egal").getCharset());
    }

    @Test
    void shouldFallBackToIsoWhenNeitherContentTypeNorCharacterEncodingIsSet() {
        assertEquals(ISO_8859_1, remoteRequest.getCharset());
    }

    private RemoteRequest requestWith(final String contentType, final String characterEncoding) {
        when(httpServletRequest.getHeaderNames()).thenAnswer(invocation -> enumeration(singletonList("Content-Type")));
        when(httpServletRequest.getHeaders("Content-Type")).thenAnswer(invocation -> enumeration(singletonList(contentType)));
        when(httpServletRequest.getCharacterEncoding()).thenReturn(characterEncoding);
        return new RemoteRequest(httpServletRequest, FormRequestMode.OFF);
    }

    @Test
    void shouldThrow() {
        assertThrows(UnsupportedEncodingException.class, () -> RemoteRequest.encode("", "FOO"));
    }

    @Test
    void withBody_eagerlyBuffersBody() throws Exception {
        final byte[] bodyContent = "test body content".getBytes();
        final var inputStream = mock(jakarta.servlet.ServletInputStream.class);
        when(inputStream.read(any(byte[].class))).thenAnswer(invocation -> {
            byte[] buffer = invocation.getArgument(0);
            System.arraycopy(bodyContent, 0, buffer, 0, bodyContent.length);
            return bodyContent.length;
        }).thenReturn(-1);
        when(httpServletRequest.getInputStream()).thenReturn(inputStream);
        when(httpServletRequest.getContentType()).thenReturn("application/json");

        remoteRequest.withBody();

        assertEquals(17, remoteRequest.getBody().length);
        final var secondInputStream = mock(jakarta.servlet.ServletInputStream.class);
        when(secondInputStream.read((byte[]) any())).thenThrow(new java.io.IOException("Stream closed"));
        when(httpServletRequest.getInputStream()).thenReturn(secondInputStream);

        assertEquals(17, remoteRequest.getBody().length);
    }

    @Test
    void withoutBody() throws Exception {
        when(httpServletRequest.getInputStream()).thenReturn(mock(jakarta.servlet.ServletInputStream.class));

        final var result = remoteRequest.withoutBody();

        assertEquals(remoteRequest, result);
        assertEquals(0, remoteRequest.getBody().length);
    }

    @Test
    void withBody_thenWithoutBody() throws Exception {
        final byte[] bodyContent = "test body content".getBytes();
        final var inputStream = mock(jakarta.servlet.ServletInputStream.class);
        when(inputStream.read(any(byte[].class))).thenAnswer(invocation -> {
            byte[] buffer = invocation.getArgument(0);
            System.arraycopy(bodyContent, 0, buffer, 0, bodyContent.length);
            return bodyContent.length;
        }).thenReturn(-1);
        when(httpServletRequest.getInputStream()).thenReturn(inputStream);
        when(httpServletRequest.getContentType()).thenReturn("application/json");

        remoteRequest.withBody();
        assertEquals(17, remoteRequest.getBody().length);

        final var result = remoteRequest.withoutBody();
        assertEquals(remoteRequest, result);
        assertEquals(0, remoteRequest.getBody().length);
    }

    @Test
    void offered_withoutBody() throws Exception {
        final byte[] bodyContent = "data".getBytes();
        final var inputStream = mock(jakarta.servlet.ServletInputStream.class);
        when(inputStream.read(any(byte[].class))).thenAnswer(invocation -> {
            byte[] buffer = invocation.getArgument(0);
            System.arraycopy(bodyContent, 0, buffer, 0, bodyContent.length);
            return bodyContent.length;
        }).thenReturn(-1);
        when(httpServletRequest.getInputStream()).thenReturn(inputStream);
        when(httpServletRequest.getContentType()).thenReturn("application/json");

        remoteRequest.withBody();
        byte[] body = remoteRequest.getBody();
        assertEquals(4, body.length);

        remoteRequest.withoutBody();
        assertEquals(0, remoteRequest.getBody().length);

        remoteRequest.withBody();
        assertEquals(4, remoteRequest.getBody().length);
    }

    @Test
    void unbuffered_buffer_viaGetBody() throws Exception {
        final byte[] bodyContent = "direct".getBytes();
        final var inputStream = mock(jakarta.servlet.ServletInputStream.class);
        when(inputStream.read(any(byte[].class))).thenAnswer(invocation -> {
            byte[] buffer = invocation.getArgument(0);
            System.arraycopy(bodyContent, 0, buffer, 0, bodyContent.length);
            return bodyContent.length;
        }).thenReturn(-1);
        when(httpServletRequest.getInputStream()).thenReturn(inputStream);
        when(httpServletRequest.getContentType()).thenReturn("application/json");

        byte[] body = remoteRequest.getBody();
        assertEquals(6, body.length);
    }

    @Test
    void offered_withBody_twice() throws Exception {
        final byte[] bodyContent = "data".getBytes();
        final var inputStream = mock(jakarta.servlet.ServletInputStream.class);
        when(inputStream.read(any(byte[].class))).thenAnswer(invocation -> {
            byte[] buffer = invocation.getArgument(0);
            System.arraycopy(bodyContent, 0, buffer, 0, bodyContent.length);
            return bodyContent.length;
        }).thenReturn(-1);
        when(httpServletRequest.getInputStream()).thenReturn(inputStream);
        when(httpServletRequest.getContentType()).thenReturn("application/json");

        remoteRequest.withBody();
        byte[] body = remoteRequest.getBody();
        assertEquals(4, body.length);

        remoteRequest.withBody();
        assertEquals(4, remoteRequest.getBody().length);
    }

    @Test
    void offered_without_thenGetInputStream() throws Exception {
        final byte[] bodyContent = "test".getBytes();
        final var inputStream = mock(jakarta.servlet.ServletInputStream.class);
        when(inputStream.read(any(byte[].class))).thenAnswer(invocation -> {
            byte[] buffer = invocation.getArgument(0);
            System.arraycopy(bodyContent, 0, buffer, 0, bodyContent.length);
            return bodyContent.length;
        }).thenReturn(-1);
        when(httpServletRequest.getInputStream()).thenReturn(inputStream);
        when(httpServletRequest.getContentType()).thenReturn("application/json");

        remoteRequest.withBody();
        assertEquals(4, remoteRequest.getBody().length);

        remoteRequest.getInputStream();
        assertEquals(4, remoteRequest.getBody().length);
    }

    @Test
    void ignoring_getInputStream_returnEmpty() throws Exception {
        final byte[] bodyContent = "test body".getBytes();
        final var inputStream = mock(jakarta.servlet.ServletInputStream.class);
        when(inputStream.read(any(byte[].class))).thenAnswer(invocation -> {
            byte[] buffer = invocation.getArgument(0);
            System.arraycopy(bodyContent, 0, buffer, 0, bodyContent.length);
            return bodyContent.length;
        }).thenReturn(-1);
        when(httpServletRequest.getInputStream()).thenReturn(inputStream);
        when(httpServletRequest.getContentType()).thenReturn("application/json");

        remoteRequest.withBody();
        assertEquals(9, remoteRequest.getBody().length);

        remoteRequest.withoutBody();

        jakarta.servlet.ServletInputStream stream = remoteRequest.getInputStream();
        byte[] streamData = new byte[10];
        int bytesRead = stream.read(streamData);
        assertEquals(-1, bytesRead);
    }

    @Test
    void withoutBody_thenWithBody_stateTransitions() throws Exception {
        final byte[] bodyContent = "new body".getBytes();
        final var inputStream = mock(jakarta.servlet.ServletInputStream.class);
        when(inputStream.read(any(byte[].class))).thenAnswer(invocation -> {
            byte[] buffer = invocation.getArgument(0);
            System.arraycopy(bodyContent, 0, buffer, 0, bodyContent.length);
            return bodyContent.length;
        }).thenReturn(-1);
        when(httpServletRequest.getInputStream()).thenReturn(inputStream);
        when(httpServletRequest.getContentType()).thenReturn("application/json");

        // Start in Unbuffered, transition to Withouted via withoutBody
        remoteRequest.withoutBody();

        // Then transition back to Offered via withBody
        remoteRequest.withBody();

        // getBody should now trigger buffering from Offered
        assertEquals(8, remoteRequest.getBody().length);
    }

    @Test
    void offered_without_returnsWithouted() throws Exception {
        final byte[] bodyContent = "test".getBytes();
        final var inputStream = mock(jakarta.servlet.ServletInputStream.class);
        when(inputStream.read(any(byte[].class))).thenAnswer(invocation -> {
            byte[] buffer = invocation.getArgument(0);
            System.arraycopy(bodyContent, 0, buffer, 0, bodyContent.length);
            return bodyContent.length;
        }).thenReturn(-1);
        when(httpServletRequest.getInputStream()).thenReturn(inputStream);
        when(httpServletRequest.getContentType()).thenReturn("application/json");

        remoteRequest.withBody();  // Unbuffered -> Offered
        assertEquals(4, remoteRequest.getBody().length);

        remoteRequest.withoutBody();  // Offered -> Withouted (via Buffering -> Ignoring)
        assertEquals(0, remoteRequest.getBody().length);
    }

    @Test
    void unbuffered_withoutBody_thenWithBody() throws Exception {
        final byte[] bodyContent = "test".getBytes();
        final var inputStream = mock(jakarta.servlet.ServletInputStream.class);
        when(inputStream.read(any(byte[].class))).thenAnswer(invocation -> {
            byte[] buffer = invocation.getArgument(0);
            System.arraycopy(bodyContent, 0, buffer, 0, bodyContent.length);
            return bodyContent.length;
        }).thenReturn(-1);
        when(httpServletRequest.getInputStream()).thenReturn(inputStream);
        when(httpServletRequest.getContentType()).thenReturn("application/json");

        // Start Unbuffered, transition to Withouted via withoutBody
        remoteRequest.withoutBody();
        assertEquals(0, remoteRequest.getBody().length);

        // Then back to Offered via withBody, then buffer
        remoteRequest.withBody();
        assertEquals(4, remoteRequest.getBody().length);
    }

    @Test
    void offered_without_beforeBuffer() throws Exception {
        final byte[] bodyContent = "data".getBytes();
        final var inputStream = mock(jakarta.servlet.ServletInputStream.class);
        when(inputStream.read(any(byte[].class))).thenAnswer(invocation -> {
            byte[] buffer = invocation.getArgument(0);
            System.arraycopy(bodyContent, 0, buffer, 0, bodyContent.length);
            return bodyContent.length;
        }).thenReturn(-1);
        when(httpServletRequest.getInputStream()).thenReturn(inputStream);
        when(httpServletRequest.getContentType()).thenReturn("application/json");

        remoteRequest.withBody();  // Unbuffered -> Offered

        // Call withoutBody BEFORE getBody, so it's called on Offered state itself
        remoteRequest.withoutBody();  // Offered.without() -> Withouted

        // Now getBody should return empty since we're in Withouted state
        assertEquals(0, remoteRequest.getBody().length);
    }

    @Test
    void streaming_getInputStream() throws Exception {
        final byte[] bodyContent = "streaming test".getBytes();
        final var inputStream = mock(jakarta.servlet.ServletInputStream.class);
        when(inputStream.read(any(byte[].class))).thenAnswer(invocation -> {
            byte[] buffer = invocation.getArgument(0);
            System.arraycopy(bodyContent, 0, buffer, 0, bodyContent.length);
            return bodyContent.length;
        }).thenReturn(-1);
        when(httpServletRequest.getInputStream()).thenReturn(inputStream);
        when(httpServletRequest.getContentType()).thenReturn("application/json");

        remoteRequest.withBody();
        remoteRequest.getInputStream();
        assertEquals(14, remoteRequest.getBody().length);
    }

    @Test
    void multipart_withBody_doesNotBuffer() throws Exception {
        final byte[] bodyContent = "multipart form data".getBytes();
        final var inputStream = mock(jakarta.servlet.ServletInputStream.class);
        when(inputStream.read(any(byte[].class))).thenAnswer(invocation -> {
            byte[] buffer = invocation.getArgument(0);
            System.arraycopy(bodyContent, 0, buffer, 0, bodyContent.length);
            return bodyContent.length;
        }).thenReturn(-1);
        when(httpServletRequest.getInputStream()).thenReturn(inputStream);
        when(httpServletRequest.getContentType()).thenReturn("multipart/form-data");

        remoteRequest.withBody();

        assertEquals(0, remoteRequest.getBody().length);
    }

    @Test
    void multipart_mixed_doesNotBuffer() throws Exception {
        final byte[] bodyContent = "mixed multipart content".getBytes();
        final var inputStream = mock(jakarta.servlet.ServletInputStream.class);
        when(inputStream.read(any(byte[].class))).thenAnswer(invocation -> {
            byte[] buffer = invocation.getArgument(0);
            System.arraycopy(bodyContent, 0, buffer, 0, bodyContent.length);
            return bodyContent.length;
        }).thenReturn(-1);
        when(httpServletRequest.getInputStream()).thenReturn(inputStream);
        when(httpServletRequest.getContentType()).thenReturn("multipart/mixed");

        remoteRequest.withBody();

        assertEquals(0, remoteRequest.getBody().length);
    }

    @Test
    void maxBufferSize_exceededByContentLength_doesNotBuffer() throws Exception {
        final RemoteRequest request = new RemoteRequest(httpServletRequest, FormRequestMode.BODY, 10);
        when(httpServletRequest.getContentLengthLong()).thenReturn(100L);
        when(httpServletRequest.getContentType()).thenReturn("application/json");

        request.withBody();

        assertEquals(0, request.getBody().length);
    }

    @Test
    void maxBufferSize_exceededByStream_downstreamCanReadFullBody() throws Exception {
        final RemoteRequest request = new RemoteRequest(httpServletRequest, FormRequestMode.BODY, 5);
        when(httpServletRequest.getContentLengthLong()).thenReturn(-1L);
        when(httpServletRequest.getContentType()).thenReturn("application/json");

        final byte[] fullBody = "0123456789".getBytes();
        final var inputStream = new ServletInputStreamAdapter(new java.io.ByteArrayInputStream(fullBody));
        when(httpServletRequest.getInputStream()).thenReturn(inputStream);

        request.withBody();

        assertEquals(0, request.getBody().length);

        final var downstreamStream = request.getInputStream();
        final byte[] readBytes = downstreamStream.readAllBytes();
        assertEquals("0123456789", new String(readBytes));

        assertEquals(downstreamStream, request.getInputStream());
    }

    @Test
    void maxBufferSize_exceededByStream_stateTransitions() throws Exception {
        final RemoteRequest request = new RemoteRequest(httpServletRequest, FormRequestMode.BODY, 5);
        when(httpServletRequest.getContentLengthLong()).thenReturn(-1L);
        when(httpServletRequest.getContentType()).thenReturn("application/json");

        final byte[] fullBody = "0123456789".getBytes();
        final var inputStream = new ServletInputStreamAdapter(new java.io.ByteArrayInputStream(fullBody));
        when(httpServletRequest.getInputStream()).thenReturn(inputStream);

        request.withBody();
        assertEquals(request, request.withoutBody());
        assertEquals(request, request.withBody());
        assertEquals(0, request.getBody().length);
    }

    @Test
    void maxBufferSize_exceededByFormParameters_doesNotBuffer() throws Exception {
        final RemoteRequest request = new RemoteRequest(httpServletRequest, FormRequestMode.PARAMETER, 5);
        when(httpServletRequest.getContentType()).thenReturn("application/x-www-form-urlencoded");
        java.util.Map<String, String[]> params = new java.util.HashMap<>();
        params.put("foo", new String[]{"barbaz"});
        when(httpServletRequest.getParameterMap()).thenReturn(params);

        request.withBody();

        assertEquals(0, request.getBody().length);
    }

    @Test
    void maxBufferSize_notExceededByFormParameters_buffersNormally() throws Exception {
        final RemoteRequest request = new RemoteRequest(httpServletRequest, FormRequestMode.PARAMETER, 50);
        when(httpServletRequest.getContentType()).thenReturn("application/x-www-form-urlencoded");
        java.util.Map<String, String[]> params = new java.util.HashMap<>();
        params.put("foo", new String[]{"bar"});
        when(httpServletRequest.getParameterMap()).thenReturn(params);

        request.withBody();

        assertEquals("foo=bar", new String(request.getBody()));
    }

    @Test
    void maxBufferSize_notExceeded_buffersNormally() throws Exception {
        final RemoteRequest request = new RemoteRequest(httpServletRequest, FormRequestMode.BODY, 50);
        when(httpServletRequest.getContentLengthLong()).thenReturn(-1L);
        when(httpServletRequest.getContentType()).thenReturn("application/json");

        final byte[] fullBody = "0123456789".getBytes();
        final var inputStream = new ServletInputStreamAdapter(new java.io.ByteArrayInputStream(fullBody));
        when(httpServletRequest.getInputStream()).thenReturn(inputStream);

        request.withBody();

        assertEquals(10, request.getBody().length);
        assertEquals("0123456789", new String(request.getBody()));
    }

}
