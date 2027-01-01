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

import de.vill.model.constraint.AndConstraint;
import de.vill.model.constraint.Constraint;
import de.vill.model.constraint.EquivalenceConstraint;
import de.vill.model.constraint.ImplicationConstraint;
import de.vill.model.constraint.NotConstraint;
import de.vill.model.constraint.OrConstraint;
import de.vill.model.constraint.ParenthesisConstraint;
import java.math.BigInteger;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/** Implementation of {@link ConstraintSplitter}. */
public class ConstraintSplitterImpl implements ConstraintSplitter {

    /** Number of conjunctions in the DNF of a constraint, and in the DNF of its negation. */
    private record DnfSize(BigInteger size, BigInteger negatedSize) {

        DnfSize negate() {
            return new DnfSize(negatedSize, size);
        }

        DnfSize and(DnfSize other) {
            return new DnfSize(size.multiply(other.size), negatedSize.add(other.negatedSize));
        }

        DnfSize or(DnfSize other) {
            return negate().and(other.negate()).negate();
        }
    }

    @Override
    public List<Constraint> split(Constraint constraint) {
        List<Constraint> result = new ArrayList<>();
        Deque<Constraint> open = new ArrayDeque<>(List.of(constraint));
        while (!open.isEmpty()) {
            Constraint current = open.pop();
            List<Constraint> parts = findParts(current);
            if (getTotalSize(parts).compareTo(getDnfSize(current).size()) < 0) {
                parts.reversed().forEach(open::push);
            } else {
                result.add(current);
            }
        }
        return result;
    }

    private BigInteger getTotalSize(List<Constraint> constraints) {
        return constraints.stream()
                .map(constraint -> getDnfSize(constraint).size())
                .reduce(BigInteger.ZERO, BigInteger::add);
    }

    /** Calculates the size without creating the DNF. */
    private DnfSize getDnfSize(Constraint constraint) {
        return switch (constraint) {
            case ParenthesisConstraint parenthesis -> getDnfSize(parenthesis.getContent());
            case NotConstraint not -> getDnfSize(not.getContent()).negate();
            case AndConstraint and ->
                and.getConstraintSubParts().stream()
                        .map(this::getDnfSize)
                        .reduce(DnfSize::and)
                        .orElseThrow();
            case OrConstraint or ->
                or.getConstraintSubParts().stream()
                        .map(this::getDnfSize)
                        .reduce(DnfSize::or)
                        .orElseThrow();
            case ImplicationConstraint implication ->
                getDnfSize(implication.getLeft()).negate().or(getDnfSize(implication.getRight()));
            case EquivalenceConstraint equivalence -> {
                DnfSize left = getDnfSize(equivalence.getLeft());
                DnfSize right = getDnfSize(equivalence.getRight());
                yield left.negate().or(right).and(right.negate().or(left));
            }
            default -> new DnfSize(BigInteger.ONE, BigInteger.ONE);
        };
    }

    private List<Constraint> findParts(Constraint constraint) {
        List<Constraint> conjuncts = findConjuncts(constraint, true);
        if (1 < conjuncts.size()) {
            return conjuncts;
        }
        // It is a disjunction. Its parts are the negated conjuncts of its negation
        return distribute(findConjuncts(constraint, false).stream()
                .map(part -> findConjuncts(part, false))
                .toList());
    }

    /**
     * Finds the constraints that must all be true so that the given one has the given value.
     *
     * @param constraint {@link Constraint}
     * @param value      value that the constraint should have
     *
     * @return the parts, or only one constraint if there are none
     */
    private List<Constraint> findConjuncts(Constraint constraint, boolean value) {
        return switch (constraint) {
            case ParenthesisConstraint parenthesis -> findConjuncts(parenthesis.getContent(), value);
            case NotConstraint not -> findConjuncts(not.getContent(), !value);
            case AndConstraint and
            when value ->
                and.getConstraintSubParts().stream()
                        .flatMap(part -> findConjuncts(part, true).stream())
                        .toList();
            case OrConstraint or
            when !value ->
                or.getConstraintSubParts().stream()
                        .flatMap(part -> findConjuncts(part, false).stream())
                        .toList();
            case ImplicationConstraint implication
            when !value ->
                Stream.concat(
                                findConjuncts(implication.getLeft(), true).stream(),
                                findConjuncts(implication.getRight(), false).stream())
                        .toList();
            case EquivalenceConstraint equivalence
            when value ->
                List.of(
                        new ImplicationConstraint(equivalence.getLeft(), equivalence.getRight()),
                        new ImplicationConstraint(equivalence.getRight(), equivalence.getLeft()));
            default -> List.of(value ? constraint : new NotConstraint(constraint));
        };
    }

    /**
     * {@code (A & B) | (C & D & E) ~> (A & B) | C, (A & B) | D, (A & B) | E}. Only one conjunction is distributed, the
     * one with the smallest result.
     */
    private List<Constraint> distribute(List<List<Constraint>> conjunctions) {
        List<BigInteger> sizes =
                conjunctions.stream().map(this::getDnfSizeOfConjunction).toList();
        BigInteger sum = sizes.stream().reduce(BigInteger.ZERO, BigInteger::add);
        int best = 0;
        BigInteger bestSize = null;
        for (int i = 0; i < conjunctions.size(); i++) {
            List<Constraint> conjunction = conjunctions.get(i);
            // Each part gets a copy of all the other conjunctions
            BigInteger size = sum.subtract(sizes.get(i))
                    .multiply(BigInteger.valueOf(conjunction.size()))
                    .add(getTotalSize(conjunction));
            if (null == bestSize || size.compareTo(bestSize) < 0) {
                best = i;
                bestSize = size;
            }
        }

        List<List<Constraint>> others = new ArrayList<>(conjunctions);
        others.remove(best);
        Optional<Constraint> rest = others.stream()
                .map(conjunction ->
                        conjunction.stream().reduce(AndConstraint::new).orElseThrow())
                .reduce(OrConstraint::new);
        return conjunctions.get(best).stream()
                .map(part -> rest.<Constraint>map(other -> new OrConstraint(other, part))
                        .orElse(part))
                .toList();
    }

    private BigInteger getDnfSizeOfConjunction(List<Constraint> conjunction) {
        return conjunction.stream().map(part -> getDnfSize(part).size()).reduce(BigInteger.ONE, BigInteger::multiply);
    }
}
