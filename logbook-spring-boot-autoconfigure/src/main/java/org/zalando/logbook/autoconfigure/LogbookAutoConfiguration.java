package org.zalando.logbook.autoconfigure;

import com.fasterxml.jackson.databind.ObjectMapper;
import feign.Logger;
import jakarta.servlet.Filter;
import jakarta.servlet.Servlet;
import lombok.Generated;
import org.apache.http.client.HttpClient;
import org.apiguardian.api.API;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.AutoConfigureAfter;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication.Type;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.core.Ordered;
import org.springframework.security.web.SecurityFilterChain;
import org.zalando.logbook.BodyFilter;
import org.zalando.logbook.CorrelationId;
import org.zalando.logbook.HeaderFilter;
import org.zalando.logbook.HttpLogFormatter;
import org.zalando.logbook.HttpLogWriter;
import org.zalando.logbook.HttpRequest;
import org.zalando.logbook.Logbook;
import org.zalando.logbook.Origin;
import org.zalando.logbook.PathFilter;
import org.zalando.logbook.QueryFilter;
import org.zalando.logbook.RequestFilter;
import org.zalando.logbook.ResponseFilter;
import org.zalando.logbook.Sink;
import org.zalando.logbook.Strategy;
import org.zalando.logbook.attributes.AttributeExtractor;
import org.zalando.logbook.attributes.NoOpAttributeExtractor;
import org.zalando.logbook.core.BodyOnlyIfStatusAtLeastStrategy;
import org.zalando.logbook.core.ChunkingSink;
import org.zalando.logbook.core.Conditions;
import org.zalando.logbook.core.CurlHttpLogFormatter;
import org.zalando.logbook.core.DefaultCorrelationId;
import org.zalando.logbook.core.DefaultHttpLogFormatter;
import org.zalando.logbook.core.DefaultHttpLogWriter;
import org.zalando.logbook.core.DefaultSink;
import org.zalando.logbook.core.DefaultStrategy;
import org.zalando.logbook.core.HeaderFilters;
import org.zalando.logbook.core.HttpStatusCodeBasedSink;
import org.zalando.logbook.core.PathFilters;
import org.zalando.logbook.core.QueryFilters;
import org.zalando.logbook.core.RequestFilters;
import org.zalando.logbook.core.ResponseFilters;
import org.zalando.logbook.core.SplunkHttpLogFormatter;
import org.zalando.logbook.core.StatusAtLeastStrategy;
import org.zalando.logbook.core.WithoutBodyStrategy;
import org.zalando.logbook.core.attributes.CompositeAttributeExtractor;
import org.zalando.logbook.httpclient.LogbookHttpRequestInterceptor;
import org.zalando.logbook.httpclient.LogbookHttpResponseInterceptor;
import org.zalando.logbook.jdkhttpclient.LogbookHttpClient;
import org.zalando.logbook.jdkhttpclient.LogbookHttpClientFactory;
import org.zalando.logbook.json.Jackson2JsonFieldBodyFilter;
import org.zalando.logbook.json.JacksonJsonFieldBodyFilter;
import org.zalando.logbook.json.JsonHttpLogFormatter;
import org.zalando.logbook.json.JsonHttpLogFormatterJackson2;
import org.zalando.logbook.openfeign.FeignLogbookLogger;
import org.zalando.logbook.servlet.AsyncOnCompleteListenerWrapper;
import org.zalando.logbook.servlet.LogbookFilter;
import org.zalando.logbook.servlet.SecureLogbookFilter;
import org.zalando.logbook.spring.LogbookClientHttpRequestInterceptor;
import tools.jackson.databind.json.JsonMapper;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Predicate;
import java.util.stream.Stream;

import static jakarta.servlet.DispatcherType.ASYNC;
import static jakarta.servlet.DispatcherType.REQUEST;
import static org.apiguardian.api.API.Status.INTERNAL;
import static org.apiguardian.api.API.Status.STABLE;
import static org.zalando.logbook.autoconfigure.LogbookAutoConfiguration.JakartaServletFilterConfiguration.newFilter;
import static org.zalando.logbook.core.BodyFilters.defaultValue;
import static org.zalando.logbook.core.BodyFilters.truncate;
import static org.zalando.logbook.core.HeaderFilters.replaceHeaders;
import static org.zalando.logbook.core.QueryFilters.replaceQuery;

