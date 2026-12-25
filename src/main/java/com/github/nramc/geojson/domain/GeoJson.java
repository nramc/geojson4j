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

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import com.github.nramc.geojson.constant.GeoJsonType;
import com.github.nramc.geojson.validator.Validatable;
import com.github.nramc.geojson.validator.ValidationError;
import com.github.nramc.geojson.validator.ValidationResult;
import java.io.Serial;
import java.io.Serializable;
import java.util.HashSet;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Abstract base class for all GeoJSON objects, such as Features, Feature Collections,
 * and different Geometry types. This class provides a common interface and ensures
 * consistent handling of GeoJSON properties.
 *
 * <p>By using a sealed class, we restrict which classes can extend this base class,
 * improving the maintainability and clarity of the hierarchy.</p>
 *
 * <p>GeoJSON Specification Reference:
 * <a href="https://datatracker.ietf.org/doc/html/rfc7946#section-3">RFC 7946 - Section 3</a>
 * </p>
 */
@JsonTypeInfo(use = JsonTypeInfo.Id.NAME, visible = true, property = "type")
@JsonSubTypes({
        @JsonSubTypes.Type(value = Point.class, name = GeoJsonType.POINT),
        @JsonSubTypes.Type(value = MultiPoint.class, name = GeoJsonType.MULTI_POINT),
        @JsonSubTypes.Type(value = LineString.class, name = GeoJsonType.LINE_STRING),
        @JsonSubTypes.Type(value = MultiLineString.class, name = GeoJsonType.MULTI_LINE_STRING),
        @JsonSubTypes.Type(value = Polygon.class, name = GeoJsonType.POLYGON),
        @JsonSubTypes.Type(value = MultiPolygon.class, name = GeoJsonType.MULTI_POLYGON),
        @JsonSubTypes.Type(value = GeometryCollection.class, name = GeoJsonType.GEOMETRY_COLLECTION),
        @JsonSubTypes.Type(value = Feature.class, name = GeoJsonType.FEATURE),
        @JsonSubTypes.Type(value = FeatureCollection.class, name = GeoJsonType.FEATURE_COLLECTION)
})
public abstract sealed class GeoJson implements Serializable, Validatable permits Feature, FeatureCollection, Geometry {

    @Serial
    private static final long serialVersionUID = 5267810340814157512L;

    protected final String type;
    protected final BoundingBox bbox;

    /** Default constructor; initialises the type to {@code Point} for deserialization compatibility. */
    protected GeoJson() {
        this(GeoJsonType.POINT);
    }

    /**
     * Constructs a GeoJSON object with the given type string.
     *
     * @param type the GeoJSON type literal (e.g. {@code "Feature"}, {@code "Point"})
     */
    protected GeoJson(String type) {
        this(type, null);
    }

    /**
     * Constructs a GeoJSON object with an optional bounding box.
     *
     * @param type the GeoJSON type literal
     * @param bbox the RFC 7946 bounding box, if provided
     */
    protected GeoJson(String type, BoundingBox bbox) {
        this.type = type;
        this.bbox = bbox;
    }

    /**
     * Gets the type of the GeoJSON object. This method is abstract, meaning that
     * each subclass must implement it to specify the appropriate GeoJSON type,
     * such as "Feature", "FeatureCollection", or specific geometry types like "Point" or "Polygon".
     *
     * <p>This method is marked with {@code @JsonIgnore} to exclude the type property
     * from JSON serialization and deserialization at the base class level. The subclasses
     * are responsible for including the type property as needed.</p>
     *
     * @return The type of the GeoJSON object.
     */
    @JsonIgnore
    protected abstract String getType();

    abstract int getCoordinateDimension();

    /**
     * Gets the optional RFC 7946 bounding box.
     *
     * @return the bounding box, or null when absent
     */
    @JsonProperty("bbox")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public BoundingBox getBbox() {
        return bbox;
    }

    /**
     * Calculates a bounding box from this object's coordinates and those of its contained objects.
     *
     * <p>The calculation is opt-in and does not change or use the bbox supplied to this object.
     * An empty result is returned when no positions are present. Coordinate dimensions must be
     * consistent throughout the object.</p>
     *
     * @return the calculated bounding box, or an empty result when there are no positions
     * @throws com.github.nramc.geojson.validator.GeoJsonValidationException if coordinates are invalid or mix 2D and 3D positions
     */
    public Optional<BoundingBox> calculateBoundingBox() {
        return BoundingBoxCalculator.calculate(this);
    }

    /**
     * Adds validation errors from the optional bounding box on this object.
     *
     * @param errors the validation error set to update
     */
    protected final void addBboxValidationErrors(Set<ValidationError> errors) {
        if (bbox == null) {
            return;
        }
        ValidationResult result = bbox.validate();
        if (result.hasErrors()) {
            errors.addAll(result.getErrors());
            return;
        }
        int coordinateDimension = getCoordinateDimension();
        if (coordinateDimension != 0 && coordinateDimension != bbox.getCoordinates().size() / 2) {
            errors.add(ValidationError.of("bbox", "bbox dimensionality must match the contained coordinates", "bbox.invalid.dimension"));
        }
    }

    static int coordinateDimensionOf(Stream<Position> positions) {
        Set<Integer> dimensions = new HashSet<>();
        positions.filter(Objects::nonNull)
                .map(Position::getCoordinates)
                .filter(Objects::nonNull)
                .map(coordinates -> coordinates.length)
                .forEach(dimensions::add);
        if (dimensions.size() == 1) {
            return dimensions.iterator().next();
        }
        return dimensions.isEmpty() ? 0 : -1;
    }

    static int combinedCoordinateDimensionOf(Stream<? extends GeoJson> objects) {
        Set<Integer> dimensions = new HashSet<>();
        objects.filter(Objects::nonNull)
                .map(GeoJson::getCoordinateDimension)
                .filter(dimension -> dimension != 0)
                .forEach(dimensions::add);
        if (dimensions.size() == 1) {
            return dimensions.iterator().next();
        }
        return dimensions.isEmpty() ? 0 : -1;
    }
}
