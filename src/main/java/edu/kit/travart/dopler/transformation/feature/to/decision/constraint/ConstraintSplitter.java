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
 * Copyright 2027 Karlsruhe Institute of Technology (KIT)
 * KASTEL - Dependability of Software-intensive Systems
 *******************************************************************************/
package edu.kit.travart.dopler.transformation.feature.to.decision.constraint;

import de.vill.model.constraint.Constraint;

import java.util.List;

/** Splits a {@link Constraint} into smaller ones, because the DNF of a constraint can be exponentially larger. */
public interface ConstraintSplitter {

    /**
     * Splits the given {@link Constraint} if the parts together have a smaller DNF. E.g.:
     * {@code A => (B | C) & (D | E) & (F | G) & (H | I) ~> A => B | C, A => D | E, A => F | G, A => H | I}
     *
     * @param constraint {@link Constraint} without numbers and strings
     *
     * @return {@link Constraint}s that are all true exactly when the given one is true
     */
    List<Constraint> split(Constraint constraint);
}
