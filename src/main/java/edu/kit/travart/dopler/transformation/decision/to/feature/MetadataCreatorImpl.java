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

import de.vill.model.Attribute;
import de.vill.model.Feature;
import edu.kit.dopler.model.basic.EnumerationLiteral;
import edu.kit.dopler.model.basic.NumberRange;
import edu.kit.dopler.model.decisions.EnumerationDecision;
import edu.kit.dopler.model.decisions.IDecision;
import edu.kit.dopler.model.decisions.NumberDecision;
import edu.kit.travart.dopler.transformation.util.DecisionProperty;
import java.util.List;
import java.util.stream.Collectors;

/** Implementation of {@link MetadataCreator}. */
public class MetadataCreatorImpl implements MetadataCreator {

    @Override
    public void addMetadata(List<IDecision<?>> decisions, DecisionFeatures features) {
        for (int i = 0; i < decisions.size(); i++) {
            IDecision<?> decision = decisions.get(i);
            int position = i + 1;
            features.findFeature(decision).ifPresent(feature -> addMetadata(feature, decision, position));
        }
    }

    private void addMetadata(Feature feature, IDecision<?> decision, int position) {
        addString(
                feature,
                DecisionProperty.VISIBILITY,
                decision.getVisibilityCondition().toString());
        addAttribute(feature, DecisionProperty.POSITION, position);
        addString(
                feature,
                DecisionProperty.ID,
                feature.getFeatureName().equals(decision.getDisplayId()) ? "" : decision.getDisplayId());
        addString(feature, DecisionProperty.QUESTION, decision.getQuestion());
        addString(feature, DecisionProperty.RANGE, createRange(decision));
        addString(feature, DecisionProperty.CARDINALITY, createCardinality(decision));
        addString(
                feature,
                DecisionProperty.RULES,
                decision.getRules().stream().map(Object::toString).collect(Collectors.joining()));
    }

    /** UVL has no empty strings, and no single quotes in strings. */
    private void addString(Feature feature, DecisionProperty property, String value) {
        if (null != value && !value.isEmpty()) {
            addAttribute(feature, property, value.replace("&", "&amp;").replace("'", "&apos;"));
        }
    }

    private void addAttribute(Feature feature, DecisionProperty property, Object value) {
        String name = property.getAttributeName();
        feature.getAttributes().put(name, new Attribute<>(name, value, feature));
    }

    private String createRange(IDecision<?> decision) {
        return switch (decision) {
            case EnumerationDecision enumeration ->
                enumeration.getEnumeration().getEnumerationLiterals().stream()
                        .map(EnumerationLiteral::getValue)
                        .collect(Collectors.joining(" | "));
            case NumberDecision number ->
                number.getRanges().stream().map(NumberRange::toString).collect(Collectors.joining(" | "));
            default -> "";
        };
    }

    private String createCardinality(IDecision<?> decision) {
        return decision instanceof EnumerationDecision enumeration
                ? enumeration.getMinCardinality() + ":" + enumeration.getMaxCardinality()
                : "";
    }
}