@API(status = STABLE)
@Configuration(proxyBeanMethods = false)
@ConditionalOnClass(Logbook.class)
@EnableConfigurationProperties(LogbookProperties.class)
@AutoConfigureAfter(name = {
        "org.springframework.boot.autoconfigure.web.WebMvcAutoConfiguration",
        "org.springframework.boot.jackson.autoconfigure.JacksonAutoConfiguration",
        "org.springframework.boot.autoconfigure.jackson.JacksonAutoConfiguration"
})
public class LogbookAutoConfiguration {

    private final LogbookProperties properties;

    @API(status = INTERNAL)
    @Autowired
    public LogbookAutoConfiguration(final LogbookProperties properties) {
        this.properties = properties;
    }

    @API(status = INTERNAL)
    @Bean
    @ConditionalOnMissingBean(Logbook.class)
    public Logbook logbook(
            final Predicate<HttpRequest> condition,
            final CorrelationId correlationId,
            final List<HeaderFilter> headerFilters,
            final List<PathFilter> pathFilters,
            final List<QueryFilter> queryFilters,
            final List<BodyFilter> bodyFilters,
            final List<RequestFilter> requestFilters,
            final List<ResponseFilter> responseFilters,
            final Strategy strategy,
            final AttributeExtractor attributeExtractor,
            final Sink sink) {

        final Predicate<HttpRequest> mergedCondition = mergeWithOriginSpecificPredicates(
                mergeWithExcludes(mergeWithIncludes(condition)));

        return Logbook.builder()
                .condition(mergedCondition)
                .correlationId(correlationId)
                .headerFilters(headerFilters)
                .queryFilters(queryFilters)
                .pathFilters(pathFilters)
                .bodyFilters(mergeWithTruncation(bodyFilters))
                .requestFilters(requestFilters)
                .responseFilters(responseFilters)
                .strategy(strategy)
                .attributeExtractor(attributeExtractor)
                .sink(sink)
                .build();
    }

    private Collection<BodyFilter> mergeWithTruncation(List<BodyFilter> bodyFilters) {
        final LogbookProperties.Write write = properties.getWrite();
        final int maxBodySize = write.getMaxBodySize();
        if (maxBodySize < 0) {
            return bodyFilters;
        }

        // To ensure that truncation will happen after all other body filters
        final List<BodyFilter> filters = new ArrayList<>(bodyFilters);
        final BodyFilter filter = truncate(maxBodySize);
        filters.add(filter);
        return filters;
    }

    private Predicate<HttpRequest> mergeWithExcludes(final Predicate<HttpRequest> predicate) {
        return mergeWithExcludes(predicate, Stream.concat(
                        properties.getExclude() // backwards compatibility for deprecated config
                                .stream()
                                .map(Conditions::requestTo),
                        properties.getPredicate().getExclude()
                                .stream()
                                .map(this::convertToPredicate)
                ));
    }

    private Predicate<HttpRequest> mergeWithIncludes(final Predicate<HttpRequest> predicate) {
        return mergeWithIncludes(predicate, Stream.concat(
                        properties.getInclude() // backwards compatibility for deprecated config
                                .stream()
                                .map(Conditions::requestTo),
                        properties.getPredicate().getInclude()
                                .stream()
                                .map(this::convertToPredicate)
                ));
    }

    private Predicate<HttpRequest> mergeWithOriginSpecificPredicates(final Predicate<HttpRequest> predicate) {
        final Predicate<HttpRequest> serverPredicate = mergeWithSidePredicates(
                predicate,
                properties.getServer().getPredicate());
        final Predicate<HttpRequest> clientPredicate = mergeWithSidePredicates(
                predicate,
                properties.getClient().getPredicate());

        return request -> request.getOrigin() == Origin.REMOTE
                ? serverPredicate.test(request)
                : clientPredicate.test(request);
    }

    private Predicate<HttpRequest> mergeWithSidePredicates(
            final Predicate<HttpRequest> predicate,
            final LogbookProperties.PredicateProperties sideProperties) {
        return mergeWithExcludes(
                mergeWithIncludes(predicate, sideProperties.getInclude().stream().map(this::convertToPredicate)),
                sideProperties.getExclude().stream().map(this::convertToPredicate));
    }

    private Predicate<HttpRequest> mergeWithExcludes(
            final Predicate<HttpRequest> predicate,
            final Stream<Predicate<HttpRequest>> excludes) {
        return excludes
                .map(Predicate::negate)
                .reduce(predicate, Predicate::and);
    }

    private Predicate<HttpRequest> mergeWithIncludes(
            final Predicate<HttpRequest> predicate,
            final Stream<Predicate<HttpRequest>> includes) {
        return includes
                .reduce(Predicate::or)
                .map(predicate::and)
                .orElse(predicate);
    }

