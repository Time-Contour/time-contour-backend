package com.timecontour.config;


import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.annotation.EnableKafka;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.BackOff;
import org.springframework.util.backoff.BackOffExecution;


@Slf4j
@EnableKafka
@Configuration
public class KafkaConfig {

    @Bean
    public DefaultErrorHandler kafkaErrorHandler() {

        BackOff backOff = () -> new BackOffExecution() {

            private final long[] intervals = {1_000L, 5_000L, 10_000L};
            private int attempt = 0;

            @Override
            public long nextBackOff() {
                if (attempt >= intervals.length) {
                    return STOP;
                }

                return intervals[attempt++];
            }
        };

        var errorHandler = new DefaultErrorHandler(
                (record, exception) -> log.error(
                        "Failed to process Kafka message: topic={}, partition={}, offset={}",
                        record.topic(),
                        record.partition(),
                        record.offset(),
                        exception
                ),
                backOff
        );

        errorHandler.setCommitRecovered(true);
        errorHandler.setResetStateOnExceptionChange(false);

        return errorHandler;
    }


}