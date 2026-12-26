package de.fileviewer.backend.storage;

import de.fileviewer.backend.config.AppProperties;
import java.io.InputStream;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.core.ResponseInputStream;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.CreateBucketRequest;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.HeadBucketRequest;
import software.amazon.awssdk.services.s3.model.NoSuchBucketException;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.S3Exception;

@Component
@ConditionalOnProperty(name = "app.storage.provider", havingValue = "s3", matchIfMissing = true)
public class S3ObjectStorageAdapter implements ObjectStoragePort {

    private static final Logger log = LoggerFactory.getLogger(S3ObjectStorageAdapter.class);

    private final S3Client s3Client;
    private final String bucketName;

    public S3ObjectStorageAdapter(S3Client s3Client, AppProperties appProperties) {
        this.s3Client = s3Client;
        this.bucketName = appProperties.storage().s3().bucket();
    }

    @Override
    public void ensureBucketExists() {
        try {
            s3Client.headBucket(HeadBucketRequest.builder().bucket(bucketName).build());
        } catch (NoSuchBucketException ex) {
            createBucket();
        } catch (S3Exception ex) {
            if (ex.statusCode() == 404) {
                createBucket();
            } else {
                throw ex;
            }
        }
    }

    private void createBucket() {
        log.info("Erstelle S3-Bucket '{}'", bucketName);
        s3Client.createBucket(CreateBucketRequest.builder().bucket(bucketName).build());
    }

    @Override
    public void putObject(String objectKey, String contentType, long sizeBytes, InputStream inputStream) {
        PutObjectRequest request = PutObjectRequest.builder()
                .bucket(bucketName)
                .key(objectKey)
                .contentType(contentType)
                .contentLength(sizeBytes)
                .build();

        s3Client.putObject(request, RequestBody.fromInputStream(inputStream, sizeBytes));
    }

    @Override
    public StoredObjectStream openStream(String objectKey, Optional<ByteRange> byteRange) {
        GetObjectRequest.Builder builder = GetObjectRequest.builder()
                .bucket(bucketName)
                .key(objectKey);

        byteRange.ifPresent(range -> builder.range(range.toS3RangeHeader()));

        ResponseInputStream<GetObjectResponse> responseStream = s3Client.getObject(builder.build());
        GetObjectResponse response = responseStream.response();

        long contentLength = response.contentLength() != null
                ? response.contentLength()
                : byteRange.map(ByteRange::contentLength).orElse(-1L);

        return new StoredObjectStream(
                responseStream,
                contentLength,
                response.contentType(),
                response.eTag()
        );
    }

    @Override
    public Optional<StoredObjectStream> openIfPresent(String objectKey) {
        try {
            return Optional.of(openStream(objectKey, Optional.empty()));
        } catch (software.amazon.awssdk.services.s3.model.NoSuchKeyException missing) {
            return Optional.empty();
        }
    }

    @Override
    public boolean exists(String objectKey) {
        try {
            s3Client.headObject(request -> request.bucket(bucketName).key(objectKey));
            return true;
        } catch (S3Exception ex) {
            if (ex.statusCode() == 404) return false;
            throw ex;
        }
    }

    @Override
    public void deleteObject(String objectKey) {
        s3Client.deleteObject(DeleteObjectRequest.builder()
                .bucket(bucketName)
                .key(objectKey)
                .build());
    }
}
