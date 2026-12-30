package com.payroll.attendance.messaging;

public record KafkaRecordPosition(String topic, int partition, long offset) {
}
