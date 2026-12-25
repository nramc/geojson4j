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
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonValue;
import com.github.nramc.geojson.validator.GeoJsonValidationException;
import com.github.nramc.geojson.validator.Validatable;
import com.github.nramc.geojson.validator.ValidationError;
import com.github.nramc.geojson.validator.ValidationResult;
import com.github.nramc.geojson.validator.ValidationUtils;
import java.io.Serializable;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/**
 * Represents a GeoJSON Point, defined by a single geographical position.
 *
 * <p>A GeoJSON position is ordered as longitude (x/easting), latitude (y/northing), and an
 * optional third ordinate for height. This class provides methods to access the coordinates and
 * validates longitude and latitude against the ranges used by RFC 7946.
 * </p>
 *
 * <ol>
 *     <li>The longitude of the point, ranging from -180 to 180 degrees.</li>
 *     <li>The latitude of the point, ranging from -90 to 90 degrees.</li>
 *     <li>Optional height in meters above or below the WGS 84 reference ellipsoid; height is not range-validated.</li>
 * </ol>
 *
 * <p>Example usage:
 * <pre>{@code
 * Position position = Position.of(40.7128, -74.0060);
 * }</pre></p>
 *
 * <p>GeoJSON Specification Reference:
 * <a href="https://datatracker.ietf.org/doc/html/rfc7946#section-3.1.1">RFC 7946 - Section 3.1.1</a></p>
 */
public class Position implements Validatable, Serializable {

    @JsonValue
    private final double[] coordinates;

    /**
     * No-argument constructor required for certain frameworks (e.g., ORM frameworks)
     * and serialization mechanisms that need to instantiate objects without arguments.
     */
    public Position() {
        this.coordinates = new double[]{Double.NaN, Double.NaN};
    }

    /**
     * Constructs a Position from a coordinate array without eager validation.
     * Use {@link #of(double[])} to create a validated position.
     *
     * <p>If object created using constructor directly, then use below option for validation,</p>
     * <ol>
     *     <li>{@link Position#validate()} to perform validation and return result</li>
     *     <li>{@link Position#isValid()} to check whether GeoJson valid or not.</li>
     * </ol>
     *
     * @param coordinates [longitude, latitude, optional height in meters]
     */
    public Position(double[] coordinates) {
        this.coordinates = coordinates;
    }

    /**
     * Creates a Position from a JSON coordinate array, ignoring ordinates after height.
     *
     * @param coordinates the JSON coordinate array
     * @return a Position containing at most the first three ordinates
     */
    @JsonCreator(mode = JsonCreator.Mode.DELEGATING)
    public static Position fromJson(double[] coordinates) {
        return new Position(coordinates.length > 3 ? Arrays.copyOf(coordinates, 3) : coordinates);
    }

    /**
     * Creates and validates a position from longitude, latitude, and optional height.
     *
     * @param coordinates [longitude, latitude, optional height in meters]
     * @throws GeoJsonValidationException with validation errors
     */
    public static Position of(double[] coordinates) {
        return ValidationUtils.validateAndThrowErrorIfInvalid(new Position(coordinates));
    }

    /**
     * Creates and validates a position from longitude and latitude.
     *
     * @param longitude The longitude of the point
     * @param latitude  The latitude of the point
     * @throws GeoJsonValidationException with validation errors
     */
    public static Position of(double longitude, double latitude) {
        return ValidationUtils.validateAndThrowErrorIfInvalid(new Position(new double[]{longitude, latitude}));
    }

    /**
     * Creates and validates a position from longitude, latitude, and height in meters above or below the WGS 84
     * reference ellipsoid.
     *
     * @param longitude The longitude of the point
     * @param latitude  The latitude of the point
     * @param altitude  The height in meters above or below the WGS 84 reference ellipsoid
     * @throws GeoJsonValidationException with validation errors
     */
    public static Position of(double longitude, double latitude, double altitude) {
        return ValidationUtils.validateAndThrowErrorIfInvalid(new Position(new double[]{longitude, latitude, altitude}));
    }

