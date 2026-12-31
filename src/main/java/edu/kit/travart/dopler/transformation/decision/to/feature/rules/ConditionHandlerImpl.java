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
import de.vill.model.constraint.GreaterEquationConstraint;
import de.vill.model.constraint.ParenthesisConstraint;
import de.vill.model.expression.Expression;
import edu.kit.dopler.model.actions.BooleanEnforce;
import edu.kit.dopler.model.actions.EnumEnforce;
import edu.kit.dopler.model.actions.IAction;
import edu.kit.dopler.model.decisions.BooleanDecision;
import edu.kit.dopler.model.decisions.IDecision;
import edu.kit.dopler.model.expressions.AND;
import edu.kit.dopler.model.expressions.BooleanLiteralExpression;
import edu.kit.dopler.model.expressions.DecisionValueCallExpression;
import edu.kit.dopler.model.expressions.DoubleLiteralExpression;
import edu.kit.dopler.model.expressions.EnumeratorLiteralExpression;
import edu.kit.dopler.model.expressions.Equals;
import edu.kit.dopler.model.expressions.GreaterThan;
import edu.kit.dopler.model.expressions.IExpression;
import edu.kit.dopler.model.expressions.IsTaken;
import edu.kit.dopler.model.expressions.LessThan;
import edu.kit.dopler.model.expressions.NOT;
import edu.kit.dopler.model.expressions.OR;
import edu.kit.dopler.model.expressions.StringLiteralExpression;
import edu.kit.dopler.model.expressions.XOR;
import edu.kit.travart.dopler.transformation.decision.to.feature.DecisionFeatures;
import edu.kit.travart.dopler.transformation.decision.to.feature.OwnedRule;
import edu.kit.travart.dopler.transformation.exceptions.CanNotBeTranslatedException;
import edu.kit.travart.dopler.transformation.exceptions.UnexpectedTypeException;

import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

/**
 * Implementation of {@link ConditionHandler}. Conditions mean the same as in the DOPLER library: a decision is taken if
 * it is visible, or if a rule of a taken decision sets it. A decision that is not taken is not selected.
 */
public class ConditionHandlerImpl implements ConditionHandler {

    private final ExpressionHandler expressionHandler;

    /**
     * Constructor of {@link ConditionHandlerImpl}.
     *
     * @param expressionHandler {@link ExpressionHandler}
     */
    public ConditionHandlerImpl(ExpressionHandler expressionHandler) {
        this.expressionHandler = expressionHandler;
    }

    @Override
    public Condition handleCondition(DecisionFeatures features, IExpression condition) {
        return translate(features, condition, new HashSet<>());
    }

    @Override
    public Condition handleRule(DecisionFeatures features, OwnedRule rule) {
        return translateRule(features, rule, new HashSet<>());
    }

    @Override
    public Condition handleReasons(DecisionFeatures features, IDecision<?> decision, boolean withOwnRules) {
        Condition feature = createLiteral(features, decision);
        Set<String> open = new HashSet<>(Set.of(decision.getDisplayId()));
        Condition reasons = translate(features, decision.getVisibilityCondition(), open);
        for (OwnedRule rule : features.findEnforcingRules(decision)) {
            if (!rule.selects(decision) || !withOwnRules && decision == rule.owner()) {
                continue;
            }
            Condition reason = translateReason(features, rule, decision, open);
            if (withOwnRules && features.isImplied(feature, reason)) {
                return new Condition(true);
            }
            reasons = addReason(features, reasons, reason);
        }
        return reasons;
    }

    @Override
    public boolean isOnlySelectedIfVisible(DecisionFeatures features, IDecision<?> decision) {
        Condition visibility = handleCondition(features, decision.getVisibilityCondition());
        Set<String> open = new HashSet<>(Set.of(decision.getDisplayId()));
        return features.findEnforcingRules(decision).stream().filter(rule -> rule.selects(decision)).allMatch(rule -> {
            Condition others = translateOtherSelections(features, rule, decision);
            return features.isImplied(translate(features, rule.rule().getCondition(), open).and(others), visibility) ||
                    features.isImplied(translateReason(features, rule, decision, open).and(others), visibility);
        });
    }

