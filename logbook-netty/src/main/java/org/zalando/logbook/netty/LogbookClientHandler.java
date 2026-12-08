package org.zalando.logbook.netty;

import io.netty.buffer.ByteBuf;
import io.netty.channel.ChannelDuplexHandler;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelPromise;
import io.netty.handler.codec.http.HttpContent;
import io.netty.handler.codec.http.HttpRequest;
import io.netty.handler.codec.http.HttpResponse;
import io.netty.handler.codec.http.LastHttpContent;
import org.apiguardian.api.API;
import org.zalando.logbook.Logbook;
import net.jcip.annotations.NotThreadSafe;

import java.io.IOException;

import static org.apiguardian.api.API.Status.EXPERIMENTAL;
import static org.zalando.fauxpas.FauxPas.throwingRunnable;
import static org.zalando.logbook.Logbook.RequestWritingStage;
import static org.zalando.logbook.Logbook.ResponseWritingStage;
import static org.zalando.logbook.Origin.LOCAL;
import static org.zalando.logbook.Origin.REMOTE;
import static org.zalando.logbook.netty.Conditionals.runIf;

@API(status = EXPERIMENTAL)
@NotThreadSafe
public final class LogbookClientHandler extends ChannelDuplexHandler {

    private final Sequence sequence;
    private final Logbook logbook;

    private Request request;
    private Response response;
    private RequestWritingStage requestStage;
    private ResponseWritingStage responseStage;

    public LogbookClientHandler(final Logbook logbook) {
        this.logbook = logbook;
        this.sequence = new Sequence(2);
    }

    LogbookClientHandler(final LogbookClientHandler upgrade) {
        this.logbook = upgrade.logbook;
        this.sequence = upgrade.sequence;
        this.requestStage = upgrade.requestStage;
    }

    @Override
    public void write(
            final ChannelHandlerContext context,
            final Object message,
            final ChannelPromise promise) {

        runIf(message, HttpRequest.class, httpRequest -> {
            this.request = new Request(context, LOCAL, httpRequest);
            this.requestStage = logbook.process(request);
        });

        runIf(message, HttpContent.class, content -> request.buffer(content.content()));
        runIf(message, ByteBuf.class, buf -> { if (request != null) request.buffer(buf); });

        runIf(message, LastHttpContent.class, content ->
                sequence.set(0, throwingRunnable(requestStage::write)));

        context.write(message, promise);
    }

    @Override
    public void channelRead(
            final ChannelHandlerContext context,
            final Object message) {

        runIf(message, HttpResponse.class, httpResponse -> startResponse(context, httpResponse));

        runIf(message, HttpContent.class, content -> response.buffer(content.content()));
        runIf(message, ByteBuf.class, buf -> { if (response != null) response.buffer(buf); });

        runIf(message, LastHttpContent.class, content ->
                sequence.set(1, throwingRunnable(responseStage::write)));

        context.fireChannelRead(message);
    }

    void startResponse(
            final ChannelHandlerContext context,
            final HttpResponse httpResponse) throws IOException {
        this.response = new Response(context, REMOTE, httpResponse);
        this.responseStage = requestStage.process(response);
    }

}
