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

import java.util.Optional;

/**
 * This interface is responsible for the names that DOPLER can not use as the id of a decision, e.g., {@code LHS/RHS}.
 */
public interface DecisionNameHandler {

    /**
     * Creates an id that the DOPLER library can read. All characters that are not possible become an underscore.
     *
     * @param name name of a feature or attribute
     *
     * @return the name itself if it is possible, otherwise a new one. It can already be used by another decision
     */
    String createId(String name);

    /**
     * Finds the name from which the id of a decision was created. Only the question contains it.
     *
     * @param id       id of the decision
     * @param question question of the decision
     *
     * @return Optional that contains the original name. It is empty if the id has no replaced characters
     */
    Optional<String> findOriginalName(String id, String question);
}
