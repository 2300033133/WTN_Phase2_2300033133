package com.payroll.attendance.config;

import com.payroll.attendance.exception.InvalidLeaveApprovedEventException;
import com.payroll.attendance.messaging.AttendanceEventFailureService;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.annotation.EnableKafka;
import org.springframework.kafka.config.ConcurrentKafkaListenerContainerFactory;
import org.springframework.kafka.core.ConsumerFactory;
import org.springframework.kafka.listener.ContainerProperties;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.FixedBackOff;

@Configuration
@EnableKafka
public class AttendanceKafkaConfiguration {

    @Bean
    ConcurrentKafkaListenerContainerFactory<String, String> attendanceLeaveEventListenerContainerFactory(
            ConsumerFactory<String, String> consumerFactory,
            DefaultErrorHandler attendanceLeaveEventErrorHandler) {
        ConcurrentKafkaListenerContainerFactory<String, String> factory =
                new ConcurrentKafkaListenerContainerFactory<>();
        factory.setConsumerFactory(consumerFactory);
        factory.setCommonErrorHandler(attendanceLeaveEventErrorHandler);
        factory.getContainerProperties().setAckMode(ContainerProperties.AckMode.MANUAL_IMMEDIATE);
        return factory;
    }

    @Bean
    DefaultErrorHandler attendanceLeaveEventErrorHandler(
            AttendanceEventFailureService failureService,
            @Value("${app.attendance.kafka-retry-backoff-ms:1000}") long retryBackoffMillis,
            @Value("${app.attendance.kafka-max-retries:3}") long maxRetries) {
        if (retryBackoffMillis < 0 || maxRetries < 0) {
            throw new IllegalArgumentException("Kafka retry settings must be non-negative");
        }
        DefaultErrorHandler errorHandler = new DefaultErrorHandler(
                (ConsumerRecord<?, ?> record, Exception exception) ->
                        failureService.recordTerminalFailure(record, safeFailureCode(exception)),
                new FixedBackOff(retryBackoffMillis, maxRetries));
        errorHandler.addNotRetryableExceptions(InvalidLeaveApprovedEventException.class);
        errorHandler.setCommitRecovered(true);
        return errorHandler;
    }

    private static String safeFailureCode(Exception exception) {
        if (exception instanceof InvalidLeaveApprovedEventException) {
            return "INVALID_EVENT";
        }
        if (exception instanceof org.springframework.dao.DataAccessException) {
            return "DATABASE_FAILURE";
        }
        return "RETRIES_EXHAUSTED";
    }
}