    private Predicate<HttpRequest> convertToPredicate(final LogbookProperties.LogbookPredicate logbookPredicate) {
        final String predicatePath = logbookPredicate.getPath();
        final List<String> predicateMethods = logbookPredicate.getMethods();

        if (predicateMethods.isEmpty()) {
            return Conditions.requestTo(predicatePath);
        }

        return predicateMethods.stream()
                .map(Conditions::requestWithMethod)
                .map(methodPredicate -> {
                    if (predicatePath != null) {
                        return Conditions.requestTo(predicatePath).and(methodPredicate);
                    } else {
                        return methodPredicate;
                    }
                })
                .reduce(Predicate::or)
                .orElse((x) -> false);
    }

    @API(status = INTERNAL)
    @Bean
    @ConditionalOnMissingBean(name = "requestCondition")
    public Predicate<HttpRequest> requestCondition() {
        return $ -> true;
    }

    @API(status = INTERNAL)
    @Bean
    @ConditionalOnMissingBean(CorrelationId.class)
    public CorrelationId correlationId() {
        return new DefaultCorrelationId();
    }

    @API(status = INTERNAL)
    @Bean
    @ConditionalOnMissingBean(QueryFilter.class)
    public QueryFilter queryFilter() {
        final List<String> parameters = properties.getObfuscate().getParameters();
        return parameters.isEmpty() ?
                QueryFilters.defaultValue() :
                replaceQuery(new HashSet<>(parameters)::contains, properties.getObfuscate().getReplacement());
    }

    @API(status = INTERNAL)
    @Bean
    @ConditionalOnMissingBean(HeaderFilter.class)
    public HeaderFilter headerFilter() {
        final Set<String> headers = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        headers.addAll(properties.getObfuscate().getHeaders());

        return headers.isEmpty() ?
                HeaderFilters.defaultValue() :
                replaceHeaders(headers, properties.getObfuscate().getReplacement());
    }

    @API(status = INTERNAL)
    @Bean
    @ConditionalOnMissingBean(PathFilter.class)
    public PathFilter pathFilter() {
        final List<String> paths = properties.getObfuscate().getPaths();
        return paths.isEmpty() ?
                PathFilter.none() :
                paths.stream()
                        .map(path -> PathFilters.replace(path, properties.getObfuscate().getReplacement()))
                        .reduce(PathFilter::merge)
                        .orElseGet(PathFilter::none);
    }

    @API(status = INTERNAL)
    @Bean
    @ConditionalOnProperty(value = "logbook.filters.body.default-enabled", havingValue = "true", matchIfMissing = true)
    public BodyFilter bodyFilter() {
        return defaultValue();
    }

    @API(status = INTERNAL)
    @Bean
    @ConditionalOnMissingBean(RequestFilter.class)
    public RequestFilter requestFilter() {
        return RequestFilters.defaultValue();
    }

    @API(status = INTERNAL)
    @Bean
    @ConditionalOnMissingBean(ResponseFilter.class)
    public ResponseFilter responseFilter() {
        return ResponseFilters.defaultValue();
    }

    @API(status = INTERNAL)
    @Bean
    @ConditionalOnMissingBean(Strategy.class)
    @ConditionalOnProperty(name = "logbook.strategy", havingValue = "default", matchIfMissing = true)
    public Strategy strategy() {
        return new DefaultStrategy();
    }

    @API(status = INTERNAL)
    @Bean
    @ConditionalOnMissingBean(Strategy.class)
    @ConditionalOnProperty(name = "logbook.strategy", havingValue = "status-at-least")
    public Strategy statusAtLeastStrategy(@Value("${logbook.minimum-status:400}") final int status) {
        return new StatusAtLeastStrategy(status);
    }

    @API(status = INTERNAL)
    @Bean
    @ConditionalOnMissingBean(Strategy.class)
    @ConditionalOnProperty(name = "logbook.strategy", havingValue = "body-only-if-status-at-least")
    public Strategy bodyOnlyIfStatusAtLeastStrategy(@Value("${logbook.minimum-status:400}") final int status) {
        return new BodyOnlyIfStatusAtLeastStrategy(status);
    }

    @API(status = INTERNAL)
    @Bean
    @ConditionalOnMissingBean(Strategy.class)
    @ConditionalOnProperty(name = "logbook.strategy", havingValue = "without-body")
    public Strategy withoutBody() {
        return new WithoutBodyStrategy();
    }

