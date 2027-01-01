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
import static org.junit.jupiter.api.Assertions.assertThrows;

import at.jku.cps.travart.core.common.IModelTransformer.STRATEGY;
import at.jku.cps.travart.core.common.IPlugin;
import de.vill.main.UVLModelFactory;
import de.vill.model.FeatureModel;
import edu.kit.dopler.model.Dopler;
import edu.kit.travart.dopler.TestUtils;
import edu.kit.travart.dopler.plugin.CsvFormat;
import edu.kit.travart.dopler.plugin.DoplerPluginImpl;
import edu.kit.travart.dopler.transformation.exceptions.CanNotBeTranslatedException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

/** Visibilities that are not only the parent of a feature become constraints. */
class VisibilityTest {

    private static final String HEADER = "ID;Question;Type;Range;Cardinality;Constraint/Rule;Visible/relevant if\n";
    private static final String BOOLEANS = """
            A;A?;Boolean;true | false;;;true
            B;B?;Boolean;true | false;;;true
            E;E?;Enumeration;x | y;1:1;;true
            D;D?;Boolean;true | false;;;""";

    /** The placeholder is for more actions of the rule. */
    private static final String CAR = """
            Sport;Sport?;Boolean;true | false;;"if (Sport) {Bluetooth = true;%s}";true
            Radio;Radio?;Boolean;true | false;;;true
            Bluetooth;Bluetooth?;Boolean;true | false;;;Radio
            """;

    private final IPlugin<Dopler> plugin = new DoplerPluginImpl();

    @ParameterizedTest
    @CsvSource(
            delimiter = ';',
            value = {
                "!A;D => !A",
                "A = false;D => !A",
                "!(A = false && B);D => !(!A & B)",
                "A && B;D => (A & B)",
                "A || E.x;D => (A | x)",
                "A ^ B;D => !(A <=> B)",
                "!isTaken(A);!D",
                "false;!D",
                "2.0 < 1.0;!D",
                "true && A;D => A"
            })
    void theVisibilityBecomesAConstraint(String visibility, String constraint) throws Exception {
        assertEquals(constraint, getConstraints(BOOLEANS + visibility, STRATEGY.ONE_WAY));
        assertEquals(constraint, getConstraints(BOOLEANS + visibility, STRATEGY.ROUNDTRIP));
    }

    @ParameterizedTest
    @CsvSource({"true", "true || A", "isTaken(E)", "!false"})
    void aVisibilityThatIsAlwaysTrueNeedsNoConstraint(String visibility) throws Exception {
        assertEquals("", getConstraints(BOOLEANS + visibility, STRATEGY.ONE_WAY));
    }

    /** Before, this was the same as the visibility A. */
    @Test
    void theFeatureIsNotBelowTheNegatedOne() throws Exception {
        assertEquals(
                "features STANDARD_MODEL_NAME alternative x y optional A B D constraints D => !A",
                toUvl(BOOLEANS + "A = false", STRATEGY.ONE_WAY));
    }

    /** The feature of the decision is necessary, because the group must be empty if the decision is not visible. */
    @ParameterizedTest
    @EnumSource(STRATEGY.class)
    void anEnumerationKeepsItsFeature(STRATEGY strategy) throws Exception {
        assertEquals(
                "features STANDARD_MODEL_NAME optional A E alternative x y constraints E <=> !A", toUvl("""
                A;A?;Boolean;true | false;;;true
                E;E?;Enumeration;x | y;1:1;;!A
                """, strategy));
    }

    @Test
    void theFeatureOfAnEnumerationHasAUniqueName() throws Exception {
        assertEquals(
                "features STANDARD_MODEL_NAME optional A E alternative \"E#E\" y constraints E <=> !A",
                toUvl("""
                A;A?;Boolean;true | false;;;true
                E;E?;Enumeration;E | y;1:1;;!A
                """, STRATEGY.ONE_WAY));
    }

    @ParameterizedTest
    @EnumSource(STRATEGY.class)
    void numbersAndTextsAreOptional(STRATEGY strategy) throws Exception {
        assertEquals(
                "features STANDARD_MODEL_NAME optional A Real N String T constraints N <=> !A "
                        + "N => (N >= 0 & N <= 5) T <=> !A",
                toUvl("""
                A;A?;Boolean;true | false;;;true
                N;N?;Double;0 - 5;;;!A
                T;T?;String;;;;!A
                """, strategy));
    }

    /** In DOPLER, a decision is also taken if a rule sets it. Such decisions are often never visible. */
    @ParameterizedTest
    @EnumSource(STRATEGY.class)
    void aRuleCanSetADecisionThatIsNotVisible(STRATEGY strategy) throws Exception {
        assertEquals(
                "features STANDARD_MODEL_NAME optional A E alternative x y constraints A => x E <=> A",
                toUvl("""
                A;A?;Boolean;true | false;;"if (A) {E = x;}";true
                E;E?;Enumeration;x | y;1:1;;false
                """, strategy));
    }

    @Test
    void theRulesOfADecisionThatIsNotTakenHaveNoEffect() throws Exception {
        assertEquals("(!A & !B) => A B => !A", getConstraints("""
                A;A?;Boolean;true | false;;;true
                B;B?;Boolean;true | false;;"if (!B) {A = true;}";!A
                """, STRATEGY.ONE_WAY));
        // The condition already requires B
        assertEquals("B => !A B => C", getConstraints("""
                A;A?;Boolean;true | false;;;true
                B;B?;Boolean;true | false;;"if (B) {C = true;}";!A
                C;C?;Boolean;true | false;;;true
                """, STRATEGY.ONE_WAY));
    }

