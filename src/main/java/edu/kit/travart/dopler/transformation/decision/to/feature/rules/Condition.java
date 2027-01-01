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
package edu.kit.travart.dopler.transformation.decision.to.feature.rules;

import de.vill.model.constraint.AndConstraint;
import de.vill.model.constraint.Constraint;
import de.vill.model.constraint.EquivalenceConstraint;
import de.vill.model.constraint.NotConstraint;
import de.vill.model.constraint.OrConstraint;
import de.vill.model.constraint.ParenthesisConstraint;

/**
 * A translated condition. It is always true, always false, or a {@link Constraint}. UVL has no constraint for the
 * first two.
 */
public final class Condition {

    private final Constraint constraint;
    private final boolean value;

    /**
     * Creates a {@link Condition} that depends on the configuration.
     *
     * @param constraint {@link Constraint} of the condition
     */
    public Condition(Constraint constraint) {
        this.constraint = constraint;
        this.value = false;
    }

    /**
     * Creates a {@link Condition} that always has the same value.
     *
     * @param value value of the condition
     */
    public Condition(boolean value) {
        this.constraint = null;
        this.value = value;
    }

    /** Returns true if the condition is true in every configuration. */
    public boolean isTrue() {
        return null == constraint && value;
    }

    /** Returns true if the condition is false in every configuration. */
    public boolean isFalse() {
        return null == constraint && !value;
    }

    /**
     * Returns the {@link Constraint} of the condition.
     *
     * @return {@link Constraint}
     *
     * @throws IllegalStateException when the condition always has the same value
     */
    public Constraint constraint() {
        if (null == constraint) {
            throw new IllegalStateException("The condition is always " + value);
        }
        return constraint;
    }

    /**
     * Compares the constraints of two conditions.
     *
     * @param other other {@link Condition}
     *
     * @return true if both have the same {@link Constraint}
     */
    public boolean hasSameConstraint(Condition other) {
        return null != constraint && constraint.equals(other.constraint);
    }

    /**
     * Negates the condition.
     *
     * @return negated {@link Condition}
     */
    public Condition not() {
        if (null == constraint) {
            return new Condition(!value);
        }
        return new Condition(
                constraint instanceof NotConstraint not ? not.getContent() : new NotConstraint(constraint));
    }

    /**
     * Connects both conditions with a logical and.
     *
     * @param other other {@link Condition}
     *
     * @return {@link Condition} that is true if both are true
     */
    public Condition and(Condition other) {
        if (isTrue() || other.isFalse()) {
            return other;
        }
        if (isFalse() || other.isTrue() || constraint.equals(other.constraint)) {
            return this;
        }
        return new Condition(new ParenthesisConstraint(new AndConstraint(constraint, other.constraint)));
    }

    /**
     * Connects both conditions with a logical or.
     *
     * @param other other {@link Condition}
     *
     * @return {@link Condition} that is true if at least one is true
     */
    public Condition or(Condition other) {
        if (isFalse() || other.isTrue()) {
            return other;
        }
        if (isTrue() || other.isFalse() || constraint.equals(other.constraint)) {
            return this;
        }
        return new Condition(new ParenthesisConstraint(new OrConstraint(constraint, other.constraint)));
    }

    /**
     * Compares both conditions.
     *
     * @param other other {@link Condition}
     *
     * @return {@link Condition} that is true if both have the same value
     */
    public Condition isEqualTo(Condition other) {
        if (null == constraint) {
            return value ? other : other.not();
        }
        if (null == other.constraint) {
            return other.value ? this : not();
        }
        return new Condition(new ParenthesisConstraint(new EquivalenceConstraint(constraint, other.constraint)));
    }
}
