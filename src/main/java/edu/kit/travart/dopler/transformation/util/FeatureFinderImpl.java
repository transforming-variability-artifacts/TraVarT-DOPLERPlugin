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
package edu.kit.travart.dopler.transformation.util;

import at.jku.cps.travart.core.helpers.TraVarTUtils;
import de.vill.model.Feature;
import de.vill.model.FeatureModel;
import de.vill.model.Group;
import de.vill.model.constraint.LiteralConstraint;
import edu.kit.travart.dopler.transformation.exceptions.FeatureNotPresentException;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Stack;

/** Implementation of {@link FeatureFinder}. */
public final class FeatureFinderImpl implements FeatureFinder {

    @Override
    public Optional<Feature> findFirstNonMandatoryParent(FeatureModel featureModel, Feature feature) {
        Feature parent = feature;
        while (null != parent.getParentFeature() && null != parent.getParentGroup() &&
                Group.GroupType.MANDATORY == parent.getParentGroup().GROUPTYPE) {
            parent = parent.getParentFeature();
        }

        if (featureModel.getRootFeature().equals(parent)) {
            return Optional.empty();
        }

        return Optional.of(parent);
    }

    @Override
    public Optional<LiteralConstraint> findFirstNonMandatoryParent(IndexedFeatureModel featureModel,
                                                                   LiteralConstraint literalConstraint) {
        String literal = TraVarTUtils.getLiteralName(literalConstraint);
        Optional<Feature> feature = featureModel.features().findFeatureByName(literal);

        if (feature.isEmpty()) {
            throw new FeatureNotPresentException(literal);
        }

        return findFirstNonMandatoryParent(featureModel.model(), feature.get()).map(
                value -> TraVarTUtils.createLiteral(value.getFeatureName()));
    }

    @Override
    public Optional<Feature> findFeatureByName(Collection<Feature> features, String featureName) {
        Stack<Feature> stack = new Stack<>();
        features.forEach(stack::push);
        while (!stack.empty()) {
            Feature current = stack.pop();

            if (current.getFeatureName().equals(featureName)) {
                return Optional.of(current);
            }

            for (Group child : current.getChildren()) {
                for (Feature feature : child.getFeatures()) {
                    stack.push(feature);
                }
            }
        }

        return Optional.empty();
    }

    @Override
    public Optional<Feature> findFeatureByName(Feature root, String featureName) {

        if (root.getFeatureName().equals(featureName)) {
            return Optional.of(root);
        }

        for (Group group : root.getChildren()) {
            for (Feature feature : group.getFeatures()) {
                Optional<Feature> featureByName = findFeatureByName(feature, featureName);
                if (featureByName.isPresent()) {
                    return featureByName;
                }
            }
        }

        return Optional.empty();
    }

    @Override
    public IndexedFeatureModel createIndex(FeatureModel featureModel) {
        return new IndexedFeatureModel(featureModel, createIndex(List.of(featureModel.getRootFeature())));
    }

    @Override
    public FeatureIndex createIndex(Collection<Feature> features) {
        return new FeatureIndex(features, featureName -> findFeatureByName(features, featureName));
    }

    @Override
    public FeatureIndex createIndex(Feature root) {
        return new FeatureIndex(List.of(root), featureName -> findFeatureByName(root, featureName));
    }
}