    @Test
    void theExampleOfTheReadme() throws Exception {
        assertEquals(
                "features STANDARD_MODEL_NAME optional Display alternative Big Small Phone Radio constraints "
                        + "Display <=> ((Phone & !Radio) | Radio) Phone => !Radio Radio => Big",
                toUvl("""
                Radio;Radio?;Boolean;true | false;;"if (Radio) {Display = Big;}";true
                Phone;Phone?;Boolean;true | false;;;!Radio
                Display;Which display?;Enumeration;Small | Big;1:1;;Phone && !Radio
                """, STRATEGY.ONE_WAY));
    }

    @Test
    void isTakenCanNotDependOnItself() {
        assertThrows(CanNotBeTranslatedException.class, () -> toUvl("""
                A;A?;Boolean;true | false;;;isTaken(B)
                B;B?;Boolean;true | false;;;isTaken(A)
                """, STRATEGY.ONE_WAY));
    }

    /** The library also allows Bluetooth without the radio, because a rule can set a decision that is not visible. */
    @ParameterizedTest
    @EnumSource(STRATEGY.class)
    void aRuleCanSetADecisionWithAParent(STRATEGY strategy) throws Exception {
        assertEquals(
                "features STANDARD_MODEL_NAME optional Bluetooth Radio Sport "
                        + "constraints Bluetooth => (Radio | Sport) Sport => Bluetooth",
                toUvl(CAR.formatted(""), strategy));
    }

    @ParameterizedTest
    @EnumSource(STRATEGY.class)
    void theParentStaysIfTheRuleSetsItToo(STRATEGY strategy) throws Exception {
        assertEquals(
                "features STANDARD_MODEL_NAME optional Radio optional Bluetooth Sport "
                        + "constraints Sport => Bluetooth",
                toUvl(CAR.formatted("Radio = true;"), strategy));
    }

    @Test
    void anEnumerationWithAParentGetsItsFeature() throws Exception {
        assertEquals(
                "features STANDARD_MODEL_NAME optional A B E alternative x y " + "constraints A => x E <=> (B | A)",
                toUvl("""
                A;A?;Boolean;true | false;;"if (A) {E = x;}";true
                B;B?;Boolean;true | false;;;true
                E;E?;Enumeration;x | y;1:1;;B
                """, STRATEGY.ONE_WAY));
    }

    /** The own rule allows E, but it only has an effect if E is already taken. */
    @Test
    void theOwnRuleOfADecision() throws Exception {
        assertEquals(
                "features STANDARD_MODEL_NAME optional A B E alternative x y "
                        + "constraints (E & A) => x B => E E => (B | A)",
                toUvl("""
                A;A?;Boolean;true | false;;;true
                B;B?;Boolean;true | false;;;true
                E;E?;Enumeration;x | y;1:1;"if (A) {E = x;}";B
                """, STRATEGY.ONE_WAY));
    }

    @Test
    void theRulesOfADecisionWithAParentNeedTheParent() throws Exception {
        assertEquals("(A & !B) => C", getConstraints("""
                A;A?;Boolean;true | false;;;true
                B;B?;Boolean;true | false;;"if (!B) {C = true;}";A
                C;C?;Boolean;true | false;;;true
                """, STRATEGY.ONE_WAY));
    }

    @Test
    void uvlRulesAlsoSelectTheParents() throws Exception {
        String uvl = """
                features
                    Car
                        optional
                            Sport
                            Radio
                                optional
                                    Bluetooth
                constraints
                    Sport => Bluetooth
                """;
        assertEquals("if (Sport) {Bluetooth = true;Radio = true;}", getRule(toDopler(uvl, STRATEGY.ONE_WAY), "Sport"));

        String roundtrip = toDopler(uvl, STRATEGY.ROUNDTRIP);
        assertEquals(
                "features Car optional Radio optional Bluetooth Sport constraints Sport => Bluetooth",
                toUvl(roundtrip.substring(roundtrip.indexOf('\n') + 1), STRATEGY.ONE_WAY));
    }

    /** B is not taken without A, so the rule can not only be there. */
    @Test
    void uvlRulesAreAtADecisionThatIsTaken() throws Exception {
        String dopler = toDopler("""
                features
                    Car
                        optional
                            C
                            A
                                optional
                                    B
                constraints
                    B | C
                """, STRATEGY.ONE_WAY);
        assertEquals("if (!B) {C = true;}", getRule(dopler, "C"));
        assertEquals("", getRule(dopler, "B"));
    }

    private String toDopler(String uvl, STRATEGY strategy) throws Exception {
        return plugin.getSerializer()
                .serialize(plugin.getTransformer().transform(new UVLModelFactory().parse(uvl), "Car", strategy, false));
    }

    private String getRule(String dopler, String id) {
        return dopler.lines()
                .map(line -> line.split(";", 6))
                .filter(cells -> cells[0].equals(id))
                .map(cells -> cells[5].substring(0, cells[5].lastIndexOf(';')).replace("\"", ""))
                .findFirst()
                .orElseThrow();
    }

    private String getConstraints(String decisions, STRATEGY strategy) throws Exception {
        String[] parts = toUvl(decisions, strategy).split(" constraints ");
        return 2 == parts.length ? parts[1] : "";
    }

    /** The UVL library writes !(A) instead of !A. This does not matter here. */
    private String toUvl(String decisions, STRATEGY strategy) throws Exception {
        Dopler decisionModel = plugin.getDeserializer().deserialize(HEADER + decisions, new CsvFormat());
        FeatureModel model = plugin.getTransformer().transform(decisionModel, "Car", strategy, false);
        assertDoesNotThrow(() -> new UVLModelFactory().parse(model.toString()));
        return TestUtils.toLineWithoutMetadata(model)
                .replaceAll("!\\((\\w+)\\)", "!$1")
                .trim();
    }
}
