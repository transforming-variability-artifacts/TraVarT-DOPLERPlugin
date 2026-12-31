/*******************************************************************************
 * SPDX-License-Identifier: MPL-2.0
 * <p>
 * This Source Code Form is subject to the terms of the Mozilla
 * Public License, v. 2.0. If a copy of the MPL was not distributed
 * with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 * <p>
 * Contributors:
 *    @author Kevin Feichtinger
 * <p>
 * Copyright 2026 Karlsruhe Institute of Technology (KIT)
 * KASTEL - Dependability of Software-intensive Systems
 *******************************************************************************/
package edu.kit.travart.dopler.transformation;

import at.jku.cps.travart.core.common.IModelTransformer.STRATEGY;
import at.jku.cps.travart.core.common.IPlugin;
import de.vill.main.UVLModelFactory;
import de.vill.model.Attribute;
import de.vill.model.Feature;
import de.vill.model.FeatureModel;
import de.vill.model.FeatureType;
import edu.kit.dopler.model.Dopler;
import edu.kit.travart.dopler.plugin.CsvFormat;
import edu.kit.travart.dopler.plugin.DoplerPluginImpl;
import edu.kit.travart.dopler.transformation.util.DecisionProperty;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** With roundtrip, the features store the properties of the original decisions that UVL does not have. */
class MetadataTest {

    private static final String HEADER = "ID;Question;Type;Range;Cardinality;Constraint/Rule;Visible/relevant if\n";
    private static final String CAR = HEADER + """
            Limit;What's the limit & unit?;Double;0 - 5.5;;"if (Limit > 3) {Radio = true;}";true
            Radio;Radio?;Boolean;true | false;;;Name = 'KIT'
            Color;Which color?;Enumeration;Red | Blue | Dark green;1:2;;Radio
            Name;Which name?;String;;;;true
            """;

    private final IPlugin<Dopler> plugin = new DoplerPluginImpl();

    @Test
    void oneAttributeForEachProperty() throws Exception {
        Map<String, Feature> features = toUvl(CAR, STRATEGY.ROUNDTRIP).getFeatureMap();

        assertEquals("{doplerQuestion=What&apos;s the limit &amp; unit?, doplerRange=0.0 - 5.5, " +
                "doplerRules=if ((getValue(Limit) > 3.0)) {Radio = true;}, doplerVisibility=true}",
                getAttributes(features.get("Limit")));
        assertEquals("{doplerQuestion=Radio?, doplerVisibility=(getValue(Name) = &apos;KIT&apos;)}",
                getAttributes(features.get("Radio")));
        assertEquals("{doplerCardinality=1:2, doplerQuestion=Which color?, doplerRange=Red | Blue | Dark green, " +
                "doplerVisibility=getValue(Radio)}", getAttributes(features.get("Color")));
        assertEquals("{doplerQuestion=Which name?, doplerVisibility=true}", getAttributes(features.get("Name")));
        assertEquals("{}", getAttributes(features.get("Red")));
    }

    @Test
    void severalRanges() throws Exception {
        FeatureModel model = toUvl(HEADER + "A;A?;Double;0 - 2 | 1 - 5;;;true\n", STRATEGY.ROUNDTRIP);
        assertEquals("{doplerQuestion=A?, doplerRange=0.0 - 2.0 | 1.0 - 5.0, doplerVisibility=true}",
                getAttributes(model.getFeatureMap().get("A")));
    }

    @Test
    void oneWayHasNoMetadata() throws Exception {
        assertFalse(toUvl(CAR, STRATEGY.ONE_WAY).toString().contains("dopler"));
    }

    /** The metadata describe the original decision model, so they do not become decisions for attributes. */
    @Test
    void metadataAreNoAttributesOfTheFeature() throws Exception {
        FeatureModel model = toUvl(CAR, STRATEGY.ROUNDTRIP);
        Feature radio = model.getFeatureMap().get("Radio");
        radio.getAttributes().put("price", new Attribute<>("price", 5, radio));

        String csv = plugin.getSerializer()
                .serialize(plugin.getTransformer().transform(model, "Car", STRATEGY.ROUNDTRIP, false));
        assertTrue(csv.contains("Radio#price#Attribute"), csv);
        assertFalse(csv.contains("dopler"), csv);
    }

    /** The metadata must be enough to write the original decision model again. */
    @ParameterizedTest
    @MethodSource("findDecisionModels")
    void metadataAreComplete(Path path) throws Exception {
        Dopler original = read(Files.readString(path));
        FeatureModel model = new UVLModelFactory().parse(plugin.getTransformer()
                .transform(original, "Car", STRATEGY.ROUNDTRIP, false).toString());

        String rows = model.getFeatureMap().values().stream()
                .filter(feature -> !get(feature, DecisionProperty.VISIBILITY).isEmpty())
                .map(feature -> createRow(feature) + "\n").collect(Collectors.joining());

        assertEquals(describe(original), describe(read(HEADER + rows)));
    }

    private static List<Path> findDecisionModels() throws IOException {
        try (Stream<Path> files = Files.walk(Path.of("src", "test", "resources", "roundtrip", "decision"))) {
            return files.filter(path -> path.toString().endsWith(".1.csv")).sorted().toList();
        }
    }

    private String createRow(Feature feature) {
        String type = "Boolean";
        if (feature.getAttributes().containsKey(DecisionProperty.CARDINALITY.getAttributeName())) {
            type = "Enumeration";
        } else if (null != feature.getFeatureType() && FeatureType.BOOL != feature.getFeatureType()) {
            type = FeatureType.STRING == feature.getFeatureType() ? "String" : "Double";
        }
        String rules = get(feature, DecisionProperty.RULES);
        return String.join(";", feature.getFeatureName(), get(feature, DecisionProperty.QUESTION), type,
                "Boolean".equals(type) ? "true | false" : get(feature, DecisionProperty.RANGE),
                get(feature, DecisionProperty.CARDINALITY), rules.isEmpty() ? "" : "\"" + rules + "\"",
                get(feature, DecisionProperty.VISIBILITY));
    }

    private String get(Feature feature, DecisionProperty property) {
        Attribute<?> attribute = feature.getAttributes().get(property.getAttributeName());
        return null == attribute ? "" : attribute.getValue().toString().replace("&apos;", "'").replace("&amp;", "&");
    }

    /** The library has no order for the decisions, and it does not write the range of numbers. */
    private List<String> describe(Dopler model) throws Exception {
        Stream<String> rows = plugin.getSerializer().serialize(model).lines();
        Stream<String> ranges = model.getDecisions().stream()
                .map(decision -> decision.getDisplayId() + " " + decision.getValidityConditions());
        return Stream.concat(rows, ranges).sorted().toList();
    }

    private String getAttributes(Feature feature) {
        Map<String, Object> values = new TreeMap<>();
        feature.getAttributes().forEach((name, attribute) -> values.put(name, attribute.getValue()));
        return values.toString();
    }

    private FeatureModel toUvl(String csv, STRATEGY strategy) throws Exception {
        return plugin.getTransformer().transform(read(csv), "Car", strategy, false);
    }

    private Dopler read(String csv) throws Exception {
        return plugin.getDeserializer().deserialize(csv, new CsvFormat());
    }
}