    /**
     * Returns the coordinates in longitude, latitude, optional-height order.
     *
     * @return The [longitude, latitude, optional height] coordinate array
     */
    @JsonIgnore
    public double[] getCoordinates() {
        return this.coordinates;
    }

    /**
     * Returns the longitude of the point.
     *
     * @return The longitude, ranging from -180 to 180 degrees.
     */
    @JsonIgnore
    public double getLongitude() {
        return coordinates.length > 0 ? coordinates[0] : Double.NaN;
    }

    /**
     * Returns the latitude of the point.
     *
     * @return The latitude, ranging from -90 to 90 degrees.
     */
    @JsonIgnore
    public double getLatitude() {
        return coordinates.length > 1 ? coordinates[1] : Double.NaN;
    }

    /**
     * Returns the optional height (altitude) of the point.
     *
     * @return The height in meters above or below the WGS 84 reference ellipsoid, or {@link Double#NaN} when absent
     */
    @JsonIgnore
    public double getAltitude() {
        return coordinates.length > 2 ? coordinates[2] : Double.NaN;
    }

    private static boolean isLengthValid(double[] coordinates) {
        // Position can have minimum 2 and maximum 3 values only
        return coordinates.length == 2 || coordinates.length == 3;
    }

    private static boolean isLongitudeValid(double longitude) {
        // Valid longitude values are between -180 and 180, both inclusive.
        return longitude >= -180 && longitude <= 180;
    }

    private static boolean isLatitudeValid(double latitude) {
        // Valid latitude values are between -90 and 90, both inclusive.
        return latitude >= -90 && latitude <= 90;
    }

    /**
     * Validates the coordinates of the current GeoJSON object and checks if they conform to
     * the expected ranges and lengths. The method performs several checks:
     * <ul>
     *     <li>Ensures that the length of the coordinates array is 2 (longitude and latitude) or 3 (including height).</li>
     *     <li>Validates the longitude value to ensure it is within the acceptable range between -180 and 180, both inclusive.</li>
     *     <li>Validates the latitude value to ensure it is within the acceptable range between -90 and 90, both inclusive.</li>
     * </ul>
     *
     * <p>If any of these validations fail, the corresponding error keys are added to a set of
     * errors, which is then wrapped in a {@code ValidationResult} object and returned.</p>
     *
     * @return A {@code ValidationResult} result of validation process.
     * @see ValidationResult
     * @see ValidationError
     */
    @Override
    @SuppressWarnings("java:S1192") // String literals should not be duplicated
    public ValidationResult validate() {
        Set<ValidationError> errors = new HashSet<>();
        if (!isLengthValid(getCoordinates())) {
            errors.add(ValidationError.of("coordinates", "coordinates length is not valid", "coordinates.length.invalid"));
        } else if (!isLongitudeValid(getLongitude())) {
            errors.add(ValidationError.of("coordinates", "longitude is not valid", "coordinates.longitude.invalid"));
        } else if (!isLatitudeValid(getLatitude())) {
            errors.add(ValidationError.of("coordinates", "latitude is not valid", "coordinates.latitude.invalid"));
        }
        return new ValidationResult(errors);
    }

    /**
     * Returns a string representation of the coordinates array.
     * The format of the output is similar to the standard array representation,
     * provided by {@link Arrays#toString(Object[])}.
     *
     * @return A string representation of the coordinates array.
     */
    @Override
    public String toString() {
        return Arrays.toString(coordinates);
    }

    /**
     * Checks if this {@code Position} is equal to the given object based on coordinate values.
     *
     * @param o The object to compare.
     * @return {@code true} if both are {@code Position} objects with equal coordinates; otherwise, {@code false}.
     */
    @Override
    public final boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof Position position)) {
            return false;
        }

        return Arrays.equals(coordinates, position.coordinates);
    }

    /**
     * Returns the hash code based on the coordinates.
     *
     * @return The hash code of the coordinates array.
     */
    @Override
    public int hashCode() {
        return Arrays.hashCode(coordinates);
    }
}
