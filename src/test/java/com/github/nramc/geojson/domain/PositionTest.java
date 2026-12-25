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

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.github.nramc.geojson.validator.GeoJsonValidationException;
import java.util.Arrays;
import org.assertj.core.api.InstanceOfAssertFactories;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;


class PositionTest {
    private static final JsonMapper JSON_MAPPER = new JsonMapper();

    @Test
    void serialization_withMandatoryValuesOnly() {
        Position position = Position.of(10.0, 15.0);
        String jsonContent = JSON_MAPPER.writeValueAsString(position);
        assertThat(jsonContent).isEqualToIgnoringWhitespace("[10.0, 15.0]");
    }

    @Test
    void serialization_withMandatoryAndOptionalValues() {
        Position position = Position.of(10.0, 15.0, 25.0);
        String jsonContent = JSON_MAPPER.writeValueAsString(position);
        assertThat(jsonContent).isEqualToIgnoringWhitespace("[10.0, 15.0, 25.0]");
    }

    @Test
    void deserialization_withAllValues() {
        String jsonString = "[18.5, 23.9, 30.2]";
        Position objectContent = JSON_MAPPER.readValue(jsonString, Position.class);
        assertThat(objectContent).isNotNull()
                .satisfies(obj -> assertThat(obj.getLongitude()).isEqualTo(18.5))
                .satisfies(obj -> assertThat(obj.getLatitude()).isEqualTo(23.9))
                .satisfies(obj -> assertThat(obj.getAltitude()).isEqualTo(30.2));
    }

    @Test
    void deserialization_withMandatoryValues() {
        String jsonString = "[24.1, 56.3]";
        Position objectContent = JSON_MAPPER.readValue(jsonString, Position.class);
        assertThat(objectContent).isNotNull()
                .satisfies(obj -> assertThat(obj.getLongitude()).isEqualTo(24.1))
                .satisfies(obj -> assertThat(obj.getLatitude()).isEqualTo(56.3))
                .satisfies(obj -> assertThat(obj.getAltitude()).isIn(Double.NaN));
    }

    @Test
    void deserialization_withAdditionalOrdinates_shouldIgnoreValuesAfterAltitude() {
        Position position = JSON_MAPPER.readValue("[24.1, 56.3, 10.0, 99.0]", Position.class);

        assertThat(position.isValid()).isTrue();
        assertThat(position.getCoordinates()).containsExactly(24.1, 56.3, 10.0);
        assertThat(JSON_MAPPER.writeValueAsString(position)).isEqualTo("[24.1,56.3,10.0]");
    }

    @Test
    void factory_withAdditionalOrdinates_shouldFailValidation() {
        assertThrows(GeoJsonValidationException.class, () -> Position.of(new double[]{24.1, 56.3, 10.0, 99.0}));
    }

    @ParameterizedTest
    @ValueSource(strings = {"[24.1]", "[]", "[-190, 90]", "[100.0, -180]", "[190, 74]", "[80.0, 98.0]"})
    void deserialization_withInvalidValues_shouldThrowSerializationError(String jsonString) {
        Position position = JSON_MAPPER.readValue(jsonString, Position.class);
        assertThat(position).isNotNull().extracting(Position::isValid).isEqualTo(false);
    }

    @ParameterizedTest
    @ValueSource(strings = {"[invalid]", "0", "c", "", " "})
    void deserialization_withInvalidValues_shouldBeDeserializable_withInvalidStatus(String jsonString) {
        assertThrows(JacksonException.class, () -> JSON_MAPPER.readValue(jsonString, Position.class));
    }

    @ParameterizedTest
    @CsvSource(quoteCharacter = '"', textBlock = """
            # longitude,    latitude,    altitude
            181,            180,         11000
            180,            181,         10000
            181,            181,         -11000
            """)
    void eagerValidation_whenValuesInvalid_shouldThrowValidationError(double longitude, double latitude, double altitude) {
        GeoJsonValidationException validationException = assertThrows(GeoJsonValidationException.class, () -> Position.of(longitude, latitude, altitude));
        assertThat(validationException).isNotNull()
                .extracting(GeoJsonValidationException::getErrors).asInstanceOf(InstanceOfAssertFactories.SET)
                .isNotEmpty();
    }

    @ParameterizedTest
    @CsvSource(quoteCharacter = '"', textBlock = """
            # longitude,    latitude
            181,            180
            180,            181
            181,            181
            """)
    void eagerValidationWithMandatoryValues_whenValuesInvalid_shouldThrowValidationError(double longitude, double latitude) {
        GeoJsonValidationException validationException = assertThrows(GeoJsonValidationException.class, () -> Position.of(longitude, latitude));
        assertThat(validationException).isNotNull()
                .extracting(GeoJsonValidationException::getErrors).asInstanceOf(InstanceOfAssertFactories.SET)
                .isNotEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "181,180,11000",
            "180,181,10000",
            "181,181,-11000",
            "181,180",
            "180,181",
            "181,181"
    })
    void eagerValidation_asArray_whenValuesInvalid_shouldThrowValidationError(String value) {
        double[] coordinates = Arrays.stream(value.split(",")).mapToDouble(Double::parseDouble).toArray();
        GeoJsonValidationException validationException = assertThrows(GeoJsonValidationException.class, () -> Position.of(coordinates));
        assertThat(validationException).isNotNull()
                .extracting(GeoJsonValidationException::getErrors).asInstanceOf(InstanceOfAssertFactories.SET)
                .isNotEmpty();
    }

    @Test
    void toString_shouldProvideFormatedStringWithAllArguments() {
        Position position = Position.of(108.1134, 45.24567);
        assertThat(position).hasToString("[108.1134, 45.24567]");
    }

    @Test
    void equals_shouldConsiderEqualityBasedOnData() {
        Position location1Variant1 = Position.of(108.1134, 45.24567);
        Position location1Variant2 = Position.of(108.1134, 45.24567);

        Position location2Variant1 = Position.of(25.1234, -54.1234);
        Position location2Variant2 = Position.of(25.1234, -54.1234);

        assertThat(location1Variant1).isEqualTo(location1Variant2);
        assertThat(location2Variant1).isEqualTo(location2Variant2);

        assertThat(location1Variant1).isNotEqualTo(location2Variant1);
        assertThat(location1Variant2).isNotEqualTo(location2Variant2);
    }

    @Test
    void hashCode_shouldConsiderHashCodeBasedOnData() {
        Position location1Variant1 = Position.of(108.1134, 45.24567);
        Position location1Variant2 = Position.of(108.1134, 45.24567);

        Position location2Variant1 = Position.of(25.1234, -54.1234);
        Position location2Variant2 = Position.of(25.1234, -54.1234);

        assertThat(location1Variant1).hasSameHashCodeAs(location1Variant2);
        assertThat(location2Variant1).hasSameHashCodeAs(location2Variant2);
    }

}
