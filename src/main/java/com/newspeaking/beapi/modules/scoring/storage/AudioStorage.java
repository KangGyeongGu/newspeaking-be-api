package com.newspeaking.beapi.modules.scoring.storage;

import com.newspeaking.beapi.modules.scoring.config.AudioStorageProperties;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3ClientBuilder;
import software.amazon.awssdk.services.s3.model.CopyObjectRequest;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import java.net.URI;
import java.util.UUID;

@Component
public class AudioStorage {

    private final S3Client s3Client;
    private final String bucket;
    private final String keyPrefix;

    public AudioStorage(AudioStorageProperties properties) {
        this.bucket = properties.bucket();
        this.keyPrefix = properties.keyPrefix();
        AudioStorageProperties.S3 s3 = properties.s3();
        S3ClientBuilder builder = S3Client.builder().region(Region.of(s3.region()));

        if (StringUtils.hasText(s3.endpoint())) {
            builder.endpointOverride(URI.create(s3.endpoint())).forcePathStyle(true);
        }

        if (StringUtils.hasText(s3.accessKey())) {
            builder.credentialsProvider(StaticCredentialsProvider.create(
                    AwsBasicCredentials.create(s3.accessKey(), s3.secretKey())));
        }

        this.s3Client = builder.build();
    }

    public String upload(Long learnHistoryId, byte[] bytes, String contentType, String originalFilename) {
        String key = buildKey(learnHistoryId, originalFilename);
        s3Client.putObject(
                PutObjectRequest.builder().bucket(bucket).key(key).contentType(contentType).build(),
                RequestBody.fromBytes(bytes));
        return key;
    }

    public byte[] download(String key) {
        return s3Client.getObjectAsBytes(GetObjectRequest.builder().bucket(bucket).key(key).build()).asByteArray();
    }

    public String archive(String key) {
        String destination = processedKey(key);

        s3Client.copyObject(CopyObjectRequest.builder()
                .sourceBucket(bucket).sourceKey(key)
                .destinationBucket(bucket).destinationKey(destination)
                .build());
        s3Client.deleteObject(DeleteObjectRequest.builder().bucket(bucket).key(key).build());

        return destination;
    }

    public String filenameOf(String key) {
        return key.substring(key.lastIndexOf('/') + 1);
    }

    private String processedKey(String key) {
        return keyPrefix + "/processed/" + filenameOf(key);
    }

    private String buildKey(Long learnHistoryId, String originalFilename) {
        return keyPrefix + "/" + learnHistoryId + "/" + UUID.randomUUID() + extensionOf(originalFilename);
    }

    private static String extensionOf(String filename) {
        if (filename == null) return "";
        int dot = filename.lastIndexOf('.');
        return dot >= 0 ? filename.substring(dot) : "";
    }
}
