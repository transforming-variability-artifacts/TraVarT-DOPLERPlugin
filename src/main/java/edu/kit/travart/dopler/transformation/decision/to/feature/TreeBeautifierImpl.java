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
package edu.kit.travart.dopler.transformation.decision.to.feature;

import static de.vill.model.Group.GroupType.ALTERNATIVE;
import static de.vill.model.Group.GroupType.MANDATORY;
import static de.vill.model.Group.GroupType.OPTIONAL;

import at.jku.cps.travart.core.common.IModelTransformer;
import de.vill.model.Feature;
import de.vill.model.Group;
import de.vill.util.Util;
import edu.kit.travart.dopler.transformation.util.FeatureFinder;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Implementation of {@link TreeBeautifier} */
public class TreeBeautifierImpl implements TreeBeautifier {

    private final FeatureFinder featureFinder;

    /**
     * Constructor of {@link TreeBeautifierImpl}.
     *
     * @param featureFinder {@link FeatureFinder}
     */
    public TreeBeautifierImpl(FeatureFinder featureFinder) {
        this.featureFinder = featureFinder;
    }

    /** Replace alternative groups with one child with mandatory groups */
    private static void replaceSingleAlternativeWithMandatoryGroups(Feature feature) {
        for (Group group : new ArrayList<>(feature.getChildren())) {

            if (ALTERNATIVE == group.GROUPTYPE && 1 == group.getFeatures().size()) {

                removeGroup(feature.getChildren(), group);

                Group mandatoryGroup = new Group(MANDATORY);

                group.getFeatures().forEach(child -> {
                    mandatoryGroup.getFeatures().add(child);
                    child.setParentGroup(mandatoryGroup);
                });

                feature.getChildren().add(mandatoryGroup);
                mandatoryGroup.setParentFeature(feature);
            }
        }
    }

    /**
     * Removes exactly the given group. {@link List#remove(Object)} is not safe here, because groups of the same type
     * below the same feature are equal, even if they contain different features.
     */
    private static void removeGroup(List<Group> groups, Group group) {
        groups.removeIf(candidate -> candidate == group);
    }

    private static void groupFeaturesTogether(Feature feature) {
        // Only mandatory and optional features can be grouped together
        List<Group> groups = feature.getChildren().stream()
                .filter(child -> MANDATORY == child.GROUPTYPE || OPTIONAL == child.GROUPTYPE)
                .toList();

        // Remove existing mandatory and optional groups
        groups.forEach(group -> removeGroup(feature.getChildren(), group));
        groups.forEach(group -> group.setParentFeature(null));

        // Reconstruct groups
        Map<Group.GroupType, List<Feature>> groupTypesWithFeatures = new LinkedHashMap<>();
        groupTypesWithFeatures.put(MANDATORY, new ArrayList<>());
        groupTypesWithFeatures.put(OPTIONAL, new ArrayList<>());
        for (Group group : groups) {
            groupTypesWithFeatures.get(group.GROUPTYPE).addAll(group.getFeatures());
        }

        // Add groups back to feature
        for (Map.Entry<Group.GroupType, List<Feature>> entry : groupTypesWithFeatures.entrySet()) {
            if (!entry.getValue().isEmpty()) {
                Group newGroup = new Group(entry.getKey());
                entry.getValue().forEach(childFeature -> newGroup.getFeatures().add(childFeature));
                feature.getChildren().add(newGroup);
                newGroup.setParentFeature(feature);
            }
        }
    }

    /**
     * Removes the standard root if there is only one mandatory feature below it. In all other cases it stays, because
     * the root of a feature model is always selected.
     */
    private static Feature removeStandardRoot(Feature rootFeature) {
        boolean isStandardRoot = null == rootFeature.getParentGroup()
                && rootFeature.getFeatureName().equals(STANDARD_MODEL_NAME);
        if (!isStandardRoot || 1 != rootFeature.getChildren().size()) {
            return rootFeature;
        }

        Group group = rootFeature.getChildren().getFirst();
        if (MANDATORY != group.GROUPTYPE || 1 != group.getFeatures().size()) {
            return rootFeature;
        }

        Feature feature = group.getFeatures().getFirst();
        feature.setParentGroup(null);
        return feature;
    }

