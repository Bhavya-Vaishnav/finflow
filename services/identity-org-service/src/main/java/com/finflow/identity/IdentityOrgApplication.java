package com.finflow.identity;

import com.finflow.common.correlation.CorrelationIdFilter;
import com.finflow.identity.shared.config.FinFlowProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Import;

@SpringBootApplication
@Import(CorrelationIdFilter.class)
@EnableConfigurationProperties(FinFlowProperties.class)
public class IdentityOrgApplication {

    public static void main(String[] args) {
        SpringApplication.run(IdentityOrgApplication.class, args);
    }
}
