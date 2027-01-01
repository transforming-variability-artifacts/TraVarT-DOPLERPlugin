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
import de.vill.model.FeatureModel;
import de.vill.model.Group;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/** Knows the ids for all features with a name that is not possible in DOPLER. No other feature has the same name. */
public final class FeatureIds {

    private final Map<String, String> idsByName = new HashMap<>();
    private final Map<String, String> namesById = new HashMap<>();

    /**
     * Constructor of {@link FeatureIds}.
     *
     * @param featureModel {@link FeatureModel} that is transformed
     * @param nameHandler  {@link DecisionNameHandler}
     */
    public FeatureIds(FeatureModel featureModel, DecisionNameHandler nameHandler) {
        Set<String> names = findNames(featureModel.getRootFeature());
        for (String name : names) {
            StringBuilder id = new StringBuilder(nameHandler.createId(name));
            if (name.contentEquals(id)) {
                continue;
            }
            while (names.contains(id.toString()) || namesById.containsKey(id.toString())) {
                id.append("*");
            }
            idsByName.put(name, id.toString());
            namesById.put(id.toString(), name);
        }
    }

    private Set<String> findNames(Feature root) {
        Set<String> names = new LinkedHashSet<>();
        Deque<Feature> open = new ArrayDeque<>(Set.of(root));
        while (!open.isEmpty()) {
            Feature feature = open.poll();
            names.add(feature.getFeatureName());
            for (Group group : feature.getChildren()) {
                open.addAll(group.getFeatures());
            }
        }
        return names;
    }

    /**
     * Finds the id for a feature.
     *
     * @param featureName name of the feature
     *
     * @return the name itself if it is possible in DOPLER, otherwise the id
     */
    public String getId(String featureName) {
        return idsByName.getOrDefault(featureName, featureName);
    }

    /**
     * Finds the feature for an id.
     *
     * @param id id of a decision
     *
     * @return name of the feature, or the id itself if it has no replaced characters
     */
    public String getName(String id) {
        return namesById.getOrDefault(id, id);
    }
}
