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
package edu.kit.travart.dopler.transformation.decision.to.feature;

import de.vill.model.Feature;
import edu.kit.dopler.model.decisions.EnumerationDecision;
import edu.kit.dopler.model.decisions.IDecision;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Knows which {@link Feature} was created from which decision or value. A value is always searched together with its
 * decision, because several decisions can have a value with the same name.
 */
public final class DecisionFeatures {

    private final Map<String, Feature> featuresOfDecisions = new HashMap<>();
    private final Map<String, Map<String, Feature>> featuresOfValues = new HashMap<>();

    /**
     * Adds the {@link Feature} of a decision.
     *
     * @param decision {@link IDecision} from which the {@link Feature} was created
     * @param feature  created {@link Feature}
     */
    public void addDecision(IDecision<?> decision, Feature feature) {
        featuresOfDecisions.put(decision.getDisplayId(), feature);
    }

    /**
     * Adds the {@link Feature} of a value.
     *
     * @param decision {@link EnumerationDecision} that has the value
     * @param value    value from which the {@link Feature} was created
     * @param feature  created {@link Feature}
     */
    public void addValue(EnumerationDecision decision, String value, Feature feature) {
        featuresOfValues.computeIfAbsent(decision.getDisplayId(), id -> new HashMap<>()).put(value, feature);
    }

    /**
     * Finds the {@link Feature} of the given decision.
     *
     * @param decision {@link IDecision} to search for
     *
     * @return Optional that contains the {@link Feature} if one was created
     */
    public Optional<Feature> findFeature(IDecision<?> decision) {
        return Optional.ofNullable(featuresOfDecisions.get(decision.getDisplayId()));
    }

    /**
     * Finds the {@link Feature} of the given value.
     *
     * @param decision {@link IDecision} that has the value
     * @param value    value to search for
     *
     * @return Optional that contains the {@link Feature} if one was created
     */
    public Optional<Feature> findFeature(IDecision<?> decision, String value) {
        return Optional.ofNullable(featuresOfValues.getOrDefault(decision.getDisplayId(), Map.of()).get(value));
    }
}
