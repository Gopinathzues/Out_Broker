
package outbroker_backend.savedsearch.service;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import outbroker_backend.common.enums.PropertyStatus;
import outbroker_backend.common.exception.ResourceNotFoundException;
import outbroker_backend.notification.service.NotificationService;
import outbroker_backend.property.dto.PropertySearchCriteria;
import outbroker_backend.property.entity.Property;
import outbroker_backend.savedsearch.dto.SavedSearchResponse;
import outbroker_backend.savedsearch.entity.SavedSearch;
import outbroker_backend.savedsearch.repository.SavedSearchRepository;
import outbroker_backend.user.entity.User;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
public class SavedSearchService {

    private final SavedSearchRepository savedSearchRepository;
    private final NotificationService notificationService;

    public SavedSearchService(
            SavedSearchRepository savedSearchRepository,
            NotificationService notificationService) {

        this.savedSearchRepository = savedSearchRepository;
        this.notificationService = notificationService;
    }

    // =====================================================
    // CREATE SAVED SEARCH
    // =====================================================

    @Transactional
    public SavedSearchResponse createSavedSearch(
            PropertySearchCriteria criteria,
            User user) {

        if (user == null || user.getId() == null) {
            throw new IllegalArgumentException(
                    "Authenticated user is required");
        }

        validateCriteria(criteria);

        SavedSearch savedSearch = new SavedSearch(
                user,
                normalizeCity(criteria.getCity()),
                criteria.getMinRent(),
                criteria.getMaxRent(),
                criteria.getPropertyType(),
                criteria.getBedrooms(),
                criteria.getBathrooms(),
                criteria.getStatus()
        );

        SavedSearch saved = savedSearchRepository.save(savedSearch);

        return toResponse(saved);
    }

    // =====================================================
    // GET USER SAVED SEARCHES
    // =====================================================

