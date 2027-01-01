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

import at.jku.cps.travart.core.common.IModelTransformer.STRATEGY;
import at.jku.cps.travart.core.common.IPlugin;
import de.vill.main.UVLModelFactory;
import de.vill.model.FeatureModel;
import edu.kit.dopler.model.Dopler;
import edu.kit.travart.dopler.plugin.CsvFormat;
import edu.kit.travart.dopler.plugin.DoplerPluginImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Numbers and strings in rules, visibilities and ranges of a decision model become UVL constraints. */
class NumberAndStringTest {

    private static final String HEADER = "ID;Question;Type;Range;Cardinality;Constraint/Rule;Visible/relevant if\n";

    private static final String DECISIONS = """
            A;A?;Boolean;true | false;;"%s";true
            B;B?;Boolean;true | false;;;true
            N;N?;Double;;;;true
            T;T?;String;;;;true
            O;O?;Double;;;;B
            """;

    private final IPlugin<Dopler> plugin = new DoplerPluginImpl();

    /** N and M are always taken, O only with A. */
    @ParameterizedTest
    @CsvSource(
            delimiter = ';',
            quoteCharacter = '"',
            value = {
                "N > 5;D => N > 5",
                "N < 5;D => N < 5",
                "N = 5;D => N == 5",
                "5 < N;D => N > 5",
                "N = 5 || N > 5;D => N >= 5",
                "N < 5 || N = 5;D => N <= 5",
                "!(N > 5);D => !(N > 5)",
                "N > M;D => N > M",
                "T = 'a b';D => T == 'a b'",
                "O > 5;D => (O & O > 5)",
                "O < 5;D => ((O & O < 5) | !O)",
                "O = 0;D => ((O & O == 0) | !O)",
                "O < N;D => ((O & O < N) | (!O & N > 0))",
                "2.0 > 1.0;\"\"",
                "1.0 = 2.0;!D"
            })
    void comparisons(String condition, String constraint) throws Exception {
        assertEquals(constraint, getConstraints("""
                A;A?;Boolean;true | false;;;true
                N;N?;Double;;;;true
                M;M?;Double;;;;true
                T;T?;String;;;;true
                O;O?;Double;;;;A
                D;D?;Boolean;true | false;;;""" + condition));
    }

    @ParameterizedTest
    @CsvSource(
            delimiter = ';',
            quoteCharacter = '"',
            value = {
                "N = 5;A => N == 5",
                "T = 'a b';A => T == 'a b'",
                "T = '';A => len(T) == 0",
                "O = 5;A => O & O == 5",
                "N = 1.5;A => N == 1.5"
            })
    void actions(String action, String constraint) throws Exception {
        // If the rule sets O, then O also gets a constraint for its visibility
        assertEquals(
                constraint,
                getConstraints(DECISIONS.formatted("if (A) {" + action + ";}")).replace(" O <=> (B | A)", ""));
    }

    /** This is how a UVL constraint with an attribute is written in DOPLER. */
    @Test
    void twoValuesMeanThatTheConditionIsFalse() throws Exception {
        assertEquals("N < 5", getConstraints(DECISIONS.formatted("if (!(N < 5)) {N = 1;N = -1;}")));
        assertEquals("!B", getConstraints(DECISIONS.formatted("if (B) {A = true;A = false;}")));
    }

    @Test
    void allowHasNoEffect() throws Exception {
        assertEquals("A => !x", getConstraints("""
                A;A?;Boolean;true | false;;"if (A) {allow(E.y);}if (A) {disAllow(E.x);}";true
                E;E?;Enumeration;x | y;1:1;;true
                """));
    }

    @Test
    void ranges() throws Exception {
        assertEquals("N >= 0 & N <= 100 O => (O >= 1.5 & O <= 3)", getConstraints("""
                A;A?;Boolean;true | false;;;true
                N;N?;Double;0 - 100;;;true
                O;O?;Double;1.5 - 3;;;A
                """));
    }

    /** O is only taken when A is true. */
    @ParameterizedTest
    @CsvSource(
            delimiterString = " -> ",
            value = {
                "0 - 2 | 5 - 8 -> (N >= 0 & N <= 2) | (N >= 5 & N <= 8) O => ((O >= 0 & O <= 2) | (O >= 5 & O <= 8))",
                "0 - 2 | 5 -> (N >= 0 & N <= 2) | N == 5 O => ((O >= 0 & O <= 2) | O == 5)",
                "1 | 3 | 5 -> N == 1 | N == 3 | N == 5 O => (O == 1 | O == 3 | O == 5)",
                "5 -> N == 5 O => (O == 5)",
                "-5 - -2 -> N >= -5 & N <= -2 O => (O >= -5 & O <= -2)",
                "-5 - 2 | 4 -> (N >= -5 & N <= 2) | N == 4 O => ((O >= -5 & O <= 2) | O == 4)",
                "-3 | -1 -> N == -3 | N == -1 O => (O == -3 | O == -1)"
            })
    void severalRanges(String range, String constraints) throws Exception {
        assertEquals(constraints, getConstraints("""
                A;A?;Boolean;true | false;;;true
                N;N?;Double;%s;;;true
                O;O?;Double;%s;;;A
                """.formatted(range, range)));
    }

    @Test
    void theExampleOfTheReadme() throws Exception {
        assertEquals(
                "features STANDARD_MODEL_NAME mandatory Real Limit optional Discount String Name constraints "
                        + "Discount => (Name & Name == 'KIT') Limit > 50 => Name Limit >= 0 & Limit <= 100",
                toUvl("""
                Limit;How much?;Double;0 - 100;;"if (Limit > 50) {Insurance = true;}";true
                Insurance;Insurance?;Boolean;true | false;;;true
                Name;What name?;String;;;;Insurance
                Discount;Discount?;Boolean;true | false;;;Name = 'KIT'
                """, STRATEGY.ONE_WAY));
    }

    /** Before, N was lost, because M also took the place of A. */
    @Test
    void allNumbersBelowADecisionStay() throws Exception {
        assertEquals("features STANDARD_MODEL_NAME optional Real N mandatory Real M", toUvl("""
                A;A?;Boolean;true | false;;;true
                N;N?;Double;;;;A
                M;M?;Double;;;;A
                """, STRATEGY.ONE_WAY));
    }

    private String getConstraints(String decisions) throws Exception {
        String[] parts = toUvl(decisions, STRATEGY.ROUNDTRIP).split(" constraints ");
        return 2 == parts.length ? parts[1] : "";
    }

    /** The UVL library writes !(A) instead of !A. This does not matter here. */
    private String toUvl(String decisions, STRATEGY strategy) throws Exception {
        Dopler decisionModel = plugin.getDeserializer().deserialize(HEADER + decisions, new CsvFormat());
        FeatureModel model = plugin.getTransformer().transform(decisionModel, "Car", strategy, false);
        assertDoesNotThrow(() -> new UVLModelFactory().parse(model.toString()));
        return model.toString()
                .replaceAll("\\s+", " ")
                .replaceAll("!\\((\\w+)\\)", "!$1")
                .trim();
    }
}
