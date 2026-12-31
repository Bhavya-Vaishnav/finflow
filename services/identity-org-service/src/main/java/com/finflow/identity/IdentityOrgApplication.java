package com.finflow.identity;

import com.finflow.common.correlation.CorrelationIdFilter;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Import;

@SpringBootApplication
@Import(CorrelationIdFilter.class)
public class IdentityOrgApplication {

    public static void main(String[] args) {
        SpringApplication.run(IdentityOrgApplication.class, args);
    }
}
