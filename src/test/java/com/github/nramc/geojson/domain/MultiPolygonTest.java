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

import static com.github.nramc.geojson.constant.GeoJsonType.MULTI_POLYGON;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.github.nramc.geojson.validator.GeoJsonValidationException;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import tools.jackson.databind.json.JsonMapper;


class MultiPolygonTest {
    private static final JsonMapper JSON_MAPPER = new JsonMapper();
    private static final String POLYGON_WITHOUT_HOLES_JSON = """
            { "type": "MultiPolygon", "coordinates": [ [ [ [100.0, 0.0], [101.0, 0.0], [101.0, 1.0], [100.0, 1.0], [100.0, 0.0] ] ] ] }""";
    private static final String POLYGON_WITH_HOLES_JSON = """
            { "type": "MultiPolygon", "coordinates": [ [
                [ [100.0, 0.0], [101.0, 0.0], [101.0, 1.0], [100.0, 1.0], [100.0, 0.0] ],
                [ [100.8, 0.8], [100.8, 0.2], [100.2, 0.2], [100.2, 0.8], [100.8, 0.8] ]
            ] ] }""";
    private static final List<Position> EXTERIOR_RING = List.of(
            Position.of(100, 0), Position.of(101, 0), Position.of(101, 1), Position.of(100, 1), Position.of(100, 0)
    );
    private static final List<Position> INTERIOR_RING = List.of(
            Position.of(100.8, 0.8), Position.of(100.8, 0.2), Position.of(100.2, 0.2), Position.of(100.2, 0.8), Position.of(100.8, 0.8)
    );

    @Test
    void deserialization_withValidSingleExterior_shouldCreateValidObject() {
        MultiPolygon multiPolygon = JSON_MAPPER.readValue(POLYGON_WITHOUT_HOLES_JSON, MultiPolygon.class);

        assertThat(multiPolygon).isNotNull()
                .satisfies(obj -> assertThat(obj.getType()).isEqualTo(MULTI_POLYGON))
                .satisfies(obj -> assertThat(obj.isValid()).isTrue())
                .extracting(MultiPolygon::getCoordinates).isNotNull().extracting(List::getFirst).isNotNull()
                .satisfies(coordinates -> assertThat(coordinates.getCoordinates()).isNotEmpty().containsExactly(EXTERIOR_RING))
                .satisfies(coordinates -> assertThat(coordinates.getExterior()).isNotEmpty().containsAll(EXTERIOR_RING))
                .satisfies(coordinates -> assertThat(coordinates.getHoles()).isNullOrEmpty());
    }

    @Test
    void deserialization_withValidExterior_shouldCreateValidObject() {
        MultiPolygon multiPolygon = JSON_MAPPER.readValue(POLYGON_WITH_HOLES_JSON, MultiPolygon.class);

        assertThat(multiPolygon).isNotNull()
                .satisfies(obj -> assertThat(obj.getType()).isEqualTo(MULTI_POLYGON))
                .satisfies(obj -> assertThat(obj.isValid()).isTrue())
                .extracting(MultiPolygon::getCoordinates).isNotNull().extracting(List::getFirst).isNotNull()
                .satisfies(coordinates -> assertThat(coordinates.getCoordinates()).isNotEmpty().containsExactly(EXTERIOR_RING, INTERIOR_RING))
                .satisfies(coordinates -> assertThat(coordinates.getExterior()).isNotEmpty().containsAll(EXTERIOR_RING))
                .satisfies(coordinates -> assertThat(coordinates.getHoles()).isNotEmpty().containsExactly(INTERIOR_RING));
    }

