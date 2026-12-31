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

/** This interface is responsible for comparing feature models. */
public interface FeatureModelComparator {

    /**
     * Checks if two models have the same features, groups, attributes and constraints. Their order does not matter, and
     * parentheses that are not needed do not matter either.
     *
     * @param first  first {@link FeatureModel}
     * @param second second {@link FeatureModel}
     *
     * @return true if there is no other difference
     */
    boolean isSame(FeatureModel first, FeatureModel second);
}
