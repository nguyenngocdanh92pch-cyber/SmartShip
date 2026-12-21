package vn.edu.shipmentservice.service.impl;

import com.google.auth.oauth2.GoogleCredentials;
import com.google.cloud.storage.BlobId;
import com.google.cloud.storage.BlobInfo;
import com.google.cloud.storage.Storage;
import com.google.cloud.storage.StorageOptions;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import vn.edu.shipmentservice.service.GcsStorageService;

import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

@Slf4j
@Service
public class GcsStorageServiceImpl implements GcsStorageService {

    private static final long MAX_FILE_SIZE_BYTES = 5L * 1024 * 1024; // 5MB

    private final String bucketName;
    private final String projectId;
    private final String credentialsPath;
    private volatile Storage storageClient;

    public GcsStorageServiceImpl(
            @Value("${gcp.storage.bucket-name}") String bucketName,
            @Value("${gcp.storage.project-id:smartship-backend}") String projectId,
            @Value("${gcp.storage.credentials-path:}") String credentialsPath) {
        this.bucketName = bucketName;
        this.projectId = projectId;
        this.credentialsPath = credentialsPath;
    }

    @Override
    public String uploadPackageImage(MultipartFile file) throws IOException {
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "File ảnh không được để trống");
        }
        if (file.getSize() > MAX_FILE_SIZE_BYTES) {
            throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE, "Kích thước ảnh vượt quá giới hạn 5MB");
        }

        byte[] header = new byte[12];
        int bytesRead;
        try (InputStream is = file.getInputStream()) {
            bytesRead = is.read(header);
        }

        DetectedImage detected = detectImageType(header, bytesRead);
        if (detected == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Chỉ chấp nhận định dạng ảnh JPEG, PNG hoặc WEBP hợp lệ");
        }

        String objectName = "packages/" + UUID.randomUUID() + detected.extension();
        Storage storage = getOrCreateStorage();
        BlobId blobId = BlobId.of(bucketName, objectName);
        BlobInfo blobInfo = BlobInfo.newBuilder(blobId)
                .setContentType(detected.mimeType())
                .build();

        try (InputStream stream = file.getInputStream()) {
            storage.createFrom(blobInfo, stream);
        }

        return String.format("https://storage.googleapis.com/%s/%s", bucketName, objectName);
    }

    private Storage getOrCreateStorage() throws IOException {
        if (storageClient == null) {
            synchronized (this) {
                if (storageClient == null) {
                    GoogleCredentials credentials;
                    if (credentialsPath != null && !credentialsPath.isBlank() && Files.exists(Path.of(credentialsPath))) {
                        try (FileInputStream fis = new FileInputStream(credentialsPath)) {
                            credentials = GoogleCredentials.fromStream(fis);
                        }
                    } else {
                        credentials = GoogleCredentials.getApplicationDefault();
                    }
                    storageClient = StorageOptions.newBuilder()
                            .setProjectId(projectId)
                            .setCredentials(credentials)
                            .build()
                            .getService();
                }
            }
        }
        return storageClient;
    }

    public static DetectedImage detectImageType(byte[] header, int length) {
        if (length >= 3
                && (header[0] & 0xFF) == 0xFF
                && (header[1] & 0xFF) == 0xD8
                && (header[2] & 0xFF) == 0xFF) {
            return new DetectedImage("image/jpeg", ".jpg");
        }
        if (length >= 8
                && (header[0] & 0xFF) == 0x89
                && header[1] == 0x50 && header[2] == 0x4E && header[3] == 0x47
                && header[4] == 0x0D && header[5] == 0x0A && header[6] == 0x1A && header[7] == 0x0A) {
            return new DetectedImage("image/png", ".png");
        }
        if (length >= 12
                && header[0] == 'R' && header[1] == 'I' && header[2] == 'F' && header[3] == 'F'
                && header[8] == 'W' && header[9] == 'E' && header[10] == 'B' && header[11] == 'P') {
            return new DetectedImage("image/webp", ".webp");
        }
        return null;
    }

    public record DetectedImage(String mimeType, String extension) {
    }
}
