package org.voror.common.file;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

public class FileHelper {

  private final StorageType type;
  private final S3FileHelper s3Helper;

  public FileHelper(StorageType type, S3FileHelper s3Helper) {
    this.type = type;
    this.s3Helper = s3Helper;
  }

  public String readString(String path) throws IOException {
    if (type == StorageType.LOCAL) {
      return Files.readString(Path.of(path));
    } else if (s3Helper != null) {
      return s3Helper.readString(path);
    } else {
      throw new IOException("No S3 helper configured for S3 storage type");
    }
  }

  public void writeString(String path, String content) throws IOException {
    if (type == StorageType.LOCAL) {
      Files.writeString(Path.of(path), content);
    } else if (s3Helper != null) {
      s3Helper.writeString(path, content);
    } else {
      throw new IOException("No S3 helper configured for S3 storage type");
    }
  }

  public void writeFile(String path, byte[] data) throws IOException {
    if (type == StorageType.LOCAL) {
      Files.write(Path.of(path), data);
    } else if (s3Helper != null) {
      s3Helper.writeFile(path, data);
    } else {
      throw new IOException("No S3 helper configured for S3 storage type");
    }
  }

  public byte[] readBytes(String path) throws IOException {
    if (type == StorageType.LOCAL) {
      return Files.readAllBytes(Path.of(path));
    } else if (s3Helper != null) {
      return s3Helper.readBytes(path);
    } else {
      throw new IOException("No S3 helper configured for S3 storage type");
    }
  }

  public boolean exists(String path) {
    if (type == StorageType.LOCAL) {
      return Files.exists(Path.of(path));
    } else if (s3Helper != null) {
      return s3Helper.exists(path);
    }
    return false;
  }

  public void createDirectory(String path) throws IOException {
    if (type == StorageType.LOCAL) {
      Files.createDirectories(Path.of(path));
    } else if (s3Helper != null) {
      s3Helper.createDirectory(path);
    }
  }

  public List<FileInfo> listFiles(String path) {
    if (type == StorageType.LOCAL) {
      return listLocalFiles(path);
    } else if (s3Helper != null) {
      return s3Helper.listFiles(path);
    }
    return new ArrayList<>();
  }

  public void delete(String path) throws IOException {
    if (type == StorageType.LOCAL) {
      Files.deleteIfExists(Path.of(path));
    } else if (s3Helper != null) {
      s3Helper.delete(path);
    }
  }

  public String getTempDir(String baseDir) {
    return baseDir + "/temp/";
  }

  public static String readCharactersFromSharedStorage(String path, long byteStart, int byteLen) throws IOException {
    byte[] allBytes;
    if (path.startsWith("s3://")) {
      throw new IOException("S3 paths not supported by readCharactersFromSharedStorage - use FileHelper.readString() instead");
    }
    allBytes = Files.readAllBytes(Path.of(path));
    byte[] slice = java.util.Arrays.copyOfRange(allBytes, (int) byteStart, (int) (byteStart + byteLen));
    return new String(slice);
  }

  public static boolean fileExists(String path) {
    if (path.startsWith("s3://")) {
      return false;
    }
    return Files.exists(Path.of(path));
  }

  public static void writeBytesToSharedStorage(String path, byte[] data) throws IOException {
    if (path.startsWith("s3://")) {
      throw new IOException("S3 paths not supported by writeBytesToSharedStorage - use FileHelper.writeString() instead");
    }
    Files.write(Path.of(path), data);
  }

  public static java.io.InputStream readFileFromSharedStorage(String path) throws IOException {
    if (path.startsWith("s3://")) {
      S3FileHelper s3Helper = new S3FileHelper("eu-west-2");
      String content = s3Helper.readString(path);
      return new java.io.ByteArrayInputStream(content.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }
    return Files.newInputStream(Path.of(path));
  }

  public static java.io.InputStreamReader readFileReaderFromSharedStorage(String path) throws IOException {
    if (path.startsWith("s3://")) {
      S3FileHelper s3Helper = new S3FileHelper("eu-west-2");
      String content = s3Helper.readString(path);
      return new java.io.InputStreamReader(new java.io.ByteArrayInputStream(content.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
    }
    return new java.io.InputStreamReader(Files.newInputStream(Path.of(path)));
  }

  public static java.io.InputStreamReader readFileReaderFromSharedStorage(String path, java.nio.charset.Charset charset) throws IOException {
    if (path.startsWith("s3://")) {
      S3FileHelper s3Helper = new S3FileHelper("eu-west-2");
      String content = s3Helper.readString(path);
      return new java.io.InputStreamReader(new java.io.ByteArrayInputStream(content.getBytes(charset)), charset);
    }
    return new java.io.InputStreamReader(Files.newInputStream(Path.of(path)), charset);
  }

  public static List<FileInfo> listFilesInSharedStorageWithInfo(String path) throws IOException {
    List<FileInfo> result = new ArrayList<>();
    if (path.startsWith("s3://")) {
      S3FileHelper s3Helper = new S3FileHelper("eu-west-2");
      return s3Helper.listFiles(path);
    }
    try (Stream<Path> stream = Files.list(Path.of(path))) {
      stream.filter(Files::isRegularFile)
          .forEach(p -> {
            try {
              result.add(new FileInfo(
                  p.toString(),
                  Files.getLastModifiedTime(p).toMillis(),
                  Files.size(p)));
            } catch (IOException e) {
              throw new RuntimeException("Failed to read file info: " + p, e);
            }
          });
    }
    return result;
  }

  private List<FileInfo> listLocalFiles(String path) {
    List<FileInfo> result = new ArrayList<>();
    try (Stream<Path> stream = Files.list(Path.of(path))) {
      stream.filter(Files::isRegularFile)
          .forEach(p -> {
            try {
              result.add(new FileInfo(
                  p.toString(),
                  Files.getLastModifiedTime(p).toMillis(),
                  Files.size(p)));
            } catch (IOException e) {
              throw new RuntimeException("Failed to read file info: " + p, e);
            }
          });
    } catch (IOException e) {
      throw new RuntimeException("Failed to list files: " + path, e);
    }
    return result;
  }
}
