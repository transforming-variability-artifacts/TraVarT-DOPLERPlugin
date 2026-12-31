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

import de.vill.model.FeatureModel;
import de.vill.model.constraint.Constraint;
import de.vill.model.constraint.ImplicationConstraint;
import edu.kit.dopler.model.actions.IAction;
import edu.kit.dopler.model.basic.Rule;
import edu.kit.travart.dopler.transformation.decision.to.feature.DecisionFeatures;

import java.util.Set;

/** This interface is responsible for translating the actions of a given {@link Rule}. */
public interface ActionHandler {

    /**
     * Translates the given {@link IAction}s and creates a single {@link Constraint} with it. This {@link Constraint}
     * will be the right side of a {@link ImplicationConstraint}.
     *
     * @param featureModel {@link FeatureModel} to which the {@link Constraint} is added
     * @param features     {@link DecisionFeatures} of the decisions and values
     * @param actions      {@link IAction}s from which the right side is generated
     *
     * @return Translated {@link Condition}. It is always true if the actions have no effect, and always false if they set
     * different values for a decision that can only have one
     */
    Condition createRight(FeatureModel featureModel, DecisionFeatures features, Set<IAction> actions);
}
