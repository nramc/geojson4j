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

import static com.github.nramc.geojson.constant.GeoJsonType.FEATURE;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.github.nramc.geojson.validator.GeoJsonValidationException;
import com.github.nramc.geojson.validator.Validatable;
import com.github.nramc.geojson.validator.ValidationError;
import com.github.nramc.geojson.validator.ValidationResult;
import com.github.nramc.geojson.validator.ValidationUtils;
import java.io.Serial;
import java.io.Serializable;
import java.text.MessageFormat;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import org.apache.commons.collections4.MapUtils;
import org.apache.commons.lang3.StringUtils;

/**
 * Represents a GeoJSON Feature object, which is a fundamental element in GeoJSON that contains a geometry, an optional identifier (id), and optional
 * properties.
 *
 * <p>A Feature in GeoJSON may represent a geographical feature, such as a point, line, or polygon,
 * and can also have properties (metadata) associated with it. The Feature also includes a type and may have a unique identifier. This class implements the
 * {@link Validatable} interface to support validation according to the GeoJSON specification.
 * </p>
 *
 * <p>A missing or null geometry is represented as {@code null}. Missing or null properties are normalized to an
 * empty map. A missing id is represented as {@code null}. Foreign members are not modeled and cannot be preserved
 * through a deserialization/serialization round-trip.</p>
 *
 * <p>This class is immutable and thread-safe. All collections are unmodifiable.</p>
 *
 * <p>GeoJSON Specification Reference:
 * <a href="https://datatracker.ietf.org/doc/html/rfc7946#section-3.2">RFC 7946 - Section 3.2</a>
 * </p>
 */
