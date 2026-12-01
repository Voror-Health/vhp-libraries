package org.voror.common.file;

public record FileInfo(String path, long lastModified, long size) {
    public String getFilePath() { return path; }
    public long getSize() { return size; }
    public long getLastModified() { return lastModified; }
}
