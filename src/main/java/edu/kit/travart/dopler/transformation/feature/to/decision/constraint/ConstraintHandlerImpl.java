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
import de.vill.model.FeatureModel;
import de.vill.model.constraint.AndConstraint;
import de.vill.model.constraint.Constraint;
import de.vill.model.constraint.ExpressionConstraint;
import de.vill.model.constraint.NotConstraint;
import edu.kit.dopler.model.actions.BooleanEnforce;
import edu.kit.dopler.model.actions.DisAllows;
import edu.kit.dopler.model.actions.EnumEnforce;
import edu.kit.dopler.model.actions.IAction;
import edu.kit.dopler.model.actions.NumberEnforce;
import edu.kit.dopler.model.actions.StringEnforce;
import edu.kit.dopler.model.actions.ValueRestrictionAction;
import edu.kit.dopler.model.basic.Rule;
import edu.kit.dopler.model.decisions.BooleanDecision;
import edu.kit.dopler.model.decisions.EnumerationDecision;
import edu.kit.dopler.model.decisions.IDecision;
import edu.kit.dopler.model.decisions.NumberDecision;
import edu.kit.dopler.model.decisions.StringDecision;
import edu.kit.dopler.model.expressions.AND;
import edu.kit.dopler.model.expressions.BooleanLiteralExpression;
import edu.kit.dopler.model.expressions.Equals;
import edu.kit.dopler.model.expressions.GreaterThan;
import edu.kit.dopler.model.expressions.IExpression;
import edu.kit.dopler.model.expressions.LessThan;
import edu.kit.dopler.model.expressions.NOT;
import edu.kit.dopler.model.expressions.OR;
import edu.kit.dopler.model.expressions.StringLiteralExpression;
import edu.kit.dopler.model.values.BooleanValue;
import edu.kit.dopler.model.values.DoubleValue;
import edu.kit.dopler.model.values.StringValue;
import edu.kit.travart.dopler.transformation.exceptions.CanNotBeTranslatedException;
import edu.kit.travart.dopler.transformation.exceptions.DecisionNotPresentException;
import edu.kit.travart.dopler.transformation.exceptions.DnfAlwaysFalseException;
import edu.kit.travart.dopler.transformation.exceptions.DnfAlwaysTrueException;
import edu.kit.travart.dopler.transformation.exceptions.ModelInvalidException;
import edu.kit.travart.dopler.transformation.exceptions.UnexpectedTypeException;
import edu.kit.travart.dopler.transformation.feature.to.decision.constraint.dnf.DnfAlwaysTrueAndFalseRemover;
import edu.kit.travart.dopler.transformation.feature.to.decision.constraint.dnf.DnfToTreeConverter;
import edu.kit.travart.dopler.transformation.feature.to.decision.constraint.dnf.TreeToDnfConverter;
import edu.kit.travart.dopler.transformation.util.IndexedDecisionModel;
import edu.kit.travart.dopler.transformation.util.IndexedFeatureModel;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.Stack;
import java.util.stream.Collectors;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Implementation of {@link ConstraintHandler}.
 */
public class ConstraintHandlerImpl implements ConstraintHandler {

    private static final Logger LOGGER = LogManager.getLogger(ConstraintHandlerImpl.class);

    private final ConstraintSplitter constraintSplitter;
    private final TreeToDnfConverter treeToDnfConverter;
    private final DnfToTreeConverter dnfToTreeConverter;
    private final ActionCreator actionCreator;
    private final ConditionCreator conditionCreator;
    private final DnfAlwaysTrueAndFalseRemover dnfAlwaysTrueAndFalseRemover;

