package com.payroll.attendance.config;

import com.payroll.attendance.exception.InvalidLeaveApprovedEventException;
import com.payroll.attendance.messaging.AttendanceEventFailureService;
import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.OffsetCommitCallback;
import org.apache.kafka.common.TopicPartition;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.kafka.KafkaException;
import org.springframework.kafka.config.ConcurrentKafkaListenerContainerFactory;
import org.springframework.kafka.core.ConsumerFactory;
import org.springframework.kafka.listener.ContainerProperties;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.kafka.listener.MessageListenerContainer;

import java.time.Duration;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class AttendanceKafkaConfigurationTest {

    private static final String TOPIC = "leave.approved.v1";
    private static final int PARTITION = 2;
    private static final long OFFSET = 17L;

    @Mock
    private AttendanceEventFailureService failureService;

    @Mock
    private ConsumerFactory<String, String> consumerFactory;

    @Mock
    private Consumer<String, String> consumer;

    @Test
    void retriesBeforeCallingRecovererAndCommitsRecoveredOffset() {
        ErrorHandlerFixture fixture = createFixture(2);
        ConsumerRecord<String, String> record = record();
        IllegalStateException failure = new IllegalStateException("temporary processor failure");

        assertRetryRequested(fixture, failure, record);
        verifyNoInteractions(failureService);
        verifyNoOffsetCommit();

        assertRetryRequested(fixture, failure, record);
        verifyNoInteractions(failureService);
        verifyNoOffsetCommit();

        fixture.errorHandler().handleRemaining(failure, List.of(record), consumer, fixture.container());

        verify(failureService, times(1)).recordTerminalFailure(record, "RETRIES_EXHAUSTED");
        verifyRecoveredOffsetCommitted(fixture.containerProperties(), record);
    }

    @Test
    void failedTerminalPersistenceDoesNotCommitRecoveredOffset() {
        ErrorHandlerFixture fixture = createFixture(0);
        ConsumerRecord<String, String> record = record();
        DataAccessResourceFailureException databaseUnavailable =
                new DataAccessResourceFailureException("dead-letter database unavailable");
        doThrow(databaseUnavailable)
                .when(failureService)
                .recordTerminalFailure(record, "DATABASE_FAILURE");

        assertThatThrownBy(() -> fixture.errorHandler().handleRemaining(
                new DataAccessResourceFailureException("event processing database failure"),
                List.of(record),
                consumer,
                fixture.container()))
                .isInstanceOf(RuntimeException.class);

        verify(failureService).recordTerminalFailure(record, "DATABASE_FAILURE");
        verifyNoOffsetCommit();
    }

    @Test
    void invalidEventUsesImmediateNonRetryableRecovery() {
        ErrorHandlerFixture fixture = createFixture(3);
        ConsumerRecord<String, String> record = record();

        fixture.errorHandler().handleRemaining(
                new InvalidLeaveApprovedEventException("invalid leave event"),
                List.of(record),
                consumer,
                fixture.container());

        verify(failureService, times(1)).recordTerminalFailure(record, "INVALID_EVENT");
        verifyRecoveredOffsetCommitted(fixture.containerProperties(), record);
    }

    private ErrorHandlerFixture createFixture(long maxRetries) {
        AttendanceKafkaConfiguration configuration = new AttendanceKafkaConfiguration();
        DefaultErrorHandler errorHandler =
                configuration.attendanceLeaveEventErrorHandler(failureService, 0, maxRetries);
        ConcurrentKafkaListenerContainerFactory<String, String> factory =
                configuration.attendanceLeaveEventListenerContainerFactory(consumerFactory, errorHandler);
        MessageListenerContainer container = mock(MessageListenerContainer.class);
        lenient().when(container.getContainerProperties()).thenReturn(factory.getContainerProperties());
        assertThat(factory.getContainerProperties().getAckMode())
                .isEqualTo(ContainerProperties.AckMode.MANUAL_IMMEDIATE);
        return new ErrorHandlerFixture(errorHandler, container, factory.getContainerProperties());
    }

    private void verifyNoOffsetCommit() {
        verify(consumer, never()).commitSync(anyMap(), nullable(Duration.class));
        verify(consumer, never()).commitAsync(anyMap(), nullable(OffsetCommitCallback.class));
    }

    private void verifyRecoveredOffsetCommitted(
            ContainerProperties containerProperties,
            ConsumerRecord<String, String> record) {
        TopicPartition topicPartition = new TopicPartition(record.topic(), record.partition());
        if (containerProperties.isSyncCommits()) {
            verify(consumer).commitSync(
                    argThat(offsets -> offsets.containsKey(topicPartition)
                            && offsets.get(topicPartition).offset() == record.offset() + 1),
                    nullable(Duration.class));
        } else {
            verify(consumer).commitAsync(
                    argThat(offsets -> offsets.containsKey(topicPartition)
                            && offsets.get(topicPartition).offset() == record.offset() + 1),
                    nullable(OffsetCommitCallback.class));
        }
    }

    private void assertRetryRequested(
            ErrorHandlerFixture fixture,
            RuntimeException failure,
            ConsumerRecord<String, String> record) {
        assertThatThrownBy(() -> fixture.errorHandler().handleRemaining(
                failure, List.of(record), consumer, fixture.container()))
                .isInstanceOf(KafkaException.class);
    }

    private ConsumerRecord<String, String> record() {
        return new ConsumerRecord<>(TOPIC, PARTITION, OFFSET, "event-key", "{\"eventId\":\"invalid\"}");
    }

    private record ErrorHandlerFixture(
            DefaultErrorHandler errorHandler,
            MessageListenerContainer container,
            ContainerProperties containerProperties) {
    }
}
