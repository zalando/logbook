package org.zalando.logbook.autoconfigure;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.util.unit.DataSize;

import static org.assertj.core.api.Assertions.assertThat;

@LogbookTest(properties = "logbook.filter.max-buffer-size = 1MB")
class FilterMaxBufferSizeTest {

    @Autowired
    private LogbookProperties properties;

    @Autowired
    @Qualifier("logbookFilter")
    private FilterRegistrationBean<?> logbookFilter;

    @Autowired
    @Qualifier("secureLogbookFilter")
    private FilterRegistrationBean<?> secureLogbookFilter;

    @Test
    void shouldBindMaxBufferSizeProperty() {
        assertThat(properties.getFilter().getMaxBufferSize()).isEqualTo(DataSize.ofMegabytes(1));
        assertThat(logbookFilter).isNotNull();
        assertThat(secureLogbookFilter).isNotNull();
    }

    @Test
    void shouldBindMaxBufferSizeFromSystemProperty() {
        new WebApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(LogbookAutoConfiguration.class))
                .withSystemProperties("logbook.filter.max-buffer-size=1MB")
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context.getBean(LogbookProperties.class).getFilter().getMaxBufferSize())
                            .isEqualTo(DataSize.ofMegabytes(1));
                    assertThat(context.getBean("logbookFilter", FilterRegistrationBean.class).getFilter())
                            .extracting("maxBufferSize")
                            .isEqualTo(DataSize.ofMegabytes(1).toBytes());
                    assertThat(context.getBean("secureLogbookFilter", FilterRegistrationBean.class).getFilter())
                            .extracting("filter.maxBufferSize")
                            .isEqualTo(DataSize.ofMegabytes(1).toBytes());
                });
    }

}
