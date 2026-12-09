package com.albadiego.breakmarket.service;

import com.albadiego.breakmarket.dto.ImageDto;
import com.albadiego.breakmarket.dto.ImageUploadResponseDto;
import com.albadiego.breakmarket.exceptions.EvidenceNotFoundException;
import com.albadiego.breakmarket.exceptions.ImageNotFoundException;
import com.albadiego.breakmarket.exceptions.InvalidImageConfirmationException;
import com.albadiego.breakmarket.exceptions.InvalidImageTypeException;
import com.albadiego.breakmarket.model.Evidence;
import com.albadiego.breakmarket.model.EvidenceImage;
import com.albadiego.breakmarket.repository.EvidenceImageRepository;
import com.albadiego.breakmarket.repository.EvidenceRepository;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectResponse;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
@Transactional
@PreAuthorize("isAuthenticated()")
@RequiredArgsConstructor
public class ImageService {

    private final S3Service s3Service;
    private final S3Client s3Client;
    private final EvidenceImageRepository repository;
    private final EvidenceRepository evidenceRepository;

    @Value("${storage.s3.bucket}")
    private String bucket;

    @PreAuthorize("hasRole('ADMIN') or @userAuthorization.authorizeEvidenceAuthor(authentication.principal, #evidenceID)")
    public ImageUploadResponseDto createUpload(UUID evidenceID, String filename, String contentType) throws EvidenceNotFoundException{
        validateContentType(contentType);

        evidenceRepository.findById(evidenceID)
                .orElseThrow(() -> new EvidenceNotFoundException(evidenceID));

        UUID imageId = UUID.randomUUID();
        String extension = getExtension(contentType);
        String key = "resources/" + evidenceID + "/" + imageId + "." + extension;
        String uploadUrl = s3Service.generateUploadUrl(key, contentType);

        return new ImageUploadResponseDto(imageId, key, uploadUrl);
    }

    @PreAuthorize("hasRole('ADMIN') or @userAuthorization.authorizeEvidenceAuthor(authentication.principal, #evidenceID)")
    public ImageDto confirmUpload(UUID evidenceID, UUID imageId, String key, String filename, String contentType) throws EvidenceNotFoundException, InvalidImageConfirmationException {
        validateContentType(contentType);

        Evidence evidence = evidenceRepository.findById(evidenceID)
                .orElseThrow(() -> new EvidenceNotFoundException(evidenceID));

        String expectedKey = "resources/" + evidenceID + "/" + imageId + "." + getExtension(contentType);
        if (!expectedKey.equals(key)) {
            throw new InvalidImageConfirmationException("Invalid image key");
        }

        var existingImage = repository.findByIdAndEvidence_Uuid(imageId, evidenceID);
        if (existingImage.isPresent()) {
            EvidenceImage image = existingImage.get();
            if (!key.equals(image.getS3Key()) || !contentType.equals(image.getContentType())) {
                throw new InvalidImageConfirmationException("Image ID is already associated with a different upload");
            }
            return toDto(image);
        }

        HeadObjectResponse object = s3Client.headObject(
                HeadObjectRequest.builder()
                        .bucket(bucket)
                        .key(key)
                        .build()
        );

        if (object.contentLength() == null
                || object.contentLength() <= 0
                || object.contentLength() > 5 * 1024 * 1024) {
            rejectUpload(key, "Image must be between 1 byte and 5 MB");
        }

        if (!contentType.equals(object.contentType())) {
            rejectUpload(key, "Image content type mismatch");
        }

        EvidenceImage image = new EvidenceImage();

        image.setId(imageId);
        image.setEvidence(evidence);
        image.setS3Key(key);
        image.setFilename(filename);
        image.setContentType(contentType);
        image.setCreatedAt(Instant.now());

        return toDto(repository.save(image));
    }

    @PreAuthorize("hasRole('ADMIN') or @userAuthorization.authorizeEvidenceAuthor(authentication.principal, #resourceId)")
    public List<ImageDto> getImages(UUID resourceId) throws EvidenceNotFoundException {
        evidenceRepository.findById(resourceId)
                .orElseThrow(() -> new EvidenceNotFoundException(resourceId));

        return repository.findAllByEvidence_Uuid(resourceId)
                .stream()
                .map(this::toDto)
                .toList();
    }

    @PreAuthorize("hasRole('ADMIN') or @userAuthorization.authorizeEvidenceAuthor(authentication.principal, #evidenceId)")
    public ImageDto getImage(UUID evidenceId, UUID imageId) {
        Evidence evidence = evidenceRepository.findById(evidenceId)
                .orElseThrow(() -> new EvidenceNotFoundException(evidenceId));
        EvidenceImage image = repository.findByIdAndEvidence(imageId, evidence)
                .orElseThrow(() -> new ImageNotFoundException(imageId, evidenceId));
        return toDto(image);
    }

    @PreAuthorize("hasRole('ADMIN') or @userAuthorization.authorizeEvidenceAuthor(authentication.principal, #evidenceUUID)")
    public void deleteImage(UUID evidenceUUID, UUID imageId) throws EvidenceNotFoundException, ImageNotFoundException {
        Evidence evidence = evidenceRepository.findById(evidenceUUID)
                .orElseThrow(() -> new EvidenceNotFoundException(evidenceUUID));

        EvidenceImage image = repository.findByIdAndEvidence(imageId, evidence)
                .orElseThrow(() ->
                        new ImageNotFoundException(imageId, evidenceUUID));

        s3Service.delete(image.getS3Key());

        repository.delete(image);
    }

    private ImageDto toDto(EvidenceImage image) {
        return ImageDto.from(image, s3Service.generateDownloadUrl(image.getS3Key()));
    }

    private void rejectUpload(String key, String reason) {
        s3Service.delete(key);
        throw new InvalidImageConfirmationException(reason);
    }

    private void validateContentType(String contentType) {
        if (!Set.of(
                "image/jpeg",
                "image/png",
                "image/webp"
        ).contains(contentType)) {
            throw new InvalidImageTypeException(contentType);
        }
    }

    private String getExtension(String contentType) {
        return switch (contentType) {
            case "image/jpeg" -> "jpg";
            case "image/png" -> "png";
            case "image/webp" -> "webp";
            default -> throw new InvalidImageTypeException(contentType);
        };
    }
}