    @Test
    void factory_shouldNormalizePolygonWinding() {
        List<Position> clockwiseExterior = List.of(
                Position.of(100, 0), Position.of(100, 1), Position.of(101, 1), Position.of(101, 0), Position.of(100, 0));
        List<Position> counterclockwiseHole = List.of(
                Position.of(100.8, 0.8), Position.of(100.2, 0.8), Position.of(100.2, 0.2),
                Position.of(100.8, 0.2), Position.of(100.8, 0.8));
        PolygonCoordinates coordinates = new PolygonCoordinates(clockwiseExterior, List.of(counterclockwiseHole));

        MultiPolygon multiPolygon = MultiPolygon.of(List.of(coordinates));

        assertThat(multiPolygon.getCoordinates().getFirst().getExterior()).containsExactlyElementsOf(EXTERIOR_RING);
        assertThat(multiPolygon.getCoordinates().getFirst().getHoles()).containsExactly(INTERIOR_RING);
        assertThat(JSON_MAPPER.readTree(JSON_MAPPER.writeValueAsString(multiPolygon)))
                .isEqualTo(JSON_MAPPER.readTree(POLYGON_WITH_HOLES_JSON));
    }

    @Test
    void deserialization_shouldAcceptOppositeExteriorWinding() {
        String clockwiseExterior = """
                { "type": "MultiPolygon", "coordinates": [
                    [ [ [100.0, 0.0], [100.0, 1.0], [101.0, 1.0], [101.0, 0.0], [100.0, 0.0] ] ]
                ] }""";

        MultiPolygon multiPolygon = JSON_MAPPER.readValue(clockwiseExterior, MultiPolygon.class);

        assertThat(multiPolygon.isValid()).isTrue();
        assertThat(multiPolygon.getCoordinates().getFirst().getExterior()).containsExactly(
                Position.of(100, 0), Position.of(100, 1), Position.of(101, 1), Position.of(101, 0), Position.of(100, 0));
    }

    @Test
    void deserialization_withValidExterior_andWithBaseTypeGeometry_shouldCreateValidObject() {
        Geometry geometry = JSON_MAPPER.readValue(POLYGON_WITH_HOLES_JSON, Geometry.class);

        assertThat(geometry).isNotNull()
                .satisfies(obj -> assertThat(obj.getType()).isEqualTo(MULTI_POLYGON))
                .satisfies(obj -> assertThat(obj.isValid()).isTrue());
    }

    @Test
    void deserialization_withValidExterior_andWithBaseTypeGeoJson_shouldCreateValidObject() {
        GeoJson geoJson = JSON_MAPPER.readValue(POLYGON_WITH_HOLES_JSON, GeoJson.class);

        assertThat(geoJson).isNotNull()
                .satisfies(obj -> assertThat(obj.getType()).isEqualTo(MULTI_POLYGON))
                .satisfies(obj -> assertThat(obj.isValid()).isTrue());
    }

    @ParameterizedTest
    @CsvSource(quoteCharacter = '"', delimiter = ';', textBlock = """
            # Error Key                         GeoJson
            coordinates.invalid.min.length;     { "type": "MultiPolygon", "coordinates": null }
            coordinates.invalid.min.length;     { "type": "MultiPolygon", "coordinates": [] }
            coordinates.exterior.ring.empty;    { "type": "MultiPolygon", "coordinates": [[[]]] }
            coordinates.ring.length.invalid;    { "type": "MultiPolygon", "coordinates": [ [ [ [100.0, 0.0], [101.0, 0.0], [100.0, 0.0] ] ] ] }
            coordinates.ring.circle.invalid;    { "type": "MultiPolygon", "coordinates": [ [ [ [100.0, 0.0], [101.0, 0.0], [101.0, 1.0], [100.0, 1.0], [180.0, 0.0] ] ] ] }
            coordinates.ring.length.invalid;    { "type": "MultiPolygon", "coordinates": [ [ [ [100.0, 0.0], [101.0, 0.0], [101.0, 1.0], [100.0, 1.0], [100.0, 0.0] ], [ [100.8, 0.8], [100.8, 0.2], [100.8, 0.8] ] ] ] }
            coordinates.ring.circle.invalid;    { "type": "MultiPolygon", "coordinates": [ [ [ [100.0, 0.0], [101.0, 0.0], [101.0, 1.0], [100.0, 1.0], [100.0, 0.0] ], [ [100.8, 0.8], [100.8, 0.2], [100.2, 0.2], [100.2, 0.8], [180.8, 0.8] ] ] ] }
            coordinates.longitude.invalid;      { "type": "MultiPolygon", "coordinates": [ [ [ [100.0, 0.0], [190.0, 0.0], [101.0, 1.0], [100.0, 1.0], [100.0, 0.0] ] ] ] }
            coordinates.latitude.invalid;       { "type": "MultiPolygon", "coordinates": [ [ [ [100.0, 0.0], [101.0, 95.0], [101.0, 1.0], [100.0, 1.0], [100.0, 0.0] ] ] ] }
            """)
    void deserialization_withInvalidJson_shouldCreateObjectWithInvalidState(String expectedErrorKey, String json) {
        assertThat(JSON_MAPPER.readValue(json, MultiPolygon.class)).isNotNull()
                .satisfies(obj -> assertThat(obj.isValid()).isFalse())
                .satisfies(obj -> assertThat(obj.validate()).isNotNull()
                                .satisfies(validationResult -> assertThat(validationResult.getErrors()).isNotEmpty()
                                                .anySatisfy(error -> assertThat(error.getKey()).isEqualTo(expectedErrorKey))
                                )
                );
    }

