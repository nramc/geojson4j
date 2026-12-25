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
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.github.nramc.geojson.validator.GeoJsonValidationException;
import com.github.nramc.geojson.validator.ValidationError;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class BoundingBoxTest {
    private static final JsonMapper JSON_MAPPER = new JsonMapper();

    @Test
    void roundTrip_shouldPreserveBboxForAllGeoJsonTypes() {
        List<String> geoJsonValues = List.of(
                """
                        {"type":"Point","coordinates":[179.0,0.0],"bbox":[177.0,-20.0,-178.0,-16.0]}""",
                """
                        {"type":"Point","coordinates":[1.0,2.0,3.0],"bbox":[0.0,1.0,2.0,4.0,5.0,6.0]}""",
                """
                        {"type":"MultiPoint","coordinates":[[1.0,2.0],[3.0,4.0]],"bbox":[1.0,2.0,3.0,4.0]}""",
                """
                        {"type":"LineString","coordinates":[[1.0,2.0],[3.0,4.0]],"bbox":[1.0,2.0,3.0,4.0]}""",
                """
                        {"type":"MultiLineString","coordinates":[[[1.0,2.0],[3.0,4.0]]],"bbox":[1.0,2.0,3.0,4.0]}""",
                """
                        {"type":"Polygon","coordinates":[[[0.0,0.0],[0.0,1.0],[1.0,1.0],[0.0,0.0]]],"bbox":[0.0,0.0,1.0,1.0]}""",
                """
                        {"type":"MultiPolygon","coordinates":[[[[0.0,0.0],[0.0,1.0],[1.0,1.0],[0.0,0.0]]]],"bbox":[0.0,0.0,1.0,1.0]}""",
                """
                        {"type":"GeometryCollection","geometries":[{"type":"Point","coordinates":[1.0,2.0]}],"bbox":[1.0,2.0,1.0,2.0]}""",
                """
                        {"type":"Feature","id":null,"geometry":null,"properties":{},"bbox":[1.0,2.0,1.0,2.0]}""",
                """
                        {"type":"FeatureCollection","features":[{"type":"Feature","id":null,"geometry":null,"properties":{}}],"bbox":[1.0,2.0,1.0,2.0]}"""
        );

        geoJsonValues.forEach(json -> {
            GeoJson object = JSON_MAPPER.readValue(json, GeoJson.class);

            assertThat(object.getBbox()).isNotNull();
            assertThat(object.isValid()).isTrue();
            assertThat(JSON_MAPPER.readTree(JSON_MAPPER.writeValueAsString(object)))
                    .isEqualTo(JSON_MAPPER.readTree(json));
        });
    }

    @Test
    void roundTrip_shouldPreserveBboxForGeometryBaseType() {
        String json = """
                {"type":"Point","coordinates":[179.0,0.0],"bbox":[177.0,-20.0,-178.0,-16.0]}""";
        Geometry geometry = JSON_MAPPER.readValue(json, Geometry.class);

        assertThat(geometry.getBbox().getCoordinates()).containsExactly(177.0, -20.0, -178.0, -16.0);
        assertThat(JSON_MAPPER.readTree(JSON_MAPPER.writeValueAsString(geometry)))
                .isEqualTo(JSON_MAPPER.readTree(json));
    }

    @Test
    void boundingBox_shouldSerializeAsAnArrayAndRoundTripDirectly() {
        BoundingBox bbox = BoundingBox.of(List.of(177.0, -20.0, -178.0, -16.0));

        assertThat(JSON_MAPPER.writeValueAsString(bbox)).isEqualTo("[177.0,-20.0,-178.0,-16.0]");
        assertThat(JSON_MAPPER.readValue("[177.0,-20.0,-178.0,-16.0]", BoundingBox.class)).isEqualTo(bbox);
    }

    @Test
    void factories_shouldAcceptBboxAcrossAllGeoJsonTypes() {
        BoundingBox bbox = BoundingBox.of(List.of(0.0, 0.0, 1.0, 1.0));
        List<Position> ring = List.of(
                Position.of(0.0, 0.0),
                Position.of(0.0, 1.0),
                Position.of(1.0, 1.0),
                Position.of(0.0, 0.0));
        PolygonCoordinates polygonCoordinates = PolygonCoordinates.of(ring);
        Feature feature = Feature.of("id", null, Map.of(), bbox);
        List<GeoJson> objects = List.of(
                Point.of(Position.of(0.0, 0.0), bbox),
                MultiPoint.of(List.of(Position.of(0.0, 0.0)), bbox),
                LineString.of(List.of(Position.of(0.0, 0.0), Position.of(1.0, 1.0)), bbox),
                MultiLineString.of(List.of(List.of(Position.of(0.0, 0.0), Position.of(1.0, 1.0))), bbox),
                Polygon.of(polygonCoordinates, bbox),
                MultiPolygon.of(List.of(polygonCoordinates), bbox),
                GeometryCollection.of(List.of(Point.of(0.0, 0.0)), bbox),
                feature,
                FeatureCollection.of(List.of(feature), bbox));

        assertThat(objects).isNotEmpty().allSatisfy(object -> {
            assertThat(object.getBbox()).isEqualTo(bbox);
            assertThat(object.isValid()).isTrue();
        });
    }

    @Test
    void serialization_shouldOmitBboxWhenAbsentForAllGeoJsonTypes() {
        List<Position> ring = List.of(
                Position.of(0.0, 0.0),
                Position.of(0.0, 1.0),
                Position.of(1.0, 1.0),
                Position.of(0.0, 0.0));
        PolygonCoordinates polygonCoordinates = PolygonCoordinates.of(ring);
        Feature feature = Feature.of("id", null, Map.of());
        List<GeoJson> objects = List.of(
                Point.of(0.0, 0.0),
                MultiPoint.of(Position.of(0.0, 0.0)),
                LineString.of(Position.of(0.0, 0.0), Position.of(1.0, 1.0)),
                MultiLineString.of(List.of(List.of(Position.of(0.0, 0.0), Position.of(1.0, 1.0)))),
                Polygon.of(polygonCoordinates),
                MultiPolygon.of(polygonCoordinates),
                GeometryCollection.of(Point.of(0.0, 0.0)),
                feature,
                FeatureCollection.of(List.of(feature)));

        objects.forEach(object ->
                assertThat(JSON_MAPPER.readTree(JSON_MAPPER.writeValueAsString(object)).has("bbox")).isFalse());
    }

    @Test
    void bbox_shouldSupportThreeDimensionsAndAntimeridianBounds() {
        List<Double> bbox3d = List.of(177.0, -20.0, 1.0, -178.0, -16.0, 3.0);
        Point point = Point.of(Position.of(179.0, -18.0, 2.0), BoundingBox.of(bbox3d));

        assertThat(point.getBbox().getCoordinates()).containsExactlyElementsOf(bbox3d);
        assertThat(point.isValid()).isTrue();
    }

    @Test
    void validation_shouldRejectUnsupportedBboxLengthAndValues() {
        Point invalidLength = new Point(POINT, Position.of(0.0, 0.0), new BoundingBox(List.of(0.0, 1.0, 2.0)));
        Point invalidValue = new Point(POINT, Position.of(0.0, 0.0), new BoundingBox(Arrays.asList(0.0, null, 2.0, 3.0)));

        assertThat(invalidLength.validate().getErrors())
                .extracting(ValidationError::getKey)
                .contains("bbox.invalid.length");
        assertThat(invalidValue.validate().getErrors())
                .extracting(ValidationError::getKey)
                .contains("bbox.invalid.value");
        Position pointPosition = Position.of(0.0, 0.0);
        BoundingBox invalidBbox = new BoundingBox(List.of(0.0, 1.0, 2.0));
        assertThatThrownBy(() -> Point.of(pointPosition, invalidBbox))
                .isInstanceOf(GeoJsonValidationException.class);
    }

    @Test
    void validation_shouldRequireBboxDimensionsToMatchContainedCoordinates() {
        BoundingBox bbox3d = new BoundingBox(List.of(0.0, 0.0, 0.0, 1.0, 1.0, 1.0));
        Point point = new Point(POINT, Position.of(0.0, 0.0), bbox3d);
        Feature feature = new Feature("Feature", "id", Point.of(0.0, 0.0), null, bbox3d);
        FeatureCollection collection = new FeatureCollection("FeatureCollection", List.of(feature), bbox3d);

        assertThat(point.validate().getErrors()).extracting(ValidationError::getKey).contains("bbox.invalid.dimension");
        assertThat(feature.validate().getErrors()).extracting(ValidationError::getKey).contains("bbox.invalid.dimension");
        assertThat(collection.validate().getErrors()).extracting(ValidationError::getKey).contains("bbox.invalid.dimension");
    }

    @Test
    void validation_shouldRejectReversedLatitudeAndAltitudeBounds() {
        BoundingBox bbox = new BoundingBox(List.of(0.0, 7.0, 10.0, 1.0, 6.0, 2.0));

        assertThat(bbox.validate().getErrors())
                .extracting(ValidationError::getKey)
                .contains("bbox.invalid.order");
    }

    @Test
    void bbox_shouldBeDefensivelyCopiedAndUnmodifiable() {
        List<Double> source = new ArrayList<>(List.of(0.0, 1.0, 2.0, 3.0));
        BoundingBox bbox = new BoundingBox(source);
        Point point = Point.of(Position.of(1.0, 2.0), bbox);
        source.set(0, 10.0);

        List<Double> copiedCoordinates = point.getBbox().getCoordinates();
        assertThat(copiedCoordinates).containsExactly(0.0, 1.0, 2.0, 3.0);
        assertThatThrownBy(() -> copiedCoordinates.set(0, 10.0))
                .isInstanceOf(UnsupportedOperationException.class);
    }
}