    /** A rule can also select the parent of the decision. */
    private Condition translateOtherSelections(DecisionFeatures features, OwnedRule rule, IDecision<?> decision) {
        Condition selected = new Condition(true);
        for (IAction action : rule.rule().getActions()) {
            if (action instanceof BooleanEnforce enforce && decision != enforce.getDecision() &&
                    Boolean.TRUE.equals(enforce.getValue().getValue())) {
                selected = selected.and(createLiteral(features, enforce.getDecision()));
            } else if (action instanceof EnumEnforce enforce && decision != enforce.getDecision()) {
                String value = enforce.getValue().toString();
                selected = selected.and(createLiteral(features.findFeature(enforce.getDecision(), value), value));
            }
        }
        return selected;
    }

    /** A decision that is selected is also taken, so its own rules do not need to check this. */
    private Condition translateReason(DecisionFeatures features, OwnedRule rule, IDecision<?> decision,
                                      Set<String> open) {
        return decision == rule.owner() ? translate(features, rule.rule().getCondition(), open) :
                translateRule(features, rule, open);
    }

    private Condition addReason(DecisionFeatures features, Condition reasons, Condition reason) {
        return features.isImplied(reason, reasons) ? reasons : reasons.or(reason);
    }

    /** @param open ids of the decisions that are translated at the moment, to find cycles */
    private Condition translate(DecisionFeatures features, IExpression condition, Set<String> open) {
        return switch (condition) {
            case BooleanLiteralExpression literal -> new Condition(literal.getLiteral());
            // Covers: 'someDecision', the short form of 'getValue(someDecision) = true'
            case DecisionValueCallExpression call -> createLiteral(features, call.getDecision());
            case IsTaken isTaken -> translateIsTaken(features, isTaken, open);
            case NOT not -> translate(features, not.getOperand(), open).not();
            case AND and -> translate(features, and.getLeftExpression(), open)
                    .and(translate(features, and.getRightExpression(), open));
            case OR or -> translate(features, or.getLeftExpression(), open)
                    .or(translate(features, or.getRightExpression(), open));
            case XOR xor -> translate(features, xor.getLeftExpression(), open)
                    .isEqualTo(translate(features, xor.getRightExpression(), open)).not();
            case Equals equals -> translateEquals(features, equals, open);
            case GreaterThan greaterThan -> translateGreaterThan(greaterThan);
            case LessThan lessThan when lessThan.getLeftExpression() instanceof DoubleLiteralExpression left &&
                    lessThan.getRightExpression() instanceof DoubleLiteralExpression right ->
                    new Condition(left.getLiteral() < right.getLiteral());
            case null, default -> throw new UnexpectedTypeException(condition);
        };
    }

    private Condition translateIsTaken(DecisionFeatures features, IsTaken isTaken, Set<String> open) {
        IDecision<?> decision = isTaken.getDecision();
        if (decision.getVisibilityCondition() instanceof BooleanLiteralExpression literal && literal.getLiteral()) {
            return new Condition(true);
        }
        if (open.contains(decision.getDisplayId())) {
            throw new CanNotBeTranslatedException(isTaken); //It would depend on itself
        }
        return translateTaken(features, decision, open);
    }

    private Condition translateEquals(DecisionFeatures features, Equals equals, Set<String> open) {
        IExpression left = equals.getLeftExpression();
        IExpression right = equals.getRightExpression();

        // Covers: 'getValue(someDecision) = someValue'
        if (left instanceof DecisionValueCallExpression call && right instanceof EnumeratorLiteralExpression literal) {
            return createLiteral(features, call.getDecision(), literal);
        }
        if (left instanceof EnumeratorLiteralExpression literal && right instanceof DecisionValueCallExpression call) {
            return createLiteral(features, call.getDecision(), literal);
        }

        // Covers: '1.0 = 1.0' and ''x' = 'x''
        if (left instanceof DoubleLiteralExpression first && right instanceof DoubleLiteralExpression second) {
            return new Condition(0 == Double.compare(first.getLiteral(), second.getLiteral()));
        }
        if (left instanceof StringLiteralExpression first && right instanceof StringLiteralExpression second) {
            return new Condition(first.getLiteral().equals(second.getLiteral()));
        }

        // Covers: 'getValue(someDecision) = true' and all others with true or false on both sides
        if (isBoolean(left) && isBoolean(right)) {
            return translate(features, left, open).isEqualTo(translate(features, right, open));
        }

        throw new CanNotBeTranslatedException(equals);
    }

