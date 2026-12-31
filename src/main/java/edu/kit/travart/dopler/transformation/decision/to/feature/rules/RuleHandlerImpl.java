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
import edu.kit.travart.dopler.transformation.decision.to.feature.DecisionFeatures;
import edu.kit.travart.dopler.transformation.decision.to.feature.OwnedRule;

import java.util.Comparator;
import java.util.List;

/** Implementation of {@link RuleHandler}. */
public class RuleHandlerImpl implements RuleHandler {

    private final ConditionHandler conditionHandler;
    private final ActionHandler actionHandler;

    /**
     * Constructor of {@link RuleHandlerImpl}.
     *
     * @param conditionHandler {@link ConditionHandler}
     * @param actionHandler    {@link ActionHandler}
     */
    public RuleHandlerImpl(ConditionHandler conditionHandler, ActionHandler actionHandler) {
        this.conditionHandler = conditionHandler;
        this.actionHandler = actionHandler;
    }

    @Override
    public void handleRules(FeatureModel featureModel, DecisionFeatures features, List<OwnedRule> allRules) {
        for (OwnedRule rule : allRules) {
            handleRule(featureModel, features, rule);
        }
        for (IDecision<?> decision : features.getConditionalDecisions()) {
            handleVisibility(featureModel, features, decision);
        }

        //Sort constraints
        featureModel.getOwnConstraints().sort(Comparator.comparing(constraint -> constraint.toString(true, "")));
    }

    private void handleRule(FeatureModel featureModel, DecisionFeatures features, OwnedRule ownedRule) {
        Condition left = conditionHandler.handleCondition(features, ownedRule.rule().getCondition());
        if (features.getConditionalDecisions().contains(ownedRule.owner())) {
            left = addOwner(featureModel, features, ownedRule.owner(), left);
        }
        if (left.isFalse()) {
            return;
        }

        Constraint right = actionHandler.createRight(featureModel, features, ownedRule.rule().getActions());
        // constraint: 'left -> right', or only 'right' if the rule always has an effect
        addConstraint(featureModel, left.isTrue() ? right : new ImplicationConstraint(left.constraint(), right));
    }

    /** The rule only has an effect if its decision is taken. The tree can already guarantee this. */
    private Condition addOwner(FeatureModel featureModel, DecisionFeatures features, IDecision<?> owner,
                               Condition condition) {
        ImpliedFeatures impliedFeatures = new ImpliedFeatures(featureModel);
        Condition taken = conditionHandler.handleTaken(features, owner);
        if (impliedFeatures.isImplied(condition, createFeatureCondition(features, owner)) ||
                impliedFeatures.isImplied(condition, taken)) {
            return condition;
        }
        return taken.and(condition);
    }

    private Condition createFeatureCondition(DecisionFeatures features, IDecision<?> decision) {
        return new Condition(TraVarTUtils.createLiteral(
                features.findFeature(decision).map(Feature::getFeatureName).orElseThrow()));
    }

    /** The feature of a boolean decision can stay unselected. The others are selected exactly when they are taken. */
    private void handleVisibility(FeatureModel featureModel, DecisionFeatures features, IDecision<?> decision) {
        Condition feature = createFeatureCondition(features, decision);
        Condition reasons = conditionHandler.handleReasons(features, decision);

        if (reasons.isFalse()) {
            addConstraint(featureModel, feature.not().constraint());
        } else if (decision instanceof BooleanDecision) {
            addConstraint(featureModel, new ImplicationConstraint(feature.constraint(), reasons.constraint()));
        } else {
            addConstraint(featureModel, new EquivalenceConstraint(feature.constraint(), reasons.constraint()));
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
