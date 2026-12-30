package com.payroll.messaging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class PayrollEventProcessor {

    private static final Logger log = LoggerFactory.getLogger(PayrollEventProcessor.class);

    public void process(PayrollGeneratedEvent event) {
        log.info(
                "Processed PayrollGenerated event: payrollId={}, employeeId={}, month={}, year={}",
                event.payrollId(),
                event.employeeId(),
                event.month(),
                event.year());
    }
}