    static Stream<Arguments> eagerValidation_whenPositionsAsList() {
        return Stream.of(
                Arguments.of("coordinates", "coordinates.invalid.min.length", List.of()),
                Arguments.of("coordinates", "coordinates.ring.length.invalid", List.of(
                        new PolygonCoordinates(List.of(List.of(Position.of(100.0, 0.0), Position.of(101.0, 0.0), Position.of(101.0, 1.0))))
                )),
                Arguments.of("coordinates", "coordinates.ring.circle.invalid", List.of(
                        new PolygonCoordinates(List.of(List.of(Position.of(100.0, 0.0), Position.of(101.0, 0.0), Position.of(101.0, 1.0), Position.of(100.0, 1.0), Position.of(180.0, 0.0))))
                )),
                Arguments.of("coordinates", "coordinates.ring.length.invalid", List.of(
                        new PolygonCoordinates(List.of(List.of(Position.of(100.0, 0.0), Position.of(101.0, 0.0), Position.of(101.0, 1.0), Position.of(100.0, 1.0), Position.of(100.0, 0.0)),
                                List.of(Position.of(100.8, 0.8), Position.of(100.8, 0.2), Position.of(100.8, 0.8))))
                )),
                Arguments.of("coordinates", "coordinates.ring.circle.invalid", List.of(
                        new PolygonCoordinates(List.of(List.of(Position.of(100.0, 0.0), Position.of(101.0, 0.0), Position.of(101.0, 1.0), Position.of(100.0, 1.0), Position.of(100.0, 0.0)),
                                List.of(Position.of(100.8, 0.8), Position.of(100.8, 0.2), Position.of(100.2, 0.2), Position.of(100.2, 0.8), Position.of(120.8, 0.8))))
                ))
        );
    }

    @ParameterizedTest
    @MethodSource("eagerValidation_whenPositionsAsList")
    final void eagerValidation_withList_whenValidationFails_shouldProvideExpectedError(String errorField, String errorKey, List<PolygonCoordinates> coordinates) {

        GeoJsonValidationException validationException = assertThrows(GeoJsonValidationException.class, () -> MultiPolygon.of(coordinates));

        assertThat(validationException).isNotNull().satisfies(validationResult ->
                assertThat(validationResult.getErrors()).isNotEmpty().anySatisfy(error ->
                        assertThat(error).satisfies(e -> assertThat(e.getField()).isEqualTo(errorField))
                                .satisfies(e -> assertThat(e.getKey()).isEqualTo(errorKey))
                )
        );
    }