    /**
     * Constructor of {@link ConstraintHandlerImpl}.
     *
     * @param constraintSplitter           {@link ConstraintSplitter}
     * @param treeToDnfConverter           {@link TreeToDnfConverter}
     * @param dnfToTreeConverter           {@link DnfToTreeConverter}
     * @param actionCreator                {@link ActionCreator}
     * @param conditionCreator             {@link ConditionCreator}
     * @param dnfAlwaysTrueAndFalseRemover {@link DnfAlwaysTrueAndFalseRemover}
     */
    public ConstraintHandlerImpl(
            ConstraintSplitter constraintSplitter,
            TreeToDnfConverter treeToDnfConverter,
            DnfToTreeConverter dnfToTreeConverter,
            ActionCreator actionCreator,
            ConditionCreator conditionCreator,
            DnfAlwaysTrueAndFalseRemover dnfAlwaysTrueAndFalseRemover) {
        this.constraintSplitter = constraintSplitter;
        this.treeToDnfConverter = treeToDnfConverter;
        this.dnfToTreeConverter = dnfToTreeConverter;
        this.actionCreator = actionCreator;
        this.conditionCreator = conditionCreator;
        this.dnfAlwaysTrueAndFalseRemover = dnfAlwaysTrueAndFalseRemover;
    }

    /**
     * If the {@link Constraint}s in the given  {@link FeatureModel} has {@link AndConstraint}s as roots, then split
     * them up into several {@link Constraint}s. E.g.: {@code (A => B) & (C => D) ~> A => B, C => D}
     *
     * @return {@link List} of all constraints in the given {@link FeatureModel} where no root {@link Constraint} is a
     * {@link AndConstraint}
     */
    private static List<Constraint> getSanitizedConstraints(FeatureModel featureModel) {
        Stack<Constraint> stack = new Stack<>();
        featureModel.getConstraints().reversed().forEach(stack::push);
        List<Constraint> sanitisedConstrains = new ArrayList<>();
        while (!stack.empty()) {
            Constraint current = stack.pop();
            if (current instanceof AndConstraint andConstraint) {
                andConstraint.getConstraintSubParts().forEach(stack::push);
            } else {
                sanitisedConstrains.add(current);
            }
        }
        return sanitisedConstrains;
    }

    @Override
    public void handleConstraints(IndexedFeatureModel featureModel, IndexedDecisionModel decisionModel) {
        for (Constraint constraint : getSanitizedConstraints(featureModel.model())) {
            if (containsExpression(constraint)) {
                handleExpressionConstraint(featureModel, decisionModel, constraint);
                continue;
            }

            for (Constraint part : constraintSplitter.split(constraint)) {
                handleConstraint(featureModel, decisionModel, part);
            }
        }
    }

    private void handleConstraint(
            IndexedFeatureModel featureModel, IndexedDecisionModel decisionModel, Constraint constraint) {
        List<List<Constraint>> dnf = convertConstraintIntoDnf(featureModel, constraint);
        // The last conjunction becomes the actions, and the others are false if the rule has an effect
        RulePlacement placement = new RulePlacement(
                featureModel,
                decisionModel.getFeatureIds(),
                dnf.isEmpty() ? dnf : List.copyOf(dnf.subList(0, dnf.size() - 1)));
        Optional<Rule> rule = createRuleFromDnf(featureModel, decisionModel, dnf, placement);
        rule.ifPresent(otherRule -> distributeRule(otherRule, decisionModel, placement));
    }

    /** Converts the given constraint into DNF. */
    private List<List<Constraint>> convertConstraintIntoDnf(IndexedFeatureModel featureModel, Constraint constraint) {
        try {
            List<List<Constraint>> dnf = treeToDnfConverter.convertToDnf(constraint);
            return dnfAlwaysTrueAndFalseRemover.removeAlwaysTruOrFalseConstraints(featureModel, dnf);
        } catch (DnfAlwaysFalseException e) {
            // Constraint is always false. Model is invalid.
            throw new ModelInvalidException("Model is invalid. One of the constraints is always false.", e);
        } catch (DnfAlwaysTrueException e) {
            // Constraint is always true. No rule should be generated. Return empty DNF.
            return new ArrayList<>();
        }
    }

