package com.sky.liverguard.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;

import java.net.URI;

@Configuration
public class R2Config {

    @Bean
    public S3Client r2S3Client(AppProperties properties) {
        AppProperties.R2 r2 = properties.getR2();
        String endpoint = (r2.getEndpoint() == null || r2.getEndpoint().isBlank())
                ? "https://localhost.invalid"
                : r2.getEndpoint();
        String accessKey = r2.getAccessKeyId() == null ? "" : r2.getAccessKeyId();
        String secretKey = r2.getSecretAccessKey() == null ? "" : r2.getSecretAccessKey();

        return S3Client.builder()
                .endpointOverride(URI.create(endpoint))
                .region(Region.of("auto"))
                .credentialsProvider(StaticCredentialsProvider.create(
                        AwsBasicCredentials.create(accessKey, secretKey)))
                .serviceConfiguration(S3Configuration.builder()
                        .pathStyleAccessEnabled(true)
                        .build())
                .build();
    }
}
