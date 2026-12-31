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

import de.vill.model.Feature;
import de.vill.model.Group;

import java.util.ArrayDeque;
import java.util.Collection;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

/**
 * Finds {@link Feature}s by their name without going through all features every time. It is filled once, so no feature
 * may be added, removed or renamed while it is used. Features may move inside the tree.
 */
public final class FeatureIndex {

    private final Map<String, Feature> featuresByName = new HashMap<>();
    private final Set<String> ambiguousNames = new HashSet<>();
    private final Function<String, Optional<Feature>> search;

    /**
     * Constructor of {@link FeatureIndex}. Use the methods of {@link FeatureFinder} to create one.
     *
     * @param features {@link Feature}s to index, together with all features below them
     * @param search   goes through the features. Only used for a name that several features have, because then the
     *                 position in the tree decides which one is found
     */
    FeatureIndex(Collection<Feature> features, Function<String, Optional<Feature>> search) {
        this.search = search;

        Deque<Feature> open = new ArrayDeque<>(features);
        while (!open.isEmpty()) {
            Feature feature = open.pop();
            Feature known = featuresByName.putIfAbsent(feature.getFeatureName(), feature);
            if (null != known && known != feature) {
                ambiguousNames.add(feature.getFeatureName());
            }
            for (Group group : feature.getChildren()) {
                group.getFeatures().forEach(open::push);
            }
        }
    }

    /**
     * Finds the {@link Feature} with the given name.
     *
     * @param featureName Name of the {@link Feature} to search for
     *
     * @return Optional that contains the {@link Feature} if one was found
     */
    public Optional<Feature> findFeatureByName(String featureName) {
        if (ambiguousNames.contains(featureName)) {
            return search.apply(featureName);
        }
        return Optional.ofNullable(featuresByName.get(featureName));
    }
}
