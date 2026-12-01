package org.voror.common.file;

import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.ListObjectsRequest;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.S3Object;

import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

public class S3FileHelper {

  private final String region;

  public S3FileHelper(String accessKey, String secretKey, String region, String bucket, String endpoint) {
    this.region = region;
  }

  public S3FileHelper(String region) {
    this.region = region;
  }

  private S3Client createClient(String bucket, String endpoint) {
    var builder = S3Client.builder()
        .region(Region.of(region))
        .credentialsProvider(DefaultCredentialsProvider.create());

    if (endpoint != null && !endpoint.isEmpty()) {
      String endpointUri = endpoint;
      if (!endpointUri.startsWith("http://") && !endpointUri.startsWith("https://")) {
        endpointUri = "https://" + endpointUri;
      }
      builder.endpointOverride(URI.create(endpointUri))
             .forcePathStyle(true);
    }

    return builder.build();
  }

  public String readString(String s3Uri) throws IOException {
    String[] parts = parseS3Uri(s3Uri);
    String bucket = parts[0];
    String key = parts[1];
    String endpoint = parts[2];

    try (var s3 = createClient(bucket, endpoint)) {
      return new String(s3.getObject(b -> b.bucket(bucket).key(key)).readAllBytes(), StandardCharsets.UTF_8);
    }
  }

  public void writeString(String s3Uri, String content) {
    String[] parts = parseS3Uri(s3Uri);
    String bucket = parts[0];
    String key = parts[1];
    String endpoint = parts[2];

    try (var s3 = createClient(bucket, endpoint)) {
      s3.putObject(b -> b.bucket(bucket).key(key),
          software.amazon.awssdk.core.sync.RequestBody.fromBytes(content.getBytes(StandardCharsets.UTF_8)));
    }
  }

  public void writeFile(String s3Uri, byte[] data) {
    String[] parts = parseS3Uri(s3Uri);
    String bucket = parts[0];
    String key = parts[1];
    String endpoint = parts[2];

    try (var s3 = createClient(bucket, endpoint)) {
      s3.putObject(b -> b.bucket(bucket).key(key), software.amazon.awssdk.core.sync.RequestBody.fromBytes(data));
    }
  }

  public byte[] readBytes(String s3Uri) throws IOException {
    String[] parts = parseS3Uri(s3Uri);
    String bucket = parts[0];
    String key = parts[1];
    String endpoint = parts[2];

    try (var s3 = createClient(bucket, endpoint)) {
      return s3.getObject(b -> b.bucket(bucket).key(key)).readAllBytes();
    }
  }

  public boolean exists(String s3Uri) {
    String[] parts = parseS3Uri(s3Uri);
    String bucket = parts[0];
    String key = parts[1];
    String endpoint = parts[2];

    try (var s3 = createClient(bucket, endpoint)) {
      s3.headObject(b -> b.bucket(bucket).key(key));
      return true;
    } catch (NoSuchKeyException e) {
      return false;
    }
  }

  public List<FileInfo> listFiles(String prefix) {
    String[] parts = parseS3Uri(prefix);
    String bucket = parts[0];
    String keyPrefix = parts[1];
    String endpoint = parts[2];

    List<FileInfo> result = new ArrayList<>();
    try (var s3 = createClient(bucket, endpoint)) {
      ListObjectsRequest request = ListObjectsRequest.builder()
          .bucket(bucket)
          .prefix(keyPrefix)
          .build();
      s3.listObjects(request).contents().forEach(obj ->
          result.add(new FileInfo(obj.key(), obj.lastModified().toEpochMilli(), (long) obj.size())));
    }
    return result;
  }

  public void delete(String s3Uri) {
    String[] parts = parseS3Uri(s3Uri);
    String bucket = parts[0];
    String key = parts[1];
    String endpoint = parts[2];

    try (var s3 = createClient(bucket, endpoint)) {
      s3.deleteObject(b -> b.bucket(bucket).key(key));
    }
  }

  public void createDirectory(String prefix) {
  }

  public void close() {
  }

  private static String[] parseS3Uri(String s3Uri) {
    if (s3Uri == null || !s3Uri.startsWith("s3://")) {
      throw new IllegalArgumentException("S3 URI must start with s3://");
    }

    String withoutScheme = s3Uri.substring(5);
    int slashIndex = withoutScheme.indexOf('/');

    if (slashIndex < 0) {
      throw new IllegalArgumentException("S3 URI must contain a bucket and key: s3://bucket/key");
    }

    String bucket = withoutScheme.substring(0, slashIndex);
    String key = withoutScheme.substring(slashIndex + 1);

    return new String[]{bucket, key, null};
  }
}
