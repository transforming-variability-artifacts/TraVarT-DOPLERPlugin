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

import edu.kit.dopler.model.basic.Rule;
import edu.kit.dopler.model.decisions.IDecision;

/**
 * A {@link Rule} together with its decision. The rule only has an effect when this decision is taken.
 *
 * @param owner {@link IDecision} that has the rule
 * @param rule  {@link Rule}
 */
public record OwnedRule(IDecision<?> owner, Rule rule) {
}
