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
package edu.kit.travart.dopler.transformation.feature.to.decision.constraint;

import at.jku.cps.travart.core.helpers.TraVarTUtils;
import de.vill.model.Attribute;
import de.vill.model.building.VariableReference;
import de.vill.model.constraint.AndConstraint;
import de.vill.model.constraint.Constraint;
import de.vill.model.constraint.EqualEquationConstraint;
import de.vill.model.constraint.ExpressionConstraint;
import de.vill.model.constraint.GreaterEqualsEquationConstraint;
import de.vill.model.constraint.GreaterEquationConstraint;
import de.vill.model.constraint.LiteralConstraint;
import de.vill.model.constraint.LowerEqualsEquationConstraint;
import de.vill.model.constraint.LowerEquationConstraint;
import de.vill.model.constraint.NotConstraint;
import de.vill.model.constraint.NotEqualsEquationConstraint;
import de.vill.model.constraint.OrConstraint;
import de.vill.model.expression.Expression;
import de.vill.model.expression.LiteralExpression;
import de.vill.model.expression.NumberExpression;
import de.vill.model.expression.StringExpression;
import edu.kit.dopler.model.decisions.IDecision;
import edu.kit.dopler.model.expressions.AND;
import edu.kit.dopler.model.expressions.BooleanLiteralExpression;
import edu.kit.dopler.model.expressions.DoubleLiteralExpression;
import edu.kit.dopler.model.expressions.Equals;
import edu.kit.dopler.model.expressions.GreaterThan;
import edu.kit.dopler.model.expressions.IExpression;
import edu.kit.dopler.model.expressions.LessThan;
import edu.kit.dopler.model.expressions.NOT;
import edu.kit.dopler.model.expressions.OR;
import edu.kit.dopler.model.expressions.StringLiteralExpression;
import edu.kit.travart.dopler.transformation.exceptions.CanNotBeTranslatedException;
import edu.kit.travart.dopler.transformation.exceptions.DecisionNotPresentException;
import edu.kit.travart.dopler.transformation.exceptions.UnexpectedTypeException;
import edu.kit.travart.dopler.transformation.util.FeatureFinder;
import edu.kit.travart.dopler.transformation.util.IndexedDecisionModel;
import edu.kit.travart.dopler.transformation.util.IndexedFeatureModel;

import java.util.Optional;

/** Implementation of ConditionCreator */
public class ConditionCreatorImpl implements ConditionCreator {

    private final FeatureFinder featureFinder;

    /**
     * Constructor of {@link ConditionCreatorImpl}.
     *
     * @param featureFinder  {@link FeatureFinder}
     */
    public ConditionCreatorImpl(FeatureFinder featureFinder) {
        this.featureFinder = featureFinder;
    }

    @Override
    public IExpression createCondition(IndexedDecisionModel decisionModel, IndexedFeatureModel featureModel,
                                       Constraint constraint) {
        return switch (constraint) {
            case NotConstraint notConstraint -> handleNot(decisionModel, featureModel, notConstraint);
            case LiteralConstraint literalConstraint -> handleLiteral(decisionModel, featureModel, literalConstraint);
            case OrConstraint orConstraint -> handleOr(decisionModel, featureModel, orConstraint);
            case AndConstraint andConstraint -> handleAnd(decisionModel, featureModel, andConstraint);
            case ExpressionConstraint expressionConstraint -> handleExpressionConstraint(expressionConstraint);
            case null, default -> throw new UnexpectedTypeException(constraint);
        };
    }

    private IExpression handleNot(IndexedDecisionModel decisionModel, IndexedFeatureModel featureModel,
                                  NotConstraint left) {
        return new NOT(createCondition(decisionModel, featureModel, left.getContent()));
    }

