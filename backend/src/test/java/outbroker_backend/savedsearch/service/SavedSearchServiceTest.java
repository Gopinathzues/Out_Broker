
package outbroker_backend.savedsearch.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import outbroker_backend.common.enums.PropertyStatus;
import outbroker_backend.common.exception.ResourceNotFoundException;
import outbroker_backend.notification.service.NotificationService;
import outbroker_backend.property.dto.PropertySearchCriteria;
import outbroker_backend.property.entity.Property;
import outbroker_backend.savedsearch.dto.SavedSearchResponse;
import outbroker_backend.savedsearch.entity.SavedSearch;
import outbroker_backend.savedsearch.repository.SavedSearchRepository;
import outbroker_backend.user.entity.User;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SavedSearchServiceTest {

    @Mock
    private SavedSearchRepository savedSearchRepository;

    @Mock
    private NotificationService notificationService;

    private SavedSearchService savedSearchService;

    private UUID userId;
    private UUID savedSearchId;

    private User user;
    private SavedSearch savedSearch;

    @BeforeEach
    void setUp() {
        savedSearchService = new SavedSearchService(
                savedSearchRepository,
                notificationService
        );

        userId = UUID.randomUUID();
        savedSearchId = UUID.randomUUID();

        user = mock(User.class);
        savedSearch = mock(SavedSearch.class);


    }

    // =========================================================
    // CREATE SAVED SEARCH
    // =========================================================

    @Test
    void createSavedSearch_shouldCreateAndReturnResponse() {

        PropertySearchCriteria criteria = new PropertySearchCriteria();
        criteria.setCity("  Chennai  ");

        LocalDateTime createdAt = LocalDateTime.now();
        when(user.getId()).thenReturn(userId);
        when(savedSearchRepository.save(any(SavedSearch.class)))
                .thenReturn(savedSearch);

        when(savedSearch.getId()).thenReturn(savedSearchId);
        when(savedSearch.getCity()).thenReturn("Chennai");
        when(savedSearch.getCreatedAt()).thenReturn(createdAt);

        SavedSearchResponse response =
                savedSearchService.createSavedSearch(criteria, user);

        assertNotNull(response);
        assertEquals(savedSearchId, response.id());
        assertEquals("Chennai", response.city());
        assertEquals(createdAt, response.createdAt());

        verify(savedSearchRepository).save(argThat(search ->
                search.getUser() == user
                        && "Chennai".equals(search.getCity())
        ));
    }

    @Test
    void createSavedSearch_shouldRejectNullCriteria() {

        assertThrows(
                IllegalArgumentException.class,
                () -> savedSearchService.createSavedSearch(null, user)
        );

        verify(savedSearchRepository, never()).save(any());
    }

    @Test
    void createSavedSearch_shouldRejectUserWithoutId() {

        User invalidUser = mock(User.class);

        when(invalidUser.getId()).thenReturn(null);

        PropertySearchCriteria criteria = new PropertySearchCriteria();
        criteria.setCity("Chennai");

        assertThrows(
                IllegalArgumentException.class,
                () -> savedSearchService.createSavedSearch(criteria, invalidUser)
        );

        verify(savedSearchRepository, never()).save(any());
    }

    // =========================================================
    // RETRIEVE SAVED SEARCHES
    // =========================================================

    @Test
    void getUserSavedSearches_shouldReturnUserSavedSearches() {

        LocalDateTime createdAt = LocalDateTime.now();

        when(savedSearchRepository.findByUserIdOrderByCreatedAtDesc(userId))
                .thenReturn(List.of(savedSearch));

        when(savedSearch.getId()).thenReturn(savedSearchId);
        when(savedSearch.getCity()).thenReturn("Chennai");
        when(savedSearch.getCreatedAt()).thenReturn(createdAt);

        List<SavedSearchResponse> result =
                savedSearchService.getUserSavedSearches(userId);

        assertEquals(1, result.size());
        assertEquals(savedSearchId, result.get(0).id());
        assertEquals("Chennai", result.get(0).city());
        assertEquals(createdAt, result.get(0).createdAt());

        verify(savedSearchRepository)
                .findByUserIdOrderByCreatedAtDesc(userId);
    }

    @Test
    void getUserSavedSearches_shouldReturnEmptyListWhenNoSearchesExist() {

        when(savedSearchRepository.findByUserIdOrderByCreatedAtDesc(userId))
                .thenReturn(List.of());

        List<SavedSearchResponse> result =
                savedSearchService.getUserSavedSearches(userId);

        assertNotNull(result);
        assertTrue(result.isEmpty());
    }

    // =========================================================
    // DELETE SAVED SEARCH
    // =========================================================

    @Test
    void deleteSavedSearch_shouldDeleteOwnedSearch() {

        when(savedSearchRepository.findById(savedSearchId))
                .thenReturn(Optional.of(savedSearch));

        when(savedSearch.getUser()).thenReturn(user);
        when(user.getId()).thenReturn(userId);

        assertDoesNotThrow(() ->
                savedSearchService.deleteSavedSearch(savedSearchId, userId)
        );

        verify(savedSearchRepository).delete(savedSearch);
    }

    @Test
    void deleteSavedSearch_shouldRejectAnotherUsersSearch() {

        UUID anotherUserId = UUID.randomUUID();

        when(savedSearchRepository.findById(savedSearchId))
                .thenReturn(Optional.of(savedSearch));

        when(savedSearch.getUser()).thenReturn(user);
        when(user.getId()).thenReturn(anotherUserId);

        assertThrows(
                AccessDeniedException.class,
                () -> savedSearchService.deleteSavedSearch(savedSearchId, userId)
        );

        verify(savedSearchRepository, never()).delete(any());
    }

    @Test
    void deleteSavedSearch_shouldRejectUnknownSearch() {

        when(savedSearchRepository.findById(savedSearchId))
                .thenReturn(Optional.empty());

        assertThrows(
                ResourceNotFoundException.class,
                () -> savedSearchService.deleteSavedSearch(savedSearchId, userId)
        );

        verify(savedSearchRepository, never()).delete(any());
    }

    // =========================================================
    // NOTIFICATION ELIGIBILITY
    // =========================================================

    @Test
    void notifyMatchingSavedSearches_shouldIgnoreNullProperty() {

        assertDoesNotThrow(() ->
                savedSearchService.notifyMatchingSavedSearches(null)
        );

        verifyNoInteractions(savedSearchRepository, notificationService);
    }

    @Test
    void notifyMatchingSavedSearches_shouldIgnoreUnavailableProperty() {

        Property property = mock(Property.class);

        when(property.getStatus()).thenReturn(PropertyStatus.SOLD);

        savedSearchService.notifyMatchingSavedSearches(property);

        verifyNoInteractions(savedSearchRepository, notificationService);
    }

    @Test
    void notifyMatchingSavedSearches_shouldIgnoreExpiredProperty() {

        Property property = mock(Property.class);

        when(property.getStatus()).thenReturn(PropertyStatus.AVAILABLE);
        when(property.getExpiresAt())
                .thenReturn(LocalDateTime.now().minusMinutes(1));

        savedSearchService.notifyMatchingSavedSearches(property);

        verifyNoInteractions(savedSearchRepository, notificationService);
    }

    @Test
    void notifyMatchingSavedSearches_shouldNotifyMatchingUser() {

        Property property = mock(Property.class);

        when(property.getStatus()).thenReturn(PropertyStatus.AVAILABLE);
        when(property.getExpiresAt())
                .thenReturn(LocalDateTime.now().plusDays(5));
        when(property.getCity()).thenReturn("Chennai");
        when(property.getMonthlyRent()).thenReturn(new BigDecimal("15000"));
        when(property.getBedrooms()).thenReturn(2);
        when(property.getBathrooms()).thenReturn(1);
        when(property.getTitle()).thenReturn("Test Property");

        when(savedSearchRepository.findMatchingSavedSearches(
                anyString(),
                any(BigDecimal.class),
                isNull(),
                anyInt(),
                anyInt(),
                eq(PropertyStatus.AVAILABLE)
        )).thenReturn(List.of(savedSearch));

        when(savedSearch.getCity()).thenReturn("Chennai");
        when(savedSearch.getMinRent()).thenReturn(null);
        when(savedSearch.getMaxRent()).thenReturn(null);
        when(savedSearch.getPropertyType()).thenReturn(null);
        when(savedSearch.getBedrooms()).thenReturn(null);
        when(savedSearch.getBathrooms()).thenReturn(null);
        when(savedSearch.getStatus()).thenReturn(null);
        when(savedSearch.getUser()).thenReturn(user);
        when(user.getId()).thenReturn(userId);

        savedSearchService.notifyMatchingSavedSearches(property);

        verify(notificationService).sendNotification(
                eq(user),
                eq("New property matching your saved search"),
                anyString(),
                eq("SAVED_SEARCH_MATCH")
        );
    }
}
