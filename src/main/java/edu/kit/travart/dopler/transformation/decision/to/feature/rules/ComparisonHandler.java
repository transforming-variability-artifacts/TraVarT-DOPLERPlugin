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

import edu.kit.dopler.model.decisions.NumberDecision;
import edu.kit.dopler.model.decisions.ValueDecision;
import edu.kit.dopler.model.expressions.IExpression;
import edu.kit.travart.dopler.transformation.decision.to.feature.DecisionFeatures;

import java.util.Optional;

/** This interface is responsible for translating comparisons of numbers and strings. */
public interface ComparisonHandler {

    /**
     * Translates an expression, if it compares numbers or strings, e.g., {@code Limit > 50}.
     *
     * @param features   {@link DecisionFeatures} of the decisions
     * @param expression {@link IExpression} to translate
     *
     * @return translated {@link Condition}, or empty if it is another expression
     */
    Optional<Condition> handleComparison(DecisionFeatures features, IExpression expression);

    /**
     * Creates the {@link Condition} that a decision has the given value. This also means that it is taken.
     *
     * @param features {@link DecisionFeatures} of the decisions
     * @param decision {@link ValueDecision}
     * @param value    number or string
     *
     * @return {@link Condition}
     */
    Condition handleValue(DecisionFeatures features, ValueDecision<?> decision, Object value);

    /**
     * Creates the {@link Condition} that the value of a decision is in one of its ranges if the decision is taken.
     *
     * @param features {@link DecisionFeatures} of the decisions
     * @param decision {@link NumberDecision}
     *
     * @return {@link Condition}, always true if there is no range
     */
    Condition handleRange(DecisionFeatures features, NumberDecision decision);
}
