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

import de.vill.model.FeatureModel;
import edu.kit.dopler.model.decisions.IDecision;

import java.util.List;

/** This interface is responsible for restoring names of features that are not possible as the id of a decision. */
public interface NameRestorer {

    /**
     * Renames the features of decisions if the question contains another name, e.g., {@code LHS_RHS} with the question
     * {@code LHS/RHS?}. A feature keeps its name if another one already has the original name.
     *
     * @param featureModel {@link FeatureModel} with the features
     * @param decisions    all {@link IDecision}s of the original model
     * @param features     {@link DecisionFeatures} that knows the features of the decisions
     */
    void restoreNames(FeatureModel featureModel, List<IDecision<?>> decisions, DecisionFeatures features);
}
