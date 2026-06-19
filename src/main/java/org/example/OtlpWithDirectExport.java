package org.example;

import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.SpanKind;
import io.opentelemetry.api.trace.Tracer;
import io.opentelemetry.exporter.otlp.http.trace.OtlpHttpSpanExporter;
import io.opentelemetry.sdk.OpenTelemetrySdk;
import io.opentelemetry.sdk.resources.Resource;
import io.opentelemetry.sdk.trace.SdkTracerProvider;
import io.opentelemetry.sdk.trace.SdkTracerProviderBuilder;
import io.opentelemetry.sdk.trace.export.SimpleSpanProcessor;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Properties;
import java.util.UUID;

import static io.opentelemetry.proto.collector.trace.v1.TraceServiceGrpc.SERVICE_NAME;
import static io.opentelemetry.semconv.resource.attributes.ResourceAttributes.TELEMETRY_SDK_LANGUAGE;

public final class OtlpWithDirectExport {

    private static final Path LOCAL_CONFIG_PATH = Path.of("local.properties");
    private static final Properties LOCAL_PROPERTIES = loadLocalProperties();

    // -------------------------------------------
    // if not RUN_ILI then run local
    private static final boolean RUN_REMOTE = true;
    private static final int NUMBER_OF_TRACES = -1;                          // if -1 then endless loop
    private static final int NUMBER_OF_TRACES_PER_MINUTE = -1;
    // if -1 there is no additional sleep and exact number of traces should be used

    // ----------------------------------<-------------------------------------------

    public static final String DT_API_URL_REMOTE = requireConfig("dt.api.url.remote");

    public static final String DT_API_URL_LOCAL = requireConfig("dt.api.url.local");

    private static final int MILLIS_IN_1_MINUTE = 60000;
    private static final int MILLIS_TO_WAIT_AFTER_SINGLE_SPAN = 10;
    private static final long TIME_TO_WAIT =
            (long) ((MILLIS_IN_1_MINUTE - (NUMBER_OF_TRACES_PER_MINUTE * MILLIS_TO_WAIT_AFTER_SINGLE_SPAN))
                    / (double) NUMBER_OF_TRACES_PER_MINUTE);

    private static final String DT_API_TOKEN_REMOTE = requireConfig("dt.api.token.remote");
    private static final String DT_API_TOKEN_LOCAL = requireConfig("dt.api.token.local");

    public static void main(String[] args) throws InterruptedException {

        System.out.println("Start with time to wait: " + TIME_TO_WAIT + " millis");

        Resource resource = Resource.getDefault().merge(Resource.builder()
                .put(SERVICE_NAME, "service 1")
                .put(TELEMETRY_SDK_LANGUAGE, "java")
                //				.put("k8s.namespace.annotation.annot2", "abc1")
                //				.put("aws.tags.awsTag1", "awsTag1")
                //				.put("k8s.namespace.annotation.attribute_name_k8s", "someK8sAtt")
                //				.put("k8s.namespace.label.someK8sLabel1", "someK8sAtt")

                .build());

        // load-generator-7d556747cc-2xm82
        // hello-world-d79bcc86d-dbqbk
        OtlpHttpSpanExporter spanExporter = OtlpHttpSpanExporter.builder()
                .setEndpoint(RUN_REMOTE ? DT_API_URL_REMOTE : DT_API_URL_LOCAL)
                .addHeader("Authorization", "Api-Token " + (RUN_REMOTE ? DT_API_TOKEN_REMOTE : DT_API_TOKEN_LOCAL))
                .addHeader("Connection", "close")
                .build();

        SimpleSpanProcessor spanProcessor = SimpleSpanProcessor
                .builder(spanExporter)
                .build();


        SdkTracerProviderBuilder sdkTracerProviderBuilder = SdkTracerProvider.builder().setResource(resource);

        sdkTracerProviderBuilder.addSpanProcessor(spanProcessor);

        SdkTracerProvider tracerProvider = sdkTracerProviderBuilder.build();

        OpenTelemetrySdk openTelemetrySdk =
                OpenTelemetrySdk.builder()
                        .setTracerProvider(tracerProvider)
                        .buildAndRegisterGlobal();

        Runtime.getRuntime().addShutdownHook(new Thread(openTelemetrySdk::close));
        Tracer tracer = openTelemetrySdk.getTracerProvider().tracerBuilder("my-tracer").build();

        long i = 0L;

        while (true) {

            String randomUUID = UUID.randomUUID().toString();
            Span span1 = tracer.spanBuilder("mo test 1")
                    .setSpanKind(SpanKind.SERVER)
                    .setAttribute("http.request.method", "GET")
                    .setAttribute("http.status_code", 200)
                    .setAttribute("url.path", "/v1/identity/group-alias/id/" + randomUUID)
                    .startSpan();

            span1.end();

            Span span2 = tracer.spanBuilder("adobe case 1")
                    .setSpanKind(SpanKind.SERVER)
                    .setAttribute("http.request.method", "GET")
                    .setAttribute("adobe.em.env_type", "y")
                    .setAttribute("http.status_code", 200)
                    .setAttribute("url.path", "/content/wknd/" + randomUUID)
                    .startSpan();

            span2.end();

            Span span3 = tracer.spanBuilder("adobe case 2")
                    .setSpanKind(SpanKind.SERVER)
                    .setAttribute("http.request.method", "GET")
                    .setAttribute("adobe.em.env_type", "x")
                    .setAttribute("http.status_code", 200)
                    .setAttribute("url.path", "/content/workdays/" + randomUUID)
                    .startSpan();

            span3.end();


            Span span4 = tracer.spanBuilder("example 4")
                    .setSpanKind(SpanKind.SERVER)
                    .setAttribute("http.request.method", "GET")
                    .setAttribute("http.status_code", 200)
                    .setAttribute("url.path", "/api/v1/workout/" + randomUUID)
                    .startSpan();

            span4.end();

            Span span5 = tracer.spanBuilder("example 5")
                    .setSpanKind(SpanKind.SERVER)
                    .setAttribute("http.request.method", "GET")
                    .setAttribute("http.status_code", 200)
                    .setAttribute("url.path", "/api/v1/test/" + randomUUID)
                    .startSpan();

            span5.end();


            Thread.sleep(MILLIS_TO_WAIT_AFTER_SINGLE_SPAN);
            System.out.println("sent at " + Instant.now() + " now wait");

            // ------------------------------------------------------------
            if (NUMBER_OF_TRACES != -1) {
                if (i < NUMBER_OF_TRACES - 1) {
                    i++;
                    Thread.sleep(TIME_TO_WAIT);
                } else {
                    break;
                }
            }
            if (NUMBER_OF_TRACES_PER_MINUTE != -1) {
                Thread.sleep(TIME_TO_WAIT);
            }
        }
        // sleep for a bit to let everything settle
        Thread.sleep(500);
        System.out.println("Bye");
    }

    private static String requireConfig(String key) {
        String value = LOCAL_PROPERTIES.getProperty(key);

        if (value == null || value.isBlank()) {
            throw new IllegalStateException("Missing required property '" + key + "' in " + LOCAL_CONFIG_PATH);
        }

        return value;
    }

    private static Properties loadLocalProperties() {
        Properties properties = new Properties();

        try (InputStream inputStream = Files.newInputStream(LOCAL_CONFIG_PATH)) {
            properties.load(inputStream);
            return properties;
        } catch (IOException exception) {
            throw new IllegalStateException("Unable to load local config from " + LOCAL_CONFIG_PATH, exception);
        }
    }

}