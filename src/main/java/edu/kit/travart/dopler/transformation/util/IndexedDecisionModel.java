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

import edu.kit.dopler.model.Dopler;
import edu.kit.dopler.model.decisions.EnumerationDecision;
import edu.kit.dopler.model.decisions.IDecision;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * A {@link Dopler} model that is being created, together with an index of its {@link IDecision}s. Without the index,
 * every search goes through all decisions. All decisions must be added with {@link #addDecision(IDecision)}.
 */
public final class IndexedDecisionModel {

    private final Dopler model;
    private final Map<String, IDecision<?>> decisionsById = new HashMap<>();
    private final Map<String, IDecision<?>> decisionsByValue = new HashMap<>();

    /**
     * Constructor of {@link IndexedDecisionModel}.
     *
     * @param model {@link Dopler} model that has no decisions yet
     */
    public IndexedDecisionModel(Dopler model) {
        this.model = model;
    }

    /**
     * Returns the model with all added decisions.
     *
     * @return {@link Dopler} model
     */
    public Dopler getModel() {
        return model;
    }

    /**
     * Adds the given decision to the model. If several decisions have the same id or value, the first one is found.
     *
     * @param decision {@link IDecision} to add
     */
    public void addDecision(IDecision<?> decision) {
        if (!model.getDecisions().add(decision)) {
            //The model already has an equal decision and keeps the old one
            return;
        }

        decisionsById.putIfAbsent(decision.getDisplayId(), decision);
        if (decision instanceof EnumerationDecision enumerationDecision) {
            enumerationDecision.getEnumeration().getEnumerationLiterals()
                    .forEach(literal -> decisionsByValue.putIfAbsent(literal.getValue(), decision));
        }
    }

    /**
     * Finds the first {@link IDecision} with the given id.
     *
     * @param id {@link String} id to search for
     *
     * @return Optional that contains an {@link IDecision} if one was found
     */
    public Optional<IDecision<?>> findDecisionById(String id) {
        return Optional.ofNullable(decisionsById.get(id));
    }

    /**
     * Finds the first {@link EnumerationDecision} that has the given value in its range.
     *
     * @param value {@link String} value to search for
     *
     * @return Optional that contains an {@link IDecision} if one was found
     */
    public Optional<IDecision<?>> findDecisionByValue(String value) {
        return Optional.ofNullable(decisionsByValue.get(value));
    }
}
