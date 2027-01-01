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
package edu.kit.travart.dopler.transformation.feature.to.decision.constraint;

import at.jku.cps.travart.core.helpers.TraVarTUtils;
import de.vill.model.Feature;
import de.vill.model.Group;
import de.vill.model.constraint.AndConstraint;
import de.vill.model.constraint.Constraint;
import de.vill.model.constraint.ImplicationConstraint;
import de.vill.model.constraint.LiteralConstraint;
import de.vill.model.constraint.NotConstraint;
import de.vill.model.constraint.OrConstraint;
import de.vill.model.constraint.ParenthesisConstraint;
import edu.kit.dopler.model.decisions.BooleanDecision;
import edu.kit.dopler.model.decisions.EnumerationDecision;
import edu.kit.dopler.model.decisions.IDecision;
import edu.kit.dopler.model.expressions.BooleanLiteralExpression;
import edu.kit.travart.dopler.transformation.util.FeatureIds;
import edu.kit.travart.dopler.transformation.util.IndexedDecisionModel;
import edu.kit.travart.dopler.transformation.util.IndexedFeatureModel;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Knows what a rule needs because of the tree. In a decision model, a rule only has an effect if its decision is taken,
 * and it can set a decision that is not visible. In a feature model, a constraint always has an effect, and a feature
 * is only selected together with the features above it.
 */
final class RulePlacement {

    private final IndexedFeatureModel featureModel;
    private final FeatureIds featureIds;
    private final Set<String> required = new HashSet<>();
    private final Set<String> selected = new HashSet<>();

    /**
     * Constructor of {@link RulePlacement}.
     *
     * @param featureModel {@link IndexedFeatureModel}
     * @param featureIds   {@link FeatureIds} of the features
     * @param excluded     conjunctions that are false if the condition of the rule is true
     */
    RulePlacement(IndexedFeatureModel featureModel, FeatureIds featureIds, Collection<List<Constraint>> excluded) {
        this.featureModel = featureModel;
        this.featureIds = featureIds;
        excluded.stream()
                .filter(conjunction -> 1 == conjunction.size())
                .map(List::getFirst)
                .filter(NotConstraint.class::isInstance)
                .map(constraint -> ((NotConstraint) constraint).getContent())
                .map(this::findFeature)
                .flatMap(Optional::stream)
                .forEach(this::select);
    }

    /**
     * Constructor of {@link RulePlacement}.
     *
     * @param featureModel {@link IndexedFeatureModel}
     * @param featureIds   {@link FeatureIds} of the features
     * @param excluded     {@link Constraint} that is false if the condition of the rule is true
     */
    RulePlacement(IndexedFeatureModel featureModel, FeatureIds featureIds, Constraint excluded) {
        this.featureModel = featureModel;
        this.featureIds = featureIds;
        selectTrueLiterals(excluded, false);
    }

    /** Selects the features that must be selected when the constraint has the given value. */
    private void selectTrueLiterals(Constraint constraint, boolean value) {
        switch (constraint) {
            case ParenthesisConstraint parenthesis -> selectTrueLiterals(parenthesis.getContent(), value);
            case NotConstraint not -> selectTrueLiterals(not.getContent(), !value);
            case AndConstraint and
            when value -> and.getConstraintSubParts().forEach(part -> selectTrueLiterals(part, true));
            case OrConstraint or
            when !value -> or.getConstraintSubParts().forEach(part -> selectTrueLiterals(part, false));
            case ImplicationConstraint implication
            when !value -> {
                selectTrueLiterals(implication.getLeft(), true);
                selectTrueLiterals(implication.getRight(), false);
            }
            case LiteralConstraint literal when value -> findFeature(literal).ifPresent(this::select);
            default -> {
                // It is not clear which part has which value
            }
        }
    }

    /**
     * Finds the features that the rule also has to select, because they are above a selected one. It is not enough that
     * the condition guarantees them because of the tree: a decision is also taken if a rule sets it, so without them,
     * decisions could be the reason for each other.
     *
     * @param conclusion {@link Constraint}s that become the actions of the rule
     *
     * @return names of the features, without those that are in the condition
     */
    List<String> findMissingParents(Collection<Constraint> conclusion) {
        List<String> parents = new ArrayList<>();
        Set<String> known = new HashSet<>(required);
        List<Feature> features = conclusion.stream()
                .map(this::findFeature)
                .flatMap(Optional::stream)
                .toList();
        features.forEach(feature -> known.add(feature.getFeatureName()));
        for (Feature feature : features) {
            Feature parent = feature.getParentFeature();
            while (null != parent) {
                if (isQuestion(parent.getParentGroup())) {
                    if (!known.add(parent.getFeatureName())) {
                        break;
                    }
                    parents.add(parent.getFeatureName());
                }
                parent = parent.getParentFeature();
            }
        }
        return parents;
    }

    /** There is nothing to choose in a mandatory group, and in a group that must have its only feature. */
    private boolean isQuestion(Group group) {
        if (null == group) {
            return false;
        }
        return switch (group.GROUPTYPE) {
            case MANDATORY -> false;
            case ALTERNATIVE, OR -> 1 < group.getFeatures().size();
            default -> true;
        };
    }

    /**
     * Checks if a decision is always taken when the condition of the rule is true.
     *
     * @param decision {@link IDecision}
     *
     * @return true if a rule at this decision has an effect
     */
    boolean isTaken(IDecision<?> decision) {
        String name = decision instanceof EnumerationDecision enumeration
                ? enumeration
                        .getEnumeration()
                        .getEnumerationLiterals()
                        .iterator()
                        .next()
                        .getValue()
                : featureIds.getName(decision.getDisplayId());
        Optional<Feature> feature = featureModel.features().findFeatureByName(name);
        if (feature.isEmpty()) {
            return decision.getVisibilityCondition() instanceof BooleanLiteralExpression literal
                    && literal.getLiteral();
        }

        // A boolean or enumeration decision asks for the feature, so the feature itself does not have to be selected
        boolean hasQuestion = decision instanceof BooleanDecision || decision instanceof EnumerationDecision;
        Feature current = hasQuestion ? feature.get().getParentFeature() : feature.get();
        while (null != current && !selected.contains(current.getFeatureName())) {
            if (isQuestion(current.getParentGroup())) {
                return false;
            }
            current = current.getParentFeature();
        }
        return true;
    }

    /**
     * Finds a decision that is always taken.
     *
     * @param decisionModel {@link IndexedDecisionModel}
     *
     * @return first {@link IDecision} that is taken. The first decision of a model is always visible
     */
    Optional<IDecision<?>> findTaken(IndexedDecisionModel decisionModel) {
        for (IDecision<?> decision : decisionModel.getModel().getDecisions()) {
            if (isTaken(decision)) {
                return Optional.of(decision);
            }
        }
        return Optional.empty();
    }

    private Optional<Feature> findFeature(Constraint constraint) {
        return constraint instanceof LiteralConstraint literal
                ? featureModel.features().findFeatureByName(TraVarTUtils.getLiteralName(literal))
                : Optional.empty();
    }

    private void select(Feature feature) {
        required.add(feature.getFeatureName());
        Feature current = feature;
        while (null != current) {
            selected.add(current.getFeatureName());
            current = current.getParentFeature();
        }
    }
}