    private boolean isBoolean(IExpression expression) {
        return switch (expression) {
            case DecisionValueCallExpression call -> call.getDecision() instanceof BooleanDecision;
            case EnumeratorLiteralExpression literal -> false;
            case DoubleLiteralExpression literal -> false;
            case StringLiteralExpression literal -> false;
            default -> true;
        };
    }

    private Condition translateGreaterThan(GreaterThan greaterThan) {
        if (greaterThan.getLeftExpression() instanceof DoubleLiteralExpression left &&
                greaterThan.getRightExpression() instanceof DoubleLiteralExpression right) {
            return new Condition(left.getLiteral() > right.getLiteral());
        }

        Optional<Expression> left = expressionHandler.handleExpression(greaterThan.getLeftExpression());
        Optional<Expression> right = expressionHandler.handleExpression(greaterThan.getRightExpression());
        if (left.isEmpty() || right.isEmpty()) {
            return new Condition(true);
        }
        return new Condition(new ParenthesisConstraint(new GreaterEquationConstraint(left.get(), right.get())));
    }

    private Condition translateRule(DecisionFeatures features, OwnedRule rule, Set<String> open) {
        IDecision<?> owner = rule.owner();
        Condition condition = translate(features, rule.rule().getCondition(), open);

        //Most of the time, the tree already guarantees that the decision is taken
        if (hasFeature(features, owner) && features.isImplied(condition, createLiteral(features, owner)) ||
                !open.contains(owner.getDisplayId()) && features.isImplied(condition,
                        translateWithout(features, owner.getVisibilityCondition(), owner, open))) {
            return condition;
        }
        return translateTaken(features, owner, !rule.onlySelectsOwner(), open).and(condition);
    }

    private Condition translateWithout(DecisionFeatures features, IExpression condition, IDecision<?> decision,
                                       Set<String> open) {
        open.add(decision.getDisplayId());
        Condition result = translate(features, condition, open);
        open.remove(decision.getDisplayId());
        return result;
    }

    private Condition translateTaken(DecisionFeatures features, IDecision<?> decision, Set<String> open) {
        return translateTaken(features, decision, true, open);
    }

    /**
     * A boolean decision can be taken without being selected, so its feature is not enough. The other decisions have a
     * feature that is selected exactly when they are taken. Only with one way, most enumeration decisions have none.
     *
     * @param withOwnRules false if the own rules of the decision do not matter
     */
    private Condition translateTaken(DecisionFeatures features, IDecision<?> decision, boolean withOwnRules,
                                     Set<String> open) {
        boolean isBoolean = decision instanceof BooleanDecision;

        //The decision is a reason for itself, e.g., its own rule sets it
        if (open.contains(decision.getDisplayId())) {
            return hasFeature(features, decision) ? createLiteral(features, decision) : new Condition(false);
        }

        Condition reasons = translateWithout(features, decision.getVisibilityCondition(), decision, open);
        if (reasons.isTrue()) {
            return reasons;
        }
        if (!isBoolean && hasFeature(features, decision)) {
            return createLiteral(features, decision);
        }

        open.add(decision.getDisplayId());
        for (OwnedRule rule : features.findEnforcingRules(decision)) {
            if (decision != rule.owner()) {
                Condition condition = translate(features, rule.rule().getCondition(), open);
                if (!features.isImplied(condition, reasons)) {
                    reasons = addReason(features, reasons, translateRule(features, rule, open));
                }
            } else if (withOwnRules && isBoolean && rule.selects(decision)) {
                reasons = addReason(features, reasons, createLiteral(features, decision));
            }
        }
        open.remove(decision.getDisplayId());
        return reasons;
    }

    private boolean hasFeature(DecisionFeatures features, IDecision<?> decision) {
        return decision instanceof BooleanDecision ||
                features.findFeature(decision).map(Feature::getParentGroup).isPresent();
    }

    private Condition createLiteral(DecisionFeatures features, IDecision<?> decision) {
        return createLiteral(features.findFeature(decision), decision.getDisplayId());
    }

    private Condition createLiteral(DecisionFeatures features, IDecision<?> decision,
                                           EnumeratorLiteralExpression literal) {
        String value = literal.getEnumerationLiteral().getValue();
        return createLiteral(features.findFeature(decision, value), value);
    }

    private Condition createLiteral(Optional<Feature> feature, String name) {
        return new Condition(TraVarTUtils.createLiteral(feature.map(Feature::getFeatureName).orElse(name)));
    }
}
