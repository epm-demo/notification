package com.platform.notification.support;

import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationHandler;
import io.opentelemetry.context.Context;
import io.opentelemetry.sdk.trace.ReadWriteSpan;
import io.opentelemetry.sdk.trace.ReadableSpan;
import io.opentelemetry.sdk.trace.SpanProcessor;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.stream.Stream;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;

@TestConfiguration(proxyBeanMethods = false)
public class TelemetryCapture {

    private final List<String> spans = new CopyOnWriteArrayList<>();
    private final List<String> observations = new CopyOnWriteArrayList<>();

    @Bean
    SpanProcessor capturingSpanProcessor() {
        return new SpanProcessor() {
            @Override
            public void onStart(Context parentContext, ReadWriteSpan span) {
                spans.add(span.getName());
            }

            @Override
            public boolean isStartRequired() {
                return true;
            }

            @Override
            public void onEnd(ReadableSpan span) {
                var data = span.toSpanData();
                spans.add(
                        data.getName() + " " + data.getAttributes() + " " + data.getEvents() + " " + data.getStatus());
            }

            @Override
            public boolean isEndRequired() {
                return true;
            }
        };
    }

    @Bean
    ObservationHandler<Observation.Context> capturingObservationHandler() {
        return new ObservationHandler<>() {
            @Override
            public void onStop(Observation.Context context) {
                observations.add(context.getName() + " " + context.getContextualName() + " "
                        + context.getAllKeyValues() + " " + context.getError());
            }

            @Override
            public boolean supportsContext(Observation.Context context) {
                return true;
            }
        };
    }

    public List<String> spans() {
        return List.copyOf(spans);
    }

    public List<String> observations() {
        return List.copyOf(observations);
    }

    public List<String> all() {
        return Stream.concat(spans.stream(), observations.stream()).toList();
    }
}
