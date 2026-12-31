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
import edu.kit.travart.dopler.transformation.decision.to.feature.ParentFinder;
import edu.kit.travart.dopler.transformation.exceptions.CanNotBeTranslatedException;
import edu.kit.travart.dopler.transformation.exceptions.UnexpectedTypeException;

import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

/**
 * Implementation of {@link ConditionHandler}. Conditions mean the same as in the DOPLER library: a decision is taken if
 * it is visible, or if a rule sets it. A decision that is not taken is not selected.
 */
public class ConditionHandlerImpl implements ConditionHandler {

    private final ExpressionHandler expressionHandler;
    private final ParentFinder parentFinder;

    /**
     * Constructor of {@link ConditionHandlerImpl}.
     *
     * @param expressionHandler {@link ExpressionHandler}
     * @param parentFinder      {@link ParentFinder}
     */
    public ConditionHandlerImpl(ExpressionHandler expressionHandler, ParentFinder parentFinder) {
        this.expressionHandler = expressionHandler;
        this.parentFinder = parentFinder;
    }

    @Override
    public Condition handleCondition(DecisionFeatures features, IExpression condition) {
        return translate(features, condition, new HashSet<>());
    }

    @Override
    public Condition handleTaken(DecisionFeatures features, IDecision<?> decision) {
        return translateTaken(features, decision, new HashSet<>());
    }

    @Override
    public Condition handleReasons(DecisionFeatures features, IDecision<?> decision) {
        return translateReasons(features, decision, new HashSet<>());
    }

    /** @param open ids of the decisions that are translated at the moment, to find cycles */
    private Condition translate(DecisionFeatures features, IExpression condition, Set<String> open) {
        return switch (condition) {
            case BooleanLiteralExpression literal -> new Condition(literal.getLiteral());
            // Covers: 'someDecision', the short form of 'getValue(someDecision) = true'
            case DecisionValueCallExpression call -> createLiteral(features, call.getDecision());
            // 'isTaken' would depend on itself
            case IsTaken isTaken when open.contains(isTaken.getDecision().getDisplayId()) ->
                    throw new CanNotBeTranslatedException(isTaken);
            case IsTaken isTaken -> translateTaken(features, isTaken.getDecision(), open);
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

    /**
     * A boolean decision can be taken without being selected, so its feature does not help. The other decisions have a
     * feature that is selected exactly when they are taken. Only with one way, most enumeration decisions have none.
     */
    private Condition translateTaken(DecisionFeatures features, IDecision<?> decision, Set<String> open) {
        boolean isBoolean = decision instanceof BooleanDecision;
        boolean hasFeature = isBoolean || features.findFeature(decision).map(Feature::getParentGroup).isPresent();

        //The decision is a reason for itself, e.g., its own rule sets it
        if (open.contains(decision.getDisplayId())) {
            return hasFeature ? createLiteral(features, decision) : new Condition(false);
        }

        Condition reasons = translateReasons(features, decision, open);
        return hasFeature && !isBoolean && !reasons.isTrue() ? createLiteral(features, decision) : reasons;
    }

    private Condition translateReasons(DecisionFeatures features, IDecision<?> decision, Set<String> open) {
        open.add(decision.getDisplayId());
        Condition reasons = translate(features, decision.getVisibilityCondition(), open);
        for (OwnedRule rule : features.findEnforcingRules(decision)) {
            if (!reasons.isTrue()) {
                reasons = reasons.or(translateRule(features, rule, open));
            }
        }
        open.remove(decision.getDisplayId());
        return reasons;
    }

    /** Like in {@link RuleHandlerImpl}, a decision with a normal parent does not have to be taken for its rules. */
    private Condition translateRule(DecisionFeatures features, OwnedRule rule, Set<String> open) {
        Condition condition = translate(features, rule.rule().getCondition(), open);
        if (parentFinder.isParent(rule.owner().getVisibilityCondition())) {
            return condition;
        }
        return translateTaken(features, rule.owner(), open).and(condition);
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