    @Override
    public Feature beautify(Feature root, DecisionFeatures features, IModelTransformer.STRATEGY strategy) {
        beautifyRecursively(root, root, features, strategy);
        restoreParents(root);
        return removeStandardRoot(root);
    }

    /** The lists of the UVL library can remove the parent of a feature or group that is moved. */
    private void restoreParents(Feature feature) {
        for (Group group : feature.getChildren()) {
            group.setParentFeature(feature);
            for (Feature child : group.getFeatures()) {
                child.setParentGroup(group);
                restoreParents(child);
            }
        }
    }

    private void beautifyRecursively(
            Feature root, Feature feature, DecisionFeatures features, IModelTransformer.STRATEGY strategy) {
        if (IModelTransformer.STRATEGY.ONE_WAY == strategy) {
            replaceSingleAlternativeWithMandatoryGroups(feature);
            simplifyTypeFeatures(root, feature, features);
            simplifyName(root, feature);
        }
        groupFeaturesTogether(feature);

        // Recursively beautify children
        for (Group group : new ArrayList<>(feature.getChildren())) {
            for (Feature childFeature : new ArrayList<>(group.getFeatures())) {
                beautifyRecursively(root, childFeature, features, strategy);
            }
        }

        // Sort features in groups
        feature.getChildren()
                .forEach(group -> sort(group.getFeatures(), Comparator.comparing(Feature::getFeatureName)));

        // Sort groups
        sort(
                feature.getChildren(),
                Comparator.comparing(TreeBeautifierImpl::getSortKey).thenComparing(group -> group.toString(true, "")));
    }

    /**
     * Sorts the elements outside of the list. {@link List#sort(Comparator)} is not safe here, because the lists of the
     * UVL library remove the parent of elements that are already at their new position.
     */
    private static <T> void sort(List<T> elements, Comparator<T> comparator) {
        List<T> sorted = elements.stream().sorted(comparator).toList();
        elements.clear();
        elements.addAll(sorted);
    }

    /**
     * Groups are sorted by their type and first feature. The '_' at the end of the name puts "DirectedOnly" before
     * "Directed". This keeps the order of the groups independent of the UVL library, which wrote the names with
     * "_" and a hash code in version 1.0.
     */
    private static String getSortKey(Group group) {
        String type = group.toString(true, "").lines().findFirst().orElse("");
        String firstFeature = group.getFeatures().stream()
                .findFirst()
                .map(first -> Util.addNecessaryQuotes(first.getFeatureName() + "_"))
                .orElse("");
        return type + " " + firstFeature;
    }

    /** Remove not needed '*' at the end of the feature name. */
    private void simplifyName(Feature root, Feature feature) {
        String id = feature.getFeatureName();
        while (id.endsWith("*")) {
            id = id.substring(0, id.length() - 1);
            if (featureFinder.findFeatureByName(root, id).isEmpty()) {
                feature.setFeatureName(id);
            } else {
                return;
            }
        }
    }

    private void simplifyTypeFeatures(Feature root, Feature feature, DecisionFeatures features) {
        List<Group> groups = feature.getChildren();
        for (Group group : new ArrayList<>(groups)) {

            // We need a mandatory group with a single child
            if (MANDATORY != group.GROUPTYPE || 1 != group.getFeatures().size()) {
                continue;
            }

            Feature first = group.getFeatures().getFirst();
            Group parentGroup = feature.getParentGroup();

            // child feature should have a type and the 'feature' should have a parent, but no type, because it is
            // deleted
            if (null == first.getFeatureType()
                    || null != feature.getFeatureType()
                    || null == parentGroup
                    || MANDATORY == parentGroup.GROUPTYPE) {
                continue;
            }

            // Put 'first' at the position of 'feature'. 'feature' is deleted.
            parentGroup.getFeatures().remove(feature);
            parentGroup.getFeatures().add(first);
            first.setParentGroup(parentGroup);
            removeGroup(groups, group);
            first.getChildren().addAll(groups);
            features.replaceFeature(feature, first);

            // Beautify here because the feature is put up in the tree
            beautifyRecursively(root, first, features, IModelTransformer.STRATEGY.ONE_WAY);

            // 'feature' can only be replaced once. All its other groups are now below 'first'.
            return;
        }
    }
}
