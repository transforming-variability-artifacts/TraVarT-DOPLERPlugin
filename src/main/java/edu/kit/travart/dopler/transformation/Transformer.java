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
package edu.kit.travart.dopler.transformation;

import at.jku.cps.travart.core.common.IModelTransformer;
import de.vill.model.FeatureModel;
import edu.kit.dopler.model.Dopler;
import edu.kit.travart.dopler.transformation.decision.to.feature.DmToFmTransformer;
import edu.kit.travart.dopler.transformation.feature.to.decision.DecisionModelRestorer;
import edu.kit.travart.dopler.transformation.feature.to.decision.FmToDmTransformer;
import java.util.Optional;

/**
 * Transforms {@link Dopler} models into {@link FeatureModel}s and vice versa.
 */
// FIXME Use a more intuitive name for class
public class Transformer implements IModelTransformer<Dopler> {

    private final DmToFmTransformer dmToFmTransformer;
    private final FmToDmTransformer fmToDmTransformer;
    private final DecisionModelRestorer decisionModelRestorer;

    /**
     * Constructor of {@link Transformer}.
     *
     * @param dmToFmTransformer     {@link DmToFmTransformer}
     * @param fmToDmTransformer     {@link FmToDmTransformer}
     * @param decisionModelRestorer {@link DecisionModelRestorer}
     */
    public Transformer(
            DmToFmTransformer dmToFmTransformer,
            FmToDmTransformer fmToDmTransformer,
            DecisionModelRestorer decisionModelRestorer) {
        this.dmToFmTransformer = dmToFmTransformer;
        this.fmToDmTransformer = fmToDmTransformer;
        this.decisionModelRestorer = decisionModelRestorer;
    }

    @Override
    public FeatureModel transform(Dopler model, String s, STRATEGY strategy, boolean intermediate) {
        return dmToFmTransformer.transform(model, strategy);
    }

    @Override
    public Dopler transform(FeatureModel featureModel, String s, STRATEGY strategy, boolean intermediate) {
        // One way ignores the metadata of the original decision model
        Optional<Dopler> original =
                STRATEGY.ROUNDTRIP == strategy ? decisionModelRestorer.restore(featureModel) : Optional.empty();
        return original.orElseGet(() -> fmToDmTransformer.transform(featureModel, strategy));
    }
}
