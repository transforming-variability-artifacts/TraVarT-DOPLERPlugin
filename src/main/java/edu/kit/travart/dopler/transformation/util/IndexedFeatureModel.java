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

import de.vill.model.FeatureModel;

/**
 * A {@link FeatureModel} together with an index of its features.
 *
 * @param model    {@link FeatureModel} that does not change during the transformation
 * @param features {@link FeatureIndex} of all features in the model
 */
public record IndexedFeatureModel(FeatureModel model, FeatureIndex features) {
}
