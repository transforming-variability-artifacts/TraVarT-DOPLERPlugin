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

import de.vill.model.Feature;
import de.vill.model.FeatureModel;
import de.vill.model.Group;
import de.vill.model.constraint.AndConstraint;
import de.vill.model.constraint.Constraint;
import de.vill.model.constraint.LiteralConstraint;
import de.vill.model.constraint.OrConstraint;
import de.vill.model.constraint.ParenthesisConstraint;

import java.util.HashSet;
import java.util.Set;

/**
 * Knows which features are selected because of the tree. A selected feature always comes with the features above it, and
 * with the mandatory features below them.
 */
final class ImpliedFeatures {

    private final FeatureModel featureModel;

    /**
     * Constructor of {@link ImpliedFeatures}.
     *
     * @param featureModel {@link FeatureModel} with a complete tree
     */
    ImpliedFeatures(FeatureModel featureModel) {
        this.featureModel = featureModel;
    }

    /**
     * Checks if the tree already guarantees a {@link Condition} when another one is true. A missing guarantee does not
     * mean that the {@link Condition} is false.
     *
     * @param condition {@link Condition} that is true
     * @param result    {@link Condition} to check
     *
     * @return true if the result is always true too
     */
    boolean isImplied(Condition condition, Condition result) {
        if (result.isTrue() || condition.isFalse()) {
            return true;
        }
        return !result.isFalse() && isSelected(result.constraint(),
                condition.isTrue() ? addFeature(featureModel.getRootFeature(), new HashSet<>()) :
                        findSelected(condition.constraint()));
    }

    private Set<String> findSelected(Constraint constraint) {
        switch (constraint) {
            case LiteralConstraint literal -> {
                Feature feature = featureModel.getFeatureMap().get(literal.getReference().getIdentifier());
                Feature start = null == feature ? featureModel.getRootFeature() : feature;
                return addFeature(start, new HashSet<>());
            }
            case ParenthesisConstraint parenthesis -> {
                return findSelected(parenthesis.getContent());
            }
            case AndConstraint and -> {
                Set<String> selected = new HashSet<>();
                and.getChildren().forEach(child -> selected.addAll(findSelected(child)));
                return selected;
            }
            case OrConstraint or -> {
                Set<String> selected = findSelected(or.getChildren().getFirst());
                or.getChildren().forEach(child -> selected.retainAll(findSelected(child)));
                return selected;
            }
            default -> {
                return addFeature(featureModel.getRootFeature(), new HashSet<>());
            }
        }
    }

    private Set<String> addFeature(Feature feature, Set<String> selected) {
        if (selected.add(feature.getFeatureName())) {
            if (null != feature.getParentFeature()) {
                addFeature(feature.getParentFeature(), selected);
            }
            feature.getChildren().stream().filter(group -> Group.GroupType.MANDATORY == group.GROUPTYPE)
                    .flatMap(group -> group.getFeatures().stream()).forEach(child -> addFeature(child, selected));
        }
        return selected;
    }

    private boolean isSelected(Constraint constraint, Set<String> selected) {
        return switch (constraint) {
            case LiteralConstraint literal -> selected.contains(literal.getReference().getIdentifier());
            case ParenthesisConstraint parenthesis -> isSelected(parenthesis.getContent(), selected);
            case AndConstraint and -> and.getChildren().stream().allMatch(child -> isSelected(child, selected));
            case OrConstraint or -> or.getChildren().stream().anyMatch(child -> isSelected(child, selected));
            default -> false;
        };
    }
}
