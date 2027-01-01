/*******************************************************************************
 * SPDX-License-Identifier: MPL-2.0
 * <p>
 * This Source Code Form is subject to the terms of the Mozilla
 * Public License, v. 2.0. If a copy of the MPL was not distributed
 * with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 * <p>
 * Contributors:
 *    @author Kevin Feichtinger
 * <p>
 * Copyright 2026 Karlsruhe Institute of Technology (KIT)
 * KASTEL - Dependability of Software-intensive Systems
 *******************************************************************************/
package edu.kit.travart.dopler.transformation.decision.to.feature.rules;

import at.jku.cps.travart.core.helpers.TraVarTUtils;
import de.vill.model.Feature;
import de.vill.model.constraint.AndConstraint;
import de.vill.model.constraint.Constraint;
import de.vill.model.constraint.EqualEquationConstraint;
import de.vill.model.constraint.GreaterEqualsEquationConstraint;
import de.vill.model.constraint.GreaterEquationConstraint;
import de.vill.model.constraint.ImplicationConstraint;
import de.vill.model.constraint.LowerEqualsEquationConstraint;
import de.vill.model.constraint.LowerEquationConstraint;
import de.vill.model.constraint.OrConstraint;
import de.vill.model.constraint.ParenthesisConstraint;
import de.vill.model.expression.Expression;
import de.vill.model.expression.LengthAggregateFunctionExpression;
import de.vill.model.expression.LiteralExpression;
import de.vill.model.expression.NumberExpression;
import de.vill.model.expression.StringExpression;
import edu.kit.dopler.model.basic.NumberRange;
import edu.kit.dopler.model.decisions.NumberDecision;
import edu.kit.dopler.model.decisions.ValueDecision;
import edu.kit.dopler.model.expressions.BinaryExpression;
import edu.kit.dopler.model.expressions.DecisionValueCallExpression;
import edu.kit.dopler.model.expressions.DoubleLiteralExpression;
import edu.kit.dopler.model.expressions.Equals;
import edu.kit.dopler.model.expressions.GreaterThan;
import edu.kit.dopler.model.expressions.IExpression;
import edu.kit.dopler.model.expressions.LessThan;
import edu.kit.dopler.model.expressions.OR;
import edu.kit.dopler.model.expressions.StringLiteralExpression;
import edu.kit.travart.dopler.transformation.decision.to.feature.DecisionFeatures;
import edu.kit.travart.dopler.transformation.exceptions.CanNotBeTranslatedException;
import edu.kit.travart.dopler.transformation.exceptions.FeatureNotPresentException;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Implementation of {@link ComparisonHandler}. In the DOPLER library, a number that is not taken is 0, and a string is
 * empty. UVL does not say what the value of an unselected feature is, so the constraints do not use it.
 */
public class ComparisonHandlerImpl implements ComparisonHandler {

    private enum Operator {
        LESS,
        LESS_OR_EQUAL,
        EQUAL,
        GREATER_OR_EQUAL,
        GREATER
    }

    /** One side of a comparison. It is a value, or the feature of a decision. */
    private record Operand(ValueDecision<?> decision, Object value) {}

    /** A possible value of an {@link Operand}: a constant, or a feature that is selected. */
    private record Case(Condition condition, Feature feature, Object value) {}

    private record Comparison(Operand left, Operator operator, Operand right) {}

    @Override
    public Optional<Condition> handleComparison(DecisionFeatures features, IExpression expression) {
        return findComparison(expression)
                .map(comparison -> compare(
                        expression,
                        comparison.operator(),
                        findCases(features, comparison.left()),
                        findCases(features, comparison.right())));
    }

    @Override
    public Condition handleValue(DecisionFeatures features, ValueDecision<?> decision, Object value) {
        Condition isEqual = compareSelected(Operator.EQUAL, findFeature(features, decision), value);
        Condition isSelected = createLiteral(features, decision);
        return features.isImplied(new Condition(true), isSelected)
                ? isEqual
                : new Condition(new AndConstraint(isSelected.constraint(), isEqual.constraint()));
    }

