package com.histar.be.media.service.impl;

import com.histar.be.common.exception.BusinessRuleException;
import com.histar.be.config.MinioProperties;
import com.histar.be.media.service.MediaStorageService;
import io.minio.MinioClient;
import io.minio.BucketExistsArgs;
import io.minio.MakeBucketArgs;
import io.minio.PutObjectArgs;
import io.minio.RemoveObjectArgs;
import io.minio.GetObjectArgs;
import io.minio.SetBucketPolicyArgs;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class MinioMediaStorageService implements MediaStorageService {

    private final MinioClient minioClient;
    private final MinioProperties minioProperties;

    @Override
    public String uploadImage(byte[] data, String contentType, String objectKey) {
        try {
            ensureBucket();
            minioClient.putObject(PutObjectArgs.builder()
                    .bucket(minioProperties.getBucket())
                    .object(objectKey)
                    .stream(new java.io.ByteArrayInputStream(data), data.length, -1)
                    .contentType(contentType)
                    .build());
            return publicUrlFor(objectKey);
        } catch (Exception ex) {
            throw new BusinessRuleException("Upload ảnh thất bại: " + ex.getMessage());
        }
    }

    String publicUrlFor(String objectKey) {
        String base = publicBase();
        return minioProperties.isPublicUrlIncludesBucket()
                ? base + "/" + minioProperties.getBucket() + "/" + objectKey
                : base + "/" + objectKey;
    }

    private String publicBase() {
        return minioProperties.getPublicUrl().replaceAll("/+$", "");
    }

    /**
     * Maps a public URL path back to its object key. Accepts both the legacy
     * path-style form (/{bucket}/{key}) and the bucket-less form served by an
     * R2 custom domain ({public-url path}/{key}). Returns null when neither fits.
     */
    private String objectKeyFromPath(String rawPath) {
        if (rawPath == null) return null;
        String marker = "/" + minioProperties.getBucket() + "/";
        int index = rawPath.indexOf(marker);
        if (index >= 0) return rawPath.substring(index + marker.length());
        if (minioProperties.isPublicUrlIncludesBucket()) return null;
        String basePath;
        try {
            basePath = java.net.URI.create(publicBase()).getRawPath();
        } catch (IllegalArgumentException ex) {
            return null;
        }
        String prefix = (basePath == null ? "" : basePath.replaceAll("/+$", "")) + "/";
        return rawPath.startsWith(prefix) && rawPath.length() > prefix.length() ? rawPath.substring(prefix.length()) : null;
    }

    private void ensureBucket() throws Exception {
        String bucket = minioProperties.getBucket();
        boolean exists = minioClient.bucketExists(BucketExistsArgs.builder().bucket(bucket).build());
        if (!exists) {
            minioClient.makeBucket(MakeBucketArgs.builder().bucket(bucket).build());
            String policy = "{\"Version\":\"2012-10-17\",\"Statement\":[{\"Effect\":\"Allow\",\"Principal\":\"*\",\"Action\":[\"s3:GetObject\"],\"Resource\":\"arn:aws:s3:::" + bucket + "/*\"}]}";
            minioClient.setBucketPolicy(SetBucketPolicyArgs.builder().bucket(bucket).config(policy).build());
        }
    }

    @Override
    public byte[] downloadImage(String objectUrl) {
        String objectKey;
        try {
            // Stored creation URLs may predate a public-host migration. Read the
            // object from our configured MinIO bucket; never fetch the old URL.
            var uri = java.net.URI.create(objectUrl);
            if (!("https".equalsIgnoreCase(uri.getScheme()) || "http".equalsIgnoreCase(uri.getScheme()))
                    || uri.getHost() == null || uri.getUserInfo() != null) throw new IllegalArgumentException();
            objectKey = objectKeyFromPath(uri.getRawPath());
            if (objectKey == null || !objectKey.matches("creations/[A-Za-z0-9_-]+/[A-Za-z0-9_-]+\\.(png|jpg|jpeg|webp)")) throw new IllegalArgumentException();
        } catch (IllegalArgumentException | NullPointerException ex) {
            throw new BusinessRuleException("Đường dẫn ảnh không hợp lệ");
        }
        try (var stream = minioClient.getObject(GetObjectArgs.builder()
                .bucket(minioProperties.getBucket())
                .object(objectKey)
                .build())) {
            return stream.readAllBytes();
        } catch (Exception ex) {
            throw new BusinessRuleException("Tải ảnh thất bại");
        }
    }

    @Override
    public void deleteObject(String objectUrl) {
        if (objectUrl == null || objectUrl.isBlank()) {
            return;
        }
        String objectKey = objectUrl;
        try {
            var uri = java.net.URI.create(objectUrl);
            if (uri.getScheme() != null) {
                String key = objectKeyFromPath(uri.getRawPath());
                if (key != null) objectKey = key;
            }
        } catch (IllegalArgumentException ignored) {
            // Not a URL: treat the value as an object key, as before.
        }
        try {
            minioClient.removeObject(RemoveObjectArgs.builder()
                    .bucket(minioProperties.getBucket())
                    .object(objectKey)
                    .build());
        } catch (Exception ex) {
            throw new BusinessRuleException("Xóa ảnh thất bại: " + ex.getMessage());
        }
    }
}
