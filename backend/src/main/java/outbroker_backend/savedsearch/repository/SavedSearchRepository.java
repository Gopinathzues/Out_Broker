package outbroker_backend.savedsearch.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import outbroker_backend.common.enums.PropertyStatus;
import outbroker_backend.common.enums.PropertyType;
import outbroker_backend.savedsearch.entity.SavedSearch;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;



@Repository
public interface SavedSearchRepository
        extends JpaRepository<SavedSearch, UUID> {

    List<SavedSearch> findByUserIdOrderByCreatedAtDesc(UUID userId);

    void deleteByUserId(UUID userId);
    @Query("""
        SELECT s
        FROM SavedSearch s
        WHERE (s.city IS NULL OR LOWER(s.city) = LOWER(:city))
          AND (s.minRent IS NULL OR (:rent IS NOT NULL AND :rent >= s.minRent))
          AND (s.maxRent IS NULL OR (:rent IS NOT NULL AND :rent <= s.maxRent))
          AND (s.propertyType IS NULL OR s.propertyType = :propertyType)
          AND (s.bedrooms IS NULL OR :bedrooms >= s.bedrooms)
          AND (s.bathrooms IS NULL OR :bathrooms >= s.bathrooms)
          AND (s.status IS NULL OR s.status = :status)
        """)
List<SavedSearch> findMatchingSavedSearches(
        @Param("city") String city,
        @Param("rent") BigDecimal rent,
        @Param("propertyType") PropertyType propertyType,
        @Param("bedrooms") int bedrooms,
        @Param("bathrooms") int bathrooms,
        @Param("status") PropertyStatus status
);
}