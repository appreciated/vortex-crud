package com.github.appreciated.vortex_crud.demo.devplatform.service;

import com.github.appreciated.vortex_crud.core.file_provider.VortexCrudResourceProvider;
import com.vaadin.flow.server.streams.DownloadHandler;
import com.vaadin.flow.server.streams.DownloadResponse;
import com.vaadin.flow.server.streams.UploadHandler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.model.*;

import java.io.InputStream;
import java.net.URI;
import java.util.function.Consumer;

/**
 * S3-compatible {@link VortexCrudResourceProvider} for storing and streaming release assets
 * (or any {@code FileField}/{@code ImageField}/{@code PdfField}/{@code VideoField}) using
 * AWS S3 or a local Podman-started MinIO S3 server (see {@code compose.yaml}).
 */
public class S3ResourceProvider implements VortexCrudResourceProvider {

    private static final Logger log = LoggerFactory.getLogger(S3ResourceProvider.class);

    private final S3Client s3Client;
    private final String bucket;
    private final String keyPrefix;

    public S3ResourceProvider(String endpoint, String region, String accessKey, String secretKey, String bucket, String keyPrefix) {
        this(buildClient(endpoint, region, accessKey, secretKey), bucket, keyPrefix);
        ensureBucketExists();
    }

    public S3ResourceProvider(S3Client s3Client, String bucket, String keyPrefix) {
        this.s3Client = s3Client;
        this.bucket = bucket;
        this.keyPrefix = normalizePrefix(keyPrefix);
    }

    private static S3Client buildClient(String endpoint, String region, String accessKey, String secretKey) {
        var builder = S3Client.builder()
                .region(Region.of(region))
                .credentialsProvider(StaticCredentialsProvider.create(AwsBasicCredentials.create(accessKey, secretKey)))
                .serviceConfiguration(S3Configuration.builder()
                        .pathStyleAccessEnabled(true)
                        .build());
        if (endpoint != null && !endpoint.isBlank()) {
            builder.endpointOverride(URI.create(endpoint));
        }
        return builder.build();
    }

    private static String normalizePrefix(String prefix) {
        if (prefix == null || prefix.isBlank()) {
            return "";
        }
        String trimmed = prefix.trim();
        while (trimmed.startsWith("/")) {
            trimmed = trimmed.substring(1);
        }
        return trimmed.endsWith("/") ? trimmed : trimmed + "/";
    }

    public void ensureBucketExists() {
        try {
            s3Client.headBucket(HeadBucketRequest.builder().bucket(bucket).build());
        } catch (S3Exception e) {
            log.info("Creating S3 bucket '{}'", bucket);
            s3Client.createBucket(CreateBucketRequest.builder().bucket(bucket).build());
        }
    }

    public String storeBytes(String fileName, byte[] content, String contentType) {
        String key = buildKey(fileName);
        PutObjectRequest.Builder req = PutObjectRequest.builder()
                .bucket(bucket)
                .key(key);
        if (contentType != null && !contentType.isBlank()) {
            req.contentType(contentType);
        }
        s3Client.putObject(req.build(), RequestBody.fromBytes(content));
        return key;
    }

    public InputStream openObjectStream(String src) {
        String key = src.startsWith(keyPrefix) ? src : buildKey(src);
        return s3Client.getObject(GetObjectRequest.builder()
                .bucket(bucket)
                .key(key)
                .build());
    }

    private String buildKey(String fileName) {
        return keyPrefix + fileName;
    }

    @Override
    public UploadHandler createUploadHandler(Consumer<String> onStoredKey) {
        return UploadHandler.inMemory((metadata, data) -> {
            String key = storeBytes(metadata.fileName(), data, metadata.contentType());
            onStoredKey.accept(key);
        });
    }

    @Override
    public DownloadHandler getResource(String src) {
        return DownloadHandler.fromInputStream(event -> {
            String fileName = src.contains("/") ? src.substring(src.lastIndexOf('/') + 1) : src;
            InputStream stream = openObjectStream(src);
            return new DownloadResponse(stream, fileName, "application/octet-stream", -1);
        });
    }
}
