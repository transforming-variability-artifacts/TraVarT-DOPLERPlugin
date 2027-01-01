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

import de.vill.model.Attribute;

/**
 * Properties of a decision that UVL does not have. With roundtrip, the feature of the decision has one attribute for
 * each of them, so that the original decision model is known.
 */
public enum DecisionProperty {
    /** Visibility of the decision. This property is never empty, so it also says which features are decisions. */
    VISIBILITY("doplerVisibility"),
    /** Place of the decision in the decision model, beginning with 1. UVL has another order. */
    POSITION("doplerPosition"),
    /** Id of the decision, if the feature has another name, because the name is not possible in DOPLER. */
    ID("doplerId"),
    /** Question of the decision. */
    QUESTION("doplerQuestion"),
    /** Range of a double or enumeration decision. */
    RANGE("doplerRange"),
    /** Cardinality of an enumeration decision. */
    CARDINALITY("doplerCardinality"),
    /** Rules of the decision. */
    RULES("doplerRules");

    private final String attributeName;

    DecisionProperty(String attributeName) {
        this.attributeName = attributeName;
    }

    /**
     * Returns the name of the attribute in UVL. It has a prefix, because {@code cardinality} is a keyword of UVL, and
     * because {@code range} has a meaning in other languages, e.g., Kconfig.
     *
     * @return name of the attribute
     */
    public String getAttributeName() {
        return attributeName;
    }

    /**
     * Checks if an attribute stores this property of the original decision, and does not belong to the feature itself.
     *
     * @param attribute {@link Attribute} to check
     *
     * @return true if it has the name for this property
     */
    public boolean isStoredIn(Attribute<?> attribute) {
        return attributeName.equals(attribute.getName());
    }
}
