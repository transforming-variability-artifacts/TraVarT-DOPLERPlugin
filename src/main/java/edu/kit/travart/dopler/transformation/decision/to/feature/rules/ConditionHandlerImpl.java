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
import de.vill.model.constraint.AndConstraint;
import de.vill.model.constraint.Constraint;
import de.vill.model.constraint.GreaterEquationConstraint;
import de.vill.model.constraint.NotConstraint;
import de.vill.model.constraint.OrConstraint;
import de.vill.model.constraint.ParenthesisConstraint;
import de.vill.model.expression.Expression;
import edu.kit.dopler.model.expressions.AND;
import edu.kit.dopler.model.expressions.BooleanLiteralExpression;
import edu.kit.dopler.model.expressions.DecisionValueCallExpression;
import edu.kit.dopler.model.expressions.EnumeratorLiteralExpression;
import edu.kit.dopler.model.expressions.Equals;
import edu.kit.dopler.model.expressions.GreaterThan;
import edu.kit.dopler.model.expressions.IExpression;
import edu.kit.dopler.model.expressions.NOT;
import edu.kit.dopler.model.expressions.OR;
import edu.kit.travart.dopler.transformation.decision.to.feature.DecisionFeatures;
import edu.kit.travart.dopler.transformation.exceptions.CanNotBeTranslatedException;
import edu.kit.travart.dopler.transformation.exceptions.UnexpectedTypeException;

import java.util.Optional;

/** Implementation of {@link ConditionHandler}. */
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

    private Optional<Constraint> handleEquals(DecisionFeatures features, Equals equals) {
        //TODO: There are probably a lot of other cases here.

        //Covers 'getValue(someDecision) = ...'
        if (equals.getLeftExpression() instanceof DecisionValueCallExpression decisionValueCallExpression) {

            // Covers: 'getValue(someDecision) = true' or 'getValue(someDecision) = false'
            if (equals.getRightExpression() instanceof BooleanLiteralExpression booleanLiteralExpression) {
                Constraint literal = createLiteral(features, decisionValueCallExpression);
                if (booleanLiteralExpression.getLiteral()) {
                    return Optional.of(literal);
                } else {
                    return Optional.of(new NotConstraint(literal));
                }
            }

            // Covers: 'getValue(someDecision) = someEnum'
            if (equals.getRightExpression() instanceof EnumeratorLiteralExpression enumeratorLiteralExpression) {
                String value = enumeratorLiteralExpression.getEnumerationLiteral().getValue();
                String name = features.findFeature(decisionValueCallExpression.getDecision(), value)
                        .map(Feature::getFeatureName).orElse(value);
                return Optional.of(TraVarTUtils.createLiteral(name));
            }
        }

        throw new CanNotBeTranslatedException(equals);
    }

    private Constraint createLiteral(DecisionFeatures features, DecisionValueCallExpression call) {
        return TraVarTUtils.createLiteral(features.findFeature(call.getDecision()).map(Feature::getFeatureName)
                .orElse(call.getDecision().getDisplayId()));
    }

    private static Optional<Constraint> handleBooleanLiteralExpression(
            BooleanLiteralExpression booleanLiteralExpression) {
        if (booleanLiteralExpression.getLiteral()) {
            //Value is TRUE
            return Optional.empty();
        } else {
            //Value is FALSE
            throw new UnexpectedTypeException(booleanLiteralExpression);
        }
    }

    @Override
    public Optional<Constraint> handleCondition(DecisionFeatures features, IExpression condition) {
        //TODO: A lot of cases a missing here.
        return switch (condition) {
            case NOT not -> handleNot(features, not);
            case BooleanLiteralExpression booleanLiteralExpression ->
                    handleBooleanLiteralExpression(booleanLiteralExpression);
            case Equals equals -> handleEquals(features, equals);
            // Covers: 'someDecision', the short form of 'getValue(someDecision) = true'
            case DecisionValueCallExpression call ->
                    Optional.of(createLiteral(features, call));
            case AND and -> handleAnd(features, and);
            case OR or -> handleOr(features, or);
            case GreaterThan greatherThan -> handleGreaterThen(greatherThan);
            case null, default -> throw new UnexpectedTypeException(condition);
        };
    }

    private Optional<Constraint> handleGreaterThen(GreaterThan greatherThan) {
        Optional<Expression> left = expressionHandler.handleExpression(greatherThan.getLeftExpression());
        Optional<Expression> right = expressionHandler.handleExpression(greatherThan.getRightExpression());

        if (right.isPresent() && left.isPresent()) {
            return Optional.of(new ParenthesisConstraint(new GreaterEquationConstraint(left.get(), right.get())));
        }

        return Optional.empty();
    }

    private Optional<Constraint> handleOr(DecisionFeatures features, OR or) {
        Optional<Constraint> left = handleCondition(features, or.getLeftExpression());
        Optional<Constraint> right = handleCondition(features, or.getRightExpression());

        if (right.isPresent() && left.isPresent()) {
            return Optional.of(new ParenthesisConstraint(new OrConstraint(left.get(), right.get())));
        }

        return Optional.empty();
    }

    private Optional<Constraint> handleAnd(DecisionFeatures features, AND and) {
        Optional<Constraint> left = handleCondition(features, and.getLeftExpression());
        Optional<Constraint> right = handleCondition(features, and.getRightExpression());

        if (right.isPresent() && left.isPresent()) {
            return Optional.of(new ParenthesisConstraint(new AndConstraint(left.get(), right.get())));
        }

        return Optional.empty();
    }

    private Optional<Constraint> handleNot(DecisionFeatures features, NOT not) {
        return handleCondition(features, not.getOperand()).map(NotConstraint::new);
    }
}
