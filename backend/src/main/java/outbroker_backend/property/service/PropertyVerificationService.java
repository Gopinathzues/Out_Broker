
package outbroker_backend.property.service;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import outbroker_backend.common.enums.PropertyStatus;
import outbroker_backend.common.enums.UserRole;
import outbroker_backend.common.enums.VerificationStatus;
import outbroker_backend.property.entity.Property;
import outbroker_backend.property.entity.PropertyVerification;
import outbroker_backend.property.repository.PropertyVerificationRepository;
import outbroker_backend.savedsearch.service.SavedSearchService;
import outbroker_backend.user.entity.User;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
public class PropertyVerificationService {

    private final PropertyVerificationRepository verificationRepository;
    private final PropertyService propertyService;
    private final SavedSearchService savedSearchService;

    public PropertyVerificationService(
            PropertyVerificationRepository verificationRepository,
            PropertyService propertyService,
            SavedSearchService savedSearchService) {

        this.verificationRepository = verificationRepository;
        this.propertyService = propertyService;
        this.savedSearchService = savedSearchService;
    }

    @Transactional
    public PropertyVerification submitForVerification(
            UUID propertyId,
            String documentUrl,
            User currentUser) {

        Property property = propertyService.getPropertyById(propertyId);

        if (currentUser.getRole() != UserRole.ADMIN
                && (property.getOwner() == null
                || !property.getOwner().getId().equals(currentUser.getId()))) {

            throw new AccessDeniedException("You do not own this property.");
        }

        if (documentUrl == null || documentUrl.isBlank()) {
            throw new IllegalArgumentException("Document URL is required.");
        }

        PropertyVerification verification =
                verificationRepository.findByPropertyId(propertyId)
                        .orElseGet(() -> new PropertyVerification(property, documentUrl));

        verification.setDocumentUrl(documentUrl.trim());
        verification.setVerificationStatus(VerificationStatus.UNVERIFIED);
        verification.setReviewedAt(null);
        verification.setReviewedByAdmin(null);
        verification.setAdminNotes(null);

        // Hide the property while its new verification submission is pending.
        property.setStatus(PropertyStatus.PENDING_VERIFICATION);

        return verificationRepository.save(verification);
    }

    @Transactional
    public PropertyVerification reviewPropertyVerification(
            UUID propertyId,
            VerificationStatus newStatus,
            String adminNotes,
            User adminUser) {

        if (adminUser.getRole() != UserRole.ADMIN) {
            throw new AccessDeniedException(
                    "Only admins can review property verification submissions.");
        }

        if (newStatus == null) {
            throw new IllegalArgumentException("Verification status is required.");
        }

        PropertyVerification verification =
                verificationRepository.findByPropertyId(propertyId)
                        .orElseThrow(() -> new IllegalArgumentException(
                                "No verification request found for property ID: " + propertyId));

        VerificationStatus previousStatus = verification.getVerificationStatus();
        Property property = verification.getProperty();

        verification.setVerificationStatus(newStatus);
        verification.setAdminNotes(adminNotes);
        verification.setReviewedByAdmin(adminUser);
        verification.setReviewedAt(LocalDateTime.now());

        if (newStatus == VerificationStatus.FULLY_VERIFIED) {
            property.setStatus(PropertyStatus.AVAILABLE);
        } else if (newStatus == VerificationStatus.REJECTED) {
            property.setStatus(PropertyStatus.REJECTED);
        } else {
            property.setStatus(PropertyStatus.PENDING_VERIFICATION);
        }

        PropertyVerification savedVerification =
                verificationRepository.save(verification);

        // Notify matching users only when verification first reaches FULLY_VERIFIED.
        if (newStatus == VerificationStatus.FULLY_VERIFIED
                && previousStatus != VerificationStatus.FULLY_VERIFIED) {

            savedSearchService.notifyMatchingSavedSearches(property);
        }

        return savedVerification;
    }

    @Transactional(readOnly = true)
    public List<PropertyVerification> getVerificationsByStatus(
            VerificationStatus status) {

        return verificationRepository.findByVerificationStatus(status);
    }
}
