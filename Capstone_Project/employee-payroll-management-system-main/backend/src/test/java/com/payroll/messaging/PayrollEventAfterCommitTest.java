package com.payroll.messaging;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.support.AbstractPlatformTransactionManager;
import org.springframework.transaction.support.DefaultTransactionStatus;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.util.concurrent.CompletableFuture;

import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PayrollEventAfterCommitTest {

    private static final String TOPIC = "payroll.events";

    @Mock
    private KafkaTemplate<String, String> kafkaTemplate;

    @Test
    void sendsKafkaMessageOnlyAfterTransactionCommit() {
        CompletableFuture<SendResult<String, String>> sendResult = new CompletableFuture<>();
        sendResult.complete(null);
        when(kafkaTemplate.send(eq(TOPIC), eq("52"), anyString())).thenReturn(sendResult);

        try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext()) {
            context.register(TestConfiguration.class);
            context.getBeanFactory().registerSingleton("kafkaTemplate", kafkaTemplate);
            context.getBeanFactory().registerSingleton("objectMapper", new ObjectMapper());
            context.refresh();

            ApplicationEventPublisher eventPublisher = context;
            PayrollGeneratedEvent event =
                    new PayrollGeneratedEvent(
                            52L, 17L, "employee@example.com", 5, 2026, new BigDecimal("1250.75"));

            eventPublisher.publishEvent(event);
            verifyNoInteractions(kafkaTemplate);

            TransactionTemplate transaction = new TransactionTemplate(
                    context.getBean(PlatformTransactionManager.class));
            transaction.executeWithoutResult(status -> {
                eventPublisher.publishEvent(event);
                verifyNoInteractions(kafkaTemplate);
            });

            verify(kafkaTemplate).send(eq(TOPIC), eq("52"), anyString());
        }
    }

    @Configuration
    @EnableTransactionManagement
    static class TestConfiguration {

        @Bean
        PayrollEventProducer payrollEventProducer(
                KafkaTemplate<String, String> kafkaTemplate,
                ObjectMapper objectMapper) {
            return new PayrollEventProducer(kafkaTemplate, objectMapper, TOPIC);
        }

        @Bean
        PlatformTransactionManager transactionManager() {
            return new TestTransactionManager();
        }
    }

    private static class TestTransactionManager extends AbstractPlatformTransactionManager {

        @Override
        protected Object doGetTransaction() {
            return new Object();
        }

        @Override
        protected void doBegin(Object transaction, TransactionDefinition definition) {
        }

        @Override
        protected void doCommit(DefaultTransactionStatus status) {
        }

        @Override
        protected void doRollback(DefaultTransactionStatus status) {
        }
    }
}
