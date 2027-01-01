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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import at.jku.cps.travart.core.common.IModelTransformer.STRATEGY;
import at.jku.cps.travart.core.common.IPlugin;
import de.vill.main.UVLModelFactory;
import de.vill.model.Attribute;
import de.vill.model.Feature;
import de.vill.model.FeatureModel;
import edu.kit.dopler.model.Dopler;
import edu.kit.travart.dopler.TestUtils;
import edu.kit.travart.dopler.plugin.CsvFormat;
import edu.kit.travart.dopler.plugin.DoplerPluginImpl;
import edu.kit.travart.dopler.transformation.util.FeatureModelComparator;
import edu.kit.travart.dopler.transformation.util.FeatureModelComparatorImpl;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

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

        assertEquals(
                "{doplerPosition=1, doplerQuestion=What&apos;s the limit &amp; unit?, doplerRange=0.0 - 5.5, "
                        + "doplerRules=if ((getValue(Limit) > 3.0)) {Radio = true;}, doplerVisibility=true}",
                getAttributes(features.get("Limit")));
        assertEquals(
                "{doplerPosition=2, doplerQuestion=Radio?, doplerVisibility=(getValue(Name) = &apos;KIT&apos;)}",
                getAttributes(features.get("Radio")));
        assertEquals(
                "{doplerCardinality=1:2, doplerPosition=3, doplerQuestion=Which color?, "
                        + "doplerRange=Red | Blue | Dark green, doplerVisibility=getValue(Radio)}",
                getAttributes(features.get("Color")));
        assertEquals(
                "{doplerPosition=4, doplerQuestion=Which name?, doplerVisibility=true}",
                getAttributes(features.get("Name")));
        assertEquals("{}", getAttributes(features.get("Red")));
    }

    @Test
    void severalRanges() throws Exception {
        FeatureModel model = toUvl(HEADER + "A;A?;Double;0 - 2 | 1 - 5;;;true\n", STRATEGY.ROUNDTRIP);
        assertEquals(
                "{doplerPosition=1, doplerQuestion=A?, doplerRange=0.0 - 2.0 | 1.0 - 5.0, doplerVisibility=true}",
                getAttributes(model.getFeatureMap().get("A")));
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "0.0 - 2.0 | 5.0 - 8.0",
                "5.0 - 8.0 | 0.0 - 2.0",
                "0.0 - 2.0 | 5.0",
                "1.0 | 3.0",
                "5.0",
                "-5.0 - -2.0",
                "-5.0 - 2.0",
                "-5.0 - -2.0 | 1.0 - 3.0",
                "-5.0"
            })
    void rangesAreRestored(String range) throws Exception {
        String csv = HEADER + "A;A?;Boolean;false | true;;;true\nN;N?;Double;" + range + ";;;getValue(A)\n";
        assertEquals(csv, toDopler(toUvl(csv, STRATEGY.ROUNDTRIP).toString(), STRATEGY.ROUNDTRIP));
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

    /** The UVL model is written and read again, as if it was stored in a file. */
    @ParameterizedTest
    @MethodSource("findDecisionModels")
    void theOriginalIsRestored(Path path) throws Exception {
        Dopler original = read(Files.readString(path));
        String uvl = plugin.getTransformer()
                .transform(original, "Car", STRATEGY.ROUNDTRIP, false)
                .toString();
        assertEquals(plugin.getSerializer().serialize(original), toDopler(uvl, STRATEGY.ROUNDTRIP));
    }

    /** Decisions for attributes have no metadata, so their order can be different. */
    @Test
    void decisionsForAttributesAreRestored() throws Exception {
        String original = toDopler("""
                features
                    Car
                        optional
                            Radio {price 5}
                            Name {label 'x'}
                """, STRATEGY.ROUNDTRIP);
        String restored = toDopler(toUvl(original, STRATEGY.ROUNDTRIP).toString(), STRATEGY.ROUNDTRIP);
        assertEquals(
                plugin.getSerializer()
                        .serialize(read(original))
                        .lines()
                        .sorted()
                        .toList(),
                restored.lines().sorted().toList());
    }

    /** Other languages can change the order and the parentheses. */
    @ParameterizedTest
    @CsvSource(
            delimiterString = " -> ",
            quoteCharacter = '"',
            value = {
                "Radio => (A | B | C) -> (Radio => ((C | (B)) | A))",
                "Limit > 5.0 => Radio -> (Limit > 5) => (Radio)",
                "(Radio & !A) => B -> (!(A) & Radio) => B"
            })
    void orderAndParenthesesAreNoChange(String constraint, String other) {
        String features = """
                features
                    Car {x 1, y 'z'}
                        mandatory
                            Real Limit
                        optional
                            Radio
                        or
                            A
                            B
                            C
                constraints
                    !A | Radio
                    %s
                """;
        String otherOrder = """
                features
                    Car {y 'z', x 1.0}
                        or
                            C
                            A
                            B
                        optional
                            Radio
                        mandatory
                            Real Limit
                constraints
                    %s
                """;
        FeatureModelComparator comparator = new FeatureModelComparatorImpl();
        FeatureModel model = parse(features.formatted(constraint));
        assertTrue(comparator.isSame(model, parse(otherOrder.formatted(other + "\n    Radio | !(A)"))));
        assertFalse(comparator.isSame(model, parse(otherOrder.formatted(other))));
        assertFalse(comparator.isSame(
                model, parse(features.replace("or\n", "alternative\n").formatted(constraint))));
        assertFalse(comparator.isSame(
                model, parse(features.replace("Real", "Integer").formatted(constraint))));
        assertFalse(
                comparator.isSame(model, parse(features.replace("x 1", "x 2").formatted(constraint))));
    }

    /** If anything was changed, the feature model decides, and it is transformed as if there were no metadata. */
    @ParameterizedTest
    @CsvSource(
            delimiterString = " -> ",
            quoteCharacter = '"',
            value = {
                "[1..2] -> [1..3]",
                "Blue\\n -> Azure\\n",
                "Radio {doplerV -> Radio {price 5, doplerV",
                "Limit > 3 => Radio -> Limit > 4 => Radio",
                "doplerRules 'if -> doplerRules 'when"
            })
    void aChangedModelIsTransformedWithoutMetadata(String text, String newText) throws Exception {
        String uvl = toUvl(CAR, STRATEGY.ROUNDTRIP).toString();
        String changed = uvl.replaceFirst(
                Pattern.quote(text.replace("\\n", "\n")), Matcher.quoteReplacement(newText.replace("\\n", "\n")));
        assertNotEquals(uvl, changed);

        FeatureModel withoutMetadata = parse(changed);
        TestUtils.toLineWithoutMetadata(withoutMetadata);
        String expected = toDopler(withoutMetadata.toString(), STRATEGY.ROUNDTRIP);
        assertEquals(expected, toDopler(changed, STRATEGY.ROUNDTRIP));
        assertTrue(expected.contains("Radio;Radio?;"), expected);
        assertFalse(expected.contains("Which name?"), expected);
    }

    /** UVL has no question, so another one in the metadata still fits to the feature model. */
    @Test
    void theQuestionCanBeChanged() throws Exception {
        String uvl = toUvl(CAR, STRATEGY.ROUNDTRIP).toString().replace("Which name?", "What is your name?");
        assertEquals(
                plugin.getSerializer().serialize(read(CAR)).replace("Which name?", "What is your name?"),
                toDopler(uvl, STRATEGY.ROUNDTRIP));
    }

    @Test
    void oneWayIgnoresTheMetadata() throws Exception {
        String csv = toDopler(toUvl(CAR, STRATEGY.ROUNDTRIP).toString(), STRATEGY.ONE_WAY);
        assertFalse(csv.contains("Which name?"), csv);
    }

    private static List<Path> findDecisionModels() throws IOException {
        try (Stream<Path> files = Files.walk(Path.of("src", "test", "resources", "roundtrip", "decision"))) {
            return files.filter(path -> path.toString().endsWith(".1.csv"))
                    .sorted()
                    .toList();
        }
    }

    private String getAttributes(Feature feature) {
        Map<String, Object> values = new TreeMap<>();
        feature.getAttributes().forEach((name, attribute) -> values.put(name, attribute.getValue()));
        return values.toString();
    }

    private FeatureModel toUvl(String csv, STRATEGY strategy) throws Exception {
        return plugin.getTransformer().transform(read(csv), "Car", strategy, false);
    }

    private String toDopler(String uvl, STRATEGY strategy) throws Exception {
        return plugin.getSerializer().serialize(plugin.getTransformer().transform(parse(uvl), "Car", strategy, false));
    }

    private FeatureModel parse(String uvl) {
        return new UVLModelFactory().parse(uvl);
    }

    private Dopler read(String csv) throws Exception {
        return plugin.getDeserializer().deserialize(csv, new CsvFormat());
    }
}
