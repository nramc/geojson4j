/*
 * Copyright 2023 the original author or authors.
 * <p>
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 * <p>
 * https://www.apache.org/licenses/LICENSE-2.0
 * <p>
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.github.nramc.geojson.domain;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import com.github.nramc.geojson.validator.Validatable;
import com.github.nramc.geojson.validator.ValidationError;
import com.github.nramc.geojson.validator.ValidationResult;
import com.github.nramc.geojson.validator.ValidationUtils;
import java.io.Serial;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Immutable RFC 7946 bounding box. The serialized form is an array containing the minimum
 * coordinate for each axis followed by the maximum coordinate for each axis.
 */
public final class BoundingBox implements Serializable, Validatable {
    @Serial
    private static final long serialVersionUID = 1L;

    private final List<Double> coordinates;

    /**
     * Creates an empty bounding box for frameworks that require a no-argument constructor.
     */
    public BoundingBox() {
        this(null);
    }

    /**
     * Creates a bounding box without eager validation, suitable for JSON deserialization.
     *
     * @param coordinates the 2D or 3D bounding-box values
     */
    @JsonCreator(mode = JsonCreator.Mode.DELEGATING)
    public BoundingBox(List<Double> coordinates) {
        this.coordinates = coordinates == null ? null : Collections.unmodifiableList(new ArrayList<>(coordinates));
    }

    /**
     * Creates and validates a bounding box.
     *
     * @param coordinates four 2D or six 3D values
     * @return a validated bounding box
     */
    public static BoundingBox of(List<Double> coordinates) {
        return ValidationUtils.validateAndThrowErrorIfInvalid(new BoundingBox(coordinates));
    }

    /**
     * Returns the bounding-box array values.
     *
     * @return an unmodifiable list, or null if not provided
     */
    @JsonValue
    public List<Double> getCoordinates() {
        return coordinates;
    }

    /**
     * Validates that the box contains either four finite 2D values or six finite 3D values.
     * Longitude order is intentionally unrestricted because east may be less than west when
     * the box crosses the antimeridian.
     *
     * @return the validation result
     */
    @Override
    public ValidationResult validate() {
        Set<ValidationError> errors = new HashSet<>();
        if (coordinates == null || (coordinates.size() != 4 && coordinates.size() != 6)) {
            errors.add(ValidationError.of("bbox", "bbox must contain four 2D or six 3D values", "bbox.invalid.length"));
        }
        boolean hasInvalidValues = coordinates != null
                && coordinates.stream().anyMatch(value -> value == null || !Double.isFinite(value));
        if (hasInvalidValues) {
            errors.add(ValidationError.of("bbox", "bbox values must be finite numbers", "bbox.invalid.value"));
        }
        if (coordinates != null && !hasInvalidValues && (coordinates.size() == 4 || coordinates.size() == 6)) {
            int northIndex = coordinates.size() == 4 ? 3 : 4;
            boolean invalidLatitudeOrder = coordinates.get(1) > coordinates.get(northIndex);
            boolean invalidAltitudeOrder = coordinates.size() == 6 && coordinates.get(2) > coordinates.get(5);
            if (invalidLatitudeOrder || invalidAltitudeOrder) {
                errors.add(ValidationError.of("bbox", "bbox minimum latitude and altitude must not exceed their maxima", "bbox.invalid.order"));
            }
        }
        return new ValidationResult(errors);
    }

    @Override
    public String toString() {
        return "BoundingBox{coordinates=%s}".formatted(coordinates);
    }

    @Override
    public boolean equals(Object object) {
        if (this == object) {
            return true;
        }
        if (!(object instanceof BoundingBox that)) {
            return false;
        }
        return Objects.equals(coordinates, that.coordinates);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(coordinates);
    }
}
