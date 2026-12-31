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
     * Creates the {@link Condition} that is true if the given decision is taken.
     *
     * @param features {@link DecisionFeatures} of the {@link Dopler} model
     * @param decision {@link IDecision}
     *
     * @return {@link Condition}, if possible only with the {@link Feature} of the decision
     */
    Condition handleTaken(DecisionFeatures features, IDecision<?> decision);

    /**
     * Creates the {@link Condition} that says why a decision is taken: it is visible, or an active rule sets it.
     *
     * @param features {@link DecisionFeatures} of the {@link Dopler} model
     * @param decision {@link IDecision}
     *
     * @return {@link Condition} without the {@link Feature} of the decision itself, except for a rule of a boolean
     * decision that sets the decision itself
     */
    Condition handleReasons(DecisionFeatures features, IDecision<?> decision);
}