public non-sealed class Feature extends GeoJson implements Validatable, Serializable {

    @Serial
    private static final long serialVersionUID = -2289506765062822864L;

    private final Serializable id;
    private final Geometry geometry;
    private final Map<String, Serializable> properties;

    /**
     * Default constructor required for frameworks (e.g., ORM frameworks or serialization mechanisms) that need to instantiate objects without arguments.
     *
     * <p>This constructor does not perform any validation. After using this constructor,
     * it is recommended to call the {@link #validate()} or {@link #isValid()} method to ensure the object is in a valid state.
     * </p>
     */
    public Feature() {
        this(FEATURE, null, null, null);
    }

    /**
     * Constructs a Feature object with the specified type, id, geometry, and properties.
     *
     * <p>This constructor is used when creating a Feature with a specified type, id, geometry, and properties.
     * The properties are copied to ensure immutability.
     * </p>
     *
     * @param type The type of the feature. It should be "Feature" as per the GeoJSON specification.
     * @param id The identifier for the feature. Can be null if no identifier is provided.
     * @param geometry The geometry representing the feature's shape. Can be null for an unlocated feature.
     * @param properties A map of properties associated with the feature. Can be empty or null.
     */
    public Feature(
            @JsonProperty("type") String type,
            @JsonProperty("id") Serializable id,
            @JsonProperty("geometry") Geometry geometry,
            @JsonProperty("properties") Map<String, Serializable> properties) {
        this(type, id, geometry, properties, null);
    }

    /**
     * Constructs a Feature with the given members and optional bounding box.
     *
     * @param type the GeoJSON type literal
     * @param id the optional feature identifier
     * @param geometry the optional feature geometry
     * @param properties the feature properties
     * @param bbox the optional RFC 7946 bounding box
     */
    @JsonCreator
    public Feature(
            @JsonProperty("type") String type,
            @JsonProperty("id") Serializable id,
            @JsonProperty("geometry") Geometry geometry,
            @JsonProperty("properties") Map<String, Serializable> properties,
            @JsonProperty("bbox") BoundingBox bbox) {
        super(type, bbox);
        this.id = id;
        this.geometry = geometry;
        Map<String, Serializable> copiedProperties = new HashMap<>(MapUtils.emptyIfNull(properties));
        copiedProperties.keySet().forEach(Objects::requireNonNull);
        this.properties = Collections.unmodifiableMap(copiedProperties);
    }

    /**
     * Constructs a Feature using the legacy string identifier API.
     *
     * @param type The type of the feature.
     * @param id The string identifier, or null if none is provided.
     * @param geometry The geometry representing the feature's shape.
     * @param properties A map of properties associated with the feature.
     */
    public Feature(String type, String id, Geometry geometry, Map<String, Serializable> properties) {
        this(type, (Serializable) id, geometry, properties);
    }

    /**
     * Factory method to create a validated {@link Feature} with the given id, geometry, and properties.
     *
     * <p>This method validates the created Feature using {@link ValidationUtils#validateAndThrowErrorIfInvalid(Validatable)}.
     * If validation fails, it throws a {@link GeoJsonValidationException} with details about the validation errors.
     * </p>
     *
     * @param id The identifier for the feature. Can be null if no identifier is provided.
     * @param geometry The geometry representing the feature's shape. Can be null for an unlocated feature.
     * @param properties A map of properties associated with the feature. Can be empty or null.
     * @return A validated {@link Feature} object.
     * @throws GeoJsonValidationException if the Feature is invalid according to GeoJSON validation rules.
     */
    public static Feature of(String id, Geometry geometry, Map<String, Serializable> properties) {
        return of((Serializable) id, geometry, properties);
    }

    /**
     * Creates a validated Feature with an optional RFC 7946 bounding box.
     *
     * @param id the optional feature identifier
     * @param geometry the optional feature geometry
     * @param properties the feature properties
     * @param bbox the optional 2D or 3D bounding box
     * @return a validated Feature
     */
    public static Feature of(String id, Geometry geometry, Map<String, Serializable> properties, BoundingBox bbox) {
        return of((Serializable) id, geometry, properties, bbox);
    }

    /**
     * Factory method to create a validated {@link Feature} with a string or numeric id.
     *
     * @param id The string or numeric identifier, or null if none is provided.
     * @param geometry The geometry representing the feature's shape. Can be null for an unlocated feature.
     * @param properties A map of properties associated with the feature. Can be empty or null.
     * @return A validated {@link Feature} object.
     * @throws GeoJsonValidationException if the Feature is invalid according to GeoJSON validation rules.
     */
    public static Feature of(Serializable id, Geometry geometry, Map<String, Serializable> properties) {
        return ValidationUtils.validateAndThrowErrorIfInvalid(new Feature(FEATURE, id, geometry, MapUtils.emptyIfNull(properties)));
    }

    /**
     * Creates a validated Feature with an optional RFC 7946 bounding box.
     *
     * @param id the optional string or numeric feature identifier
     * @param geometry the optional feature geometry
     * @param properties the feature properties
     * @param bbox the optional 2D or 3D bounding box
     * @return a validated Feature
     */
    public static Feature of(Serializable id, Geometry geometry, Map<String, Serializable> properties, BoundingBox bbox) {
        return ValidationUtils.validateAndThrowErrorIfInvalid(
                new Feature(FEATURE, id, geometry, MapUtils.emptyIfNull(properties), bbox));
    }

    /**
     * Gets the type of the Feature.
     *
     * @return The type of the feature, which is "Feature".
     */
    @Override
    public String getType() {
        return type;
    }

    /**
     * Gets the properties associated with the Feature.
     *
     * <p>These properties are stored in a map where the key is the property name, and the value is the property value.
     * The map is unmodifiable.
     * </p>
     *
     * @return An unmodifiable map of properties associated with the feature.
     */
    public Map<String, Serializable> getProperties() {
        return properties;
    }

    /**
     * Retrieves a property by its name.
     *
     * @param property The name of the property to retrieve.
     * @return The value of the property, or null if the property does not exist.
     */
    public Serializable getProperty(String property) {
        return properties.get(property);
    }

    /**
     * Retrieves a property by its name, wrapped in an Optional.
     *
     * <p>If the property does not exist or its value is {@code null}, an empty {@link Optional} will be returned.</p>
     *
     * @param property The name of the property to retrieve.
     * @return An {@link Optional} containing the property value, or an empty Optional if the property does not exist.
     */
    public Optional<Serializable> getPropertyIfExists(String property) {
        return Optional.ofNullable(properties.getOrDefault(property, null));
    }

    /**
     * Gets the geometry representing the feature's shape.
     *
     * <p>The geometry defines the shape of the feature (e.g., Point, LineString, Polygon).</p>
     *
     * @return The geometry of the feature.
     */
    public Geometry getGeometry() {
        return geometry;
    }

    @Override
    int getCoordinateDimension() {
        return geometry == null ? 0 : geometry.getCoordinateDimension();
    }

    /**
     * Gets the identifier for the Feature.
     *
     * <p>The id is optional in GeoJSON and can be null if no identifier is provided. Numeric ids are returned as
     * strings here for compatibility; use {@link #getIdValue()} to retain their type.</p>
     *
     * @return The id of the feature, or null if not provided.
     */
    @JsonIgnore
    public String getId() {
        return id == null ? null : id.toString();
    }

    /**
     * Gets the identifier in its original string or numeric form.
     *
     * @return The id as a string or number, or null if not provided.
     */
    @JsonProperty("id")
    public Serializable getIdValue() {
        return id;
    }

    /**
     * Validates the Feature according to the GeoJSON specification.
     *
     * <p>The validation checks include:
     * <ul>
     *     <li>The type must be "Feature".</li>
     *     <li>If present, the geometry must be valid, as determined by the {@link Geometry#validate()} method.</li>
     * </ul>
     * </p>
     *
     * @return A {@link ValidationResult} containing any validation errors, or an empty result if valid.
     */
    @Override
    public ValidationResult validate() {
        Set<ValidationError> errors = new HashSet<>();
        if (StringUtils.isBlank(type) || !Objects.equals(type, FEATURE)) {
            errors.add(ValidationError.of("type", "type '%s' is not valid. expected '%s'".formatted(type, FEATURE), "type.invalid"));
        }
        if (id != null && !(id instanceof String) && !(id instanceof Number)) {
            errors.add(ValidationError.of("id", "id must be a string or number", "id.invalid"));
        }
        Optional.ofNullable(geometry).map(Geometry::validate)
                .filter(ValidationResult::hasErrors)
                .map(ValidationResult::getErrors)
                .ifPresent(errors::addAll);
        addBboxValidationErrors(errors);

        return new ValidationResult(errors);
    }

    /**
     * Returns a string representation of the Feature object.
     *
     * <p>The returned string includes the type, id, geometry, and properties
     * of the feature in a formatted manner. This can be useful for debugging or logging purposes.</p>
     *
     * @return a string representation of the Feature object, including its type, id, geometry, and properties.
     */
    @Override
    public String toString() {
        return MessageFormat.format("Feature'{'type=''{0}'', id=''{1}'', geometry={2}, properties={3}{4}'}'",
                type, id, geometry, properties, bbox == null ? "" : ", bbox=" + bbox);
    }

    /**
     * Compares this Feature object with another for equality.
     *
     * <p>The comparison checks if the given object is also a Feature and
     * verifies that the {@code type}, {@code id}, {@code geometry}, and {@code properties} fields are equal.</p>
     *
     * @param o the object to compare with this Feature.
     * @return {@code true} if the objects are equal, {@code false} otherwise.
     */
    @Override
    public final boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof Feature feature)) {
            return false;
        }

        return type.equals(feature.type)
                && Objects.equals(id, feature.id)
                && Objects.equals(geometry, feature.geometry)
                && properties.equals(feature.properties)
                && Objects.equals(bbox, feature.bbox);
    }

    /**
     * Computes the hash code for this Feature object.
     *
     * <p>The hash code is calculated using the {@code type}, {@code id},
     * {@code geometry}, and {@code properties} fields, ensuring consistency with the {@link #equals(Object)} method.</p>
     *
     * @return the computed hash code for this Feature object.
     */
    @Override
    public int hashCode() {
        int result = type.hashCode();
        result = 31 * result + Objects.hashCode(id);
        result = 31 * result + Objects.hashCode(geometry);
        result = 31 * result + properties.hashCode();
        return bbox == null ? result : 31 * result + bbox.hashCode();
    }
}
