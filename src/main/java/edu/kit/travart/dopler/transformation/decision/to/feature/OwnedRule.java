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

import edu.kit.dopler.model.actions.Enforce;
import edu.kit.dopler.model.actions.IAction;
import edu.kit.dopler.model.basic.Rule;
import edu.kit.dopler.model.decisions.IDecision;

/**
 * A {@link Rule} together with its decision. The rule only has an effect when this decision is taken.
 *
 * @param owner {@link IDecision} that has the rule
 * @param rule  {@link Rule}
 */
public record OwnedRule(IDecision<?> owner, Rule rule) {

    /**
     * Checks if the rule selects a decision. A rule can also set a boolean decision to false.
     *
     * @param decision {@link IDecision}
     *
     * @return true if the rule sets the decision to a value other than false
     */
    public boolean selects(IDecision<?> decision) {
        return rule.getActions().stream().anyMatch(action -> selects(action, decision));
    }

    /**
     * Checks if the rule only selects its own decision, so it has no other effect.
     *
     * @return true if there is no other action
     */
    public boolean onlySelectsOwner() {
        return rule.getActions().stream().allMatch(action -> selects(action, owner));
    }

    private boolean selects(IAction action, IDecision<?> decision) {
        return action instanceof Enforce enforce
                && decision.getDisplayId().equals(enforce.getDecision().getDisplayId())
                && !Boolean.FALSE.equals(enforce.getValue().getValue());
    }
}
