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

import static com.github.nramc.geojson.constant.GeoJsonType.POINT;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.github.nramc.geojson.validator.GeoJsonValidationException;
import com.github.nramc.geojson.validator.ValidationError;
import com.github.nramc.geojson.validator.ValidationResult;
import com.github.nramc.geojson.validator.ValidationUtils;
import java.io.Serial;
import java.text.MessageFormat;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;
import org.apache.commons.lang3.StringUtils;

/**
 * Represents a GeoJSON Point geometry.
 *
 * <p>A GeoJSON Point is defined by a single {@link Position} which includes the coordinates
 * (longitude, latitude, and optional height) of the point. This class provides methods
 * to create and validate Point objects in compliance with the GeoJSON specification.
 * </p>
 *
 * <p>Note: The constructor does not perform validation eagerly. To validate a {@code Point}
 * object, the {@link #validate()}  or {@link #isValid()} method must be called explicitly.
 * Alternatively, you can use the static factory methods that validate the data eagerly
 * and throw {@code GeoJsonValidationException} if the data is invalid.
 * </p>
 *
 * <p>Example usage:
 * <pre>{@code
 * Point point = Point.of(40.7128, -74.0060);
 * }</pre></p>
 *
 * <p>GeoJSON Specification Reference:
 * <a href="https://datatracker.ietf.org/doc/html/rfc7946#section-3.1.2">RFC 7946 - Section 3.1.2</a></p>
 *
 * @see Position
 * @see Geometry
 */
public final class Point extends Geometry {
    @Serial
    private static final long serialVersionUID = -1358332841840790954L;

    private final Position coordinates;

    /**
     * No-argument constructor required for certain frameworks (e.g., ORM frameworks)
     * and serialization mechanisms that need to instantiate objects without arguments.
     *
     * <p>This constructor does not perform any validation. After using this constructor,
     * it is recommended to call the {@link #validate()} or {@link #isValid()} method to ensure the object is in a valid state.
     * </p>
     */
    public Point() {
        this(POINT, null);
    }

    /**
     * Constructs a new {@code Point} with the specified type and coordinates.
     * This constructor is typically used for deserialization of JSON data.
     *
     * <p>If object created using constructor directly, then validation does not performed eagerly.
     * To perform validation, use below options,
     * <ol>
     *     <li>{@link Point#validate()} to perform validation and return result</li>
     *     <li>{@link Point#isValid()} to check whether GeoJson valid or not.</li>
     * </ol>
     * </p>
     *
     * @param type        The type of the GeoJSON object, which must be "Point".
     * @param coordinates The {@link Position} representing the coordinates of the point.
     */
    public Point(@JsonProperty("type") String type, @JsonProperty("coordinates") Position coordinates) {
        this(type, coordinates, null);
    }

    /**
     * Constructs a Point with the given coordinates and optional bounding box.
     *
     * @param type the GeoJSON type literal
     * @param coordinates the point position
     * @param bbox the optional RFC 7946 bounding box
     */
    @JsonCreator
    public Point(
            @JsonProperty("type") String type,
            @JsonProperty("coordinates") Position coordinates,
            @JsonProperty("bbox") BoundingBox bbox) {
        super(type, bbox);
        this.coordinates = coordinates;
    }

    /**
     * Creates a new {@code Point} instance with the specified coordinates, performing validation.
     *
     * @param coordinates The {@link Position} representing the coordinates of the point.
     * @return A validated {@code Point} object.
     * @throws GeoJsonValidationException if the provided coordinates are invalid.
     */
    public static Point of(Position coordinates) {
        return ValidationUtils.validateAndThrowErrorIfInvalid(new Point(POINT, coordinates));
    }

    /**
     * Creates a validated Point with an optional RFC 7946 bounding box.
     *
     * @param coordinates the position representing the point
     * @param bbox the optional 2D or 3D bounding box
     * @return a validated Point
     */
    public static Point of(Position coordinates, BoundingBox bbox) {
        return ValidationUtils.validateAndThrowErrorIfInvalid(new Point(POINT, coordinates, bbox));
    }

