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

import at.jku.cps.travart.core.common.IModelTransformer;
import edu.kit.dopler.model.basic.EnumerationLiteral;
import edu.kit.dopler.model.decisions.EnumerationDecision;
import edu.kit.dopler.model.decisions.IDecision;
import edu.kit.dopler.model.expressions.BooleanLiteralExpression;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Finds the names for the features of values. Values of different decisions can have the same name, but every feature
 * needs its own name. If a name is not unique, the feature gets the id of the decision in front, e.g.,
 * {@code Payment#None}.
 */
final class ValueNames {

    /** Between the id of the decision and the value. UVL puts names with this character into quotes. */
    static final String DELIMITER = "#";

    private final Map<String, Integer> uses = new HashMap<>();
    private final Set<String> newNames = new HashSet<>();

    /**
     * Constructor of {@link ValueNames}.
     *
     * @param decisions all {@link IDecision}s that become features
     * @param strategy  With one way, most enumeration decisions have no own feature
     * @param parentFinder {@link ParentFinder} that knows which decisions need an own feature with one way
     * @param features {@link DecisionFeatures} that knows which decisions are set by a rule
     */
    ValueNames(
            List<IDecision<?>> decisions,
            IModelTransformer.STRATEGY strategy,
            ParentFinder parentFinder,
            DecisionFeatures features) {
        for (IDecision<?> decision : decisions) {
            if (decision instanceof EnumerationDecision enumerationDecision) {
                enumerationDecision.getEnumeration().getEnumerationLiterals().stream()
                        .map(EnumerationLiteral::getValue)
                        .distinct()
                        .forEach(this::addUse);
            }
            if (!(decision instanceof EnumerationDecision)
                    || IModelTransformer.STRATEGY.ONE_WAY != strategy
                    || !parentFinder.isParent(decision.getVisibilityCondition())
                    || !features.findEnforcingRules(decision).isEmpty() && !isAlwaysVisible(decision)) {
                addUse(decision.getDisplayId());
            }
        }
    }

    private boolean isAlwaysVisible(IDecision<?> decision) {
        return decision.getVisibilityCondition() instanceof BooleanLiteralExpression;
    }

    private void addUse(String name) {
        uses.merge(name, 1, Integer::sum);
    }

    /**
     * Returns the name for the feature of a value. Must be called once for each value.
     *
     * @param decision {@link EnumerationDecision} that has the value
     * @param value    value that becomes a feature
     *
     * @return the value itself if it is unique, otherwise a new name
     */
    String createName(EnumerationDecision decision, String value) {
        if (1 == uses.get(value)) {
            return value;
        }

        StringBuilder name = new StringBuilder(decision.getDisplayId() + DELIMITER + value);
        while (uses.containsKey(name.toString()) || !newNames.add(name.toString())) {
            name.append("*");
        }
        return name.toString();
    }
}