    private IExpression handleAnd(IndexedDecisionModel decisionModel, IndexedFeatureModel featureModel,
                                  AndConstraint left) {
        return left.getConstraintSubParts().stream()
                .map(part -> createCondition(decisionModel, featureModel, part))
                .reduce(AND::new).orElseThrow(() -> new UnexpectedTypeException(left));
    }

    private IExpression handleOr(IndexedDecisionModel decisionModel, IndexedFeatureModel featureModel,
                                 OrConstraint left) {
        return left.getConstraintSubParts().stream()
                .map(part -> createCondition(decisionModel, featureModel, part))
                .reduce(OR::new).orElseThrow(() -> new UnexpectedTypeException(left));
    }

    private IExpression handleLiteral(IndexedDecisionModel decisionModel, IndexedFeatureModel featureModel,
                                      LiteralConstraint literalConstraint) {

        LiteralConstraint firstNonMandatoryParent;
        Optional<LiteralConstraint> replaced =
                featureFinder.findFirstNonMandatoryParent(featureModel, literalConstraint);
        if (replaced.isEmpty()) {
            return new BooleanLiteralExpression(true);
        } else {
            firstNonMandatoryParent = replaced.get();
        }

        IExpression condition;
        String literal = TraVarTUtils.getLiteralName(firstNonMandatoryParent);
        Optional<IDecision<?>> decisionById = decisionModel.findDecisionById(literal);
        Optional<IDecision<?>> decisionByValue = decisionModel.findDecisionByValue(literal);

        if (decisionByValue.isPresent()) {
            return new StringLiteralExpression(decisionByValue.get().getDisplayId() + "." + literal);
        } else if (decisionById.isPresent()) {
            condition = new StringLiteralExpression(literal);
        } else {
            throw new DecisionNotPresentException(literal);
        }
        return condition;
    }

    private IExpression handleExpressionConstraint(ExpressionConstraint constraint) {
        return switch (constraint) {
            case EqualEquationConstraint ignored ->
                    new Equals(handleExpression(constraint.getLeft()), handleExpression(constraint.getRight()));
            case NotEqualsEquationConstraint ignored -> new NOT(new Equals(handleExpression(constraint.getLeft()),
                    handleExpression(constraint.getRight())));
            case GreaterEquationConstraint ignored ->
                    new GreaterThan(handleExpression(constraint.getLeft()), handleExpression(constraint.getRight()));
            case GreaterEqualsEquationConstraint ignored ->
                    new OR(new Equals(handleExpression(constraint.getLeft()), handleExpression(constraint.getRight())),
                            new GreaterThan(handleExpression(constraint.getLeft()),
                                    handleExpression(constraint.getRight())));
            case LowerEquationConstraint ignored ->
                    new LessThan(handleExpression(constraint.getLeft()), handleExpression(constraint.getRight()));
            case LowerEqualsEquationConstraint ignored ->
                    new OR(new Equals(handleExpression(constraint.getLeft()), handleExpression(constraint.getRight())),
                            new LessThan(handleExpression(constraint.getLeft()),
                                    handleExpression(constraint.getRight())));
            case null, default -> throw new UnexpectedTypeException(constraint);
        };
    }

    private IExpression handleExpression(Expression expression) {
        //Ignore constraints that contains complex expressions;
        return switch (expression) {
            case NumberExpression numberExpression -> new DoubleLiteralExpression(numberExpression.getNumber());
            case StringExpression stringExpression -> new StringLiteralExpression(stringExpression.getString());
            case LiteralExpression literalExpression -> new StringLiteralExpression(getFeatureName(literalExpression));
            case null, default -> throw new CanNotBeTranslatedException(expression);
        };
    }

    /** Returns the name of the feature the expression refers to, directly or through one of its attributes. */
    private String getFeatureName(LiteralExpression expression) {
        return switch (expression.getContent()) {
            case Attribute<?> attribute -> attribute.getFeature().getFeatureName();
            case null -> throw new CanNotBeTranslatedException(expression);
            case VariableReference reference -> reference.getIdentifier();
        };
    }
}
