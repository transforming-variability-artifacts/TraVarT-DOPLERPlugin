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
package edu.kit.travart.dopler.transformation.util;

import de.vill.model.Attribute;
import de.vill.model.Feature;
import de.vill.model.FeatureModel;
import de.vill.model.Group;
import de.vill.model.constraint.AndConstraint;
import de.vill.model.constraint.Constraint;
import de.vill.model.constraint.ExpressionConstraint;
import de.vill.model.constraint.LiteralConstraint;
import de.vill.model.constraint.OrConstraint;
import de.vill.model.constraint.ParenthesisConstraint;
import de.vill.model.expression.Expression;
import de.vill.model.expression.LengthAggregateFunctionExpression;
import de.vill.model.expression.LiteralExpression;
import de.vill.model.expression.NumberExpression;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import java.util.stream.Stream;

/** Implementation of {@link FeatureModelComparator}. It compares a description of each feature and constraint. */
public class FeatureModelComparatorImpl implements FeatureModelComparator {

    private static final String SEPARATOR = "\n";

    @Override
    public boolean isSame(FeatureModel first, FeatureModel second) {
        return first.getImports().isEmpty()
                && second.getImports().isEmpty()
                && describeFeatures(first).equals(describeFeatures(second))
                && describeConstraints(first).equals(describeConstraints(second));
    }

    private List<String> describeFeatures(FeatureModel model) {
        List<String> descriptions = new ArrayList<>();
        addDescriptions(model.getRootFeature(), "", descriptions);
        return descriptions.stream().sorted().toList();
    }

    private void addDescriptions(Feature feature, String place, List<String> descriptions) {
        List<String> attributes = feature.getAttributes().values().stream()
                .map(this::describe)
                .sorted()
                .toList();
        descriptions.add(String.join(
                SEPARATOR,
                feature.getFeatureName(),
                String.valueOf(feature.getFeatureType()),
                String.valueOf(feature.getCardinality()),
                place,
                attributes.toString()));

        for (Group group : feature.getChildren()) {
            String groupDescription = describe(feature, group);
            group.getFeatures().forEach(child -> addDescriptions(child, groupDescription, descriptions));
        }
    }

    /** It does not matter if optional or mandatory features are in one group or in several. */
    private String describe(Feature parent, Group group) {
        boolean isGroupImportant =
                switch (group.GROUPTYPE) {
                    case MANDATORY, OPTIONAL -> false;
                    case OR, ALTERNATIVE, GROUP_CARDINALITY -> true;
                };
        String features = isGroupImportant
                ? group.getFeatures().stream()
                        .map(Feature::getFeatureName)
                        .sorted()
                        .toList()
                        .toString()
                : "";
        return String.join(
                SEPARATOR,
                parent.getFeatureName(),
                group.GROUPTYPE.toString(),
                String.valueOf(group.getCardinality()),
                features);
    }

    private String describe(Attribute<?> attribute) {
        Object value = attribute.getValue() instanceof Number number ? number.doubleValue() : attribute.getValue();
        return attribute.getName() + " " + value;
    }

    private List<String> describeConstraints(FeatureModel model) {
        return model.getConstraints().stream().map(this::describe).sorted().toList();
    }

    private String describe(Constraint constraint) {
        return switch (constraint) {
            case ParenthesisConstraint parenthesis -> describe(parenthesis.getContent());
            case LiteralConstraint literal -> literal.getReference().getIdentifier();
            case AndConstraint and -> describe("&", findParts(and, part -> part instanceof AndConstraint));
            case OrConstraint or -> describe("|", findParts(or, part -> part instanceof OrConstraint));
            case ExpressionConstraint expression ->
                describe(
                        expression.getClass().getSimpleName(),
                        Stream.of(expression.getLeft(), expression.getRight()).map(this::describe));
            default ->
                describe(
                        constraint.getClass().getSimpleName(),
                        constraint.getConstraintSubParts().stream().map(this::describe));
        };
    }

    private String describe(String operator, Stream<String> parts) {
        return operator + parts.toList();
    }

    /** {@code (A & B) & C} and {@code A & (B & C)} are the same. */
    private Stream<String> findParts(Constraint constraint, Predicate<Constraint> isSameOperator) {
        List<String> parts = new ArrayList<>();
        addParts(constraint, isSameOperator, parts);
        return parts.stream().sorted();
    }

    private void addParts(Constraint constraint, Predicate<Constraint> isSameOperator, List<String> parts) {
        for (Constraint part : constraint.getConstraintSubParts()) {
            Constraint content = part;
            while (content instanceof ParenthesisConstraint parenthesis) {
                content = parenthesis.getContent();
            }
            if (isSameOperator.test(content)) {
                addParts(content, isSameOperator, parts);
            } else {
                parts.add(describe(content));
            }
        }
    }

    private String describe(Expression expression) {
        return switch (expression) {
            case NumberExpression number -> String.valueOf(number.getNumber() + 0.0);
            case LengthAggregateFunctionExpression length ->
                "len " + length.getReference().getIdentifier();
            case LiteralExpression literal
            when null != literal.getContent() -> literal.getContent().getIdentifier();
            default -> expression.toString(true, "");
        };
    }
}