    @API(status = INTERNAL)
    @Bean
    @ConditionalOnMissingBean(Sink.class)
    @ConditionalOnProperty(name = "logbook.write.chunk-size", matchIfMissing = true)
    @ConditionalOnBooleanProperty(value = "logbook.write.status-code-based", havingValue = false, matchIfMissing = true)
    public Sink sink(final HttpLogFormatter formatter, final HttpLogWriter writer) {
        return new DefaultSink(formatter, writer);
    }

    @API(status = INTERNAL)
    @Bean
    @ConditionalOnMissingBean(Sink.class)
    @ConditionalOnBooleanProperty(value = "logbook.write.status-code-based")
    public Sink statusCodeBasedSink(final HttpLogFormatter formatter) {
        return new HttpStatusCodeBasedSink(formatter);
    }

    @API(status = INTERNAL)
    @Bean
    @Primary
    @ConditionalOnBean(Sink.class)
    @ConditionalOnProperty("logbook.write.chunk-size")
    public Sink chunkingSink(final Sink sink) {
        return new ChunkingSink(sink, properties.getWrite().getChunkSize());
    }

    @API(status = INTERNAL)
    @Bean
    @ConditionalOnMissingBean(HttpLogFormatter.class)
    @ConditionalOnProperty(name = "logbook.format.style", havingValue = "http")
    public HttpLogFormatter httpFormatter() {
        return new DefaultHttpLogFormatter();
    }

    @API(status = INTERNAL)
    @Bean
    @ConditionalOnMissingBean(HttpLogFormatter.class)
    @ConditionalOnProperty(name = "logbook.format.style", havingValue = "curl")
    public HttpLogFormatter curlFormatter() {
        return new CurlHttpLogFormatter();
    }

    @API(status = INTERNAL)
    @Bean
    @ConditionalOnMissingBean(HttpLogFormatter.class)
    @ConditionalOnProperty(name = "logbook.format.style", havingValue = "splunk")
    public HttpLogFormatter splunkHttpLogFormatter() {
        return new SplunkHttpLogFormatter();
    }

    @API(status = INTERNAL)
    @Bean
    @ConditionalOnMissingBean(HttpLogWriter.class)
    public HttpLogWriter writer() {
        return new DefaultHttpLogWriter();
    }

    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass(name = "org.springframework.http.client.ClientHttpRequestInterceptor")
    static class ClientHttpAutoConfiguration {

        @Bean
        @ConditionalOnMissingBean(LogbookClientHttpRequestInterceptor.class)
        public LogbookClientHttpRequestInterceptor logbookClientHttpRequestInterceptor(final Logbook logbook) {
            return new LogbookClientHttpRequestInterceptor(logbook);
        }
    }

    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass(LogbookHttpClient.class)
    static class JdkHttpClientAutoConfiguration {

        @Bean
        @ConditionalOnMissingBean(LogbookHttpClientFactory.class)
        LogbookHttpClientFactory logbookHttpClientFactory(
                final Logbook logbook,
                @Value("${logbook.jdkhttpclient.decompress-response:false}") final boolean decompressResponse) {
            return new LogbookHttpClientFactory(logbook, decompressResponse);
        }
    }

    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass({
            HttpClient.class,
            LogbookHttpRequestInterceptor.class,
            LogbookHttpResponseInterceptor.class
    })
    static class HttpClientAutoConfiguration {

        @Bean
        @ConditionalOnMissingBean(LogbookHttpRequestInterceptor.class)
        public LogbookHttpRequestInterceptor logbookHttpRequestInterceptor(final Logbook logbook) {
            return new LogbookHttpRequestInterceptor(logbook);
        }

        @Bean
        @ConditionalOnMissingBean(LogbookHttpResponseInterceptor.class)
        public LogbookHttpResponseInterceptor logbookHttpResponseInterceptor(@Value("${logbook.httpclient.decompress-response:false}") final boolean decompressResponse) {
            return new LogbookHttpResponseInterceptor(decompressResponse);
        }

    }

    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass({
            org.apache.hc.client5.http.classic.HttpClient.class,
            org.zalando.logbook.httpclient5.LogbookHttpRequestInterceptor.class,
            org.zalando.logbook.httpclient5.LogbookHttpResponseInterceptor.class
    })
    static class HttpClient5AutoConfiguration {

