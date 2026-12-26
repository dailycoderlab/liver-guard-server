package com.sky.liverguard;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@MapperScan("com.sky.liverguard.mapper")
@ConfigurationPropertiesScan
@EnableScheduling
public class LiverGuardServerApplication {

    public static void main(String[] args) {
        SpringApplication.run(LiverGuardServerApplication.class, args);
    }
}
