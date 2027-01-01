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
package edu.kit.travart.dopler.transformation.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.vill.main.UVLModelFactory;
import edu.kit.dopler.model.Dopler;
import edu.kit.dopler.model.basic.Enumeration;
import edu.kit.dopler.model.basic.EnumerationLiteral;
import edu.kit.dopler.model.decisions.BooleanDecision;
import edu.kit.dopler.model.decisions.EnumerationDecision;
import edu.kit.dopler.model.decisions.IDecision;
import edu.kit.dopler.model.expressions.BooleanLiteralExpression;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class IndexedDecisionModelTest {

    private Dopler dopler;
    private IndexedDecisionModel model;

    @BeforeEach
    void createModel() {
        dopler = new Dopler();
        dopler.setDecisions(new LinkedHashSet<>());
        model = new IndexedDecisionModel(
                dopler,
                new FeatureIds(new UVLModelFactory().parse("features\n    A\n"), new DecisionNameHandlerImpl()));
    }

    @Test
    void addedDecisionsAreInTheModel() {
        IDecision<?> a = booleanDecision("A");
        IDecision<?> b = enumDecision("B", "x", "y");
        model.addDecision(a);
        model.addDecision(b);

        assertSame(dopler, model.getModel());
        assertEquals(List.of(a, b), List.copyOf(dopler.getDecisions()));
    }

    @Test
    void findsDecisionsByIdAndValue() {
        IDecision<?> a = booleanDecision("A");
        IDecision<?> b = enumDecision("B", "x", "y");
        model.addDecision(a);
        model.addDecision(b);

        assertSame(a, model.findDecisionById("A").orElseThrow());
        assertSame(b, model.findDecisionById("B").orElseThrow());
        assertSame(b, model.findDecisionByValue("x").orElseThrow());
        assertSame(b, model.findDecisionByValue("y").orElseThrow());
    }

    @Test
    void idsAndValuesAreNotMixed() {
        model.addDecision(booleanDecision("A"));
        model.addDecision(enumDecision("B", "x"));

        assertTrue(model.findDecisionByValue("A").isEmpty());
        assertTrue(model.findDecisionById("x").isEmpty());
        assertTrue(model.findDecisionById("unknown").isEmpty());
    }

    @Test
    void theFirstDecisionWithTheSameIdOrValueIsFound() {
        IDecision<?> first = enumDecision("A", "x");
        IDecision<?> second = enumDecision("B", "x");
        model.addDecision(first);
        model.addDecision(second);
        model.addDecision(booleanDecision("A"));

        assertEquals(3, dopler.getDecisions().size());
        assertSame(first, model.findDecisionById("A").orElseThrow());
        assertSame(first, model.findDecisionByValue("x").orElseThrow());
    }

    /** The set of the model ignores an equal decision, so its values must not be found. */
    @Test
    void anEqualDecisionIsIgnored() {
        IDecision<?> first = enumDecision("A", "x");
        model.addDecision(first);
        model.addDecision(enumDecision("A", "y"));

        assertEquals(1, dopler.getDecisions().size());
        assertSame(first, model.findDecisionById("A").orElseThrow());
        assertTrue(model.findDecisionByValue("y").isEmpty());
    }

    private static IDecision<?> booleanDecision(String id) {
        return new BooleanDecision(id, id + "?", "", new BooleanLiteralExpression(true), new LinkedHashSet<>());
    }

    private static IDecision<?> enumDecision(String id, String... values) {
        Set<EnumerationLiteral> literals = new LinkedHashSet<>();
        for (String value : values) {
            literals.add(new EnumerationLiteral(value));
        }
        return new EnumerationDecision(
                id,
                id + "?",
                "",
                new BooleanLiteralExpression(true),
                new LinkedHashSet<>(),
                new Enumeration(literals),
                1,
                1);
    }
}
