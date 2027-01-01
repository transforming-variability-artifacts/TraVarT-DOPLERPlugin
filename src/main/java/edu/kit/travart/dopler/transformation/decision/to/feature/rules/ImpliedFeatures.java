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
import de.vill.model.Group;
import de.vill.model.constraint.AndConstraint;
import de.vill.model.constraint.Constraint;
import de.vill.model.constraint.LiteralConstraint;
import de.vill.model.constraint.NotConstraint;
import de.vill.model.constraint.OrConstraint;
import de.vill.model.constraint.ParenthesisConstraint;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;

/**
 * Knows which features are selected because of the tree. A selected feature always comes with the features above it, and
 * with the mandatory features below them.
 */
public final class ImpliedFeatures {

    private final Map<String, Feature> features = new HashMap<>();
    private final Set<Feature> openFeatures = Collections.newSetFromMap(new IdentityHashMap<>());

    /**
     * Constructor of {@link ImpliedFeatures}.
     *
     * @param root {@link Feature} at the root of the tree
     */
    public ImpliedFeatures(Feature root) {
        addFeature(root);
    }

    /**
     * Adds a new {@link Feature} of the tree, and all below it.
     *
     * @param feature {@link Feature}
     */
    public void addFeature(Feature feature) {
        features.put(feature.getFeatureName(), feature);
        feature.getChildren().forEach(group -> group.getFeatures().forEach(this::addFeature));
    }

    /**
     * Marks features with a place in the tree that is not sure yet. They do not guarantee the features above them.
     *
     * @param newOpenFeatures {@link Feature}s
     */
    public void open(Collection<Feature> newOpenFeatures) {
        openFeatures.addAll(newOpenFeatures);
    }

    /**
     * Removes the mark, because the place in the tree is right.
     *
     * @param closedFeatures {@link Feature}s
     */
    public void close(Collection<Feature> closedFeatures) {
        closedFeatures.forEach(openFeatures::remove);
    }

    /**
     * Checks if a {@link Feature} is in the tree.
     *
     * @param feature {@link Feature} to search for
     *
     * @return true if it is the root or below the root
     */
    public boolean contains(Feature feature) {
        return feature == features.get(feature.getFeatureName());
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
    public boolean isImplied(Condition condition, Condition result) {
        if (result.isTrue() || condition.isFalse()) {
            return true;
        }
        return !result.isFalse()
                && isSelected(
                        result.constraint(), condition.isTrue() ? Set.of() : findSelected(condition.constraint()));
    }

    /** Finds the names of the features in a constraint that must be selected, and of all features above them. */
    private Set<String> findSelected(Constraint constraint) {
        Set<String> selected = new HashSet<>();
        switch (constraint) {
            case LiteralConstraint literal -> {
                Feature feature = features.get(literal.getReference().getIdentifier());
                while (null != feature) {
                    selected.add(feature.getFeatureName());
                    feature = openFeatures.contains(feature) ? null : feature.getParentFeature();
                }
            }
            case ParenthesisConstraint parenthesis -> selected.addAll(findSelected(parenthesis.getContent()));
            case AndConstraint and -> and.getChildren().forEach(child -> selected.addAll(findSelected(child)));
            case OrConstraint or -> {
                selected.addAll(findSelected(or.getChildren().getFirst()));
                or.getChildren().forEach(child -> selected.retainAll(findSelected(child)));
            }
            case NotConstraint not -> selected.addAll(findSelectedIfFalse(not.getContent()));
            default -> {
                // No feature must be selected
            }
        }
        return selected;
    }

    /** The same as {@link #findSelected(Constraint)} for a constraint that is false, e.g., {@code A | !B}. */
    private Set<String> findSelectedIfFalse(Constraint constraint) {
        Set<String> selected = new HashSet<>();
        switch (constraint) {
            case NotConstraint not -> selected.addAll(findSelected(not.getContent()));
            case ParenthesisConstraint parenthesis -> selected.addAll(findSelectedIfFalse(parenthesis.getContent()));
            case OrConstraint or -> or.getChildren().forEach(child -> selected.addAll(findSelectedIfFalse(child)));
            case AndConstraint and -> {
                selected.addAll(findSelectedIfFalse(and.getChildren().getFirst()));
                and.getChildren().forEach(child -> selected.retainAll(findSelectedIfFalse(child)));
            }
            default -> {
                // No feature must be selected
            }
        }
        return selected;
    }

    private boolean isSelected(Constraint constraint, Set<String> selected) {
        return switch (constraint) {
            case LiteralConstraint literal -> {
                Feature feature = features.get(literal.getReference().getIdentifier());
                yield null != feature && isSelected(feature, selected);
            }
            case ParenthesisConstraint parenthesis -> isSelected(parenthesis.getContent(), selected);
            case AndConstraint and -> and.getChildren().stream().allMatch(child -> isSelected(child, selected));
            case OrConstraint or -> or.getChildren().stream().anyMatch(child -> isSelected(child, selected));
            default -> false;
        };
    }

    /** A mandatory feature is selected together with the feature above it. */
    private boolean isSelected(Feature feature, Set<String> selected) {
        Feature current = feature;
        while (!selected.contains(current.getFeatureName())) {
            if (null == current.getParentGroup()) {
                return true; // The root is always selected
            }
            if (!isMandatory(current.getParentGroup())) {
                return false;
            }
            current = current.getParentFeature();
        }
        return true;
    }

    /** A group with only one feature to choose from is also mandatory, e.g., from an enumeration with one value. */
    private boolean isMandatory(Group group) {
        return switch (group.GROUPTYPE) {
            case MANDATORY -> true;
            case ALTERNATIVE, OR -> 1 == group.getFeatures().size();
            default -> false;
        };
    }
}