    static Stream<Arguments> eagerValidation_whenPositionsAsVararg() {
        return Stream.of(
                Arguments.of("coordinates", "coordinates.invalid.min.length", new PolygonCoordinates[]{}),
                Arguments.of("coordinates", "coordinates.ring.length.invalid", new PolygonCoordinates[]{
                        new PolygonCoordinates(List.of(List.of(Position.of(100.0, 0.0), Position.of(101.0, 0.0), Position.of(101.0, 1.0))))
                }),
                Arguments.of("coordinates", "coordinates.ring.circle.invalid", new PolygonCoordinates[]{
                        new PolygonCoordinates(List.of(List.of(Position.of(100.0, 0.0), Position.of(101.0, 0.0), Position.of(101.0, 1.0), Position.of(100.0, 1.0), Position.of(180.0, 0.0))))
                }),
                Arguments.of("coordinates", "coordinates.ring.length.invalid", new PolygonCoordinates[]{
                        new PolygonCoordinates(List.of(
                                List.of(Position.of(100.0, 0.0), Position.of(101.0, 0.0), Position.of(101.0, 1.0), Position.of(100.0, 1.0), Position.of(100.0, 0.0)),
                                List.of(Position.of(100.8, 0.8), Position.of(100.8, 0.2), Position.of(100.8, 0.8))
                        ))
                }),
                Arguments.of("coordinates", "coordinates.ring.circle.invalid", new PolygonCoordinates[]{
                        new PolygonCoordinates(List.of(
                                List.of(Position.of(100.0, 0.0), Position.of(101.0, 0.0), Position.of(101.0, 1.0), Position.of(100.0, 1.0), Position.of(100.0, 0.0)),
                                List.of(Position.of(100.8, 0.8), Position.of(100.8, 0.2), Position.of(100.2, 0.2), Position.of(100.2, 0.8), Position.of(120.8, 0.8))
                        ))
                })
        );
    }

    @SafeVarargs
    @ParameterizedTest
    @MethodSource("eagerValidation_whenPositionsAsVararg")
    final void eagerValidation_withVarArg_whenValidationFails_shouldProvideExpectedError(String errorField, String errorKey, PolygonCoordinates... coordinates) {

        GeoJsonValidationException validationException = assertThrows(GeoJsonValidationException.class, () -> MultiPolygon.of(coordinates));

        assertThat(validationException).isNotNull().satisfies(validationResult ->
                assertThat(validationResult.getErrors()).isNotEmpty().anySatisfy(error ->
                        assertThat(error).satisfies(e -> assertThat(e.getField()).isEqualTo(errorField))
                                .satisfies(e -> assertThat(e.getKey()).isEqualTo(errorKey))
                )
        );
    }

    @Test
    void serialization_withExterior_shouldCreateValidGeoJson() {
        MultiPolygon multiPolygon = MultiPolygon.of(PolygonCoordinates.of(EXTERIOR_RING));
        String jsonContent = JSON_MAPPER.writeValueAsString(multiPolygon);
        assertThat(jsonContent).isEqualToIgnoringWhitespace(POLYGON_WITHOUT_HOLES_JSON);
    }

    @Test
    void serialization_withExteriorAndHoles_shouldCreateValidGeoJson() {
        MultiPolygon multiPolygon = MultiPolygon.of(PolygonCoordinates.of(EXTERIOR_RING, INTERIOR_RING));
        String jsonContent = JSON_MAPPER.writeValueAsString(multiPolygon);
        assertThat(jsonContent).isEqualToIgnoringWhitespace(POLYGON_WITH_HOLES_JSON);
    }

    @Test
    void serialization_withExteriorAndHoles_andWithBaseTypeGeometry_shouldCreateValidGeoJson() {
        Geometry geometry = MultiPolygon.of(PolygonCoordinates.of(EXTERIOR_RING, INTERIOR_RING));
        String jsonContent = JSON_MAPPER.writeValueAsString(geometry);
        assertThat(jsonContent).isEqualToIgnoringWhitespace(POLYGON_WITH_HOLES_JSON);
    }

