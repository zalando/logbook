package org.zalando.logbook.autoconfigure;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.FilteredClassLoader;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.zalando.logbook.Logbook;
import org.zalando.logbook.httpclient5.LogbookHttpResponseExecHandler;

import static org.assertj.core.api.Assertions.assertThat;

class HttpClient5AutoConfigurationTest {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withBean(Logbook.class, Logbook::create)
            .withUserConfiguration(
                    LogbookAutoConfiguration.HttpClient5AutoConfiguration.class,
                    LogbookAutoConfiguration.HttpClient5ResponseExecHandlerAutoConfiguration.class);

    @Test
    void shouldInitializeResponseExecHandler() {
        contextRunner.run(context -> assertThat(context)
                .hasSingleBean(LogbookHttpResponseExecHandler.class)
                .hasBean("logbookHttpClient5ResponseExecHandler"));
    }

    @Test
    void shouldBackOffResponseExecHandler() {
        final LogbookHttpResponseExecHandler customHandler = new LogbookHttpResponseExecHandler();

        contextRunner
                .withBean("customResponseExecHandler", LogbookHttpResponseExecHandler.class, () -> customHandler)
                .run(context -> {
                    assertThat(context).hasSingleBean(LogbookHttpResponseExecHandler.class);
                    assertThat(context.getBean(LogbookHttpResponseExecHandler.class)).isSameAs(customHandler);
                    assertThat(context).doesNotHaveBean("logbookHttpClient5ResponseExecHandler");
                });
    }

    @Test
    void shouldBackOffWhenHttpClient5IsMissing() {
        contextRunner
                .withClassLoader(new FilteredClassLoader(org.apache.hc.client5.http.classic.HttpClient.class))
                .run(context -> assertThat(context).doesNotHaveBean(LogbookHttpResponseExecHandler.class));
    }

}
