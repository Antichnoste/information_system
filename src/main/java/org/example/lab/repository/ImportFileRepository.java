package org.example.lab.repository;

import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import io.minio.RemoveObjectArgs;
import jakarta.annotation.PreDestroy;
import jakarta.enterprise.context.ApplicationScoped;
import java.io.ByteArrayInputStream;
import java.util.concurrent.TimeUnit;
import okhttp3.ConnectionPool;
import okhttp3.OkHttpClient;

@ApplicationScoped
public class ImportFileRepository {
    private static final String BUCKET = "imports";

    private final MinioClient client = MinioClient.builder()
            .endpoint("http://minio:9000")
            .region("us-east-1")
            .credentials(
                System.getenv("MINIO_USER"),
                System.getenv("MINIO_PASSWORD")
            )
            .httpClient(new OkHttpClient.Builder()
                    .connectTimeout(3, TimeUnit.SECONDS)
                    .callTimeout(10, TimeUnit.SECONDS)
                    .connectionPool(new ConnectionPool(0, 1, TimeUnit.SECONDS))
                    .retryOnConnectionFailure(false)
                    .build(), true)
            .build();

    public void put(String key, byte[] bytes) throws Exception {
        client.putObject(PutObjectArgs.builder()
                .bucket(BUCKET).object(key)
                .stream(new ByteArrayInputStream(bytes), bytes.length, -1)
                .contentType("application/json")
                .build());
    }

    public void delete(String key) throws Exception {
        client.removeObject(RemoveObjectArgs.builder()
                .bucket(BUCKET)
                .object(key)
                .build());
    }

    @PreDestroy
    void close() throws Exception {
        client.close();
    }
}
