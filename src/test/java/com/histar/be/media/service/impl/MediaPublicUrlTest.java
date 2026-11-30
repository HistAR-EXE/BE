package com.histar.be.media.service.impl;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.histar.be.config.MinioProperties;
import io.minio.*;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class MediaPublicUrlTest {
    private static MinioProperties r2() {
        var properties = new MinioProperties();
        properties.setBucket("histar-media");
        properties.setPublicUrl("https://media.timelens.asia/");
        properties.setPublicUrlIncludesBucket(false);
        return properties;
    }

    @Test void r2CustomDomainUrlsOmitTheBucket() throws Exception {
        var client = mock(MinioClient.class);
        when(client.bucketExists(any(BucketExistsArgs.class))).thenReturn(true);
        var url = new MinioMediaStorageService(client, r2()).uploadImage(new byte[]{1}, "image/jpeg", "avatars/u/a.jpg");
        assertThat(url).isEqualTo("https://media.timelens.asia/avatars/u/a.jpg");
        verify(client).putObject(argThat(args -> args.bucket().equals("histar-media") && args.object().equals("avatars/u/a.jpg")));
    }

    @Test void pathStyleMinioUrlsKeepTheBucketByDefault() {
        var properties = new MinioProperties();
        properties.setBucket("timelens-media");
        properties.setPublicUrl("http://localhost:9000");
        assertThat(new MinioMediaStorageService(mock(MinioClient.class), properties).publicUrlFor("avatars/u/a.png"))
                .isEqualTo("http://localhost:9000/timelens-media/avatars/u/a.png");
    }

    @Test void r2ModeReadsBothBucketLessAndLegacyCreationUrls() throws Exception {
        var client = mock(MinioClient.class);
        var response = mock(GetObjectResponse.class);
        when(response.readAllBytes()).thenReturn(new byte[]{7});
        when(client.getObject(any(GetObjectArgs.class))).thenReturn(response);
        var service = new MinioMediaStorageService(client, r2());
        assertThat(service.downloadImage("https://media.timelens.asia/creations/u/p.png")).containsExactly(7);
        assertThat(service.downloadImage("https://media.timelens.asia/histar-media/creations/u/p.png")).containsExactly(7);
        verify(client, times(2)).getObject(argThat(args -> args.object().equals("creations/u/p.png")));
    }

    @Test void r2ModeDeletesBucketLessUrlsByKey() throws Exception {
        var client = mock(MinioClient.class);
        new MinioMediaStorageService(client, r2()).deleteObject("https://media.timelens.asia/panoramas/l/x.jpg");
        verify(client).removeObject(argThat(args -> args.bucket().equals("histar-media") && args.object().equals("panoramas/l/x.jpg")));
    }

    @Test void productionDefaultsToBucketLessUrlsAndMigrationRepairsStoredOnes() throws Exception {
        assertThat(Files.readString(Path.of("src/main/resources/application-prod.yml")))
                .contains("public-url-includes-bucket: ${MINIO_PUBLIC_URL_INCLUDES_BUCKET:false}");
        String migration = Files.readString(Path.of("src/main/resources/db/migration/V117__strip_bucket_from_r2_media_urls.sql"));
        assertThat(migration).contains("UPDATE profiles", "UPDATE user_creations", "UPDATE panoramas", "UPDATE media_transcode_jobs");
        // The SQL regex must turn the legacy URL into the public one; check the same pattern here.
        String legacy = "https://media.timelens.asia/histar-media/avatars/u/a.jpg";
        assertThat(legacy.replaceFirst("^(https://(demo-)?media\\.timelens\\.asia)/histar-(demo-)?media/", "$1/"))
                .isEqualTo("https://media.timelens.asia/avatars/u/a.jpg");
        assertThat("https://demo-media.timelens.asia/histar-demo-media/creations/u/p.png"
                .replaceFirst("^(https://(demo-)?media\\.timelens\\.asia)/histar-(demo-)?media/", "$1/"))
                .isEqualTo("https://demo-media.timelens.asia/creations/u/p.png");
    }
}
