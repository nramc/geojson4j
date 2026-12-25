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
import static com.github.nramc.geojson.constant.GeoJsonType.POLYGON;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.entry;

import com.github.nramc.geojson.validator.GeoJsonValidationException;
import com.github.nramc.geojson.validator.ValidationError;
import com.github.nramc.geojson.validator.ValidationResult;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.Serializable;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class FeatureTest {

    private static final JsonMapper JSON_MAPPER = new JsonMapper();

    @Test
    void deserialization() {
        String json = """
                {
                  "id": "ID_001",
                  "type": "Feature",
                  "geometry": {"type": "Polygon", "coordinates": [[[11.539417624693925, 48.17613313877797], [11.538077298468238, 48.168150074081154], [11.561556116500725, 48.1685970352552], [11.558505718881861, 48.1759482169781], [11.539417624693925, 48.17613313877797]]]},
                  "properties": {"name": "Olympic Park", "size": 85}
                }""";
        Feature object = JSON_MAPPER.readValue(json, Feature.class);
        assertThat(object).isNotNull()
                .satisfies(feature -> assertThat(feature.getType()).isEqualTo(FEATURE))
                .satisfies(feature -> assertThat(feature.isValid()).isTrue()).satisfies(feature -> assertThat(feature.isValid()).isTrue())
                .satisfies(feature -> assertThat(feature.getId()).isEqualTo("ID_001"))
                .satisfies(feature -> assertThat(feature.getGeometry()).extracting(GeoJson::getType).isEqualTo(POLYGON))
                .satisfies(feature -> assertThat(feature.getProperties()).contains(entry("name", "Olympic Park")))
                .satisfies(feature -> assertThat(feature.getProperties()).contains(entry("size", 85)));
    }

    @Test
    void deserialization_withoutId() {
        String json = """
                {
                  "type": "Feature",
                  "geometry": {"type": "Polygon", "coordinates": [[[11.539417624693925, 48.17613313877797], [11.538077298468238, 48.168150074081154], [11.561556116500725, 48.1685970352552], [11.558505718881861, 48.1759482169781], [11.539417624693925, 48.17613313877797]]]},
                  "properties": {"name": "Olympic Park", "size": 85}
                }""";
        Feature object = JSON_MAPPER.readValue(json, Feature.class);
        assertThat(object).isNotNull()
                .satisfies(feature -> assertThat(feature.getType()).isEqualTo(FEATURE))
                .satisfies(feature -> assertThat(feature.getId()).isNullOrEmpty())
                .satisfies(feature -> assertThat(feature.isValid()).isTrue())
                .satisfies(feature -> assertThat(feature.getGeometry()).extracting(GeoJson::getType).isEqualTo(POLYGON))
                .satisfies(feature -> assertThat(feature.getProperties()).contains(entry("name", "Olympic Park")))
                .satisfies(feature -> assertThat(feature.getProperties()).contains(entry("size", 85)));
    }

    @Test
    void deserialization_withNullGeometry() {
        String json = """
                {
                  "type": "Feature",
                  "id": "unlocated",
                  "geometry": null,
                  "properties": {"name": "Unlocated"}
                }""";

        Feature feature = JSON_MAPPER.readValue(json, Feature.class);

        assertThat(feature.getGeometry()).isNull();
        assertThat(feature.isValid()).isTrue();
    }

    @Test
    void deserialization_withNullPropertyValue_shouldValidateAndRoundTrip() {
        String json = """
                {
                  "type": "Feature",
                  "id": "test",
                  "geometry": null,
                  "properties": {"note": null}
                }""";

        Feature feature = JSON_MAPPER.readValue(json, Feature.class);

        assertThat(feature.isValid()).isTrue();
        assertThat(feature.getProperties()).containsKey("note").contains(entry("note", null));
        assertThat(feature.getPropertyIfExists("note")).isEmpty();
        assertThat(JSON_MAPPER.readTree(JSON_MAPPER.writeValueAsString(feature))).isEqualTo(JSON_MAPPER.readTree(json));
    }

    @Test
    @SuppressWarnings("java:S5778")
        // Suppress Sonar warning about multiple function calls
    void factory_withNullPropertyValue_shouldPreserveImmutableProperties() {
        Map<String, Serializable> properties = new HashMap<>();
        properties.put("note", null);

        Feature feature = Feature.of("id", null, properties);

        assertThat(feature.getProperties()).contains(entry("note", null));
        assertThatThrownBy(() -> feature.getProperties().put("other", "value"))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void numericId_shouldPreserveJsonNumberAndExposeTypedValue() {
        String json = """
                {
                  "type": "Feature",
                  "id": 42,
                  "geometry": null,
                  "properties": {}
                }""";

        GeoJson deserialized = JSON_MAPPER.readValue(json, GeoJson.class);
        assertThat(deserialized).isInstanceOf(Feature.class);
        Feature feature = (Feature) deserialized;

        assertThat(feature.getId()).isEqualTo("42");
        assertThat(feature.getIdValue()).isEqualTo(42);
        assertThat(feature.isValid()).isTrue();

        String serializedJson = JSON_MAPPER.writeValueAsString(feature);
        assertThat(serializedJson.indexOf("\"id\"")).isEqualTo(serializedJson.lastIndexOf("\"id\""));
        JsonNode serialized = JSON_MAPPER.readTree(serializedJson);
        assertThat(serialized.get("id").isNumber()).isTrue();
        assertThat(serialized.get("id").asInt()).isEqualTo(42);
    }

    @Test
    void numericId_factoryShouldAcceptNumbers() {
        Feature feature = Feature.of(42, null, Map.of());

        assertThat(feature.getId()).isEqualTo("42");
        assertThat(feature.getIdValue()).isEqualTo(42);
    }

    @Test
    void invalidId_shouldFailValidation() {
        Feature feature = new Feature(FEATURE, Boolean.TRUE, null, Map.of());

        assertThat(feature.validate().getErrors())
                .extracting(ValidationError::getKey)
                .contains("id.invalid");
        assertThatThrownBy(() -> Feature.of((Serializable) Boolean.TRUE, null, Map.of()))
                .isInstanceOf(GeoJsonValidationException.class);
    }

    @Test
    void checkFeatureProperties_shouldSatisfyAsExpected() {
        Feature feature = Feature.of("a9fa1f6a-b1b2-4030-b02f-b3d451558656", Point.of(45.0, 45.0), Map.of("name", "Park"));
        assertThat(feature).isNotNull()
                .satisfies(obj -> assertThat(obj.getType()).isEqualTo(FEATURE))
                .satisfies(obj -> assertThat(obj.getId()).isEqualTo("a9fa1f6a-b1b2-4030-b02f-b3d451558656"))
                .satisfies(obj -> assertThat(obj.getProperties()).containsExactly(entry("name", "Park")))
                .satisfies(obj -> assertThat(obj.getProperty("name")).isEqualTo("Park"))
                .satisfies(obj -> assertThat(obj.getProperty("size")).isNull())
                .satisfies(obj -> assertThat(obj.getPropertyIfExists("name")).hasValue("Park"))
                .satisfies(obj -> assertThat(obj.getPropertyIfExists("size")).isEmpty())
                .satisfies(obj -> assertThat(obj.getGeometry()).isEqualTo(Point.of(45.0, 45.0)))
                .satisfies(obj -> assertThat(obj.isValid()).isTrue());
    }

    @Test
    void toString_shouldProvideFormatedStringWithAllArguments() {
        Feature feature = Feature.of("a9fa1f6a-b1b2-4030-b02f-b3d451558656", Point.of(45.0, 45.0), Map.of("name", "Park"));
        assertThat(feature).isNotNull()
                .hasToString(
                        "Feature{type='Feature', id='a9fa1f6a-b1b2-4030-b02f-b3d451558656', geometry=Point{type='Point', coordinates=[45.0, 45.0]}, properties={name=Park}}");
    }

    @Test
    void equals_shouldConsiderEqualityBasedOnData() {
        Feature location1Variant1 = Feature.of("a9fa1f6a-b1b2-4030-b02f-b3d451558656", Point.of(45.0, 45.0), Map.of("name", "Park"));
        Feature location1Variant2 = Feature.of("a9fa1f6a-b1b2-4030-b02f-b3d451558656", Point.of(45.0, 45.0), Map.of("name", "Park"));

        Feature location2Variant1 = Feature.of("1e4b1fa0-b3f6-48cd-a9d5-78ffa9e5ac42", Point.of(95.0, 10.0), Map.of("name", "Temple"));
        Feature location2Variant2 = Feature.of("1e4b1fa0-b3f6-48cd-a9d5-78ffa9e5ac42", Point.of(95.0, 10.0), Map.of("name", "Temple"));

        assertThat(location1Variant1).isEqualTo(location1Variant2);
        assertThat(location2Variant1).isEqualTo(location2Variant2);

        assertThat(location1Variant1).isNotEqualTo(location2Variant1);
        assertThat(location1Variant2).isNotEqualTo(location2Variant2);
    }

    @Test
    void hashCode_shouldConsiderHashCodeBasedOnData() {
        Feature location1Variant1 = Feature.of("a9fa1f6a-b1b2-4030-b02f-b3d451558656", Point.of(45.0, 45.0), Map.of("name", "Park"));
        Feature location1Variant2 = Feature.of("a9fa1f6a-b1b2-4030-b02f-b3d451558656", Point.of(45.0, 45.0), Map.of("name", "Park"));

        Feature location2Variant1 = Feature.of("1e4b1fa0-b3f6-48cd-a9d5-78ffa9e5ac42", Point.of(95.0, 10.0), Map.of("name", "Temple"));
        Feature location2Variant2 = Feature.of("1e4b1fa0-b3f6-48cd-a9d5-78ffa9e5ac42", Point.of(95.0, 10.0), Map.of("name", "Temple"));

        assertThat(location1Variant1).hasSameHashCodeAs(location1Variant2);
        assertThat(location2Variant1).hasSameHashCodeAs(location2Variant2);

    }

    @Test
    void equalsAndHashCode_shouldSupportNullGeometry() {
        Feature feature = Feature.of("unlocated", null, Map.of("name", "Unlocated"));
        Feature equalFeature = Feature.of("unlocated", null, Map.of("name", "Unlocated"));

        assertThat(feature).isEqualTo(equalFeature).hasSameHashCodeAs(equalFeature);
        assertThat(Set.of(feature)).contains(equalFeature);
        assertThat(feature).isNotEqualTo(Feature.of("different-id", null, Map.of("name", "Unlocated")));
    }

    @Test
    void verifyJavaSerializationAndDeserialization() throws Exception {
        Feature originalFeature = Feature.of(
                "test-id-123",
                Point.of(45.0, 45.0),
                Map.of("name", "Test Location", "type", "Park")
        );

        // Serialize to byte array
        byte[] serialized;
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream();
                ObjectOutputStream oos = new ObjectOutputStream(baos)) {
            oos.writeObject(originalFeature);
            serialized = baos.toByteArray();
        }

        // Deserialize from byte array
        Feature deserializedFeature;
        try (ByteArrayInputStream bais = new ByteArrayInputStream(serialized);
                ObjectInputStream ois = new ObjectInputStream(bais)) {
            deserializedFeature = (Feature) ois.readObject();
        }

        // Verify the deserialized object equals the original
        assertThat(deserializedFeature)
                .isNotNull()
                .isEqualTo(originalFeature);
        assertThat(deserializedFeature.getId()).isEqualTo(originalFeature.getId());
        assertThat(deserializedFeature.getGeometry()).isEqualTo(originalFeature.getGeometry());
        assertThat(deserializedFeature.getProperties()).isEqualTo(originalFeature.getProperties());
    }

    @Test
    void verifyJsonSerializationAndDeserialization() {
        Feature originalFeature = Feature.of(
                "test-id-456",
                Point.of(180.0, 90.0),
                Map.of("name", "JSON Test", "category", "Monument")
        );

        // Serialize to JSON string
        String jsonString = JSON_MAPPER.writeValueAsString(originalFeature);

        // Verify JSON string matches expected format
        String expectedJson = """
                {
                  "type": "Feature",
                  "id": "test-id-456",
                  "geometry": {
                    "type": "Point",
                    "coordinates": [180.0, 90.0]
                  },
                  "properties": {
                    "name": "JSON Test",
                    "category": "Monument"
                  }
                }""";

        // Compare JSON strings by parsing them to remove formatting differences
        assertThat(JSON_MAPPER.readTree(jsonString))
                .isEqualTo(JSON_MAPPER.readTree(expectedJson));

        // Deserialize from JSON string
        Feature deserializedFeature = JSON_MAPPER.readValue(jsonString, Feature.class);

        // Verify the deserialized object equals the original
        assertThat(deserializedFeature).isNotNull().isEqualTo(originalFeature);
        assertThat(deserializedFeature.getId()).isEqualTo(originalFeature.getId());
        assertThat(deserializedFeature.getGeometry()).isEqualTo(originalFeature.getGeometry());
        assertThat(deserializedFeature.getProperties()).isEqualTo(originalFeature.getProperties());
    }

    @Test
    void verifyJsonSerialization_VerifyJsonStructure() {
        Feature feature = Feature.of(
                "test-id-789",
                Point.of(35.0, -75.0),
                Map.of("name", "Structure Test", "visited", true)
        );

        // Serialize to JSON string
        String jsonString = JSON_MAPPER.writeValueAsString(feature);

        // Verify JSON structure using JsonNode
        JsonNode jsonNode = JSON_MAPPER.readTree(jsonString);

        assertThat(jsonNode.get("type").asString()).isEqualTo("Feature");
        assertThat(jsonNode.get("id").asString()).isEqualTo("test-id-789");

        JsonNode geometryNode = jsonNode.get("geometry");
        assertThat(geometryNode.get("type").asString()).isEqualTo("Point");
        assertThat(geometryNode.get("coordinates").get(0).asDouble()).isEqualTo(35.0);
        assertThat(geometryNode.get("coordinates").get(1).asDouble()).isEqualTo(-75.0);

        JsonNode propertiesNode = jsonNode.get("properties");
        assertThat(propertiesNode.get("name").asString()).isEqualTo("Structure Test");
        assertThat(propertiesNode.get("visited").asBoolean()).isTrue();
    }

    @Test
    void verifyNonExistsPropertyHandledGracefully() {
        Feature feature = new Feature(FEATURE, "test-id", Point.of(0.0, 0.0), null);

        assertThat(feature.getProperties()).isNotNull().isEmpty();

        assertThat(feature.getProperty("non-existent")).isNull();
        assertThat(feature.getPropertyIfExists("non-existent")).isEmpty();
    }

    @Test
    void verifyValidationWithNullGeometry() {
        Feature feature = new Feature(FEATURE, "test-id", null, Map.of());

        ValidationResult result = feature.validate();

        assertThat(result.hasErrors()).isFalse();
    }

    @Test
    void verifyValidationWithInvalidType() {
        Feature feature = new Feature("InvalidType", "test-id", Point.of(0.0, 0.0), Map.of());

        ValidationResult result = feature.validate();

        assertThat(result.hasErrors()).isTrue();
        assertThat(result.getErrors())
                .extracting(ValidationError::getField)
                .contains("type");
    }

    @Test
    void verifyPropertyRetrieval() {
        Map<String, Serializable> props = Map.of(
                "stringProp", "value",
                "intProp", 42,
                "boolProp", true
        );

        Feature feature = Feature.of("test-id", Point.of(0.0, 0.0), props);

        assertThat(feature.getProperty("stringProp")).isEqualTo("value");
        assertThat(feature.getProperty("intProp")).isEqualTo(42);
        assertThat(feature.getProperty("boolProp")).asString().isEqualTo("true");
        assertThat(feature.getProperty("nonExistent")).isNull();

        assertThat(feature.getPropertyIfExists("stringProp")).hasValue("value");
        assertThat(feature.getPropertyIfExists("nonExistent")).isEmpty();
    }

    @Test
    void verifyFactoryMethodValidation() {
        var point = new Point("Point", null);
        assertThatThrownBy(() -> Feature.of("test-id", point, null))
                .isInstanceOf(GeoJsonValidationException.class).hasMessageContaining("GeoJson Invalid");
    }

    @Test
    void verifyFactoryMethodAllowsNullGeometry() {
        Feature feature = Feature.of("test-id", null, null);

        assertThat(feature.getGeometry()).isNull();
        assertThat(feature.isValid()).isTrue();
    }

    @Test
    void verifyDefaultConstructor() {
        Feature feature = new Feature();

        assertThat(feature.getType()).isEqualTo(FEATURE);
        assertThat(feature.getId()).isNull();
        assertThat(feature.getGeometry()).isNull();
        assertThat(feature.getProperties()).isEmpty();

        ValidationResult result = feature.validate();
        assertThat(result.hasErrors()).isFalse();
    }

    @Test
    void verifyImmutabilityOfProperties() {
        Map<String, Serializable> mutableProps = new HashMap<>();
        mutableProps.put("key", "value");

        Feature feature = Feature.of("test-id", Point.of(0.0, 0.0), mutableProps);

        Map<String, Serializable> properties = feature.getProperties();
        assertThatThrownBy(() -> properties.put("newKey", "newValue"))
                .isInstanceOf(UnsupportedOperationException.class);

        // Original map should be unaffected by the feature creation
        mutableProps.put("anotherKey", "anotherValue");
        assertThat(properties).doesNotContainKey("anotherKey");
    }
}