        @Bean
        @ConditionalOnMissingBean(org.zalando.logbook.httpclient5.LogbookHttpRequestInterceptor.class)
        public org.zalando.logbook.httpclient5.LogbookHttpRequestInterceptor logbookHttpClient5RequestInterceptor(final Logbook logbook) {
            return new org.zalando.logbook.httpclient5.LogbookHttpRequestInterceptor(logbook);
        }

        @Bean
        @ConditionalOnMissingBean(org.zalando.logbook.httpclient5.LogbookHttpResponseInterceptor.class)
        public org.zalando.logbook.httpclient5.LogbookHttpResponseInterceptor logbookHttpClient5ResponseInterceptor(@Value("${logbook.httpclient5.decompress-response:false}") final boolean decompressResponse) {
            return new org.zalando.logbook.httpclient5.LogbookHttpResponseInterceptor(decompressResponse);
        }

    }

    @Configuration(proxyBeanMethods = false)
    @ConditionalOnWebApplication(type = Type.SERVLET)
    @ConditionalOnClass({
            Servlet.class,
            LogbookFilter.class
    })
    static class JakartaServletFilterConfiguration {

        private static final String FILTER_NAME = "logbookFilter";

        private final LogbookProperties properties;

        @API(status = INTERNAL)
        @Autowired
        public JakartaServletFilterConfiguration(final LogbookProperties properties) {
            this.properties = properties;
        }

        @Bean
        @ConditionalOnProperty(name = "logbook.filter.enabled", havingValue = "true", matchIfMissing = true)
        @ConditionalOnMissingBean(name = FILTER_NAME)
        public FilterRegistrationBean<?> logbookFilter(
                final Logbook logbook,
                final AsyncOnCompleteListenerWrapper asyncOnCompleteListenerWrapper) {

            LogbookFilter filter = new LogbookFilter(logbook)
                    .withFormRequestMode(properties.getFilter().getFormRequestMode())
                    .withAsyncOnCompleteListenerWrapper(asyncOnCompleteListenerWrapper);

            if (properties.getFilter().getMaxBufferSize() != null) {
                filter = filter.withMaxBufferSize(properties.getFilter().getMaxBufferSize().toBytes());
            }

            return newFilter(filter, FILTER_NAME, Ordered.LOWEST_PRECEDENCE);
        }

        // Declared here, rather than at the top level, so that it is not registered in non-servlet applications
        @Bean
        @ConditionalOnMissingBean
        public AsyncOnCompleteListenerWrapper asyncOnCompleteListenerWrapper() {
            return AsyncOnCompleteListenerWrapper.identity();
        }

        static FilterRegistrationBean<?> newFilter(final Filter filter, final String filterName, final int order) {
            final FilterRegistrationBean<?> registration = new FilterRegistrationBean<>(filter);
            registration.setName(filterName);
            registration.setDispatcherTypes(REQUEST, ASYNC);
            registration.setOrder(order);
            return registration;
        }

    }

    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass({
            SecurityFilterChain.class,
            Servlet.class,
            LogbookFilter.class
    })
    @ConditionalOnWebApplication(type = Type.SERVLET)
    @AutoConfigureAfter(name = {
            "org.springframework.boot.autoconfigure.security.servlet.SecurityFilterAutoConfiguration"
    })
    static class JakartaSecurityServletFilterConfiguration {

        private static final String FILTER_NAME = "secureLogbookFilter";

        private final LogbookProperties properties;

        @API(status = INTERNAL)
        @Autowired
        public JakartaSecurityServletFilterConfiguration(final LogbookProperties properties) {
            this.properties = properties;
        }

        @Bean
        @ConditionalOnProperty(name = "logbook.secure-filter.enabled", havingValue = "true", matchIfMissing = true)
        @ConditionalOnMissingBean(name = FILTER_NAME)
        public FilterRegistrationBean<?> secureLogbookFilter(
                final Logbook logbook,
                final AsyncOnCompleteListenerWrapper asyncOnCompleteListenerWrapper) {

            SecureLogbookFilter filter = new SecureLogbookFilter(logbook)
                    .withAsyncOnCompleteListenerWrapper(asyncOnCompleteListenerWrapper);

            if (properties.getFilter().getMaxBufferSize() != null) {
                filter = filter.withMaxBufferSize(properties.getFilter().getMaxBufferSize().toBytes());
            }

            return newFilter(filter, FILTER_NAME, Ordered.HIGHEST_PRECEDENCE + 1);
        }
    }

    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass(name = "tools.jackson.databind.json.JsonMapper")
    static class JacksonConfiguration {

        @Autowired
        private LogbookProperties properties;

