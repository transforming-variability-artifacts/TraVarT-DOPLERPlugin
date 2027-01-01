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
import de.vill.model.constraint.EquivalenceConstraint;
import de.vill.model.constraint.ExpressionConstraint;
import de.vill.model.constraint.GreaterEqualsEquationConstraint;
import de.vill.model.constraint.GreaterEquationConstraint;
import de.vill.model.constraint.ImplicationConstraint;
import de.vill.model.constraint.LiteralConstraint;
import de.vill.model.constraint.LowerEqualsEquationConstraint;
import de.vill.model.constraint.LowerEquationConstraint;
import de.vill.model.constraint.NotConstraint;
import de.vill.model.constraint.NotEqualsEquationConstraint;
import de.vill.model.constraint.OrConstraint;
import de.vill.model.constraint.ParenthesisConstraint;
import de.vill.model.expression.Expression;
import de.vill.model.expression.LengthAggregateFunctionExpression;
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
import java.util.List;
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
    public IExpression createCondition(
            IndexedDecisionModel decisionModel, IndexedFeatureModel featureModel, Constraint constraint) {
        return switch (constraint) {
            case NotConstraint notConstraint -> handleNot(decisionModel, featureModel, notConstraint);
            case LiteralConstraint literalConstraint -> handleLiteral(decisionModel, featureModel, literalConstraint);
            case OrConstraint orConstraint -> handleOr(decisionModel, featureModel, orConstraint);
            case AndConstraint andConstraint -> handleAnd(decisionModel, featureModel, andConstraint);
            case ParenthesisConstraint parenthesis ->
                createCondition(decisionModel, featureModel, parenthesis.getContent());
            case ImplicationConstraint implication ->
                or(
                        not(createCondition(decisionModel, featureModel, implication.getLeft())),
                        createCondition(decisionModel, featureModel, implication.getRight()));
            case EquivalenceConstraint equivalence -> handleEquivalence(decisionModel, featureModel, equivalence);
            case ExpressionConstraint expressionConstraint ->
                handleExpressionConstraint(decisionModel, featureModel, expressionConstraint);
            case null, default -> throw new UnexpectedTypeException(constraint);
        };
    }

    private IExpression handleNot(
            IndexedDecisionModel decisionModel, IndexedFeatureModel featureModel, NotConstraint left) {
        return not(createCondition(decisionModel, featureModel, left.getContent()));
    }

    private IExpression handleEquivalence(
            IndexedDecisionModel decisionModel, IndexedFeatureModel featureModel, EquivalenceConstraint equivalence) {
        IExpression left = createCondition(decisionModel, featureModel, equivalence.getLeft());
        IExpression right = createCondition(decisionModel, featureModel, equivalence.getRight());
        return and(or(not(left), right), or(not(right), left));
    }

    private IExpression handleAnd(
            IndexedDecisionModel decisionModel, IndexedFeatureModel featureModel, AndConstraint left) {
        return left.getConstraintSubParts().stream()
                .map(part -> createCondition(decisionModel, featureModel, part))
                .reduce(this::and)
                .orElseThrow(() -> new UnexpectedTypeException(left));
    }

    private IExpression handleOr(
            IndexedDecisionModel decisionModel, IndexedFeatureModel featureModel, OrConstraint left) {
        return left.getConstraintSubParts().stream()
                .map(part -> createCondition(decisionModel, featureModel, part))
                .reduce(this::or)
                .orElseThrow(() -> new UnexpectedTypeException(left));
    }

    private IExpression handleLiteral(
            IndexedDecisionModel decisionModel, IndexedFeatureModel featureModel, LiteralConstraint literalConstraint) {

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
        Optional<IDecision<?>> decisionById = decisionModel.findCheckDecision(literal);
        Optional<IDecision<?>> decisionByValue = decisionModel.findDecisionByValue(literal);

        if (decisionByValue.isPresent()) {
            return decisionModel.createValueCondition(decisionByValue.get(), literal);
        } else if (decisionById.isPresent()) {
            condition = new StringLiteralExpression(decisionById.get().getDisplayId());
        } else {
            throw new DecisionNotPresentException(literal);
        }
        return condition;
    }

    /**
     * The value of an attribute is known, but it is only used if its feature is selected. Otherwise, it is 0, or empty.
     * So there is one comparison for each case.
     */
    private IExpression handleExpressionConstraint(
            IndexedDecisionModel decisionModel, IndexedFeatureModel featureModel, ExpressionConstraint constraint) {
        // There is no other way to write an empty string in UVL
        if (constraint instanceof EqualEquationConstraint
                && constraint.getLeft() instanceof LengthAggregateFunctionExpression length
                && constraint.getRight() instanceof NumberExpression number
                && 0 == number.getNumber()) {
            return new Equals(createValue(decisionModel, length.getReference()), createString(""));
        }

        IExpression result = new BooleanLiteralExpression(false);
        for (Operand left : createOperands(decisionModel, featureModel, constraint.getLeft())) {
            for (Operand right : createOperands(decisionModel, featureModel, constraint.getRight())) {
                IExpression comparison =
                        and(and(left.condition(), right.condition()), compare(constraint, left.value(), right.value()));
                result = or(result, comparison);
            }
        }
        return result;
    }

    /** One side of a comparison. The condition says when it has this value. */
    private record Operand(IExpression condition, IExpression value) {}

    private List<Operand> createOperands(
            IndexedDecisionModel decisionModel, IndexedFeatureModel featureModel, Expression expression) {
        IExpression always = new BooleanLiteralExpression(true);
        return switch (expression) {
            case NumberExpression number ->
                List.of(new Operand(always, new DoubleLiteralExpression(number.getNumber())));
            case StringExpression stringExpression ->
                List.of(new Operand(always, createString(stringExpression.getString())));
            case LiteralExpression literal
            when literal.getContent() instanceof Attribute<?> attribute ->
                createOperands(decisionModel, featureModel, attribute);
            case LiteralExpression literal
            when null != literal.getContent() ->
                List.of(new Operand(always, createValue(decisionModel, literal.getContent())));
            // Ignore constraints that contain complex expressions
            case null, default -> throw new CanNotBeTranslatedException(expression);
        };
    }

    private List<Operand> createOperands(
            IndexedDecisionModel decisionModel, IndexedFeatureModel featureModel, Attribute<?> attribute) {
        IExpression selected = handleLiteral(
                decisionModel,
                featureModel,
                TraVarTUtils.createLiteral(attribute.getFeature().getFeatureName()));
        IExpression value;
        IExpression standard;
        switch (attribute.getValue()) {
            case Number number -> {
                value = new DoubleLiteralExpression(number.doubleValue());
                standard = new DoubleLiteralExpression(0.0);
            }
            case String attributeValue -> {
                value = createString(attributeValue);
                standard = createString("");
            }
            case null, default -> throw new CanNotBeTranslatedException(attribute);
        }
        return selected instanceof BooleanLiteralExpression
                ? List.of(new Operand(selected, value))
                : List.of(new Operand(selected, value), new Operand(new NOT(selected), standard));
    }

    private IExpression createValue(IndexedDecisionModel decisionModel, VariableReference reference) {
        return decisionModel
                .findValueDecision(reference.getIdentifier())
                .map(decision -> new StringLiteralExpression(decision.getDisplayId()))
                .orElseThrow(() -> new CanNotBeTranslatedException(reference));
    }

    private StringLiteralExpression createString(String value) {
        return new StringLiteralExpression("'" + value + "'");
    }

    private IExpression not(IExpression operand) {
        return switch (operand) {
            case BooleanLiteralExpression literal -> new BooleanLiteralExpression(!literal.getLiteral());
            case NOT not -> not.getOperand();
            default -> new NOT(operand);
        };
    }

    private IExpression and(IExpression left, IExpression right) {
        if (left instanceof BooleanLiteralExpression literal) {
            return literal.getLiteral() ? right : left;
        }
        if (right instanceof BooleanLiteralExpression literal) {
            return literal.getLiteral() ? left : right;
        }
        return new AND(left, right);
    }

    private IExpression or(IExpression left, IExpression right) {
        if (left instanceof BooleanLiteralExpression literal) {
            return literal.getLiteral() ? left : right;
        }
        if (right instanceof BooleanLiteralExpression literal) {
            return literal.getLiteral() ? right : left;
        }
        return new OR(left, right);
    }

    private boolean isString(IExpression expression) {
        return expression instanceof StringLiteralExpression literal
                && literal.getLiteral().startsWith("'");
    }

    private IExpression compare(ExpressionConstraint constraint, IExpression left, IExpression right) {
        if (left instanceof DoubleLiteralExpression first && right instanceof DoubleLiteralExpression second) {
            int result = Double.compare(first.getLiteral() + 0.0, second.getLiteral() + 0.0);
            return new BooleanLiteralExpression(
                    switch (constraint) {
                        case EqualEquationConstraint ignored -> 0 == result;
                        case NotEqualsEquationConstraint ignored -> 0 != result;
                        case GreaterEquationConstraint ignored -> 0 < result;
                        case GreaterEqualsEquationConstraint ignored -> 0 <= result;
                        case LowerEquationConstraint ignored -> 0 > result;
                        case LowerEqualsEquationConstraint ignored -> 0 >= result;
                        default -> throw new UnexpectedTypeException(constraint);
                    });
        }

        IExpression equals = isString(left) && isString(right)
                ? new BooleanLiteralExpression(left.toString().equals(right.toString()))
                : new Equals(left, right);
        return switch (constraint) {
            case EqualEquationConstraint ignored -> equals;
            case NotEqualsEquationConstraint ignored -> new NOT(equals);
            case GreaterEquationConstraint ignored -> new GreaterThan(left, right);
            case GreaterEqualsEquationConstraint ignored -> new OR(equals, new GreaterThan(left, right));
            case LowerEquationConstraint ignored -> new LessThan(left, right);
            case LowerEqualsEquationConstraint ignored -> new OR(equals, new LessThan(left, right));
            case null, default -> throw new UnexpectedTypeException(constraint);
        };
    }
}
