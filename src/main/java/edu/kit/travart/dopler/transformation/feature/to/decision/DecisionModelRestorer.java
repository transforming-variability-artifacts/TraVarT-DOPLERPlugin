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
package edu.kit.travart.dopler.transformation.feature.to.decision;

import de.vill.model.FeatureModel;
import edu.kit.dopler.model.Dopler;
import edu.kit.travart.dopler.transformation.util.DecisionProperty;

import java.util.Optional;

/** This interface is responsible for restoring the original decision model from its metadata in a feature model. */
public interface DecisionModelRestorer {

    /**
     * Restores the original decision model with the attributes for each {@link DecisionProperty}.
     *
     * @param featureModel {@link FeatureModel} that was created from a decision model with roundtrip
     *
     * @return Optional that contains the original {@link Dopler} model. It is empty if there are no metadata, or if the
     * feature model was changed
     */
    Optional<Dopler> restore(FeatureModel featureModel);
}
