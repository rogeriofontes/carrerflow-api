package com.careerflow.infrastructure.storage;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.UUID;

/** Stores resume PDFs on the local filesystem and signs temporary download links (HMAC-SHA256). */
@Component
public class ResumeFileStorage {

    private final Path root;
    private final byte[] signingKey;

    public ResumeFileStorage(@Value("${careerflow.storage.resume-dir:./data/resumes}") String dir,
                             @Value("${careerflow.storage.signing-key:${careerflow.jwt.secret}}") String signingKey) {
        this.root = Path.of(dir).toAbsolutePath().normalize();
        this.signingKey = signingKey.getBytes(StandardCharsets.UTF_8);
    }

    public String store(byte[] content) {
        String key = UUID.randomUUID() + ".pdf";
        try {
            Files.createDirectories(root);
            Files.write(resolve(key), content);
        } catch (IOException e) {
            throw new UncheckedIOException("Could not store resume file", e);
        }
        return key;
    }

    public byte[] read(String key) {
        try {
            return Files.readAllBytes(resolve(key));
        } catch (IOException e) {
            throw new UncheckedIOException("Could not read resume file", e);
        }
    }

    public void delete(String key) {
        if (key == null) {
            return;
        }
        try {
            Files.deleteIfExists(resolve(key));
        } catch (IOException e) {
            throw new UncheckedIOException("Could not delete resume file", e);
        }
    }

    public String sign(UUID resumeId, long expiresEpochSecond) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(signingKey, "HmacSHA256"));
            return HexFormat.of().formatHex(
                    mac.doFinal((resumeId + ":" + expiresEpochSecond).getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    public boolean verify(UUID resumeId, long expiresEpochSecond, String signature) {
        return signature != null && MessageDigest.isEqual(
                sign(resumeId, expiresEpochSecond).getBytes(StandardCharsets.UTF_8),
                signature.getBytes(StandardCharsets.UTF_8));
    }

    private Path resolve(String key) {
        Path path = root.resolve(key).normalize();
        if (!path.startsWith(root)) {
            throw new IllegalArgumentException("Invalid file key");
        }
        return path;
    }
}