    @Override
    public Condition handleRange(DecisionFeatures features, NumberDecision decision) {
        if (decision.getRanges().isEmpty()) {
            return new Condition(true);
        }

        Feature feature = findFeature(features, decision);
        List<Constraint> ranges = decision.getRanges().stream()
                .map(range -> createRange(feature, range))
                .toList();
        Constraint range = 1 == ranges.size()
                ? ranges.getFirst()
                : new OrConstraint(ranges.stream().map(this::addParentheses).toArray(Constraint[]::new));
        Condition isSelected = createLiteral(features, decision);
        return new Condition(
                features.isImplied(new Condition(true), isSelected)
                        ? range
                        : new ImplicationConstraint(isSelected.constraint(), new ParenthesisConstraint(range)));
    }

    private Constraint createRange(Feature feature, NumberRange range) {
        if (range.isSingleValue()) {
            return compareSelected(Operator.EQUAL, feature, range.lower()).constraint();
        }
        return new AndConstraint(
                compareSelected(Operator.GREATER_OR_EQUAL, feature, range.lower())
                        .constraint(),
                compareSelected(Operator.LESS_OR_EQUAL, feature, range.upper()).constraint());
    }

    private Constraint addParentheses(Constraint constraint) {
        return constraint instanceof AndConstraint ? new ParenthesisConstraint(constraint) : constraint;
    }

    private Optional<Comparison> findComparison(IExpression expression) {
        Optional<Operator> operator = findOperator(expression);
        if (operator.isEmpty()) {
            return Optional.empty();
        }
        BinaryExpression comparison =
                (BinaryExpression) (expression instanceof OR or ? or.getLeftExpression() : expression);
        Optional<Operand> left = findOperand(comparison.getLeftExpression());
        Optional<Operand> right = findOperand(comparison.getRightExpression());
        return left.isPresent() && right.isPresent()
                ? Optional.of(new Comparison(left.get(), operator.get(), right.get()))
                : Optional.empty();
    }

    /** The library has no operators for 'less or equal' and 'greater or equal', so they are two comparisons. */
    private Optional<Operator> findOperator(IExpression expression) {
        return switch (expression) {
            case Equals equals -> Optional.of(Operator.EQUAL);
            case LessThan lessThan -> Optional.of(Operator.LESS);
            case GreaterThan greaterThan -> Optional.of(Operator.GREATER);
            case OR or -> {
                Optional<Operator> first = findOperator(or.getLeftExpression());
                Optional<Operator> second = findOperator(or.getRightExpression());
                if (first.isEmpty() || second.isEmpty() || !hasSameOperands(or)) {
                    yield Optional.empty();
                }
                List<Operator> both = List.of(first.get(), second.get());
                if (!both.contains(Operator.EQUAL)) {
                    yield Optional.empty();
                }
                yield both.contains(Operator.LESS)
                        ? Optional.of(Operator.LESS_OR_EQUAL)
                        : both.contains(Operator.GREATER) ? Optional.of(Operator.GREATER_OR_EQUAL) : Optional.empty();
            }
            default -> Optional.empty();
        };
    }

    private boolean hasSameOperands(OR or) {
        return or.getLeftExpression() instanceof BinaryExpression first
                && !(first instanceof OR)
                && or.getRightExpression() instanceof BinaryExpression second
                && !(second instanceof OR)
                && findOperand(first.getLeftExpression()).isPresent()
                && findOperand(first.getRightExpression()).isPresent()
                && Objects.equals(findOperand(first.getLeftExpression()), findOperand(second.getLeftExpression()))
                && Objects.equals(findOperand(first.getRightExpression()), findOperand(second.getRightExpression()));
    }

    private Optional<Operand> findOperand(IExpression expression) {
        return switch (expression) {
            case DoubleLiteralExpression literal -> Optional.of(new Operand(null, literal.getLiteral()));
            case StringLiteralExpression literal -> Optional.of(new Operand(null, removeQuotes(literal.getLiteral())));
            case DecisionValueCallExpression call
            when call.getDecision() instanceof ValueDecision<?> decision -> Optional.of(new Operand(decision, null));
            default -> Optional.empty();
        };
    }

