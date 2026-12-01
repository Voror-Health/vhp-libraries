package org.voror.common.file;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class FileHelperTest {

    @TempDir
    Path tempDir;

    @Test
    void testWriteAndReadString() throws IOException {
        FileHelper helper = new FileHelper(StorageType.LOCAL, null);
        Path testFile = tempDir.resolve("test.txt");
        String content = "Hello, World!";

        helper.writeString(testFile.toString(), content);
        assertEquals(content, helper.readString(testFile.toString()));
    }

    @Test
    void testWriteAndReadBytes() throws IOException {
        FileHelper helper = new FileHelper(StorageType.LOCAL, null);
        Path testFile = tempDir.resolve("test.bin");
        byte[] data = "Binary data".getBytes();

        helper.writeFile(testFile.toString(), data);
        assertArrayEquals(data, helper.readBytes(testFile.toString()));
    }

    @Test
    void testExists() throws IOException {
        FileHelper helper = new FileHelper(StorageType.LOCAL, null);
        Path testFile = tempDir.resolve("exists.txt");
        Files.writeString(testFile, "content");

        assertTrue(helper.exists(testFile.toString()));
        assertFalse(helper.exists(tempDir.resolve("missing.txt").toString()));
    }

    @Test
    void testListFiles() throws IOException {
        FileHelper helper = new FileHelper(StorageType.LOCAL, null);
        Files.writeString(tempDir.resolve("a.txt"), "a");
        Files.writeString(tempDir.resolve("b.txt"), "b");

        List<FileInfo> files = helper.listFiles(tempDir.toString());
        assertEquals(2, files.size());
    }

    @Test
    void testDelete() throws IOException {
        FileHelper helper = new FileHelper(StorageType.LOCAL, null);
        Path testFile = tempDir.resolve("delete.txt");
        Files.writeString(testFile, "content");

        helper.delete(testFile.toString());
        assertFalse(Files.exists(testFile));
    }

    @Test
    void testGetTempDir() {
        FileHelper helper = new FileHelper(StorageType.LOCAL, null);
        String tempDirPath = helper.getTempDir("/data/app");
        assertEquals("/data/app/temp/", tempDirPath);
    }
}
