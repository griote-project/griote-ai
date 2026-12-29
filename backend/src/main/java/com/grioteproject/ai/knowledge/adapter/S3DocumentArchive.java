package com.grioteproject.ai.knowledge.adapter;

import com.grioteproject.ai.knowledge.port.DocumentArchive;
import java.util.Map;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.ChecksumAlgorithm;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.S3Exception;

/**
 * Originals in an S3 bucket, under {@code works/<source>/<ref>/<sha-256>.<ext>}: the content
 * names the object, so a file already kept is not sent again, and an object is never
 * overwritten with other bytes.
 */
public class S3DocumentArchive implements DocumentArchive {

    private static final Map<String, String> EXTENSIONS = Map.of(
            "application/pdf", "pdf", "text/markdown", "md", "text/plain", "txt");

    private static final java.util.regex.Pattern SAFE = java.util.regex.Pattern.compile("[^A-Za-z0-9/._-]");

    private final S3Client s3;
    private final String bucket;

    public S3DocumentArchive(S3Client s3, String bucket) {
        this.s3 = s3;
        this.bucket = bucket;
    }

    @Override
    public String keep(String sourceRef, String contentHash, String mediaType, byte[] content) {
        String key = "works/" + SAFE.matcher(sourceRef.replaceFirst(":", "/")).replaceAll("_") + "/" + contentHash + "."
                + EXTENSIONS.getOrDefault(mediaType, "bin");
        if (!exists(key)) {
            s3.putObject(request -> request.bucket(bucket).key(key).contentType(mediaType)
                    .checksumAlgorithm(ChecksumAlgorithm.SHA256), RequestBody.fromBytes(content));
        }
        return key;
    }

    private boolean exists(String key) {
        try {
            s3.headObject(request -> request.bucket(bucket).key(key));
            return true;
        } catch (NoSuchKeyException exception) {
            return false;
        } catch (S3Exception exception) {
            if (exception.statusCode() == 404) {
                return false;
            }
            throw exception;
        }
    }
}
