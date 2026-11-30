package com.histar.be.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "minio")
public class MinioProperties {

    private String endpoint = "http://localhost:9000";
    private String publicUrl = "http://localhost:9000";
    private String accessKey = "minioadmin";
    private String secretKey = "minioadmin";
    private String bucket = "timelens-media";
    /**
     * Whether public object URLs contain the bucket as the first path segment.
     * True for path-style MinIO ({publicUrl}/{bucket}/{key}). False for a
     * Cloudflare R2 custom domain, which is bound to one bucket and serves
     * objects at {publicUrl}/{key}.
     */
    private boolean publicUrlIncludesBucket = true;

    public boolean isPublicUrlIncludesBucket() {
        return publicUrlIncludesBucket;
    }

    public void setPublicUrlIncludesBucket(boolean publicUrlIncludesBucket) {
        this.publicUrlIncludesBucket = publicUrlIncludesBucket;
    }

    public String getEndpoint() {
        return endpoint;
    }

    public void setEndpoint(String endpoint) {
        this.endpoint = endpoint;
    }

    public String getPublicUrl() {
        return publicUrl;
    }

    public void setPublicUrl(String publicUrl) {
        this.publicUrl = publicUrl;
    }

    public String getAccessKey() {
        return accessKey;
    }

    public void setAccessKey(String accessKey) {
        this.accessKey = accessKey;
    }

    public String getSecretKey() {
        return secretKey;
    }

    public void setSecretKey(String secretKey) {
        this.secretKey = secretKey;
    }

    public String getBucket() {
        return bucket;
    }

    public void setBucket(String bucket) {
        this.bucket = bucket;
    }
}
