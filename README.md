# Logbook: HTTP request and response logging

[![Logbook](docs/logbook.jpg)](#attributions)

[![Stability: Active](https://masterminds.github.io/stability/active.svg)](https://masterminds.github.io/stability/active.html)
![Build Status](https://github.com/zalando/logbook/workflows/build/badge.svg)
[![Coverage Status](https://img.shields.io/coveralls/zalando/logbook/main.svg)](https://coveralls.io/r/zalando/logbook)
[![Javadoc](http://javadoc.io/badge/org.zalando/logbook-core.svg)](http://www.javadoc.io/doc/org.zalando/logbook-core)
[![Release](https://img.shields.io/github/release/zalando/logbook.svg)](https://github.com/zalando/logbook/releases)
[![Maven Central](https://img.shields.io/maven-central/v/org.zalando/logbook-parent.svg)](https://central.sonatype.com/artifact/org.zalando/logbook-parent)
[![License](https://img.shields.io/badge/license-MIT-blue.svg)](https://raw.githubusercontent.com/zalando/logbook/main/LICENSE)

> **Logbook** noun, /lɑɡ bʊk/: A book in which measurements from the ship's log are recorded, along with other salient details of the voyage.

**Logbook** is an extensible Java library to enable complete request and response logging for different client- and server-side technologies. It satisfies a special need by a) allowing web application
developers to log any HTTP traffic that an application receives or sends b) in a way that makes it easy to persist and analyze it later. This can be useful for traditional log analysis, meeting audit
requirements or investigating individual historic traffic issues.
 
Logbook is ready to use out of the box for most common setups. Even for uncommon applications and technologies, it should be simple to implement the necessary interfaces to connect a
library/framework/etc. to it.

**Contents:**

<!-- toc -->

- [Features](#features)
- [Dependencies](#dependencies)
  * [Jackson Version Support](#jackson-version-support)
- [Installation](#installation)
- [Usage](#usage)
  * [Strategy](#strategy)
  * [Attribute Extractor](#attribute-extractor)
  * [Phases](#phases)
  * [Servlet](#servlet)
  * [HTTP Client](#http-client)
  * [HTTP Client 5](#http-client-5)
  * [JAX-RS 3.x (aka Jakarta RESTful Web Services)](#jax-rs-3x-aka-jakarta-restful-web-services)
  * [JDK HTTP Server](#jdk-http-server)
  * [Netty](#netty)
  * [OkHttp v2.x](#okhttp-v2x)
  * [OkHttp v3.x](#okhttp-v3x)
  * [Ktor](#ktor)
  * [Spring](#spring)
  * [Spring Boot Starter](#spring-boot-starter)
  * [logstash-logback-encoder](#logstash-logback-encoder)
- [Known Issues](#known-issues)
- [Getting Help with Logbook](#getting-help-with-logbook)
- [Getting Involved/Contributing](#getting-involvedcontributing)
- [Alternatives](#alternatives)
- [Credits and References](#credits-and-references)

<!-- tocstop -->

## Features

- **Logging**: of HTTP requests and responses, including the body; partial logging (no body) for unauthorized requests
- **Customization**: of logging format, logging destination, and conditions that request to log
- **Support**: for Servlet containers, Apache's HTTP client, Square's OkHttp, and (via its elegant API) other frameworks
- Optional obfuscation of sensitive data
- [Spring Boot](http://projects.spring.io/spring-boot/) Auto Configuration
- [Scalyr](docs/scalyr.md) compatible
- Sensible defaults

## Dependencies

- **Java 17 or higher** (required - Spring 7 / Spring Boot 4 and JAX-RS 3.x)
- Any build tool using Maven Central, or direct download
- Servlet Container (optional)
- Apache HTTP Client 4.x **or 5.x** (optional)
- JAX-RS 3.x (aka Jakarta RESTful Web Services) Client and Server (optional)
- Netty 4.x (optional)
- OkHttp 2.x **or 3.x** (optional)
- Spring **7.x** (optional)
- Spring Boot **4.x** (optional)
- Ktor (optional)
- logstash-logback-encoder 5.x (optional)
- **Jackson 2.x or 3.x** (optional, required for JSON formatting)

### Jackson Version Support

Logbook's core functionality works without Jackson. JSON formatting (logbook-json) and JWT attribute extraction (JwtClaimsExtractor, etc.) are **optional and support both Jackson 2 and Jackson 3 automatically**.

**How it works:**

Logbook detects which Jackson version is available on the classpath and uses the appropriate implementation:
- If **Jackson 2** is available, Logbook uses Jackson 2 implementations (formatters, JWT extractors, and JSON compacting)
- If **Jackson 3** is available, Logbook uses Jackson 3 implementations (formatters, JWT extractors, and JSON compacting)
- If **both** are available, Jackson 3 is preferred
- If **neither** is available, JSON formatting is disabled but core logging still works

**For Spring Boot 3.x:**
- Jackson 2 is provided by default via `spring-boot-starter-web` or `spring-boot-starter-jackson`
- JSON formatting works out of the box with no additional configuration

**For Spring Boot 4.x:**
- Jackson 3 is provided by default via `spring-boot-starter-jackson`
- JSON formatting works out of the box with Jackson 3
- If you want to use Jackson 2 instead, add it explicitly:
  ```xml
  <dependency>
      <groupId>com.fasterxml.jackson.core</groupId>
      <artifactId>jackson-databind</artifactId>
      <version>2.X.X</version>
  </dependency>
  ```

**Manual configuration (if not using Spring Boot):**

Add either Jackson 2 or Jackson 3 (or both):

Jackson 2:
```xml
<dependency>
    <groupId>com.fasterxml.jackson.core</groupId>
    <artifactId>jackson-databind</artifactId>
    <version>2.X.X</version>
</dependency>
```

Jackson 3:
```xml
<dependency>
    <groupId>tools.jackson.core</groupId>
    <artifactId>jackson-databind</artifactId>
    <version>3.X.X</version>
</dependency>
```

## Installation

Add the following dependency to your project:

```xml
<dependency>
    <groupId>org.zalando</groupId>
    <artifactId>logbook-core</artifactId>
    <version>${logbook.version}</version>
</dependency>
```

Additional modules/artifacts of Logbook always share the same version number.

Alternatively, you can import our *bill of materials*...

```xml
<dependencyManagement>
  <dependencies>
    <dependency>
      <groupId>org.zalando</groupId>
      <artifactId>logbook-bom</artifactId>
      <version>${logbook.version}</version>
      <type>pom</type>
      <scope>import</scope>
    </dependency>
  </dependencies>
</dependencyManagement>
```

<details>
  <summary>... which allows you to omit versions:</summary>

```xml
<dependency>
    <groupId>org.zalando</groupId>
    <artifactId>logbook-core</artifactId>
</dependency>
<dependency>
    <groupId>org.zalando</groupId>
    <artifactId>logbook-httpclient</artifactId>
</dependency>
<dependency>
    <groupId>org.zalando</groupId>
    <artifactId>logbook-jaxrs</artifactId>
</dependency>
<dependency>
    <groupId>org.zalando</groupId>
    <artifactId>logbook-json</artifactId>
</dependency>
<dependency>
    <groupId>org.zalando</groupId>
    <artifactId>logbook-netty</artifactId>
</dependency>
<dependency>
    <groupId>org.zalando</groupId>
    <artifactId>logbook-okhttp</artifactId>
</dependency>
<dependency>
    <groupId>org.zalando</groupId>
    <artifactId>logbook-okhttp2</artifactId>
</dependency>
<dependency>
    <groupId>org.zalando</groupId>
    <artifactId>logbook-servlet</artifactId>
</dependency>
<dependency>
    <groupId>org.zalando</groupId>
    <artifactId>logbook-spring-boot-starter</artifactId>
</dependency>
<dependency>
    <groupId>org.zalando</groupId>
    <artifactId>logbook-ktor-common</artifactId>
</dependency>
<dependency>
    <groupId>org.zalando</groupId>
    <artifactId>logbook-ktor-client</artifactId>
</dependency>
<dependency>
    <groupId>org.zalando</groupId>
    <artifactId>logbook-ktor-server</artifactId>
</dependency>
<dependency>
    <groupId>org.zalando</groupId>
    <artifactId>logbook-ktor</artifactId>
</dependency>
<dependency>
    <groupId>org.zalando</groupId>
    <artifactId>logbook-logstash</artifactId>
</dependency>
```
</details>

The logbook logger must be configured to trace level in order to log the requests and responses. With Spring Boot (using Logback) this can be accomplished by adding the following line to your `application.properties`:

```
logging.level.org.zalando.logbook: TRACE
```

## Usage

All integrations require an instance of `Logbook` which holds all configuration and wires all necessary parts together.
You can either create one using all the defaults:

```java
Logbook logbook = Logbook.create();
```
or create a customized version using the `LogbookBuilder`:

```java
Logbook logbook = Logbook.builder()
    .condition(new CustomCondition())
    .queryFilter(new CustomQueryFilter())
    .pathFilter(new CustomPathFilter())
    .headerFilter(new CustomHeaderFilter())
    .bodyFilter(new CustomBodyFilter())
    .requestFilter(new CustomRequestFilter())
    .responseFilter(new CustomResponseFilter())
    .sink(new DefaultSink(
            new CustomHttpLogFormatter(),
            new CustomHttpLogWriter()
    ))
    .build();
```

### Strategy

Logbook used to have a very rigid strategy how to do request/response logging:

- Requests/responses are logged separately
- Requests/responses are logged soon as possible
- Requests/responses are logged as a pair or not logged at all  
  (i.e. no partial logging of traffic)

Some of those restrictions could be mitigated with custom [`HttpLogWriter`](#writing)
implementations, but they were never ideal.

Starting with version 2.0 Logbook now comes with a [Strategy pattern](https://en.wikipedia.org/wiki/Strategy_pattern)
at its core. Make sure you read the documentation of the [`Strategy`](logbook-api/src/main/java/org/zalando/logbook/Strategy.java)
interface to understand the implications.

Logbook comes with some built-in strategies:

- [`BodyOnlyIfStatusAtLeastStrategy`](logbook-core/src/main/java/org/zalando/logbook/core/BodyOnlyIfStatusAtLeastStrategy.java)
- [`StatusAtLeastStrategy`](logbook-core/src/main/java/org/zalando/logbook/core/StatusAtLeastStrategy.java)
- [`WithoutBodyStrategy`](logbook-core/src/main/java/org/zalando/logbook/core/WithoutBodyStrategy.java)

### Attribute Extractor
Starting with version 3.4.0, Logbook is equipped with a feature called *Attribute Extractor*. Attributes are basically a
list of key/value pairs that can be extracted from request and/or response, and logged with them. The idea was sprouted
from [issue 381](https://github.com/zalando/logbook/issues/381), where a feature was requested to extract the subject
claim from JWT tokens in the authorization header.

The `AttributeExtractor` interface has two `extract` methods: One that can extract attributes from the request only, and
one that has both request and response at its avail. The both return an instance of the `HttpAttributes` class, which is
basically a fancy `Map<String, Object>`. Notice that since the map values are of type `Object`, they should have a 
proper `toString()` method in order for them to appear in the logs in a meaningful way. Alternatively, log formatters 
can work around this by implementing their own serialization logic. For instance, the built-in log formatter 
`JsonHttpLogFormatter` uses `ObjectMapper` to serialize the values.

Here is an example:

```java
final class OriginExtractor implements AttributeExtractor {

  @Override
  public HttpAttributes extract(final HttpRequest request) {
    return HttpAttributes.of("origin", request.getOrigin());
  }
    
}
```

Logbook must then be created by registering this attribute extractor:

```java
final Logbook logbook = Logbook.builder()
        .attributeExtractor(new OriginExtractor())
        .build();
```

This will result in request logs to include something like:
```text
"attributes":{"origin":"LOCAL"}
```

For more advanced examples, look at the `JwtFirstMatchingClaimExtractor` and `JwtAllMatchingClaimsExtractor` classes.
The former extracts the first claim matching a list of claim names from the request JWT token.
The latter extracts all claims matching a list of claim names from the request JWT token.

If you require to incorporate multiple `AttributeExtractor`s, you can use the class `CompositeAttributeExtractor`:

```java
final List<AttributeExtractor> extractors = List.of(
    extractor1,
    extractor2,
    extractor3
);

final Logbook logbook = Logbook.builder()
        .attributeExtractor(new CompositeAttributeExtractor(extractors))
        .build();
```

### Phases

Logbook works in several different phases:

1. [Conditional](#conditional),
2. [Filtering](#filtering),
3. [Formatting](#formatting) and
4. [Writing](#writing)

Each phase is represented by one or more interfaces that can be used for customization. Every phase has a sensible default.

#### Conditional

Logging HTTP messages and including their bodies is a rather expensive task, so it makes a lot of sense to disable logging for certain requests. A common use case would be to ignore *health check*
requests from a load balancer, or any request to management endpoints typically issued by developers.

Defining a condition is as easy as writing a special `Predicate` that decides whether a request (and its corresponding response) should be logged or not. Alternatively you can use and combine
predefined predicates:

```java
Logbook logbook = Logbook.builder()
    .condition(exclude(
        requestTo("/health"),
        requestTo("/admin/**"),
        contentType("application/octet-stream"),
        header("X-Secret", newHashSet("1", "true")::contains)))
    .build();
```

Exclusion patterns, e.g. `/admin/**`, are loosely following [Ant's style of path patterns](https://ant.apache.org/manual/dirtasks.html#patterns)
without taking the the query string of the URL into consideration.

#### Filtering

The goal of *Filtering* is to prevent the logging of certain sensitive parts of HTTP requests and responses. This
usually includes the *Authorization* header, but could also apply to certain plaintext query or form parameters —
e.g. *password*.

Logbook supports different types of filters:

| Type             | Operates on                    | Applies to | Default                                                                                            |
|------------------|--------------------------------|------------|----------------------------------------------------------------------------------------------------|
| `QueryFilter`    | Query string                   | request    | `access_token`                                                                                     |
| `PathFilter`     | Path                           | request    | n/a                                                                                                |
| `HeaderFilter`   | Header (single key-value pair) | both       | `Authorization`                                                                                    |
| `BodyFilter`     | Content-Type and body          | both       | json: `access_token` and `refresh_token`<br> form: `client_secret`, `password` and `refresh_token` |
| `RequestFilter`  | `HttpRequest`                  | request    | Replace binary, multipart and stream bodies.                                                       |
| `ResponseFilter` | `HttpResponse`                 | response   | Replace binary, multipart and stream bodies.                                                       |

`QueryFilter`, `PathFilter`, `HeaderFilter` and `BodyFilter` are relatively high-level and should cover all needs in ~90% of all
cases. For more complicated setups one should fallback to the low-level variants, i.e. `RequestFilter` and `ResponseFilter`
respectively (in conjunction with `ForwardingHttpRequest`/`ForwardingHttpResponse`).

You can configure filters like this:

```java
import static org.zalando.logbook.core.HeaderFilters.authorization;
import static org.zalando.logbook.core.HeaderFilters.eachHeader;
import static org.zalando.logbook.core.QueryFilters.accessToken;
import static org.zalando.logbook.core.QueryFilters.replaceQuery;

Logbook logbook = Logbook.builder()
        .requestFilter(RequestFilters.replaceBody(message -> contentType("audio/*").test(message) ? "mmh mmh mmh mmh" : null))
        .responseFilter(ResponseFilters.replaceBody(message -> contentType("*/*-stream").test(message) ? "It just keeps going and going..." : null))
        .queryFilter(accessToken())
        .queryFilter(replaceQuery("password", "<secret>"))
        .headerFilter(authorization())
        .headerFilter(eachHeader("X-Secret"::equalsIgnoreCase, "<secret>"))
        .build();
```

You can configure as many filters as you want - they will run consecutively.

##### JsonPath body filtering (experimental)

You can apply [JSON Path](https://github.com/json-path/JsonPath) filtering to JSON bodies.
Here are some examples:

```java
import static org.zalando.logbook.json.JsonPathBodyFilters.jsonPath;
import static java.util.regex.Pattern.compile;

Logbook logbook = Logbook.builder()
        .bodyFilter(jsonPath("$.password").delete())
        .bodyFilter(jsonPath("$.active").replace("unknown"))
        .bodyFilter(jsonPath("$.address").replace("X"))
        .bodyFilter(jsonPath("$.name").replace(compile("^(\\w).+"), "$1."))
        .bodyFilter(jsonPath("$.friends.*.name").replace(compile("^(\\w).+"), "$1."))
        .bodyFilter(jsonPath("$.grades.*").replace(1.0))
        .build();
```

Take a look at the following example, before and after filtering was applied:

<details>
  <summary>Before</summary>

```json
{
  "id": 1,
  "name": "Alice",
  "password": "s3cr3t",
  "active": true,
  "address": "Anhalter Straße 17 13, 67278 Bockenheim an der Weinstraße",
  "friends": [
    {
      "id": 2,
      "name": "Bob"
    },
    {
      "id": 3,
      "name": "Charlie"
    }
  ],
  "grades": {
    "Math": 1.0,
    "English": 2.2,
    "Science": 1.9,
    "PE": 4.0
  }
}
```
</details>

<details>
  <summary>After</summary>

```json
{
  "id": 1,
  "name": "Alice",
  "active": "unknown",
  "address": "XXX",
  "friends": [
    {
      "id": 2,
      "name": "B."
    },
    {
      "id": 3,
      "name": "C."
    }
  ],
  "grades": {
    "Math": 1.0,
    "English": 1.0,
    "Science": 1.0,
    "PE": 1.0
  }
}
```
</details>

#### Correlation

Logbook uses a *correlation id* to correlate requests and responses. This allows match-related requests and responses that would usually be located in different places in the log file.

If the default implementation of the correlation id is insufficient for your use case, you may provide a custom implementation:

```java
Logbook logbook = Logbook.builder()
    .correlationId(new CustomCorrelationId())
    .build();
```

#### Formatting

*Formatting* defines how requests and responses will be transformed to strings basically. Formatters do **not** specify where requests and responses are logged to — writers do that work.

Logbook comes with two different default formatters: *HTTP* and *JSON*.

##### HTTP

*HTTP* is the default formatting style, provided by the `DefaultHttpLogFormatter`. It is primarily designed to be used for local development and debugging, not for production use. This is because it’s
not as readily machine-readable as JSON.

###### Request

```http
Incoming Request: 2d66e4bc-9a0d-11e5-a84c-1f39510f0d6b
GET http://example.org/test HTTP/1.1
Accept: application/json
Host: localhost
Content-Type: text/plain

Hello world!
```

###### Response

```http
Outgoing Response: 2d66e4bc-9a0d-11e5-a84c-1f39510f0d6b
Duration: 25 ms
HTTP/1.1 200
Content-Type: application/json

{"value":"Hello world!"}
```

##### JSON

*JSON* is an alternative formatting style, provided by the `JsonHttpLogFormatter`. Unlike HTTP, it is primarily designed for production use — parsers and log consumers can easily consume it.

Requires the following dependency:

```xml
<dependency>
  <groupId>org.zalando</groupId>
  <artifactId>logbook-json</artifactId>
</dependency>
```

###### Request

```json
{
  "origin": "remote",
  "type": "request",
  "correlation": "2d66e4bc-9a0d-11e5-a84c-1f39510f0d6b",
  "protocol": "HTTP/1.1",
  "sender": "127.0.0.1",
  "method": "GET",
  "uri": "http://example.org/test",
  "host": "example.org",
  "path": "/test",
  "scheme": "http",
  "port": null,
  "headers": {
    "Accept": ["application/json"],
    "Content-Type": ["text/plain"]
  },
  "body": "Hello world!"
}
```

###### Response

```json
{
  "origin": "local",
  "type": "response",
  "correlation": "2d66e4bc-9a0d-11e5-a84c-1f39510f0d6b",
  "duration": 25,
  "protocol": "HTTP/1.1",
  "status": 200,
  "headers": {
    "Content-Type": ["text/plain"]
  },
  "body": "Hello world!"
}
```

Note: Bodies of type `application/json` (and `application/*+json`) will be *inlined* into the resulting JSON tree. I.e.,
a JSON response body will **not** be escaped and represented as a string:

```json
{
  "origin": "local",
  "type": "response",
  "correlation": "2d66e4bc-9a0d-11e5-a84c-1f39510f0d6b",
  "duration": 25,
  "protocol": "HTTP/1.1",
  "status": 200,
  "headers": {
    "Content-Type": ["application/json"]
  },
  "body": {
    "greeting": "Hello, world!"
  }
}
```


> [!NOTE]  
> Logbook is using [BodyFilters](#Filtering) to inline json payload or to find fields for obfuscation. 
> Filters for JSON bodies are using Jackson, which comes with a defect of dropping off precision from floating point 
> numbers (see [FasterXML/jackson-core/issues/984](https://github.com/FasterXML/jackson-core/issues/984)).
> 
> This can be changed by passing different `JsonGeneratorWrapper` implementations  to the filter respective filters. 
> Available wrappers:
> * `DefaultJsonGeneratorWrapper` - default implementation, which doesn't alter Jackson's `JsonGenerator` behavior
> * `NumberAsStringJsonGeneratorWrapper` - writes floating point numbers as strings, and preserves their precision.
> * `PreciseFloatJsonGeneratorWrapper` - writes floating point with precision, may lead to a performance penalty as 
> BigDecimal is usually used as the representation accessed from JsonParser.


##### Common Log Format

The Common Log Format ([CLF](https://httpd.apache.org/docs/trunk/logs.html#common)) is a standardized text file format used by web servers when generating server log files. The format is supported via
the `CommonsLogFormatSink`:

```text
185.85.220.253 - - [02/Aug/2019:08:16:41 0000] "GET /search?q=zalando HTTP/1.1" 200 -
```

##### Elastic Common Schema Format

The Elastic Common Schema format ([ECS](https://www.elastic.co/docs/reference/ecs)) is a standardized schema for 
structuring log and event data, making it easier to search, analyze, and correlate logs across different applications and services. 
The format is supported when `logbook-spring-boot-ecs-autoconfigure` is on the classpath via the following `EcsSinkSupport` 
implementations provided by the autoconfiguration:
1. `DefaultEcsSink`
2. `HttpStatusCodeBasedEcsSink` (when `logbook.write.status-code-based = true` is [configured](#logger-features)) 

##### Extended Log Format

The Extended Log Format ([ELF](https://en.wikipedia.org/wiki/Extended_Log_Format)) is a standardized text file format, like Common Log Format (CLF), that is used by web servers when generating log
files, but ELF files provide more information and flexibility. The format is supported via the `ExtendedLogFormatSink`.
Also see [W3C](https://www.w3.org/TR/WD-logfile.html) document.

Default fields:

```text
date time c-ip s-dns cs-method cs-uri-stem cs-uri-query sc-status sc-bytes cs-bytes time-taken cs-protocol cs(User-Agent) cs(Cookie) cs(Referrer)
```

Default log output example:

```text
2019-08-02 08:16:41 185.85.220.253 localhost POST /search ?q=zalando 200 21 20 0.125 HTTP/1.1 "Mozilla/5.0 (Windows NT 6.1; Win64; x64; rv:47.0) Gecko/20100101 Firefox/47.0" "name=value" "https://example.com/page?q=123"
```

Users may override default fields with their custom fields through the constructor of `ExtendedLogFormatSink`:

```java
new ExtendedLogFormatSink(new DefaultHttpLogWriter(),"date time cs(Custom-Request-Header) sc(Custom-Response-Header)")
```

For Http header fields: `cs(Any-Header)` and `sc(Any-Header)`, users could specify any headers they want to extract from the request.

Other supported fields are listed in the value of `ExtendedLogFormatSink.Field`, which can be put in the custom field expression.

##### cURL

*cURL* is an alternative formatting style, provided by the `CurlHttpLogFormatter` which will render requests as
executable [`cURL`](https://curl.haxx.se/) commands. Unlike JSON, it is primarily designed for humans.

###### Request

```bash
curl -v -X GET 'http://localhost/test' -H 'Accept: application/json'
```

###### Response

See [HTTP](#http) or provide own fallback for responses:

```java
new CurlHttpLogFormatter(new JsonHttpLogFormatter());
```

##### Splunk

*Splunk* is an alternative formatting style, provided by the `SplunkHttpLogFormatter` which will render
requests and response as key-value pairs.

###### Request

```text
origin=remote type=request correlation=2d66e4bc-9a0d-11e5-a84c-1f39510f0d6b protocol=HTTP/1.1 sender=127.0.0.1 method=POST uri=http://example.org/test host=example.org scheme=http port=null path=/test headers={Accept=[application/json], Content-Type=[text/plain]} body=Hello world!

```

###### Response

```text
origin=local type=response correlation=2d66e4bc-9a0d-11e5-a84c-1f39510f0d6b duration=25 protocol=HTTP/1.1 status=200 headers={Content-Type=[text/plain]} body=Hello world!
```

#### Writing

Writing defines where formatted requests and responses are written to. Logbook comes with three implementations:
Logger, Stream and Chunking.

##### Logger

By default, requests and responses are logged with an *slf4j* logger that uses the `org.zalando.logbook.Logbook`
category and the log level `trace`. This can be customized:

```java
Logbook logbook = Logbook.builder()
    .sink(new DefaultSink(new DefaultHttpLogFormatter()))
    .build();
```

##### Logger features

Logger can also log the responses with `WARN` / `ERROR` levels based on the HTTP response status codes. This can be customized programmatically:
```java
Logbook logbook = Logbook.builder()
        .sink(new HttpStatusCodeBasedSink(new DefaultHttpLogFormatter()))
        .build();
```

or by configuring a property

```
logbook.write.status-code-based: true
```

##### Stream

An alternative implementation is to log requests and responses to a `PrintStream`, e.g. `System.out` or `System.err`. This is usually a bad choice for running in production, but can sometimes be
useful for short-term local development and/or investigation.

```java
Logbook logbook = Logbook.builder()
    .sink(new DefaultSink(
            new DefaultHttpLogFormatter(),
            new StreamHttpLogWriter(System.err)
    ))
    .build();
```

##### Chunking

The `ChunkingSink` will split long messages into smaller chunks and will write them individually while delegating to another sink:

```java
Logbook logbook = Logbook.builder()
    .sink(new ChunkingSink(sink, 1000))
    .build();

```

#### Sink

The combination of `HttpLogFormatter` and `HttpLogWriter` suits most use cases well, but it has limitations.
Implementing the `Sink` interface directly allows for more sophisticated use cases, e.g. writing requests/responses
to a structured persistent storage like a database.

Multiple sinks can be combined into one using the `CompositeSink`.

### Servlet

You’ll have to register the `LogbookFilter` as a `Filter` in your filter chain — either in your `web.xml` file (please note that the xml approach will use all the defaults and is not configurable):

```xml
<filter>
    <filter-name>LogbookFilter</filter-name>
    <filter-class>org.zalando.logbook.servlet.LogbookFilter</filter-class>
</filter>
<filter-mapping>
    <filter-name>LogbookFilter</filter-name>
    <url-pattern>/*</url-pattern>
    <dispatcher>REQUEST</dispatcher>
    <dispatcher>ASYNC</dispatcher>
</filter-mapping>
```

or programmatically, via the `ServletContext`:

```java
context.addFilter("LogbookFilter", new LogbookFilter(logbook))
    .addMappingForUrlPatterns(EnumSet.of(REQUEST, ASYNC), true, "/*"); 
```

**Beware**: The `ERROR` dispatch is not supported. You're strongly advised to produce error responses within the
`REQUEST` or `ASNYC` dispatch.

The `LogbookFilter` will, by default, treat requests with a `application/x-www-form-urlencoded` body not different from
any other request, i.e you will see the request body in the logs. The downside of this approach is that you won't be
able to use any of the `HttpServletRequest.getParameter*(..)` methods. See issue [#94](../../issues/94) for some more
details.

#### Form Requests

As of Logbook 1.5.0, you can now specify one of three strategies that define how Logbook deals with this situation by
using the `logbook.filter.form-request` system property:

| Value            | Pros                                                                              | Cons                                               |
|------------------|-----------------------------------------------------------------------------------|----------------------------------------------------|
| `body` (default) | Body is logged                                                                    | Downstream code can **not use `getParameter*()`**  |
| `parameter`      | Body is logged (but it's reconstructed from parameters)                           | Downstream code can **not use `getInputStream()`** |
| `off`            | Downstream code can decide whether to use `getInputStream()` or `getParameter*()` | Body is **not logged**                             |

#### Security

Secure applications usually need a slightly different setup. You should generally avoid logging unauthorized requests, especially the body, because it quickly allows attackers to flood your logfile —
and, consequently, your precious disk space. Assuming that your application handles authorization inside another filter, you have two choices:

- Don't log unauthorized requests
- Log unauthorized requests without the request body

You can easily achieve the former setup by placing the `LogbookFilter` after your security filter. The latter is a little bit more sophisticated. You’ll need two `LogbookFilter` instances — one before
your security filter, and one after it:

```java
context.addFilter("SecureLogbookFilter", new SecureLogbookFilter(logbook))
    .addMappingForUrlPatterns(EnumSet.of(REQUEST, ASYNC), true, "/*");
context.addFilter("securityFilter", new SecurityFilter())
    .addMappingForUrlPatterns(EnumSet.of(REQUEST), true, "/*");
context.addFilter("LogbookFilter", new LogbookFilter(logbook))
    .addMappingForUrlPatterns(EnumSet.of(REQUEST, ASYNC), true, "/*");
```

The first logbook filter will log unauthorized requests **only**. The second filter will log authorized requests, as always.

#### Async Completion Listener

For asynchronous requests the response is written on a different thread than the one that handled the request. `LogbookFilter` registers an `AsyncOnCompleteListener` to log the response once it becomes
available, so any thread-local context — a tracing context, an MDC, a security context — is no longer visible by the time the response is logged.

`AsyncOnCompleteListenerWrapper` wraps that listener before it is registered, on the request thread, which is where such context can still be captured:

```java
AsyncOnCompleteListenerWrapper wrapper = listener -> {
    final ContextSnapshot snapshot = contextSnapshotFactory.captureAll();
    return event -> {
        try (ContextSnapshot.Scope ignored = snapshot.setThreadLocals()) {
            listener.onComplete(event);
        }
    };
};

context.addFilter("LogbookFilter", new LogbookFilter(logbook).withAsyncOnCompleteListenerWrapper(wrapper))
    .addMappingForUrlPatterns(EnumSet.of(REQUEST, ASYNC), true, "/*");
```

`SecureLogbookFilter` supports the same. The default, `AsyncOnCompleteListenerWrapper.identity()`, registers the listener as-is.

With the Spring Boot starter it is enough to declare an `AsyncOnCompleteListenerWrapper` bean; it is picked up by both the `logbookFilter` and the `secureLogbookFilter`.

Note that `wrap` is called once per filter for every asynchronous request — twice when both filters are registered — and always on the request thread. Implementations must therefore be stateless and thread-safe, and should capture the context inside `wrap` as shown above rather than storing it in a field.

### HTTP Client

The `logbook-httpclient` module contains both an `HttpRequestInterceptor` and an `HttpResponseInterceptor` to use with the `HttpClient`:

```java
CloseableHttpClient client = HttpClientBuilder.create()
        .addInterceptorFirst(new LogbookHttpRequestInterceptor(logbook))
        .addInterceptorFirst(new LogbookHttpResponseInterceptor())
        .build();
```

Since the `LogbookHttpResponseInterceptor` is incompatible with the `HttpAsyncClient` there is another way to log responses:

```java
CloseableHttpAsyncClient client = HttpAsyncClientBuilder.create()
        .addInterceptorFirst(new LogbookHttpRequestInterceptor(logbook))
        .build();
        
// and then wrap your response consumer
client.execute(producer, new LogbookHttpAsyncResponseConsumer<>(consumer), callback)
```

### HTTP Client 5

The recommended classic `HttpClient` integration combines a request interceptor with a response execution handler:

```java
CloseableHttpClient client = HttpClientBuilder.create()
        .addRequestInterceptorLast(new LogbookHttpRequestInterceptor(logbook))
        .addExecInterceptorFirst("Logbook", new LogbookHttpResponseExecHandler())
        .build();
```

The request interceptor should be added last so that it sees headers added by HttpClient's protocol processing, including default headers and the configured user agent. The execution handler should be added first so that it logs the final response after HttpClient has applied response decompression, when content compression is enabled. Together they log one logical request/response pair, even when HttpClient performs redirects, retries, or authentication challenges internally. Do not register a `LogbookHttpResponseInterceptor` on the same client, since it represents the alternative per-exchange response integration.

Request capture happens at HttpClient's final protocol-processing boundary. Connection-pool waiting, DNS lookup, connection establishment, and TLS negotiation occur before that point, so they are not included in the logged correlation duration. A request that fails before reaching protocol processing is not logged by this integration.

Response headers are logged as exposed by HttpClient. A transparently decoded entity can therefore retain its original `Content-Encoding` or encoded `Content-Length` header even though the logged body is decoded.

The original combined `LogbookHttpExecHandler` remains available for compatibility and avoids an additional protocol interceptor:

```java
CloseableHttpClient client = HttpClientBuilder.create()
        .addExecInterceptorFirst("Logbook", new LogbookHttpExecHandler(logbook))
        .build();
```

This combined handler captures the request before HttpClient runs its protocol interceptors. Headers added later by `setDefaultHeaders`, `setUserAgent`, or request interceptors are therefore not included in the request log.

To log every physical exchange instead of one logical exchange, use protocol interceptors. Enabling the response interceptor's decompression option makes gzip and x-gzip bodies available to logging and body filters before HttpClient performs its own decompression:

```java
CloseableHttpClient client = HttpClientBuilder.create()
        .addRequestInterceptorLast(new LogbookHttpRequestInterceptor(logbook))
        .addResponseInterceptorLast(new LogbookHttpResponseInterceptor(true))
        .build();
```

This mode performs an additional logging-only decompression pass and is limited to gzip and x-gzip. It is useful when each redirect, retry, or authentication exchange that produces a response must be logged separately; an I/O failure without a response still produces only its request record. When using the Spring-provided legacy response-interceptor bean, enable this behavior with `logbook.httpclient5.decompress-response=true`; the interceptor beans still need to be registered on the client.

For the asynchronous client, register the request interceptor last and wrap the response consumer. HttpClient 5.6 transparently decompresses the result before it reaches the consumer when content compression is enabled, so additional Logbook decompression is normally disabled:

```java
CloseableHttpAsyncClient client = HttpAsyncClientBuilder.create()
        .addRequestInterceptorLast(new LogbookHttpRequestInterceptor(logbook))
        .build();

// and then wrap your response consumer
client.execute(
        producer,
        new LogbookHttpAsyncResponseConsumer<>(
                consumer,
                SimpleHttpResponse::getBodyBytes,
                false),
        callback);
```

### JAX-RS 3.x (aka Jakarta RESTful Web Services)

The `logbook-jaxrs` module contains:

A `LogbookClientFilter` to be used for applications making HTTP requests

```java
client.register(new LogbookClientFilter(logbook));
```

A `LogbookServerFilter` for be used with HTTP servers

```java
resourceConfig.register(new LogbookServerFilter(logbook));
```

### JDK HTTP Server

The `logbook-jdkserver` module provides support for
[JDK HTTP server](https://docs.oracle.com/javase/8/docs/jre/api/net/httpserver/spec/com/sun/net/httpserver/HttpServer.html)
and contains:

A `LogbookFilter` to be used with the builtin server

```java
httpServer.createContext(path,handler).getFilters().add(new LogbookFilter(logbook))
```

### Netty

The `logbook-netty` module contains:

A `LogbookClientHandler` to be used with an `HttpClient`:

```java
HttpClient httpClient =
        HttpClient.create()
                .doOnConnected(
                        (connection -> connection.addHandlerLast(new LogbookClientHandler(logbook)))
                );
```

A `LogbookServerHandler` for use used with an `HttpServer`:

```java
HttpServer httpServer =
        HttpServer.create()
                .doOnConnection(
                        connection -> connection.addHandlerLast(new LogbookServerHandler(logbook))
                );
```

#### Spring WebFlux

Users of Spring WebFlux can pick any of the following options:

- Programmatically create a `NettyWebServer` (passing an `HttpServer`)
- Register a custom `NettyServerCustomizer`
- Programmatically create a `ReactorClientHttpConnector` (passing an `HttpClient`)
- Register a custom `WebClientCustomizer`
- Use separate connector-independent module `logbook-spring-webflux`

##### Reactive server mode

On the reactive stack the Spring Boot starter registers a Reactor Netty handler by default. It sits at the
transport layer, so the request is logged before tracing has started and the request entry carries no trace id.

Set `logbook.reactive.server-mode` to `web-filter` to log through `LogbookWebFilter` instead. It runs inside the
WebFlux pipeline, after tracing has started. It can also capture responses resolved inside the WebFlux/controller
pipeline, including responses produced by `@RestControllerAdvice`. It does not guarantee capture of every global
`WebExceptionHandler` or default error response:

```yaml
logbook:
  reactive:
    server-mode: web-filter

spring:
  reactor:
    # required for the trace id to reach the MDC, e.g. %X{traceId}
    context-propagation: auto
```

Tracing contexts live in the Reactor context, while logging patterns such as `%X{traceId}` read the MDC. Spring Boot
only bridges the two when `spring.reactor.context-propagation` is set to `auto`, so without it Logbook's entries are
still written without a trace id.

The filter is registered before Spring Security, so requests rejected by it are logged as well — the same behaviour
the Reactor Netty handler provides. Declare your own `logbookServerFilter` bean to choose a different order.

The default is `netty`. Only one of the two is ever registered, and `logbook.filter.enabled: false` still
disables server logging in either mode.

##### Reactive client tracing

The client handler runs on an event loop thread, outside the reactive chain that issued the request, so Logbook
restores the tracing context from the channel before writing. This needs a `WebClient` instrumented with
observations, since it is the client observation that carries the trace onto the channel. Spring Boot's
autoconfigured `WebClient.Builder` already does so; a hand-built one needs `.observationRegistry(...)`.
Without it the outgoing entries are still logged, only without a trace id.

Restoring the context needs `io.micrometer:context-propagation`, which Micrometer tracing brings along; when it is
absent the step is skipped.

#### Micronaut

Users of Micronaut can follow the [official docs](https://docs.micronaut.io/snapshot/guide/index.html#nettyClientPipeline) on how to integrate Logbook with Micronaut.

:warning: Even though Quarkus and Vert.x use Netty under the hood, unfortunately neither of them allows accessing or customizing it (yet).

### OkHttp v2.x

The `logbook-okhttp2` module contains an `Interceptor` to use with version 2.x of the `OkHttpClient`:

```java
OkHttpClient client = new OkHttpClient();
client.networkInterceptors().add(new LogbookInterceptor(logbook));
```

If you're expecting gzip-compressed responses you need to register our `GzipInterceptor` in addition.
The transparent gzip support built into OkHttp will run after any network interceptor which forces
logbook to log compressed binary responses.

```java
OkHttpClient client = new OkHttpClient();
client.networkInterceptors().add(new LogbookInterceptor(logbook));
client.networkInterceptors().add(new GzipInterceptor());
```

### OkHttp v3.x

The `logbook-okhttp` module contains an `Interceptor` to use with version 3.x of the `OkHttpClient`:

```java
OkHttpClient client = new OkHttpClient.Builder()
        .addNetworkInterceptor(new LogbookInterceptor(logbook))
        .build();
```

If you're expecting gzip-compressed responses you need to register our `GzipInterceptor` in addition.
The transparent gzip support built into OkHttp will run after any network interceptor which forces
logbook to log compressed binary responses.

```java
OkHttpClient client = new OkHttpClient.Builder()
        .addNetworkInterceptor(new LogbookInterceptor(logbook))
        .addNetworkInterceptor(new GzipInterceptor())
        .build();
```

### Ktor

The `logbook-ktor-client` module contains:

A `LogbookClient` to be used with an `HttpClient`:

```kotlin
private val client = HttpClient(CIO) {
    install(LogbookClient) {
        logbook = logbook
    }
}
```

The `logbook-ktor-server` module contains:

A `LogbookServer` to be used with an `Application`:

```kotlin
private val server = embeddedServer(CIO) {
    install(LogbookServer) {
        logbook = logbook
    }
}
```

Alternatively, you can use `logbook-ktor`, which ships both `logbook-ktor-client` and `logbook-ktor-server` modules.

### Spring
The `logbook-spring` module contains a `ClientHttpRequestInterceptor` to use with `RestTemplate`:

```java
    LogbookClientHttpRequestInterceptor interceptor = new LogbookClientHttpRequestInterceptor(logbook);
    RestTemplate restTemplate = new RestTemplate();
    restTemplate.getInterceptors().add(interceptor);
```

### Spring Boot Starter

Logbook comes with a convenient auto configuration for Spring Boot users. It sets up all of the following parts automatically with sensible defaults:

- Servlet filter
- Second Servlet filter for unauthorized requests (if Spring Security is detected)
- Header-/Parameter-/Body-Filters
- HTTP-/JSON-style formatter
- Logging writer

Instead of declaring a dependency to `logbook-core` declare one to the Spring Boot Starter:

```xml
<dependency>
    <groupId>org.zalando</groupId>
    <artifactId>logbook-spring-boot-starter</artifactId>
    <version>${logbook.version}</version>
</dependency>
```

Every bean can be overridden and customized if needed, e.g. like this:

```java
@Bean
public BodyFilter bodyFilter() {
    return merge(
            defaultValue(), 
            replaceJsonStringProperty(singleton("secret"), "XXX"));
}
```

Please refer to [`LogbookAutoConfiguration`](logbook-spring-boot-autoconfigure/src/main/java/org/zalando/logbook/autoconfigure/LogbookAutoConfiguration.java)
or the following table to see a list of possible integration points:

| Type                     | Name                  | Default                                                                   |
|--------------------------|-----------------------|---------------------------------------------------------------------------|
| `FilterRegistrationBean` | `secureLogbookFilter` | Based on `LogbookFilter`                                                  |
| `FilterRegistrationBean` | `logbookFilter`       | Based on `LogbookFilter`                                                  |
| `Logbook`                |                       | Based on condition, filters, formatter and writer                         |
| `Predicate<HttpRequest>` | `requestCondition`    | No filter; is later combined with `logbook.exclude` and `logbook.exclude` |
| `HeaderFilter`           |                       | Based on `logbook.obfuscate.headers`                                      |
| `PathFilter`             |                       | Based on `logbook.obfuscate.paths`                                        |
| `QueryFilter`            |                       | Based on `logbook.obfuscate.parameters`                                   |
| `BodyFilter`             |                       | `BodyFilters.defaultValue()`, see [filtering](#filtering)                 |
| `RequestFilter`          |                       | `RequestFilters.defaultValue()`, see [filtering](#filtering)              |
| `ResponseFilter`         |                       | `ResponseFilters.defaultValue()`, see [filtering](#filtering)             |
| `Strategy`               |                       | `DefaultStrategy`                                                         |
| `AttributeExtractor`     |                       | `NoOpAttributeExtractor`                                                  |
| `Sink`                   |                       | `DefaultSink`                                                             |
| `HttpLogFormatter`       |                       | `JsonHttpLogFormatter`                                                    |
| `HttpLogWriter`          |                       | `DefaultHttpLogWriter`                                                    |
| `AsyncOnCompleteListenerWrapper` | `asyncOnCompleteListenerWrapper` | Identity, see [async completion listener](#async-completion-listener)     |

Multiple filters are merged into one.

#### Autoconfigured beans from `logbook-spring`
Some classes from `logbook-spring` are included in the auto configuration.

You can autowire `LogbookClientHttpRequestInterceptor` with code like:
```java
private final RestTemplate restTemplate;
MyClient(RestTemplateBuilder builder, LogbookClientHttpRequestInterceptor interceptor){
  this.restTemplate = builder
    .additionalInterceptors(interceptor)
    .build();
}
```

#### Configuration

The following tables show the available configuration (sorted alphabetically):

| Configuration                            | Description                                                                                                                                                                                                         | Default            |
|------------------------------------------|---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|--------------------|
| `logbook.attribute-extractors`           | List of [AttributeExtractor](#attribute-extractor)s, including configurations such as `type` (currently `JwtFirstMatchingClaimExtractor` or `JwtAllMatchingClaimsExtractor`), `claim-names` and `claim-key`.        | `[]`               |
| `logbook.client.predicate.include`       | Include only certain paths and methods for outgoing requests (if defined)                                                                                                                                           | `[]`               |
| `logbook.client.predicate.exclude`       | Exclude certain paths and methods for outgoing requests (overrides `logbook.client.predicate.include`)                                                                                                              | `[]`               |
| `logbook.filter.enabled`                 | Enable the [`LogbookFilter`](#servlet)                                                                                                                                                                              | `true`             |
| `logbook.filter.form-request-mode`       | Determines how [form requests](#form-requests) are handled                                                                                                                                                          | `body`             |
| `logbook.filter.max-buffer-size`         | Maximum amount of request/response body data to buffer in memory before discarding capture and streaming directly                                                                                                   | `-1` (disabled)    |
| `logbook.filters.body.default-enabled`   | Enables/disables default body filters that are collected by java.util.ServiceLoader                                                                                                                                 | `true`             |
| `logbook.format.style`                   | [Formatting style](#formatting) (`http`, `json`, `curl` or `splunk`)                                                                                                                                                | `json`             |
| `logbook.httpclient.decompress-response` | Enables/disables additional decompression process for HttpClient with gzip encoded body (to logging purposes only). This means extra decompression and possible performance impact.                                 | `false` (disabled) |
| `logbook.httpclient5.decompress-response`| Enables/disables logging-only gzip/x-gzip decompression for the legacy HttpClient 5 response-interceptor integration. When content compression is enabled, the recommended response execution handler uses HttpClient's decompressed response instead. | `false` (disabled) |
| `logbook.minimum-status`                 | Minimum status to enable logging (`status-at-least` and `body-only-if-status-at-least`)                                                                                                                             | `400`              |
| `logbook.obfuscate.headers`              | List of header names that need obfuscation                                                                                                                                                                          | `[Authorization]`  |
| `logbook.obfuscate.json-body-fields`     | List of JSON body fields to be obfuscated                                                                                                                                                                           | `[]`               |
| `logbook.obfuscate.parameters`           | List of parameter names that need obfuscation                                                                                                                                                                       | `[access_token]`   |
| `logbook.obfuscate.paths`                | List of paths that need obfuscation. Check [Filtering](#filtering) for syntax.                                                                                                                                      | `[]`               |
| `logbook.obfuscate.replacement`          | A value to be used instead of an obfuscated one                                                                                                                                                                     | `XXX`              |
| `logbook.predicate.include`              | Include only certain paths and methods for all requests (if defined)                                                                                                                                                 | `[]`               |
| `logbook.predicate.exclude`              | Exclude certain paths and methods for all requests (overrides `logbook.predicate.include`)                                                                                                                           | `[]`               |
| `logbook.reactive.server-mode`           | Selects the reactive server integration: `netty` or `web-filter` (see [Spring WebFlux](#spring-webflux))                                                                                                            | `netty`            |
| `logbook.server.predicate.include`       | Include only certain paths and methods for incoming requests (if defined)                                                                                                                                             | `[]`               |
| `logbook.server.predicate.exclude`       | Exclude certain paths and methods for incoming requests (overrides `logbook.server.predicate.include`)                                                                                                              | `[]`               |
| `logbook.secure-filter.enabled`          | Enable the [`SecureLogbookFilter`](#servlet)                                                                                                                                                                        | `true`             |
| `logbook.strategy`                       | [Strategy](#strategy) (`default`, `status-at-least`, `body-only-if-status-at-least`, `without-body`)                                                                                                                | `default`          |
| `logbook.write.chunk-size`               | Splits log lines into smaller chunks of size up-to `chunk-size`.                                                                                                                                                    | `0` (disabled)     |
| `logbook.write.status-code-based`        | Enables status-code-aware log levels. Responses with 2xx/3xx are logged at `TRACE`, 4xx at `WARN`, 5xx at `ERROR`. Requests are always logged at `TRACE`.                                                          | `false`            |
| `logbook.write.max-body-size`            | Truncates the body up to `max-body-size` characters and appends `...`.  <br/> :warning: Logbook will still buffer the full body, if the request is eligible for logging, regardless of the `logbook.write.max-body-size` value | `-1` (disabled)    |
| `logbook.write.validate-json-body`       | Validates JSON bodies before embedding as raw JSON values. If validation fails, the body is logged as a quoted string instead. Adds a small parsing overhead per request/response.                                  | `false`            |

The global predicates are applied to both incoming and outgoing requests. Use `logbook.server.predicate` for incoming requests and `logbook.client.predicate` for outgoing requests when they need different filters:

```yaml
logbook:
  server:
    predicate:
      include:
        - path: /api/**
        - path: /int/**
  client:
    predicate:
      include:
        - path: /**
```

##### Example configuration

```yaml
logbook:
  predicate:
    include:
      - path: /api/**
        methods: 
         - GET
         - POST
      - path: /actuator/**
    exclude:
      - path: /actuator/health
      - path: /api/admin/**
        methods: 
         - POST
  filter.enabled: true
  secure-filter.enabled: true
  format.style: http
  strategy: body-only-if-status-at-least
  minimum-status: 400
  obfuscate:
    headers:
      - Authorization
      - X-Secret
    parameters:
      - access_token
      - password
  write:
    chunk-size: 1000
  attribute-extractors:
    - type: JwtFirstMatchingClaimExtractor
      claim-names: [ "sub", "subject" ]
      claim-key: Principal
    - type: JwtAllMatchingClaimsExtractor
      claim-names: [ "sub", "iat" ]
```

### logstash-logback-encoder

For basic Logback configuraton

```
<appender name="STDOUT" class="ch.qos.logback.core.ConsoleAppender">
    <encoder class="net.logstash.logback.encoder.LogstashEncoder"/>
</appender>
```

configure Logbook with a `LogstashLogbackSink`

```
HttpLogFormatter formatter = new JsonHttpLogFormatter();
LogstashLogbackSink sink = new LogstashLogbackSink(formatter);
```

for outputs like

```
{
  "@timestamp" : "2019-03-08T09:37:46.239+01:00",
  "@version" : "1",
  "message" : "GET http://localhost/test?limit=1",
  "logger_name" : "org.zalando.logbook.Logbook",
  "thread_name" : "main",
  "level" : "TRACE",
  "level_value" : 5000,
  "http" : {
     // logbook request/response contents
  }
}
```

#### Customizing default Logging Level

You have the flexibility to customize the default logging level by initializing `LogstashLogbackSink` with a specific level. For instance:

```
LogstashLogbackSink sink = new LogstashLogbackSink(formatter, Level.INFO); 
```

## Known Issues

1. The Logbook Servlet Filter interferes with downstream code using `getWriter` and/or `getParameter*()`. See [Servlet](#servlet) for more details.
2. The Logbook Servlet Filter does **NOT** support `ERROR` dispatch. You're strongly encouraged to not use it to produce error responses.

## Getting Help with Logbook

If you have questions, concerns, bug reports, etc., please file an issue in this repository's [Issue Tracker](https://github.com/zalando/logbook/issues).

## Getting Involved/Contributing

To contribute, simply make a pull request and add a brief description (1-2 sentences) of your addition or change. For
more details, check the [contribution guidelines](.github/CONTRIBUTING.md).

## Alternatives

- [Apache HttpClient Wire Logging](http://hc.apache.org/httpcomponents-client-4.5.x/logging.html)
    - Client-side only
    - Apache HttpClient exclusive
    - Support for HTTP bodies
- [Spring Boot Access Logging](http://docs.spring.io/spring-boot/docs/current/reference/htmlsingle/#howto-configure-accesslogs)
    - Spring application only
    - Server-side only
    - Tomcat/Undertow/Jetty exclusive
    - **No** support for HTTP bodies
- [Tomcat Request Dumper Filter](https://tomcat.apache.org/tomcat-7.0-doc/config/filter.html#Request_Dumper_Filter)
    - Server-side only
    - Tomcat exclusive
    - **No** support for HTTP bodies
- [logback-access](http://logback.qos.ch/access.html)
    - Server-side only
    - Any servlet container
    - Support for HTTP bodies

## Credits and References

![Creative Commons (Attribution-Share Alike 3.0 Unported](https://licensebuttons.net/l/by-sa/3.0/80x15.png)
[*Grand Turk, a replica of a three-masted 6th rate frigate from Nelson's days - logbook and charts*](https://commons.wikimedia.org/wiki/File:Grand_Turk(34).jpg)
by [JoJan](https://commons.wikimedia.org/wiki/User:JoJan) is licensed under a
[Creative Commons (Attribution-Share Alike 3.0 Unported)](http://creativecommons.org/licenses/by-sa/3.0/).