    /** The library keeps the quotes of strings in conditions, but not of strings in actions. */
    private String removeQuotes(String literal) {
        boolean hasQuotes = 1 < literal.length() && literal.startsWith("'") && literal.endsWith("'");
        return hasQuotes ? literal.substring(1, literal.length() - 1) : literal;
    }

    private List<Case> findCases(DecisionFeatures features, Operand operand) {
        ValueDecision<?> decision = operand.decision();
        if (null == decision) {
            return List.of(new Case(new Condition(true), null, operand.value()));
        }

        Condition isSelected = createLiteral(features, decision);
        Feature feature = findFeature(features, decision);
        return features.isImplied(new Condition(true), isSelected)
                ? List.of(new Case(new Condition(true), feature, null))
                : List.of(
                        new Case(isSelected, feature, null),
                        new Case(isSelected.not(), null, decision.getStandardValue()));
    }

    private Condition compare(IExpression expression, Operator operator, List<Case> left, List<Case> right) {
        Condition result = new Condition(false);
        for (Case first : left) {
            for (Case second : right) {
                Condition comparison = compare(expression, operator, first, second);
                result = result.or(first.condition().and(second.condition()).and(comparison));
            }
        }
        return result;
    }

    private Condition compare(IExpression expression, Operator operator, Case left, Case right) {
        if (null != left.feature() && null != right.feature()) {
            return new Condition(createConstraint(
                    operator, new LiteralExpression(left.feature()), new LiteralExpression(right.feature())));
        }
        if (null != left.feature()) {
            return compareSelected(operator, left.feature(), right.value());
        }
        if (null != right.feature()) {
            return compareSelected(mirror(operator), right.feature(), left.value());
        }
        return new Condition(compareValues(expression, operator, left.value(), right.value()));
    }

    private boolean compareValues(IExpression expression, Operator operator, Object left, Object right) {
        if (left instanceof Double first && right instanceof Double second) {
            int result = Double.compare(first + 0.0, second + 0.0); // 0.0 and -0.0 are the same
            return switch (operator) {
                case LESS -> 0 > result;
                case LESS_OR_EQUAL -> 0 >= result;
                case EQUAL -> 0 == result;
                case GREATER_OR_EQUAL -> 0 <= result;
                case GREATER -> 0 < result;
            };
        }
        if (Operator.EQUAL == operator && left instanceof String && right instanceof String) {
            return left.equals(right);
        }
        throw new CanNotBeTranslatedException(expression);
    }

    private Condition compareSelected(Operator operator, Feature feature, Object value) {
        Expression expression = new LiteralExpression(feature);
        if (value instanceof String stringValue) {
            // UVL has no empty string
            return new Condition(
                    stringValue.isEmpty()
                            ? createConstraint(
                                    operator, new LengthAggregateFunctionExpression(feature), new NumberExpression(0))
                            : createConstraint(operator, expression, new StringExpression(stringValue)));
        }
        return new Condition(createConstraint(operator, expression, new NumberExpression((Double) value)));
    }

    private Constraint createConstraint(Operator operator, Expression left, Expression right) {
        return switch (operator) {
            case LESS -> new LowerEquationConstraint(left, right);
            case LESS_OR_EQUAL -> new LowerEqualsEquationConstraint(left, right);
            case EQUAL -> new EqualEquationConstraint(left, right);
            case GREATER_OR_EQUAL -> new GreaterEqualsEquationConstraint(left, right);
            case GREATER -> new GreaterEquationConstraint(left, right);
        };
    }

    private Operator mirror(Operator operator) {
        return switch (operator) {
            case LESS -> Operator.GREATER;
            case LESS_OR_EQUAL -> Operator.GREATER_OR_EQUAL;
            case EQUAL -> Operator.EQUAL;
            case GREATER_OR_EQUAL -> Operator.LESS_OR_EQUAL;
            case GREATER -> Operator.LESS;
        };
    }

    private Feature findFeature(DecisionFeatures features, ValueDecision<?> decision) {
        return features.findFeature(decision)
                .orElseThrow(() -> new FeatureNotPresentException(decision.getDisplayId()));
    }

    private Condition createLiteral(DecisionFeatures features, ValueDecision<?> decision) {
        return new Condition(
                TraVarTUtils.createLiteral(findFeature(features, decision).getFeatureName()));
    }
}
