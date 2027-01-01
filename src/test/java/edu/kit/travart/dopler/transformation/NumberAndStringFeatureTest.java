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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import at.jku.cps.travart.core.common.IModelTransformer.STRATEGY;
import at.jku.cps.travart.core.common.IPlugin;
import de.vill.main.UVLModelFactory;
import edu.kit.dopler.model.Dopler;
import edu.kit.travart.dopler.plugin.CsvFormat;
import edu.kit.travart.dopler.plugin.DoplerPluginImpl;
import edu.kit.travart.dopler.transformation.exceptions.ModelInvalidException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** UVL features with a number or a string, and their constraints, become decisions that the DOPLER library can read. */
class NumberAndStringFeatureTest {

    private static final String FEATURES = """
            features
                Car
                    mandatory
                        Integer Doors {price 5}
                            optional
                                Child
                    optional
                        A {price 5, label 'x'}
                        String Name
                            mandatory
                                String Below
                            optional
                                Style
                    alternative
                        Real Size
                            optional
                                Big
                        None
            constraints
                %s
            """;

    private final IPlugin<Dopler> plugin = new DoplerPluginImpl();

    /** A number in a group has another name than its feature, and a string needs quotes. */
    @ParameterizedTest
    @CsvSource(
            delimiterString = " -> ",
            quoteCharacter = '"',
            value = {
                "Doors > 3 -> if (!(Doors > 3.0)) {A = true;A = false;}",
                "!(Doors < 3) -> if (!!(Doors < 3.0)) {A = true;A = false;}",
                "A => Size > 3 -> if (!(!A || (Size* > 3.0))) {A = true;A = false;}",
                "Name == 'a b' => A -> if (!(!(Name = 'a b') || A)) {A = true;A = false;}",
                "A => len(Name) == 0 -> if (!(!A || (Name = ''))) {A = true;A = false;}"
            })
    void comparisons(String constraint, String rule) throws Exception {
        assertRule(rule, constraint);
    }

    /** A number or string is no condition, so its check decision or its value in the group is used. */
    @ParameterizedTest
    @CsvSource(
            delimiterString = " -> ",
            quoteCharacter = '"',
            value = {
                "A => Name -> if (A) {NameCheck = true;}",
                "A => !Name -> if (A) {NameCheck = false;}",
                "Name => A -> if (NameCheck) {A = true;}",
                "A => Size -> if (A) {Car = Size;}",
                "A => !Size -> if (A) {disAllow(Car.Size);}",
                "Size => A -> if (Car.Size) {A = true;}",
                "A => Style -> if (A) {Style = true;NameCheck = true;}"
            })
    void selections(String constraint, String rule) throws Exception {
        assertRule(rule, constraint);
    }

    /** An attribute only has its value if the feature is selected. */
    @ParameterizedTest
    @CsvSource(
            delimiterString = " -> ",
            quoteCharacter = '"',
            value = {
                "A.price > Doors -> if (!((A && (5.0 > Doors)) || (!A && (0.0 > Doors)))) {A = true;A = false;}",
                "Doors.price > Doors -> if (!(5.0 > Doors)) {A = true;A = false;}",
                "A.price > 3 -> if (!A) {A = true;A = false;}",
                "Name == A.label -> if (!((A && (Name = 'x')) || (!A && (Name = '')))) {A = true;A = false;}"
            })
    void attributes(String constraint, String rule) throws Exception {
        assertRule(rule, constraint);
    }

    @Test
    void constants() throws Exception {
        assertFalse(toDopler(FEATURES.formatted("Doors.price > 3"), STRATEGY.ONE_WAY)
                .contains("if ("));
        assertThrows(
                ModelInvalidException.class, () -> toDopler(FEATURES.formatted("Doors.price < 3"), STRATEGY.ONE_WAY));
    }

    /** DOPLER has no calculations. The other constraints stay. */
    @Test
    void calculationsAreLost() throws Exception {
        String model = toDopler(FEATURES.formatted("Doors + 1 > 3\n    A => Name"), STRATEGY.ONE_WAY);
        assertTrue(model.contains("\"if (A) {NameCheck = true;}\""), model);
    }

    /** The library can not read a string without a comparison as a visibility. */
    @Test
    void featuresBelowANumberOrString() throws Exception {
        String model = toDopler(FEATURES.formatted("A | !A"), STRATEGY.ROUNDTRIP);
        assertTrue(model.contains("Child;Child?;Boolean;false | true;;;isTaken(Doors)\n"), model);
        assertTrue(model.contains("Below;What Below?;String;;;;isTaken(Name)\n"), model);
        assertTrue(model.contains("Style;Style?;Boolean;false | true;;;isTaken(Name)\n"), model);
        assertTrue(model.contains("Big;Big?;Boolean;false | true;;;Car*.Size\n"), model);
    }

    @Test
    void rootWithANumber() throws Exception {
        String model = toDopler("features\n    Integer Car\n        optional\n            A\n", STRATEGY.ONE_WAY);
        assertTrue(model.contains("Car;How much Car?;Double;;;;true\nA;A?;Boolean;false | true;;;true\n"), model);
    }

    /** The library can not read models that set and compare strings, so the rule uses another decision. */
    @Test
    void aStringIsOnlyUsedForAContradictionIfThereIsNothingElse() throws Exception {
        String model = toDopler("""
                features
                    Car
                        mandatory
                            String A
                        alternative
                            B
                            C
                constraints
                    A == 'x'
                """, STRATEGY.ONE_WAY);
        assertTrue(model.contains("\"if (!(A = 'x')) {Car = B;disAllow(Car.B);}\""), model);
        assertEquals(
                "features STANDARD_MODEL_NAME alternative B C mandatory String A constraints A == 'x'", back(model));
    }

    @Test
    void theWayBack() throws Exception {
        assertEquals(
                "features STANDARD_MODEL_NAME alternative None Real Size optional Big mandatory Real Doors "
                        + "optional A Child String Name mandatory String Below optional Style constraints "
                        + "(!A | (Size & Size > 3)) A => Name",
                back(toDopler(FEATURES.formatted("A => Size > 3\n    A => Name"), STRATEGY.ONE_WAY)));
    }

    private void assertRule(String rule, String constraint) throws Exception {
        String model = toDopler(FEATURES.formatted(constraint), STRATEGY.ONE_WAY);
        assertTrue(model.contains("\"" + rule + "\""), model);
    }

    /** Also checks that the library can read the result. */
    private String toDopler(String uvl, STRATEGY strategy) throws Exception {
        Dopler model = plugin.getTransformer().transform(new UVLModelFactory().parse(uvl), "Car", strategy, false);
        String csv = plugin.getSerializer().serialize(model);
        if (!csv.contains("#Attribute = '")) {
            read(csv);
        }
        return csv;
    }

    private Dopler read(String csv) throws Exception {
        return plugin.getDeserializer().deserialize(csv, new CsvFormat());
    }

    /** The UVL library writes !(A) instead of !A. This does not matter here. */
    private String back(String csv) throws Exception {
        return plugin.getTransformer()
                .transform(read(csv), "Car", STRATEGY.ONE_WAY, false)
                .toString()
                .replaceAll("\\s+", " ")
                .replaceAll("!\\((\\w+)\\)", "!$1")
                .trim();
    }
}
