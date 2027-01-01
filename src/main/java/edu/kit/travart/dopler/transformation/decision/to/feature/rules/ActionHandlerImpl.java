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
import de.vill.model.constraint.AndConstraint;
import de.vill.model.constraint.Constraint;
import de.vill.model.constraint.LiteralConstraint;
import de.vill.model.constraint.NotConstraint;
import edu.kit.dopler.model.actions.Allows;
import edu.kit.dopler.model.actions.BooleanEnforce;
import edu.kit.dopler.model.actions.DisAllows;
import edu.kit.dopler.model.actions.Enforce;
import edu.kit.dopler.model.actions.EnumEnforce;
import edu.kit.dopler.model.actions.IAction;
import edu.kit.dopler.model.actions.NumberEnforce;
import edu.kit.dopler.model.actions.StringEnforce;
import edu.kit.dopler.model.decisions.IDecision;
import edu.kit.dopler.model.decisions.ValueDecision;
import edu.kit.dopler.model.values.BooleanValue;
import edu.kit.travart.dopler.transformation.decision.to.feature.DecisionFeatures;
import edu.kit.travart.dopler.transformation.exceptions.FeatureNotPresentException;
import edu.kit.travart.dopler.transformation.exceptions.UnexpectedTypeException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** Implementation of {@link ActionHandler}. */
public class ActionHandlerImpl implements ActionHandler {

    private final ComparisonHandler comparisonHandler;

    /**
     * Constructor of {@link ActionHandlerImpl}.
     *
     * @param comparisonHandler {@link ComparisonHandler}
     */
    public ActionHandlerImpl(ComparisonHandler comparisonHandler) {
        this.comparisonHandler = comparisonHandler;
    }

    /** Create a constraint from the actions. */
    @Override
    public Condition createRight(FeatureModel featureModel, DecisionFeatures features, Set<IAction> actions) {
        // All values are allowed without a rule, so 'allow' has no effect
        List<IAction> sortedActions = new ArrayList<>(
                actions.stream().filter(action -> !(action instanceof Allows)).toList());
        if (sortedActions.isEmpty()) {
            return new Condition(true);
        }
        if (isContradiction(sortedActions)) {
            return new Condition(false);
        }
        sortedActions.sort(Comparator.comparing(Object::toString));

        List<Constraint> constraints = removeParents(
                features,
                sortedActions.stream()
                        .map(action -> createRightLiteral(featureModel, features, action))
                        .toList());
        return new Condition(
                1 == constraints.size()
                        ? constraints.getFirst()
                        : new AndConstraint(constraints.toArray(Constraint[]::new)));
    }

    /**
     * Only an enumeration decision can have several values. Rules that set two for another decision say that their
     * condition must be false. The same is true for a value that is set and not allowed.
     * UVL constraints with attributes, e.g., {@code N > 5}, become such rules.
     */
    private boolean isContradiction(List<IAction> actions) {
        Map<IDecision<?>, Object> values = new IdentityHashMap<>();
        return actions.stream()
                        .filter(action -> action instanceof Enforce && !(action instanceof EnumEnforce))
                        .map(Enforce.class::cast)
                        .anyMatch(enforce -> {
                            Object value = enforce.getValue().getValue();
                            Object other = values.putIfAbsent(enforce.getDecision(), value);
                            return null != other && !other.equals(value);
                        })
                || actions.stream()
                        .filter(DisAllows.class::isInstance)
                        .map(DisAllows.class::cast)
                        .anyMatch(disAllows -> actions.stream()
                                .anyMatch(action -> action instanceof EnumEnforce enforce
                                        && enforce.getDecision() == disAllows.getDecision()
                                        && enforce.getValue()
                                                .getValue()
                                                .equals(disAllows
                                                        .getDisAllowValue()
                                                        .getValue())));
    }

    /** A feature above another selected feature is not necessary, because the tree already guarantees it. */
    private List<Constraint> removeParents(DecisionFeatures features, List<Constraint> constraints) {
        List<Constraint> remaining = new ArrayList<>(constraints);
        for (Constraint constraint : constraints) {
            boolean isParent = remaining.stream()
                    .filter(other -> other != constraint)
                    .anyMatch(other -> features.isImplied(new Condition(other), new Condition(constraint)));
            if (isParent) {
                remaining.removeIf(other -> other == constraint);
            }
        }
        return remaining;
    }

    /** Create a single constraint from the given {@link IAction}. */
    private Constraint createRightLiteral(FeatureModel featureModel, DecisionFeatures features, IAction action) {
        return switch (action) {
            case BooleanEnforce booleanEnforce -> handleBooleanEnforce(featureModel, features, booleanEnforce);
            case EnumEnforce enumEnforce -> handleEnumEnforce(featureModel, features, enumEnforce);
            case DisAllows disAllows -> handleDisAllows(featureModel, features, disAllows);
            case NumberEnforce enforce -> handleValueEnforce(features, enforce);
            case StringEnforce enforce -> handleValueEnforce(features, enforce);
            case null, default -> throw new UnexpectedTypeException(action);
        };
    }

    private Constraint handleValueEnforce(DecisionFeatures features, Enforce enforce) {
        return comparisonHandler
                .handleValue(
                        features,
                        (ValueDecision<?>) enforce.getDecision(),
                        enforce.getValue().getValue())
                .constraint();
    }

    private NotConstraint handleDisAllows(FeatureModel featureModel, DecisionFeatures features, DisAllows disAllows) {
        String value = disAllows.getDisAllowValue().getValue().toString();
        return new NotConstraint(
                createLiteral(featureModel, features.findFeature(disAllows.getDecision(), value), value));
    }

    private LiteralConstraint handleEnumEnforce(
            FeatureModel featureModel, DecisionFeatures features, EnumEnforce enumEnforce) {
        String value = enumEnforce.getValue().toString();
        return createLiteral(featureModel, features.findFeature(enumEnforce.getDecision(), value), value);
    }

    private Constraint handleBooleanEnforce(
            FeatureModel featureModel, DecisionFeatures features, BooleanEnforce booleanEnforce) {
        LiteralConstraint literal = createLiteral(
                featureModel,
                features.findFeature(booleanEnforce.getDecision()),
                booleanEnforce.getDecision().getDisplayId());

        if (booleanEnforce.getValue() instanceof BooleanValue booleanValue && booleanValue.getValue()) {
            // decision = true
            return literal;
        } else {
            // decision = false
            return new NotConstraint(literal);
        }
    }

    /** The feature must still be in the model, because not all features stay in the tree. */
    private LiteralConstraint createLiteral(FeatureModel featureModel, Optional<Feature> feature, String name) {
        return feature.map(Feature::getFeatureName)
                .filter(featureModel.getFeatureMap()::containsKey)
                .map(TraVarTUtils::createLiteral)
                .orElseThrow(() -> new FeatureNotPresentException(name));
    }
}
