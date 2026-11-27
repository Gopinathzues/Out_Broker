package outbroker_backend.savedsearch.repository;

import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.test.context.ActiveProfiles;
import outbroker_backend.common.enums.PropertyStatus;
import outbroker_backend.common.enums.PropertyType;
import outbroker_backend.savedsearch.entity.SavedSearch;
import outbroker_backend.user.entity.User;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@ActiveProfiles("test")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class SavedSearchRepositoryTest {

    @Autowired
    private SavedSearchRepository savedSearchRepository;

    @Autowired
    private EntityManager entityManager;

    private PropertyType propertyType;
    private PropertyStatus status;

    @BeforeEach
    void setUp() {
        propertyType = PropertyType.values()[0];
        status = PropertyStatus.values()[0];

        User user = new User("9000000001");
        entityManager.persist(user);
        entityManager.flush();

        SavedSearch search = new SavedSearch(
                user,
                "Chennai",
                new BigDecimal("10000"),
                new BigDecimal("20000"),
                propertyType,
                2,
                1,
                status
        );

        savedSearchRepository.saveAndFlush(search);
    }

    @Test
    void findMatchingSavedSearches_shouldMatchAllCriteria() {
        List<SavedSearch> results =
                savedSearchRepository.findMatchingSavedSearches(
                        "chennai",
                        new BigDecimal("20000"),
                        propertyType,
                        2,
                        1,
                        status
                );

        assertThat(results).hasSize(1);
        assertThat(results.get(0).getCity()).isEqualTo("Chennai");
    }

    @Test
    void findMatchingSavedSearches_shouldRejectRentBelowMinimum() {
        List<SavedSearch> results =
                savedSearchRepository.findMatchingSavedSearches(
                        "Chennai",
                        new BigDecimal("9999"),
                        propertyType,
                        2,
                        1,
                        status
                );

        assertThat(results).isEmpty();
    }

    @Test
    void findMatchingSavedSearches_shouldRejectRentAboveMaximum() {
        List<SavedSearch> results =
                savedSearchRepository.findMatchingSavedSearches(
                        "Chennai",
                        new BigDecimal("20001"),
                        propertyType,
                        2,
                        1,
                        status
                );

        assertThat(results).isEmpty();
    }

    @Test
    void findMatchingSavedSearches_shouldRejectDifferentCity() {
        List<SavedSearch> results =
                savedSearchRepository.findMatchingSavedSearches(
                        "Coimbatore",
                        new BigDecimal("15000"),
                        propertyType,
                        2,
                        1,
                        status
                );

        assertThat(results).isEmpty();
    }

    @Test
    void findMatchingSavedSearches_shouldRejectInsufficientBedrooms() {
        List<SavedSearch> results =
                savedSearchRepository.findMatchingSavedSearches(
                        "Chennai",
                        new BigDecimal("15000"),
                        propertyType,
                        1,
                        1,
                        status
                );

        assertThat(results).isEmpty();
    }

    @Test
    void findMatchingSavedSearches_shouldRejectInsufficientBathrooms() {
        List<SavedSearch> results =
                savedSearchRepository.findMatchingSavedSearches(
                        "Chennai",
                        new BigDecimal("15000"),
                        propertyType,
                        2,
                        0,
                        status
                );

        assertThat(results).isEmpty();
    }
}