    /** Converts the given constraint in DNF into a {@link Rule} from the decision model. */
    private Optional<Rule> createRuleFromDnf(
            IndexedFeatureModel featureModel,
            IndexedDecisionModel decisionModel,
            List<List<Constraint>> dnf,
            RulePlacement placement) {

        // DNF contains no OR
        if (1 == dnf.size()) {
            Set<IAction> actions = createActions(decisionModel, dnf.getFirst(), placement);
            return Optional.of(new Rule(new BooleanLiteralExpression(true), actions));
        }

        // DNF contains at least one OR
        if (1 < dnf.size()) {
            // Outer right conjunction contains the actions
            Set<IAction> actions = createActions(decisionModel, dnf.removeLast(), placement);

            // All the other conjunctions create the condition
            IExpression condition = conditionCreator.createCondition(decisionModel, featureModel, createLeft(dnf));

            return Optional.of(new Rule(condition, actions));
        }

        return Optional.empty();
    }

    private boolean containsExpression(Constraint constraint) {
        return constraint instanceof ExpressionConstraint
                || constraint.getConstraintSubParts().stream().anyMatch(this::containsExpression);
    }

    private Set<IAction> createActions(
            IndexedDecisionModel decisionModel, List<Constraint> conjunction, RulePlacement placement) {
        Set<IAction> actions = new LinkedHashSet<>();
        for (Constraint constraint : conjunction) {
            actions.add(actionCreator.createAction(decisionModel, constraint));
        }
        for (String parent : placement.findMissingParents(conjunction)) {
            actions.add(actionCreator.createAction(decisionModel, TraVarTUtils.createLiteral(parent)));
        }
        return actions;
    }

    /**
     * There is no way to model a constraint like "A < 10" as an action. Therefore, the whole constraint becomes the
     * condition, and the action is a contradiction. This needs no DNF, which could be exponentially larger.
     */
    private void handleExpressionConstraint(
            IndexedFeatureModel featureModel, IndexedDecisionModel decisionModel, Constraint constraint) {
        IExpression condition;
        try {
            condition = conditionCreator.createCondition(decisionModel, featureModel, constraint);
        } catch (CanNotBeTranslatedException e) {
            // DOPLER has no calculations, e.g., A + B > 5
            LOGGER.warn("The constraint {} can not be written in DOPLER, it is lost", constraint);
            return;
        }

        // Only constants, e.g., the attribute of a feature that is always selected
        if (condition instanceof BooleanLiteralExpression literal) {
            if (!literal.getLiteral()) {
                throw new ModelInvalidException("Model is invalid. One of the constraints is always false.");
            }
            return;
        }

        Rule rule = new Rule(new NOT(condition), new LinkedHashSet<>(createContradiction(decisionModel)));
        distributeRule(rule, decisionModel, new RulePlacement(featureModel, decisionModel.getFeatureIds(), constraint));
    }

    /** Converts the given left side of the DNF to a tree and removes double negations if needed. */
    private Constraint createLeft(List<List<Constraint>> leftSide) {
        Constraint left = new NotConstraint(dnfToTreeConverter.createDnfFromList(leftSide));
        if (((NotConstraint) left).getContent() instanceof NotConstraint) {
            left = ((NotConstraint) ((NotConstraint) left).getContent()).getContent();
        }
        return left;
    }

    /** Distribute the generated rule to its decisions. Without one that is always taken, it goes to another decision. */
    private void distributeRule(Rule rule, IndexedDecisionModel decisionModel, RulePlacement placement) {
        List<IDecision<?>> decisions = new ArrayList<>();
        // Add rule to the decisions of the condition
        // To keep rules like if(true) {decision=true}, they are need to restore to fm
        if (rule.getCondition() instanceof BooleanLiteralExpression) {
            rule.getActions().stream()
                    .sorted(Comparator.comparing(Object::toString))
                    .filter(action -> action instanceof ValueRestrictionAction)
                    .map(action -> (ValueRestrictionAction) action)
                    .forEach(action -> decisions.add(action.getDecision()));
        } else {
            Set<String> decisionIds = getDecisionIds(rule.getCondition());
            for (String decisionId : decisionIds) {
                Optional<IDecision<?>> decisionOptional = decisionModel.findDecisionById(decisionId);
                decisionOptional.ifPresent(decisions::add);
            }
        }
        decisions.removeIf(decision -> !placement.isTaken(decision));
        if (decisions.isEmpty()) {
            placement.findTaken(decisionModel).ifPresent(decisions::add);
        }
        decisions.forEach(decision -> decision.addRule(rule));
    }

