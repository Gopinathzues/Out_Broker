package outbroker_backend.savedsearch.dto;

import outbroker_backend.common.enums.PropertyStatus;
import outbroker_backend.common.enums.PropertyType;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

public record SavedSearchResponse(
        UUID id,
        String city,
        BigDecimal minRent,
        BigDecimal maxRent,
        PropertyType propertyType,
        Integer bedrooms,
        Integer bathrooms,
        PropertyStatus status,
        LocalDateTime createdAt
) {}