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
import static org.junit.jupiter.api.Assertions.assertTrue;

import at.jku.cps.travart.core.common.IModelTransformer.STRATEGY;
import at.jku.cps.travart.core.common.IPlugin;
import de.vill.main.UVLModelFactory;
import de.vill.model.FeatureModel;
import edu.kit.dopler.model.Dopler;
import edu.kit.travart.dopler.plugin.CsvFormat;
import edu.kit.travart.dopler.plugin.DoplerPluginImpl;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

/** UVL allows more characters in the name of a feature than DOPLER in the id of a decision. */
class DecisionNameTest {

    private static final String CAR = """
            features
                "Car (new)"
                    mandatory
                        "Engine/Motor"
                            alternative
                                "1/2"
                                "a:b"
                                Integer "Power (kW)"
                    optional
                        "LHS/RHS" {"max/load" 5}
                        LHS_RHS
                        String "Name/Id"
            constraints
                "LHS/RHS" => "1/2"
                "a:b" => !LHS_RHS
                "Power (kW)" > 3 => LHS_RHS
                "Name/Id" == 'x/y' => "LHS/RHS"
            """;

    private final IPlugin<Dopler> plugin = new DoplerPluginImpl();

    /** The id is possible in DOPLER, the question has the original name, and values are in quotes. */
    @ParameterizedTest
    @CsvSource(
            delimiterString = " -> ",
            quoteCharacter = '\0',
            value = {
                "ONE_WAY -> Engine_Motor;Which Engine/Motor?;Enumeration;1/2 | a:b | Power (kW);1:1;"
                        + "\"if (Engine_Motor.'a:b') {LHS_RHS = false;}\";true",
                "ONE_WAY -> Power _kW_*;How much Power (kW)?;Double;;;;Engine_Motor.'Power (kW)'",
                "ONE_WAY -> Name_Id;What Name/Id?;String;;;;Name_IdCheck",
                "ROUNDTRIP -> Engine_Motor#;Which Engine/Motor?;Enumeration;Engine/Motor;1:1;;Car _new_#.'Car (new)'",
                "ROUNDTRIP -> LHS_RHS*#max_load#Attribute;How much max/load?;Double;;;;false"
            })
    void decisions(STRATEGY strategy, String row) throws Exception {
        String csv = toDopler(CAR, strategy);
        assertTrue(csv.lines().toList().contains(row), csv);
    }

    /** {@code LHS_RHS} is the name of another feature. */
    @Test
    void idsAreUnique() throws Exception {
        String csv = toDopler(CAR, STRATEGY.ONE_WAY);
        assertTrue(csv.contains("\nLHS_RHS*;LHS/RHS?;Boolean"), csv);
        assertTrue(csv.contains("\nLHS_RHS;LHS_RHS?;Boolean"), csv);
        assertTrue(csv.contains("if (LHS_RHS*) {Engine_Motor = '1/2';}"), csv);
    }

    /** With one way, the names of the decisions are used. */
    @Test
    void oneWay() throws Exception {
        FeatureModel model = toUvl(toDopler(CAR, STRATEGY.ONE_WAY), STRATEGY.ONE_WAY);
        assertEquals(
                new TreeSet<>(
                        Set.of("STANDARD_MODEL_NAME", "1/2", "a:b", "Power _kW_", "LHS_RHS", "LHS_RHS*", "Name_Id")),
                new TreeSet<>(model.getFeatureMap().keySet()));
        assertTrue(model.toString().contains("\"LHS_RHS*\" => \"1/2\""), model.toString());
    }

    @Test
    void roundtripHasTheOriginalNames() throws Exception {
        FeatureModel model = toUvl(toDopler(CAR, STRATEGY.ROUNDTRIP), STRATEGY.ROUNDTRIP);
        assertTrue(
                model.getFeatureMap()
                        .keySet()
                        .containsAll(Set.of(
                                "Car (new)",
                                "Engine/Motor",
                                "1/2",
                                "a:b",
                                "Power (kW)",
                                "LHS/RHS",
                                "LHS_RHS",
                                "Name/Id")),
                model.toString());
        assertTrue(model.toString().contains("\"LHS/RHS\" => \"1/2\""), model.toString());
        assertEquals(
                5.0,
                model.getFeatureMap()
                        .get("LHS/RHS")
                        .getAttributes()
                        .get("max/load")
                        .getValue());
        assertEquals(
                "LHS_RHS*",
                model.getFeatureMap()
                        .get("LHS/RHS")
                        .getAttributes()
                        .get("doplerId")
                        .getValue());
        assertFalse(model.getFeatureMap().get("LHS_RHS").getAttributes().containsKey("doplerId"));
    }

    /** The metadata know the ids, so the decision model is the same after the way back. */
    @Test
    void theDecisionModelIsRestored() throws Exception {
        String csv = toDopler(CAR, STRATEGY.ROUNDTRIP);
        String restored = toDopler(toUvl(csv, STRATEGY.ROUNDTRIP).toString(), STRATEGY.ROUNDTRIP);
        assertEquals(
                plugin.getSerializer().serialize(read(csv)).lines().sorted().toList(),
                restored.lines().sorted().toList());
    }

    /** These values have a special meaning without quotes. */
    @ParameterizedTest
    @EnumSource(STRATEGY.class)
    void valuesWithASpecialMeaning(STRATEGY strategy) throws Exception {
        String csv = toDopler("""
                features
                    Car
                        alternative
                            "42"
                            "true"
                            "x, y"
                        optional
                            A
                constraints
                    A => "42"
                    "true" => A
                    "x, y" => !A
                """, strategy);
        FeatureModel model = toUvl(csv, strategy);
        assertTrue(model.getFeatureMap().keySet().containsAll(Set.of("42", "true", "x, y", "A")), csv);
        assertEquals(3, model.getOwnConstraints().size(), csv);
    }

    private FeatureModel toUvl(String csv, STRATEGY strategy) throws Exception {
        return plugin.getTransformer().transform(read(csv), "Car", strategy, false);
    }

    private String toDopler(String uvl, STRATEGY strategy) throws Exception {
        return plugin.getSerializer()
                .serialize(plugin.getTransformer().transform(new UVLModelFactory().parse(uvl), "Car", strategy, false));
    }

    private Dopler read(String csv) throws Exception {
        return plugin.getDeserializer().deserialize(csv, new CsvFormat());
    }
}
