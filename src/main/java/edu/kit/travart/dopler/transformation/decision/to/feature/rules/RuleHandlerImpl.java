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
import edu.kit.dopler.model.basic.Rule;
import edu.kit.travart.dopler.transformation.util.FeatureFinder;
import edu.kit.travart.dopler.transformation.util.FeatureIndex;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/** Implementation of {@link RuleHandler}. */
public class RuleHandlerImpl implements RuleHandler {

    private final ConditionHandler conditionHandler;
    private final ActionHandler actionHandler;
    private final FeatureFinder featureFinder;

    /**
     * Constructor of {@link RuleHandlerImpl}.
     *
     * @param conditionHandler {@link ConditionHandler}
     * @param actionHandler    {@link ActionHandler}
     * @param featureFinder    {@link FeatureFinder}
     */
    public RuleHandlerImpl(ConditionHandler conditionHandler, ActionHandler actionHandler,
                           FeatureFinder featureFinder) {
        this.conditionHandler = conditionHandler;
        this.actionHandler = actionHandler;
        this.featureFinder = featureFinder;
    }

    @Override
    public void handleRules(FeatureModel featureModel, List<Rule> allRules) {
        //Rules only add constraints, the features stay the same
        FeatureIndex features = featureFinder.createIndex(featureModel.getRootFeature());
        for (Rule rule : allRules) {
            handleRule(featureModel, features, rule);
        }

        //Sort constraints
        featureModel.getOwnConstraints().sort(Comparator.comparing(constraint -> constraint.toString(true, "")));
    }

    private void handleRule(FeatureModel featureModel, FeatureIndex features, Rule rule) {
        Optional<Constraint> left = conditionHandler.handleCondition(rule.getCondition());
        Constraint right = actionHandler.createRight(features, rule.getActions());

        Constraint newConstraint;
        if (left.isPresent()) {
            // constraint: 'left -> right'
            newConstraint = new ImplicationConstraint(left.get(), right);
        } else {
            // constraint: 'right'
            newConstraint = right;
        }
        // Check if constraint already exists before adding
        boolean constraintExists = featureModel.getOwnConstraints().stream()
            .anyMatch(existingConstraint -> existingConstraint.equals(newConstraint));
        if (!constraintExists) {
            featureModel.getOwnConstraints().add(newConstraint);
        }
    }
}
