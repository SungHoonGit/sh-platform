package com.shplatform.companyinsight;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

@SpringBootApplication
@ComponentScan(basePackages = {
    "com.shplatform.companyinsight",
    "com.shplatform.common"
})
@EntityScan(basePackages = {
    "com.shplatform.companyinsight",
    "com.shplatform.common.scheduling",
    "com.shplatform.common.notification"
})
@EnableJpaRepositories(basePackages = {
    "com.shplatform.companyinsight",
    "com.shplatform.common.scheduling",
    "com.shplatform.common.notification"
})
public class CompanyInsightApplication {

    public static void main(String[] args) {
        SpringApplication.run(CompanyInsightApplication.class, args);
    }
}