    private Set<String> getDecisionIds(IExpression condition) {
        Set<String> decisionIds = new LinkedHashSet<>();
        // Recursive lookUp for decisionIds
        if (condition instanceof StringLiteralExpression stringLiteralExpression) {
            decisionIds.add(stringLiteralExpression.getLiteral());
        } else if (condition instanceof Equals equalsExpression) {
            decisionIds.addAll(getDecisionIds(equalsExpression.getLeftExpression()));
            decisionIds.addAll(getDecisionIds(equalsExpression.getRightExpression()));
        } else if (condition instanceof NOT notExpression) {
            decisionIds.addAll(getDecisionIds(notExpression.getOperand()));
        } else if (condition instanceof AND andExpression) {
            decisionIds.addAll(getDecisionIds(andExpression.getLeftExpression()));
            decisionIds.addAll(getDecisionIds(andExpression.getRightExpression()));
        } else if (condition instanceof OR orExpression) {
            decisionIds.addAll(getDecisionIds(orExpression.getLeftExpression()));
            decisionIds.addAll(getDecisionIds(orExpression.getRightExpression()));
        } else if (condition instanceof GreaterThan greaterThanExpression) {
            decisionIds.addAll(getDecisionIds(greaterThanExpression.getLeftExpression()));
            decisionIds.addAll(getDecisionIds(greaterThanExpression.getRightExpression()));
        } else if (condition instanceof LessThan lessThanExpression) {
            decisionIds.addAll(getDecisionIds(lessThanExpression.getLeftExpression()));
            decisionIds.addAll(getDecisionIds(lessThanExpression.getRightExpression()));
        }
        // Other Expression types are ignored (e.g. Boolean, Double) and these do not contain decision IDs.

        // Strip part after first dot to get the correct ID
        decisionIds = decisionIds.stream()
                .map(id -> {
                    int firstIndex = id.indexOf('.');
                    return (firstIndex != -1) ? id.substring(0, firstIndex) : id;
                })
                .collect(Collectors.toSet());

        return decisionIds;
    }

    /** Creates a set of {@link IAction}s that contradict each other. */
    private List<IAction> createContradiction(IndexedDecisionModel decisionModel) {
        // Use always the same decision to create contradiction, if possible without a string, because the library can
        // not read models that set and compare strings
        Optional<IDecision<?>> decisionOptional = decisionModel.getModel().getDecisions().stream()
                .min(Comparator.<IDecision<?>>comparingInt(decision -> switch (decision) {
                            case BooleanDecision ignored -> 0;
                            case NumberDecision ignored -> 0;
                            case EnumerationDecision ignored -> 1;
                            default -> 2;
                        })
                        .thenComparing(IDecision::getDisplayId));
        if (decisionOptional.isEmpty()) {
            throw new DecisionNotPresentException("First");
        }

        return switch (decisionOptional.get()) {
            case BooleanDecision booleanDecision ->
                List.of(
                        new BooleanEnforce(booleanDecision, new BooleanValue(Boolean.TRUE)),
                        new BooleanEnforce(booleanDecision, new BooleanValue(Boolean.FALSE)));
            case StringDecision stringDecision ->
                List.of(
                        new StringEnforce(stringDecision, new StringValue("A")),
                        new StringEnforce(stringDecision, new StringValue("B")));
            case NumberDecision numberDecision ->
                List.of(
                        new NumberEnforce(numberDecision, new DoubleValue(1.0)),
                        new NumberEnforce(numberDecision, new DoubleValue(-1.0)));
            case EnumerationDecision enumeration -> {
                StringValue value = new StringValue(enumeration
                        .getEnumeration()
                        .getEnumerationLiterals()
                        .iterator()
                        .next()
                        .getValue());
                yield List.of(new EnumEnforce(enumeration, value), new DisAllows(enumeration, value));
            }
            default -> throw new UnexpectedTypeException(decisionOptional.get());
        };
    }
}