    @Test
    void serialization_withExteriorAndHoles_andWithBaseTypeGroJson_shouldCreateValidGeoJson() {
        GeoJson geoJson = MultiPolygon.of(PolygonCoordinates.of(EXTERIOR_RING, INTERIOR_RING));
        String jsonContent = JSON_MAPPER.writeValueAsString(geoJson);
        assertThat(jsonContent).isEqualToIgnoringWhitespace(POLYGON_WITH_HOLES_JSON);
    }

    @Test
    void toString_shouldProvideFormatedStringWithAllArguments() {
        List<Position> exteriorRing = List.of(
                Position.of(100, 0),
                Position.of(101, 0),
                Position.of(101, 1),
                Position.of(100, 1),
                Position.of(100, 0)
        );
        List<Position> hole = List.of(
                Position.of(100.8, 0.8),
                Position.of(100.8, 0.2),
                Position.of(100.2, 0.2),
                Position.of(100.2, 0.8),
                Position.of(100.8, 0.8)
        );

        MultiPolygon multiPolygon = MultiPolygon.of(PolygonCoordinates.of(exteriorRing, hole));
        assertThat(multiPolygon).hasToString("MultiPolygon{type='MultiPolygon', coordinates=[[[[100.0, 0.0], [101.0, 0.0], [101.0, 1.0], [100.0, 1.0], [100.0, 0.0]], [[100.8, 0.8], [100.8, 0.2], [100.2, 0.2], [100.2, 0.8], [100.8, 0.8]]]]}");
    }

    @Test
    void equals_shouldConsiderEqualityBasedOnData() {
        List<Position> exteriorRing = List.of(
                Position.of(100, 0),
                Position.of(101, 0),
                Position.of(101, 1),
                Position.of(100, 1),
                Position.of(100, 0)
        );
        List<Position> hole = List.of(
                Position.of(100.8, 0.8),
                Position.of(100.8, 0.2),
                Position.of(100.2, 0.2),
                Position.of(100.2, 0.8),
                Position.of(100.8, 0.8)
        );

        MultiPolygon location1Variant1 = MultiPolygon.of(PolygonCoordinates.of(exteriorRing, hole));
        MultiPolygon location1Variant2 = MultiPolygon.of(PolygonCoordinates.of(exteriorRing, hole));

        MultiPolygon location2Variant1 = MultiPolygon.of(PolygonCoordinates.of(hole, exteriorRing));
        MultiPolygon location2Variant2 = MultiPolygon.of(PolygonCoordinates.of(hole, exteriorRing));

        assertThat(location1Variant1).isEqualTo(location1Variant2);
        assertThat(location2Variant1).isEqualTo(location2Variant2);

        assertThat(location1Variant1).isNotEqualTo(location2Variant1);
        assertThat(location1Variant2).isNotEqualTo(location2Variant2);
    }

    @Test
    void hashCode_shouldConsiderHashCodeBasedOnData() {
        List<Position> exteriorRing = List.of(
                Position.of(100, 0),
                Position.of(101, 0),
                Position.of(101, 1),
                Position.of(100, 1),
                Position.of(100, 0)
        );
        List<Position> hole = List.of(
                Position.of(100.8, 0.8),
                Position.of(100.8, 0.2),
                Position.of(100.2, 0.2),
                Position.of(100.2, 0.8),
                Position.of(100.8, 0.8)
        );

        MultiPolygon location1Variant1 = MultiPolygon.of(PolygonCoordinates.of(exteriorRing, hole));
        MultiPolygon location1Variant2 = MultiPolygon.of(PolygonCoordinates.of(exteriorRing, hole));

        MultiPolygon location2Variant1 = MultiPolygon.of(PolygonCoordinates.of(hole, exteriorRing));
        MultiPolygon location2Variant2 = MultiPolygon.of(PolygonCoordinates.of(hole, exteriorRing));

        assertThat(location1Variant1).hasSameHashCodeAs(location1Variant2);
        assertThat(location2Variant1).hasSameHashCodeAs(location2Variant2);
    }

}
