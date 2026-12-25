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

import com.github.nramc.geojson.validator.GeoJsonValidationException;
import com.github.nramc.geojson.validator.ValidationError;
import com.github.nramc.geojson.validator.ValidationResult;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.ToDoubleFunction;

final class BoundingBoxCalculator {
    private static final double CIRCLE_DEGREES = 360.0;
    private static final String COORDINATES_FIELD = "coordinates";

    private BoundingBoxCalculator() {
    }

    static Optional<BoundingBox> calculate(GeoJson geoJson) {
        PositionCollector collector = new PositionCollector();
        collectPositions(geoJson, collector);
        return collector.toBoundingBox();
    }

    private static void collectPositions(GeoJson geoJson, PositionCollector collector) {
        switch (geoJson) {
            case Feature feature when feature.getGeometry() != null -> collectPositions(feature.getGeometry(), collector);
            case Feature ignored -> {
                // An unlocated feature contributes no positions.
            }
            case FeatureCollection collection -> collectFeatures(collection.getFeatures(), collector);
            case Geometry geometry -> collectPositions(geometry, collector);
        }
    }

    private static void collectPositions(Geometry geometry, PositionCollector collector) {
        switch (geometry) {
            case Point point when point.getCoordinates() != null -> collector.add(point.getCoordinates());
            case Point ignored -> {
                // A point without coordinates contributes no positions.
            }
            case MultiPoint points -> collector.addAll(points.getCoordinates());
            case LineString line -> collector.addAll(line.getCoordinates());
            case MultiLineString lines -> collectLines(lines.getCoordinates(), collector);
            case Polygon polygon -> collectPolygon(polygon.getCoordinates(), collector);
            case MultiPolygon polygons -> collectPolygons(polygons.getCoordinates(), collector);
            case GeometryCollection collection -> collectGeometries(collection.getGeometries(), collector);
        }
    }

    private static void collectFeatures(Collection<Feature> features, PositionCollector collector) {
        for (Feature feature : features) {
            collectPositions(requireMember(feature, "features"), collector);
        }
    }

    private static void collectGeometries(Collection<Geometry> geometries, PositionCollector collector) {
        for (Geometry geometry : geometries) {
            collectPositions(requireMember(geometry, "geometries"), collector);
        }
    }

    private static void collectLines(Collection<List<Position>> lines, PositionCollector collector) {
        if (lines == null) {
            return;
        }
        for (List<Position> line : lines) {
            collector.addAll(requireMember(line, COORDINATES_FIELD));
        }
    }

    private static void collectPolygons(Collection<PolygonCoordinates> polygons, PositionCollector collector) {
        if (polygons == null) {
            return;
        }
        for (PolygonCoordinates polygon : polygons) {
            collectPolygon(requireMember(polygon, COORDINATES_FIELD), collector);
        }
    }

    private static void collectPolygon(PolygonCoordinates polygon, PositionCollector collector) {
        if (polygon == null) {
            return;
        }
        collector.addAll(polygon.getExterior());
        Collection<List<Position>> holes = polygon.getHoles();
        if (holes == null) {
            return;
        }
        for (List<Position> hole : holes) {
            collector.addAll(requireMember(hole, COORDINATES_FIELD));
        }
    }

    private static <T> T requireMember(T member, String field) {
        if (member == null) {
            throw new GeoJsonValidationException(
                    "GeoJson Invalid",
                    Set.of(ValidationError.of(field, "collection member must not be null", "geojson.member.invalid.null")));
        }
        return member;
    }

    private record LongitudeBounds(double west, double east) {
    }

    private static final class PositionCollector {
        private final List<Position> positions = new ArrayList<>();
        private final Set<Integer> dimensions = new HashSet<>();
        private final Set<ValidationError> errors = new HashSet<>();

        private void addAll(Collection<Position> positionsToAdd) {
            if (positionsToAdd != null) {
                positionsToAdd.forEach(this::add);
            }
        }

        private void add(Position position) {
            if (position == null) {
                errors.add(ValidationError.of(COORDINATES_FIELD, "position must not be null", "coordinates.invalid.empty"));
                return;
            }
            double[] coordinates = position.getCoordinates();
            if (coordinates == null) {
                errors.add(ValidationError.of(COORDINATES_FIELD, "position coordinates must not be null", "coordinates.invalid.empty"));
                return;
            }
            positions.add(position);

            ValidationResult validation = position.validate();
            errors.addAll(validation.getErrors());
            if (coordinates.length != 2 && coordinates.length != 3) {
                return;
            }
            dimensions.add(coordinates.length);
            if (coordinates.length == 3 && !Double.isFinite(coordinates[2])) {
                errors.add(ValidationError.of(COORDINATES_FIELD, "height must be finite to calculate a bbox", "coordinates.invalid.value"));
            }
        }

        private Optional<BoundingBox> toBoundingBox() {
            if (positions.isEmpty() && errors.isEmpty()) {
                return Optional.empty();
            }
            if (dimensions.size() > 1) {
                errors.add(ValidationError.of(COORDINATES_FIELD, "all positions must have the same dimensionality", "bbox.invalid.dimension"));
            }
            if (!errors.isEmpty()) {
                throw new GeoJsonValidationException("GeoJson Invalid", errors);
            }

            int dimension = dimensions.iterator().next();
            double south = minimum(Position::getLatitude);
            double north = maximum(Position::getLatitude);
            LongitudeBounds longitudes = calculateLongitudeBounds();
            List<Double> coordinates = dimension == 2
                    ? List.of(longitudes.west(), south, longitudes.east(), north)
                    : List.of(longitudes.west(), south, minimum(Position::getAltitude),
                            longitudes.east(), north, maximum(Position::getAltitude));
            return Optional.of(BoundingBox.of(coordinates));
        }

        private double minimum(ToDoubleFunction<Position> value) {
            return positions.stream().mapToDouble(value).min().orElseThrow();
        }

        private double maximum(ToDoubleFunction<Position> value) {
            return positions.stream().mapToDouble(value).max().orElseThrow();
        }

        private LongitudeBounds calculateLongitudeBounds() {
            List<Double> longitudes = positions.stream()
                    .map(Position::getLongitude)
                    .map(PositionCollector::normalizeLongitude)
                    .sorted()
                    .toList();
            int largestGapIndex = largestLongitudeGapIndex(longitudes);
            double west = longitudeAt(longitudes.get((largestGapIndex + 1) % longitudes.size()));
            double east = longitudeAt(longitudes.get(largestGapIndex));
            return new LongitudeBounds(west, east);
        }

        private static double normalizeLongitude(double longitude) {
            double normalized = longitude + 180.0;
            return normalized == CIRCLE_DEGREES ? 0.0 : normalized;
        }

        private static double longitudeAt(double normalizedLongitude) {
            return normalizedLongitude - 180.0;
        }

        private int largestLongitudeGapIndex(List<Double> longitudes) {
            int largestGapIndex = 0;
            double largestGap = -1.0;
            for (int index = 0; index < longitudes.size(); index++) {
                double current = longitudes.get(index);
                double next = index + 1 < longitudes.size()
                        ? longitudes.get(index + 1)
                        : longitudes.getFirst() + CIRCLE_DEGREES;
                double gap = next - current;
                // Keeping the first equal-sized gap makes tie resolution deterministic.
                if (gap > largestGap) {
                    largestGap = gap;
                    largestGapIndex = index;
                }
            }
            return largestGapIndex;
        }
    }
}
