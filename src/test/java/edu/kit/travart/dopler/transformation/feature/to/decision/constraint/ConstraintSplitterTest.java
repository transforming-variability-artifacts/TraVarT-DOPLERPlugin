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
 * Copyright 2027 Karlsruhe Institute of Technology (KIT)
 * KASTEL - Dependability of Software-intensive Systems
 *******************************************************************************/
package edu.kit.travart.dopler.transformation.feature.to.decision.constraint;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.vill.main.UVLModelFactory;
import de.vill.model.Feature;
import de.vill.model.constraint.AndConstraint;
import de.vill.model.constraint.Constraint;
import de.vill.model.constraint.EquivalenceConstraint;
import de.vill.model.constraint.ImplicationConstraint;
import de.vill.model.constraint.LiteralConstraint;
import de.vill.model.constraint.NotConstraint;
import de.vill.model.constraint.OrConstraint;
import de.vill.model.constraint.ParenthesisConstraint;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** A constraint is only split if this makes the DNF smaller, and the meaning stays the same. */
class ConstraintSplitterTest {

    private static final List<String> NAMES = List.of("A", "B", "C", "D", "E", "F", "G", "H", "I");

    private final ConstraintSplitter splitter = new ConstraintSplitterImpl();

    @ParameterizedTest
    @ValueSource(
            strings = {
                "A",
                "!A",
                "A => B",
                "A => B & C",
                "A | B | C",
                "A => (B | C) & (D | E)",
                "A <=> B",
                "(A & B) | (C & D) | (E & F) | (G & H)"
            })
    void smallConstraintsStay(String text) throws Exception {
        Constraint constraint = parse(text);
        assertEquals(List.of(constraint), splitter.split(constraint));
    }

    @ParameterizedTest
    @CsvSource({
        "A => (B | C) & (D | E) & (F | G) & (H | I), 4",
        "!(A & ((B & C) | (D & E) | (F & G) | (H & I))), 4",
        "A <=> (B & C) | (D & E) | (F & G) | (H & I), 5"
    })
    void largeConstraintsAreSplit(String text, int size) throws Exception {
        Constraint constraint = parse(text);
        List<Constraint> parts = splitter.split(constraint);
        assertEquals(size, parts.size(), parts.toString());
        assertSameMeaning(constraint, parts);
    }

    @Test
    void randomConstraintsKeepTheirMeaning() {
        Random random = new Random(1);
        int split = 0;
        for (int i = 0; i < 300; i++) {
            Constraint constraint = createRandom(random, 16);
            List<Constraint> parts = splitter.split(constraint);
            assertSameMeaning(constraint, parts);
            split += 1 < parts.size() ? 1 : 0;
        }
        assertTrue(50 < split, "Only " + split + " constraints were split");
    }

    /** The DNF of this constraint has more than 2^1000 conjunctions. */
    @Test
    void veryLargeConstraint() throws Exception {
        String brackets = IntStream.range(0, 1000).mapToObj(i -> "(B | C)").collect(Collectors.joining(" & "));
        assertEquals(1000, splitter.split(parse("A => " + brackets)).size());
    }

    private Constraint parse(String constraint) throws Exception {
        return new UVLModelFactory()
                .parse("features\n\tRoot\n\t\toptional\n\t\t\t" + String.join("\n\t\t\t", NAMES) + "\nconstraints\n\t"
                        + constraint + "\n")
                .getOwnConstraints()
                .getFirst();
    }

    private Constraint createRandom(Random random, int literals) {
        if (1 == literals) {
            return new LiteralConstraint(new Feature(NAMES.get(random.nextInt(NAMES.size()))));
        }
        int size = 1 + random.nextInt(literals - 1);
        Constraint left = createRandom(random, size);
        Constraint right = createRandom(random, literals - size);
        return switch (random.nextInt(6)) {
            case 0, 1 -> new AndConstraint(left, right);
            case 2, 3 -> new OrConstraint(new NotConstraint(left), right);
            case 4 -> new ImplicationConstraint(left, right);
            default -> new EquivalenceConstraint(left, right);
        };
    }

    private void assertSameMeaning(Constraint constraint, List<Constraint> parts) {
        for (int i = 0; i < 1 << NAMES.size(); i++) {
            Set<String> selected = new HashSet<>();
            for (int j = 0; j < NAMES.size(); j++) {
                if (0 != (i & 1 << j)) {
                    selected.add(NAMES.get(j));
                }
            }
            assertEquals(
                    isTrue(constraint, selected),
                    parts.stream().allMatch(part -> isTrue(part, selected)),
                    constraint + " with " + selected);
        }
    }

    private boolean isTrue(Constraint constraint, Set<String> selected) {
        return switch (constraint) {
            case ParenthesisConstraint parenthesis -> isTrue(parenthesis.getContent(), selected);
            case NotConstraint not -> !isTrue(not.getContent(), selected);
            case AndConstraint and -> and.getConstraintSubParts().stream().allMatch(part -> isTrue(part, selected));
            case OrConstraint or -> or.getConstraintSubParts().stream().anyMatch(part -> isTrue(part, selected));
            case ImplicationConstraint implication ->
                !isTrue(implication.getLeft(), selected) || isTrue(implication.getRight(), selected);
            case EquivalenceConstraint equivalence ->
                isTrue(equivalence.getLeft(), selected) == isTrue(equivalence.getRight(), selected);
            case LiteralConstraint literal ->
                selected.contains(literal.getReference().getIdentifier());
            default -> throw new IllegalArgumentException(constraint.toString());
        };
    }
}
