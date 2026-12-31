package com.finflow.financecore;

import com.finflow.common.correlation.CorrelationIdFilter;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Import;

@SpringBootApplication
@Import(CorrelationIdFilter.class)
public class FinanceCoreApplication {

    public static void main(String[] args) {
        SpringApplication.run(FinanceCoreApplication.class, args);
    }
}
