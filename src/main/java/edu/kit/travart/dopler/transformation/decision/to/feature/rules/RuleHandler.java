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
import edu.kit.dopler.model.Dopler;
import edu.kit.travart.dopler.transformation.decision.to.feature.DecisionFeatures;
import edu.kit.travart.dopler.transformation.decision.to.feature.OwnedRule;

import java.util.List;

/**
 * This interface is responsible for translating {@link Rule}s inside a {@link Dopler} model to constraints inside a
 * {@link FeatureModel}.
 */
public interface RuleHandler {

    /**
     * Converts the given rules, and the visibilities that are not in the tree, to {@link Constraint}s and adds them to
     * the given {@link FeatureModel}.
     *
     * @param featureModel {@link FeatureModel} to which the {@link Constraint}s are added
     * @param features     {@link DecisionFeatures} of the {@link Dopler} model
     * @param allRules     {@link OwnedRule}s to convert
     */
    void handleRules(FeatureModel featureModel, DecisionFeatures features, List<OwnedRule> allRules);
}
