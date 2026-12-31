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
package edu.kit.travart.dopler.transformation.decision.to.feature;

import de.vill.model.Feature;
import edu.kit.dopler.model.Dopler;
import edu.kit.dopler.model.expressions.IExpression;

import java.util.Optional;

/**
 * This interface is responsible for finding the correct parent of a {@link Feature} from a visibility in the
 * {@link Dopler} model.
 */
public interface ParentFinder {

    /**
     * Chooses a single {@link Feature} depending on the given visibility. This method is used to find
     * parent {@link Feature}s.
     *
     * @param features   {@link DecisionFeatures} to choose from
     * @param visibility Visibility from which the {@link Feature} is chosen
     *
     * @return Optional that contains the parent. It is empty if the parent is the root, also for a visibility that needs a
     * constraint
     */
    Optional<Feature> getParentFromVisibility(DecisionFeatures features, IExpression visibility);

    /**
     * Checks if a visibility can be expressed only with the position in the tree. This is the case for {@code true}, a
     * boolean decision that is selected, a value of an enumeration decision, and a number or string that is taken.
     *
     * @param visibility Visibility of a decision
     *
     * @return false if the visibility needs a constraint, e.g., {@code !A} or {@code A && B}
     */
    boolean isParent(IExpression visibility);
}
