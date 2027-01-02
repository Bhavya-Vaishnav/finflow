package com.finflow.identity.iam.adapter;

import com.finflow.identity.iam.service.CommonPasswordChecker;
import com.finflow.identity.iam.service.PasswordPolicy;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class IamConfig {

    @Bean
    PasswordPolicy passwordPolicy(CommonPasswordChecker commonPasswordChecker) {
        return new PasswordPolicy(commonPasswordChecker);
    }
}
