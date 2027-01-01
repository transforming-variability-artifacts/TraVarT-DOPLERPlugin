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
import edu.kit.dopler.model.basic.EnumerationLiteral;
import edu.kit.dopler.model.decisions.BooleanDecision;
import edu.kit.dopler.model.decisions.EnumerationDecision;
import edu.kit.dopler.model.decisions.IDecision;
import edu.kit.dopler.model.decisions.ValueDecision;
import edu.kit.dopler.model.expressions.IExpression;
import edu.kit.dopler.model.expressions.StringLiteralExpression;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * A {@link Dopler} model that is being created, together with an index of its {@link IDecision}s. Without the index,
 * every search goes through all decisions. All decisions must be added with {@link #addDecision(IDecision)}.
 */
public final class IndexedDecisionModel {

    private final Dopler model;
    private final FeatureIds featureIds;
    private final Map<String, IDecision<?>> decisionsById = new HashMap<>();
    private final Map<String, IDecision<?>> decisionsByValue = new HashMap<>();
    private final Map<String, ValueDecision<?>> valueDecisions = new HashMap<>();
    private final Map<String, BooleanDecision> checkDecisions = new HashMap<>();

    /**
     * Constructor of {@link IndexedDecisionModel}.
     *
     * @param model      {@link Dopler} model that has no decisions yet
     * @param featureIds {@link FeatureIds} of the features that become decisions
     */
    public IndexedDecisionModel(Dopler model, FeatureIds featureIds) {
        this.model = model;
        this.featureIds = featureIds;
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
            // The model already has an equal decision and keeps the old one
            return;
        }

        decisionsById.putIfAbsent(decision.getDisplayId(), decision);
        if (decision instanceof EnumerationDecision enumerationDecision) {
            enumerationDecision
                    .getEnumeration()
                    .getEnumerationLiterals()
                    .forEach(literal -> decisionsByValue.putIfAbsent(literal.getValue(), decision));
        }
    }

    /**
     * Finds the first {@link IDecision} with the given id.
     *
     * @param id {@link String} id to search for, or the name of a feature
     *
     * @return Optional that contains an {@link IDecision} if one was found
     */
    public Optional<IDecision<?>> findDecisionById(String id) {
        return Optional.ofNullable(decisionsById.get(featureIds.getId(id)));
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

    /**
     * Returns the ids for all features with a name that is not possible in DOPLER.
     *
     * @return {@link FeatureIds}
     */
    public FeatureIds getFeatureIds() {
        return featureIds;
    }

    /**
     * Creates the expression that is true if an enumeration decision has a value, e.g., {@code D.A} or
     * {@code D.'A/B'}.
     *
     * @param decision {@link IDecision} that has the value
     * @param value    name of the value
     *
     * @return {@link IExpression} for a condition
     */
    public IExpression createValueCondition(IDecision<?> decision, String value) {
        return new StringLiteralExpression(
                decision.getDisplayId() + "." + new EnumerationLiteral(value).getReference());
    }

    /**
     * Adds the decision for the number or string of a feature. Its id can be different from the name of the feature.
     *
     * @param featureName name of the feature with a type
     * @param decision    {@link ValueDecision} to add
     */
    public void addValueDecision(String featureName, ValueDecision<?> decision) {
        addDecision(decision);
        valueDecisions.put(featureName, decision);
    }

    /**
     * Finds the decision for the number or string of a feature.
     *
     * @param featureName name of the feature
     *
     * @return Optional that contains a {@link ValueDecision} if the feature has such a type
     */
    public Optional<ValueDecision<?>> findValueDecision(String featureName) {
        return Optional.ofNullable(valueDecisions.get(featureName));
    }

    /**
     * Adds the decision that asks if an optional feature with a type is selected.
     *
     * @param featureName name of the feature with a type
     * @param decision    {@link BooleanDecision} to add
     */
    public void addCheckDecision(String featureName, BooleanDecision decision) {
        addDecision(decision);
        checkDecisions.put(featureName, decision);
    }

    /**
     * Finds the decision that asks if a feature is selected. For most features, it has the name of the feature.
     *
     * @param featureName name of the feature
     *
     * @return Optional that contains an {@link IDecision} if one was found
     */
    public Optional<IDecision<?>> findCheckDecision(String featureName) {
        BooleanDecision checkDecision = checkDecisions.get(featureName);
        return null == checkDecision ? findDecisionById(featureName) : Optional.of(checkDecision);
    }
}
