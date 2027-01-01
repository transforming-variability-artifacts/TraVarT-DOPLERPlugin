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

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import at.jku.cps.travart.core.common.IModelTransformer.STRATEGY;
import at.jku.cps.travart.core.common.IPlugin;
import de.vill.main.UVLModelFactory;
import de.vill.model.FeatureModel;
import edu.kit.dopler.model.Dopler;
import edu.kit.travart.dopler.TestUtils;
import edu.kit.travart.dopler.plugin.CsvFormat;
import edu.kit.travart.dopler.plugin.DoplerPluginImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** In a decision model, a value can have the same name as another value or decision. In UVL, all names are unique. */
class EqualNamesTest {

    private static final String HEADER = "ID;Question;Type;Range;Cardinality;Constraint/Rule;Visible/relevant if\n";
    private static final String PAYMENT = "Payment;Which payment?;Enumeration;Card | None;1:1;;true\n";
    private static final String DELIVERY = "Delivery;Which delivery?;Enumeration;Post | None;1:1;;true\n";

    private final IPlugin<Dopler> plugin = new DoplerPluginImpl();

    @Test
    void valuesWithTheSameNameGetTheirDecisionInFront() throws Exception {
        assertEquals(
                "features STANDARD_MODEL_NAME alternative \"Delivery#None\" Post alternative Card \"Payment#None\"",
                toUvl(PAYMENT + DELIVERY, STRATEGY.ONE_WAY));
    }

    @Test
    void theParentIsTheValueOfTheRightDecision() throws Exception {
        assertEquals(
                "features STANDARD_MODEL_NAME alternative \"Delivery#None\" Post "
                        + "alternative Card \"Payment#None\" optional Reason",
                toUvl(PAYMENT + DELIVERY + "Reason;Reason?;Boolean;true | false;;;Payment.None", STRATEGY.ONE_WAY));
    }

    @ParameterizedTest
    @EnumSource(STRATEGY.class)
    void rulesUseTheValueOfTheRightDecision(STRATEGY strategy) throws Exception {
        String uvl = toUvl("""
                Payment;Which payment?;Enumeration;Card | None;1:1;"if (Payment.None) {disAllow(Delivery.None);}";true
                Delivery;Which delivery?;Enumeration;Post | None;1:1;"if (Delivery.Post) {Payment = None;}";true
                """, strategy);
        assertTrue(
                uvl.endsWith("constraints \"Payment#None\" => !(\"Delivery#None\") Post => \"Payment#None\"")
                        || uvl.endsWith("constraints \"Payment#None\" => !\"Delivery#None\" Post => \"Payment#None\""),
                uvl);
    }

    /** With one way, an enumeration decision has no own feature, so the name of the value stays. */
    @Test
    void aValueWithTheNameOfADecision() throws Exception {
        String decisions = """
                Engine;Which engine?;Enumeration;Gas | Electro;1:1;;true
                Electro;Which electro engine?;Enumeration;Small | Big;1:1;;Engine.Electro
                """;
        assertEquals(
                "features STANDARD_MODEL_NAME alternative Electro alternative Big Small Gas",
                toUvl(decisions, STRATEGY.ONE_WAY));
        assertEquals(
                "features Engine alternative \"Engine#Electro\" mandatory Electro alternative Big Small Gas",
                toUvl(decisions, STRATEGY.ROUNDTRIP));
    }

    /** Before, Size was below its own value Small, so it was not in the result. */
    @Test
    void noDecisionIsMissing() throws Exception {
        assertEquals(
                "features STANDARD_MODEL_NAME alternative Big \"Engine#Small\" alternative Large \"Size#Small\"",
                toUvl("""
                        Engine;Which engine?;Enumeration;Small | Big;1:1;;true
                        Size;Which size?;Enumeration;Small | Large;1:1;;Engine.Small
                        """, STRATEGY.ONE_WAY));
    }

    @Test
    void aNewNameIsUniqueToo() throws Exception {
        assertEquals(
                "features STANDARD_MODEL_NAME alternative \"Delivery#None\" Post "
                        + "alternative \"Other#None\" \"Payment#None\" alternative Card \"Payment#None*\"",
                toUvl(
                        PAYMENT + DELIVERY + "Other;Which other?;Enumeration;Payment#None | None;1:1;;true",
                        STRATEGY.ONE_WAY));
    }

    /** The '#' of the new name does not disturb the '#' in the ids of the decisions for attributes. */
    @Test
    void attributesOfAFeatureWithANewName() throws Exception {
        FeatureModel model = new UVLModelFactory().parse("""
                features
                    Payment
                        alternative
                            Card
                            "Payment#None" {info 'no payment', cost 3}
                """);
        Dopler decisionModel = plugin.getTransformer().transform(model, "Car", STRATEGY.ROUNDTRIP, false);
        String csv = plugin.getSerializer().serialize(decisionModel);
        FeatureModel back = plugin.getTransformer()
                .transform(
                        plugin.getDeserializer().deserialize(csv, new CsvFormat()), "Car", STRATEGY.ROUNDTRIP, false);
        assertEquals(2, back.getFeatureMap().get("Payment#None").getAttributes().size());
    }

    private String toUvl(String decisions, STRATEGY strategy) throws Exception {
        Dopler decisionModel = plugin.getDeserializer().deserialize(HEADER + decisions, new CsvFormat());
        FeatureModel model = plugin.getTransformer().transform(decisionModel, "Car", strategy, false);
        assertDoesNotThrow(() -> new UVLModelFactory().parse(model.toString()));
        return TestUtils.toLineWithoutMetadata(model);
    }
}