    @Transactional(readOnly = true)
    public List<SavedSearchResponse> getUserSavedSearches(UUID userId) {

        if (userId == null) {
            throw new IllegalArgumentException(
                    "User ID is required");
        }

        return savedSearchRepository
                .findByUserIdOrderByCreatedAtDesc(userId)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    // =====================================================
    // DELETE SAVED SEARCH
    // =====================================================

    @Transactional
    public void deleteSavedSearch(
            UUID savedSearchId,
            UUID userId) {

        if (savedSearchId == null || userId == null) {
            throw new IllegalArgumentException(
                    "Saved search ID and user ID are required");
        }

        SavedSearch savedSearch = savedSearchRepository
                .findById(savedSearchId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Saved search not found"));

        if (savedSearch.getUser() == null
                || !savedSearch.getUser().getId().equals(userId)) {

            throw new AccessDeniedException(
                    "You do not have permission to delete this saved search.");
        }

        savedSearchRepository.delete(savedSearch);
    }

    // =====================================================
    // NOTIFY MATCHING SAVED SEARCHES
    // =====================================================

    /**
     * Called when a property becomes available.
     *
     * Only matching saved searches receive notifications.
     * Multiple matching searches belonging to the same user
     * produce only one notification for this property.
     */
    @Transactional
    public void notifyMatchingSavedSearches(Property property) {

        if (property == null) {
            return;
        }

        // Only available properties can trigger notifications.
        if (property.getStatus() != PropertyStatus.AVAILABLE) {
            return;
        }

        // Never notify users about expired properties.
        if (property.getExpiresAt() != null
                && !property.getExpiresAt().isAfter(LocalDateTime.now())) {

            return;
        }

        // Retrieve matching saved searches directly from the database.
        List<SavedSearch> savedSearches =
                savedSearchRepository.findMatchingSavedSearches(
                        property.getCity(),
                        property.getMonthlyRent(),
                        property.getPropertyType(),
                        property.getBedrooms(),
                        property.getBathrooms(),
                        property.getStatus()
                );

        Set<UUID> notifiedUserIds = new HashSet<>();

        for (SavedSearch savedSearch : savedSearches) {

            if (!matches(savedSearch, property)) {
                continue;
            }

            User user = savedSearch.getUser();

            if (user == null || user.getId() == null) {
                continue;
            }

            // Prevent duplicate notifications to the same user.
            if (!notifiedUserIds.add(user.getId())) {
                continue;
            }

            notificationService.sendNotification(
                    user,
                    "New property matching your saved search",
                    buildNotificationMessage(property),
                    "SAVED_SEARCH_MATCH"
            );
        }
    }

    // =====================================================
    // DELETE ALL SAVED SEARCHES FOR A USER
    // =====================================================

    @Transactional
    public void deleteUserSavedSearches(UUID userId) {

        if (userId == null) {
            throw new IllegalArgumentException(
                    "User ID is required");
        }

        savedSearchRepository.deleteByUserId(userId);
    }

    // =====================================================
    // MATCHING VALIDATION
    // =====================================================

    private boolean matches(
            SavedSearch savedSearch,
            Property property) {

        if (savedSearch == null || property == null) {
            return false;
        }

        // CITY
        if (savedSearch.getCity() != null
                && !savedSearch.getCity().isBlank()) {

            if (property.getCity() == null
                    || !property.getCity()
                            .equalsIgnoreCase(savedSearch.getCity().trim())) {

                return false;
            }
        }

        // MINIMUM RENT
        if (savedSearch.getMinRent() != null) {

            if (property.getMonthlyRent() == null
                    || property.getMonthlyRent()
                            .compareTo(savedSearch.getMinRent()) < 0) {

                return false;
            }
        }

        // MAXIMUM RENT
        if (savedSearch.getMaxRent() != null) {

            if (property.getMonthlyRent() == null
                    || property.getMonthlyRent()
                            .compareTo(savedSearch.getMaxRent()) > 0) {

                return false;
            }
        }

        // PROPERTY TYPE
        if (savedSearch.getPropertyType() != null
                && property.getPropertyType() != savedSearch.getPropertyType()) {

            return false;
        }

        // BEDROOMS
        if (savedSearch.getBedrooms() != null
                && property.getBedrooms() < savedSearch.getBedrooms()) {

            return false;
        }

        // BATHROOMS
        if (savedSearch.getBathrooms() != null
                && property.getBathrooms() < savedSearch.getBathrooms()) {

            return false;
        }

        // PROPERTY STATUS
        if (savedSearch.getStatus() != null
                && property.getStatus() != savedSearch.getStatus()) {

            return false;
        }

        return true;
    }

    // =====================================================
    // NOTIFICATION MESSAGE
    // =====================================================

    private String buildNotificationMessage(Property property) {

        String title = property.getTitle() != null
                ? property.getTitle()
                : "New property";

        String city = property.getCity() != null
                ? property.getCity()
                : "your preferred location";

        return title + " is now available in " + city + ".";
    }

    // =====================================================
    // SAVED SEARCH RESPONSE MAPPER
    // =====================================================

    private SavedSearchResponse toResponse(SavedSearch search) {

        return new SavedSearchResponse(
                search.getId(),
                search.getCity(),
                search.getMinRent(),
                search.getMaxRent(),
                search.getPropertyType(),
                search.getBedrooms(),
                search.getBathrooms(),
                search.getStatus(),
                search.getCreatedAt()
        );
    }

    // =====================================================
    // CRITERIA VALIDATION
    // =====================================================

    private void validateCriteria(PropertySearchCriteria criteria) {

        if (criteria == null) {
            throw new IllegalArgumentException(
                    "Search criteria are required");
        }

        // RENT VALIDATION
        if (criteria.getMinRent() != null
                && criteria.getMinRent().signum() < 0) {

            throw new IllegalArgumentException(
                    "Minimum rent cannot be negative");
        }

        if (criteria.getMaxRent() != null
                && criteria.getMaxRent().signum() < 0) {

            throw new IllegalArgumentException(
                    "Maximum rent cannot be negative");
        }

        if (criteria.getMinRent() != null
                && criteria.getMaxRent() != null
                && criteria.getMinRent()
                        .compareTo(criteria.getMaxRent()) > 0) {

            throw new IllegalArgumentException(
                    "Minimum rent cannot be greater than maximum rent");
        }

        // BEDROOM VALIDATION
        if (criteria.getBedrooms() != null
                && criteria.getBedrooms() < 0) {

            throw new IllegalArgumentException(
                    "Bedrooms cannot be negative");
        }

        // BATHROOM VALIDATION
        if (criteria.getBathrooms() != null
                && criteria.getBathrooms() < 0) {

            throw new IllegalArgumentException(
                    "Bathrooms cannot be negative");
        }
    }

    // =====================================================
    // CITY NORMALIZATION
    // =====================================================

    private String normalizeCity(String city) {

        if (city == null || city.isBlank()) {
            return null;
        }

        return city.trim();
    }
}
