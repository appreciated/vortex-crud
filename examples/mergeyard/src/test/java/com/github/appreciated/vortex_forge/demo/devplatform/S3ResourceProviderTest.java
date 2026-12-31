package com.github.appreciated.vortex_forge.demo.devplatform;

import com.github.appreciated.vortex_forge.demo.devplatform.service.S3ResourceProvider;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import software.amazon.awssdk.core.ResponseInputStream;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.http.AbortableInputStream;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectResponse;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class S3ResourceProviderTest {

    @Test
    void uploadsAndStreamsObjectsViaS3Client() throws Exception {
        S3Client s3 = mock(S3Client.class);
        when(s3.putObject(any(PutObjectRequest.class), any(RequestBody.class)))
                .thenReturn(PutObjectResponse.builder().eTag("etag-1").build());

        byte[] payload = "vortex-forge-release-binary".getBytes(StandardCharsets.UTF_8);
        when(s3.getObject(any(GetObjectRequest.class))).thenReturn(
                new ResponseInputStream<>(
                        GetObjectResponse.builder().contentLength((long) payload.length).build(),
                        AbortableInputStream.create(new ByteArrayInputStream(payload))
                )
        );

        S3ResourceProvider provider = new S3ResourceProvider(s3, "vortex-releases", "releases");

        String storedKey = provider.storeBytes("vortex-crud-1.0.0.jar", payload, "application/java-archive");
        assertEquals("releases/vortex-crud-1.0.0.jar", storedKey);

        ArgumentCaptor<PutObjectRequest> putCaptor = ArgumentCaptor.forClass(PutObjectRequest.class);
        verify(s3).putObject(putCaptor.capture(), any(RequestBody.class));
        assertEquals("vortex-releases", putCaptor.getValue().bucket());
        assertEquals("releases/vortex-crud-1.0.0.jar", putCaptor.getValue().key());
        assertEquals("application/java-archive", putCaptor.getValue().contentType());

        try (var in = provider.openObjectStream(storedKey)) {
            assertArrayEquals(payload, in.readAllBytes());
        }
        assertNotNull(provider.getResource(storedKey));
    }
}