    /**
     * Creates a new {@code Point} instance from longitude and latitude values, performing validation.
     *
     * @param longitude The longitude of the point.
     * @param latitude  The latitude of the point.
     * @return A validated {@code Point} object.
     * @throws GeoJsonValidationException if the provided longitude or latitude are invalid.
     */
    public static Point of(double longitude, double latitude) {
        return ValidationUtils.validateAndThrowErrorIfInvalid(new Point(POINT, Position.of(longitude, latitude)));
    }

    /**
     * Creates a new {@code Point} instance from longitude, latitude, and height values, performing validation.
     *
     * @param longitude The longitude of the point.
     * @param latitude  The latitude of the point.
     * @param altitude  The height in meters above or below the WGS 84 reference ellipsoid.
     * @return A validated {@code Point} object.
     * @throws GeoJsonValidationException if the provided values are invalid.
     */
    public static Point of(double longitude, double latitude, double altitude) {
        return ValidationUtils.validateAndThrowErrorIfInvalid(new Point(POINT, Position.of(longitude, latitude, altitude)));
    }

    /**
     * Validates the {@code Point} object, checking for any errors in the type or coordinates.
     *
     * @return A {@link ValidationResult} object containing any validation errors found.
     */
    @Override
    public ValidationResult validate() {
        Set<ValidationError> errors = new HashSet<>();
        if (StringUtils.isBlank(type) || !Objects.equals(type, POINT)) {
            errors.add(ValidationError.of("type", "type '%s' is not valid. expected '%s'".formatted(type, POINT), "type.invalid"));
        }
        if (coordinates == null) {
            errors.add(ValidationError.of("coordinates", "coordinates should not be empty/blank", "coordinates.invalid.empty"));
        } else {
            ValidationResult coordinateValidationResult = coordinates.validate();
            if (coordinateValidationResult.hasErrors()) {
                errors.addAll(coordinateValidationResult.getErrors());
            }
        }
        addBboxValidationErrors(errors);

        return new ValidationResult(errors);
    }

    /**
     * Gets the type of the GeoJson.
     *
     * @return The type of the GeoJson, which is "Point".
     */
    @Override
    public String getType() {
        return type;
    }

    /**
     * Gets the coordinates of the Point.
     *
     * @return The {@link Position} object representing the coordinates of the Point.
     */
    public Position getCoordinates() {
        return coordinates;
    }

    @Override
    int getCoordinateDimension() {
        return coordinates == null || coordinates.getCoordinates() == null ? 0 : coordinates.getCoordinates().length;
    }

    /**
     * Returns a string representation of the {@link Point} object.
     * <pre>
     * Point{type='Point', coordinates=[longitude, latitude, height(optional)]}
     * </pre>
     *
     * @return A formatted string with the type and coordinates of the point.
     */
    @Override
    public String toString() {
        return MessageFormat.format("Point'{'type=''{0}'', coordinates={1}{2}'}'", type, coordinates, bbox == null ? "" : ", bbox=" + bbox);
    }

    /**
     * Checks if this Point is equal to another object.
     *
     * @param o The object to compare with.
     * @return {@code true} if both objects are of type Point and have equal type and coordinates, otherwise {@code false}.
     */
    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof Point point)) {
            return false;
        }

        return Objects.equals(type, point.type) && Objects.equals(coordinates, point.coordinates) && Objects.equals(bbox, point.bbox);
    }

    /**
     * Computes the hash code for this Point.
     *
     * @return The hash code, calculated using the type and coordinates.
     */
    @Override
    public int hashCode() {
        int result = Objects.hashCode(type);
        result = 31 * result + Objects.hashCode(coordinates);
        return bbox == null ? result : 31 * result + bbox.hashCode();
    }
}
