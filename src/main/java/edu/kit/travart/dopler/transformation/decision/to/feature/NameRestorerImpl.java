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
import de.vill.model.FeatureModel;
import edu.kit.dopler.model.decisions.IDecision;
import edu.kit.travart.dopler.transformation.util.DecisionNameHandler;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Implementation of {@link NameRestorer}. */
public class NameRestorerImpl implements NameRestorer {

    private final DecisionNameHandler nameHandler;

    /**
     * Constructor of {@link NameRestorerImpl}.
     *
     * @param nameHandler {@link DecisionNameHandler}
     */
    public NameRestorerImpl(DecisionNameHandler nameHandler) {
        this.nameHandler = nameHandler;
    }

    @Override
    public void restoreNames(FeatureModel featureModel, List<IDecision<?>> decisions, DecisionFeatures features) {
        Map<String, Feature> featureMap = featureModel.getFeatureMap();
        for (IDecision<?> decision : decisions) {
            Optional<Feature> feature = features.findFeature(decision);
            Optional<String> name = nameHandler.findOriginalName(decision.getDisplayId(), decision.getQuestion());
            if (feature.isPresent() && name.isPresent() && !featureMap.containsKey(name.get())) {
                featureMap.remove(feature.get().getFeatureName());
                feature.get().setFeatureName(name.get());
                featureMap.put(name.get(), feature.get());
            }
        }
    }
}
