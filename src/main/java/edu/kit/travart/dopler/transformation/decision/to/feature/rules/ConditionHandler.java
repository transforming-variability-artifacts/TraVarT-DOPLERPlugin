/*******************************************************************************
 * SPDX-License-Identifier: MPL-2.0
 * <p>
 * This Source Code Form is subject to the terms of the Mozilla
 * Public License, v. 2.0. If a copy of the MPL was not distributed
 * with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 * <p>
 * Contributors:
 *    @author Yannick Kraml
 *    @author Kevin Feichtinger
 * <p>
 * Copyright 2024 Karlsruhe Institute of Technology (KIT)
 * KASTEL - Dependability of Software-intensive Systems
 *******************************************************************************/
package edu.kit.travart.dopler.transformation.decision.to.feature.rules;

import de.vill.model.Feature;
import edu.kit.dopler.model.Dopler;
import edu.kit.dopler.model.decisions.IDecision;
import edu.kit.dopler.model.expressions.IExpression;
import edu.kit.travart.dopler.transformation.decision.to.feature.DecisionFeatures;
import edu.kit.travart.dopler.transformation.decision.to.feature.OwnedRule;

/** This interface is responsible for translating the condition of a given {@link Rule}. */
public interface ConditionHandler {

    /**
     * Translates the given condition of a rule or the visibility of a decision.
     *
     * @param features  {@link DecisionFeatures} of the {@link Dopler} model
     * @param condition Condition to translate.
     *
     * @return translated {@link Condition}
     */
    Condition handleCondition(DecisionFeatures features, IExpression condition);

    /**
     * Creates the {@link Condition} that is true if a rule has an effect: its condition is true, and its decision is
     * taken.
     *
     * @param features {@link DecisionFeatures} of the {@link Dopler} model
     * @param rule     {@link OwnedRule}
     *
     * @return {@link Condition}. The decision is only part of it if the tree does not already guarantee that it is taken
     */
    Condition handleRule(DecisionFeatures features, OwnedRule rule);

    /**
     * Creates the {@link Condition} that says why a decision is taken: it is visible, or a rule sets it.
     *
     * @param features {@link DecisionFeatures} of the {@link Dopler} model
     * @param decision {@link IDecision}
     * @param withOwnRules true to also use the rules of the decision itself. They allow that it is taken, but they do
     *                     not require it, because they only have an effect if it is already taken
     *
     * @return {@link Condition} for the constraint of the decision
     */
    Condition handleReasons(DecisionFeatures features, IDecision<?> decision, boolean withOwnRules);

    /**
     * Checks if a decision can only be selected when it is visible. If a rule can select it when it is not visible, the
     * {@link Feature} can not be below the one of its visibility.
     *
     * @param features {@link DecisionFeatures} of the {@link Dopler} model
     * @param decision {@link IDecision} with a visibility that is a parent
     *
     * @return true if the visibility can be the parent
     */
    boolean isOnlySelectedIfVisible(DecisionFeatures features, IDecision<?> decision);
}
