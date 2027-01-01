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

import at.jku.cps.travart.core.helpers.TraVarTUtils;
import de.vill.model.Feature;
import de.vill.model.FeatureModel;
import de.vill.model.constraint.Constraint;
import de.vill.model.constraint.EquivalenceConstraint;
import de.vill.model.constraint.ImplicationConstraint;
import edu.kit.dopler.model.decisions.BooleanDecision;
import edu.kit.dopler.model.decisions.IDecision;
import edu.kit.dopler.model.decisions.NumberDecision;
import edu.kit.travart.dopler.transformation.decision.to.feature.DecisionFeatures;
import edu.kit.travart.dopler.transformation.decision.to.feature.OwnedRule;
import java.util.Comparator;
import java.util.List;

/** Implementation of {@link RuleHandler}. */
public class RuleHandlerImpl implements RuleHandler {

    private final ConditionHandler conditionHandler;
    private final ActionHandler actionHandler;
    private final ComparisonHandler comparisonHandler;

    /**
     * Constructor of {@link RuleHandlerImpl}.
     *
     * @param conditionHandler  {@link ConditionHandler}
     * @param actionHandler     {@link ActionHandler}
     * @param comparisonHandler {@link ComparisonHandler}
     */
    public RuleHandlerImpl(
            ConditionHandler conditionHandler, ActionHandler actionHandler, ComparisonHandler comparisonHandler) {
        this.conditionHandler = conditionHandler;
        this.actionHandler = actionHandler;
        this.comparisonHandler = comparisonHandler;
    }

    @Override
    public void handleRules(FeatureModel featureModel, DecisionFeatures features, List<OwnedRule> allRules) {
        for (OwnedRule rule : allRules) {
            handleRule(featureModel, features, rule);
        }
        for (IDecision<?> decision : features.getConditionalDecisions()) {
            handleVisibility(featureModel, features, decision);
        }
        for (IDecision<?> decision : features.getDecisions()) {
            if (decision instanceof NumberDecision number) {
                addImplication(featureModel, new Condition(true), comparisonHandler.handleRange(features, number));
            }
        }

        // Sort constraints
        featureModel.getOwnConstraints().sort(Comparator.comparing(constraint -> constraint.toString(true, "")));
    }

    private void handleRule(FeatureModel featureModel, DecisionFeatures features, OwnedRule ownedRule) {
        Condition left = conditionHandler.handleRule(features, ownedRule);
        if (left.isFalse()) {
            return;
        }

        Condition right = actionHandler.createRight(
                featureModel, features, ownedRule.rule().getActions());
        if (left.isTrue() && right.isFalse()) {
            // The model has no configuration. UVL has no constraint that is always false.
            right = createRootCondition(featureModel).not();
        }
        if (features.isImplied(left, right)) {
            return; // The tree already guarantees it
        }
        // constraint: 'left -> right', or only 'right' if the rule always has an effect
        addImplication(featureModel, left, right);
    }

    private Condition createRootCondition(FeatureModel featureModel) {
        return new Condition(
                TraVarTUtils.createLiteral(featureModel.getRootFeature().getFeatureName()));
    }

    private Condition createFeatureCondition(DecisionFeatures features, IDecision<?> decision) {
        return new Condition(TraVarTUtils.createLiteral(
                features.findFeature(decision).map(Feature::getFeatureName).orElseThrow()));
    }

    /** The feature of a boolean decision can stay unselected. The others are selected exactly when they are taken. */
    private void handleVisibility(FeatureModel featureModel, DecisionFeatures features, IDecision<?> decision) {
        Condition feature = createFeatureCondition(features, decision);
        Condition allowed = conditionHandler.handleReasons(features, decision, true);
        Condition required = decision instanceof BooleanDecision
                ? new Condition(false)
                : conditionHandler.handleReasons(features, decision, false);

        if (!allowed.isTrue() && !allowed.isFalse() && allowed.hasSameConstraint(required)) {
            addConstraint(featureModel, new EquivalenceConstraint(feature.constraint(), allowed.constraint()));
            return;
        }
        addImplication(featureModel, feature, allowed);
        addImplication(featureModel, required, feature);
    }

    private void addImplication(FeatureModel featureModel, Condition left, Condition right) {
        if (left.isFalse() || right.isTrue()) {
            return;
        }
        if (left.isTrue()) {
            addConstraint(featureModel, right.constraint());
        } else if (right.isFalse()) {
            addConstraint(featureModel, left.not().constraint());
        } else {
            addConstraint(featureModel, new ImplicationConstraint(left.constraint(), right.constraint()));
        }
    }

    private void addConstraint(FeatureModel featureModel, Constraint newConstraint) {
        // Check if constraint already exists before adding
        boolean constraintExists = featureModel.getOwnConstraints().stream()
                .anyMatch(existingConstraint -> existingConstraint.equals(newConstraint));
        if (!constraintExists) {
            featureModel.getOwnConstraints().add(newConstraint);
        }
    }
}
