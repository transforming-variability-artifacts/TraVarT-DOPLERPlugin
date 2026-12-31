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

import edu.kit.dopler.model.decisions.IDecision;
import edu.kit.travart.dopler.transformation.util.DecisionProperty;

import java.util.List;

/** This interface is responsible for storing the original decisions in the feature model. */
public interface MetadataCreator {

    /**
     * Adds an attribute for each {@link DecisionProperty} to the features of the decisions. Decisions for attributes
     * have no feature, so they get none.
     *
     * @param decisions all {@link IDecision}s of the original model in their order
     * @param features  {@link DecisionFeatures} that knows the features of the decisions
     */
    void addMetadata(List<IDecision<?>> decisions, DecisionFeatures features);
}
