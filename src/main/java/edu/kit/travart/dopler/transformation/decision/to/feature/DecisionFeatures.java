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

import de.vill.model.Feature;
import edu.kit.dopler.model.actions.Enforce;
import edu.kit.dopler.model.decisions.EnumerationDecision;
import edu.kit.dopler.model.decisions.IDecision;
import edu.kit.travart.dopler.transformation.decision.to.feature.rules.Condition;
import edu.kit.travart.dopler.transformation.decision.to.feature.rules.ImpliedFeatures;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Knows which {@link Feature} was created from which decision or value. A value is always searched together with its
 * decision, because several decisions can have a value with the same name. Also knows which rules set a decision, and
 * for which decisions the tree is not enough.
 */
public final class DecisionFeatures {

    private final Map<String, Feature> featuresOfDecisions = new HashMap<>();
    private final Map<String, Map<String, Feature>> featuresOfValues = new HashMap<>();
    private final Map<String, List<OwnedRule>> enforcingRules = new HashMap<>();
    private final Set<IDecision<?>> conditionalDecisions = Collections.newSetFromMap(new IdentityHashMap<>());
    private final List<IDecision<?>> decisions;
    private ImpliedFeatures impliedFeatures;

    /**
     * Constructor of {@link DecisionFeatures}.
     *
     * @param decisions all {@link IDecision}s of the model
     */
    public DecisionFeatures(List<IDecision<?>> decisions) {
        this.decisions = List.copyOf(decisions);
        for (IDecision<?> owner : decisions) {
            owner.getRules().stream()
                    .sorted(Comparator.comparing(Object::toString))
                    .forEach(rule -> addEnforcingRule(new OwnedRule(owner, rule)));
        }
    }

    private void addEnforcingRule(OwnedRule ownedRule) {
        ownedRule.rule().getActions().stream()
                .filter(Enforce.class::isInstance)
                .map(Enforce.class::cast)
                .map(enforce -> enforce.getDecision().getDisplayId())
                .distinct()
                .forEach(id -> enforcingRules
                        .computeIfAbsent(id, key -> new ArrayList<>())
                        .add(ownedRule));
    }

    /**
     * Finds the rules that set the given decision.
     *
     * @param decision {@link IDecision} to search for
     *
     * @return all rules with an action that sets the decision
     */
    public List<OwnedRule> findEnforcingRules(IDecision<?> decision) {
        return enforcingRules.getOrDefault(decision.getDisplayId(), List.of());
    }

    /**
     * Adds a decision that needs a constraint, because the parent of its {@link Feature} does not say when it is taken.
     *
     * @param decision {@link IDecision}
     */
    public void addConditionalDecision(IDecision<?> decision) {
        conditionalDecisions.add(decision);
    }

    /**
     * Returns the decisions that need a constraint for their visibility.
     *
     * @return {@link IDecision}s in the order of the model
     */
    public List<IDecision<?>> getConditionalDecisions() {
        return decisions.stream().filter(conditionalDecisions::contains).toList();
    }

    /**
     * Returns all decisions of the model.
     *
     * @return {@link IDecision}s in the order of the model, without those for attributes
     */
    public List<IDecision<?>> getDecisions() {
        return decisions;
    }

    /**
     * Replaces a {@link Feature} by another one that is always selected together with it.
     *
     * @param oldFeature {@link Feature} that is not in the tree any more
     * @param newFeature {@link Feature} at its place
     */
    public void replaceFeature(Feature oldFeature, Feature newFeature) {
        featuresOfDecisions.replaceAll((id, feature) -> feature == oldFeature ? newFeature : feature);
        featuresOfValues
                .values()
                .forEach(values -> values.replaceAll((value, feature) -> feature == oldFeature ? newFeature : feature));
    }

    /**
     * Checks if a decision needs a constraint for its visibility.
     *
     * @param decision {@link IDecision}
     *
     * @return true if it was added with {@link #addConditionalDecision(IDecision)}
     */
    public boolean isConditional(IDecision<?> decision) {
        return conditionalDecisions.contains(decision);
    }

    /**
     * Sets the tree with the features. Without it, no {@link Condition} implies another one.
     *
     * @param impliedFeatures {@link ImpliedFeatures} of the tree
     */
    public void setImpliedFeatures(ImpliedFeatures impliedFeatures) {
        this.impliedFeatures = impliedFeatures;
    }

    /**
     * Checks if the tree already guarantees a {@link Condition} when another one is true.
     *
     * @param condition {@link Condition} that is true
     * @param result    {@link Condition} to check
     *
     * @return true if the result is always true too
     */
    public boolean isImplied(Condition condition, Condition result) {
        return null != impliedFeatures && impliedFeatures.isImplied(condition, result);
    }

    /**
     * Adds the {@link Feature} of a decision.
     *
     * @param decision {@link IDecision} from which the {@link Feature} was created
     * @param feature  created {@link Feature}
     */
    public void addDecision(IDecision<?> decision, Feature feature) {
        featuresOfDecisions.put(decision.getDisplayId(), feature);
    }

    /**
     * Adds the {@link Feature} of a value.
     *
     * @param decision {@link EnumerationDecision} that has the value
     * @param value    value from which the {@link Feature} was created
     * @param feature  created {@link Feature}
     */
    public void addValue(EnumerationDecision decision, String value, Feature feature) {
        featuresOfValues
                .computeIfAbsent(decision.getDisplayId(), id -> new HashMap<>())
                .put(value, feature);
    }

    /**
     * Finds the {@link Feature} of the given decision.
     *
     * @param decision {@link IDecision} to search for
     *
     * @return Optional that contains the {@link Feature} if one was created
     */
    public Optional<Feature> findFeature(IDecision<?> decision) {
        return Optional.ofNullable(featuresOfDecisions.get(decision.getDisplayId()));
    }

    /**
     * Finds the {@link Feature} of the given value.
     *
     * @param decision {@link IDecision} that has the value
     * @param value    value to search for
     *
     * @return Optional that contains the {@link Feature} if one was created
     */
    public Optional<Feature> findFeature(IDecision<?> decision, String value) {
        return Optional.ofNullable(
                featuresOfValues.getOrDefault(decision.getDisplayId(), Map.of()).get(value));
    }
}