        @API(status = INTERNAL)
        @Bean
        @ConditionalOnMissingBean(tools.jackson.databind.ObjectMapper.class)
        public JsonMapper jsonMapper() {
            return new JsonMapper();
        }

        @API(status = INTERNAL)
        @Bean
        @ConditionalOnMissingBean(AttributeExtractor.class)
        public AttributeExtractor attributeExtractor(JsonMapper jsonMapper) {
            final List<LogbookProperties.ExtractorProperty> attributeExtractors = properties.getAttributeExtractors();
            return switch (attributeExtractors.size()) {
                case 0 -> new NoOpAttributeExtractor();
                case 1 -> attributeExtractors.get(0).toExtractor(jsonMapper);
                default -> new CompositeAttributeExtractor(
                        attributeExtractors.stream()
                                .map(property -> property.toExtractor(jsonMapper))
                                .toList()
                );
            };
        }

        @API(status = INTERNAL)
        @Bean
        @ConditionalOnMissingBean(HttpLogFormatter.class)
        @ConditionalOnProperty(name = "logbook.format.style", havingValue = "json", matchIfMissing = true)
        public HttpLogFormatter jsonFormatter() {
            return new JsonHttpLogFormatter(new JsonMapper(), properties.getWrite().isValidateJsonBody());
        }

        @API(status = INTERNAL)
        @Bean
        @ConditionalOnMissingBean(JacksonJsonFieldBodyFilter.class)
        public BodyFilter jsonBodyFieldsFilter() {
            final LogbookProperties.Obfuscate obfuscate = properties.getObfuscate();
            final List<String> jsonBodyFields = obfuscate.getJsonBodyFields();
            if (jsonBodyFields.isEmpty()) {
                return BodyFilter.none();
            }
            return new JacksonJsonFieldBodyFilter(jsonBodyFields, obfuscate.getReplacement());
        }
    }

    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass(ObjectMapper.class)
    @ConditionalOnMissingClass("tools.jackson.databind.ObjectMapper")
    // A hack to not have JaCoCo complaining about missing test coverage for this method as jackson 3 classes are not in the classpath during tests
    @Generated
    @Deprecated(since = "4.0.0", forRemoval = true)
    static class Jackson2Configuration {

        @Autowired
        private LogbookProperties properties;

        @API(status = INTERNAL)
        @Bean
        @ConditionalOnMissingBean(ObjectMapper.class)
        public ObjectMapper objectMapper() {
            return new ObjectMapper();
        }

        @API(status = INTERNAL)
        @Bean
        @ConditionalOnMissingBean(AttributeExtractor.class)
        public AttributeExtractor jackson2AttributeExtractor(final ObjectMapper objectMapper) {
            final List<LogbookProperties.ExtractorProperty> attributeExtractors = properties.getAttributeExtractors();
            return switch (attributeExtractors.size()) {
                case 0 -> new NoOpAttributeExtractor();
                case 1 -> attributeExtractors.get(0).toExtractor(objectMapper);
                default -> new CompositeAttributeExtractor(
                        attributeExtractors.stream()
                                .map(property -> property.toExtractor(objectMapper))
                                .toList()
                );
            };
        }

        @API(status = INTERNAL)
        @Bean
        @ConditionalOnMissingBean(HttpLogFormatter.class)
        @ConditionalOnProperty(name = "logbook.format.style", havingValue = "json", matchIfMissing = true)
        public HttpLogFormatter jackson2JsonFormatter(final ObjectMapper mapper) {
            return new JsonHttpLogFormatterJackson2(mapper, properties.getWrite().isValidateJsonBody());
        }

        @API(status = INTERNAL)
        @Bean
        @ConditionalOnMissingBean(Jackson2JsonFieldBodyFilter.class)
        public BodyFilter jsonBodyFieldsFilter() {
            final LogbookProperties.Obfuscate obfuscate = properties.getObfuscate();
            final List<String> jsonBodyFields = obfuscate.getJsonBodyFields();
            if (jsonBodyFields.isEmpty()) {
                return BodyFilter.none();
            }
            return new Jackson2JsonFieldBodyFilter(jsonBodyFields, obfuscate.getReplacement());
        }
    }

    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass({
            Logger.class,
            FeignLogbookLogger.class
    })
    static class FeignLogbookLoggerConfiguration {

        @Bean
        @ConditionalOnMissingBean(Logger.class)
        public Logger feignLogbookLogger(Logbook logbook) {
            return new FeignLogbookLogger(logbook);
        }
    }
}
