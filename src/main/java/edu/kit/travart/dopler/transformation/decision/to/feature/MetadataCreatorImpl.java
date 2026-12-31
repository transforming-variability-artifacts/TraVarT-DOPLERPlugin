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
import edu.kit.dopler.model.decisions.EnumerationDecision;
import edu.kit.dopler.model.decisions.IDecision;
import edu.kit.dopler.model.decisions.NumberDecision;
import edu.kit.dopler.model.expressions.DoubleLiteralExpression;
import edu.kit.dopler.model.expressions.Equals;
import edu.kit.dopler.model.expressions.OR;
import edu.kit.travart.dopler.transformation.util.DecisionProperty;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/** Implementation of {@link MetadataCreator}. */
public class MetadataCreatorImpl implements MetadataCreator {

    @Override
    public void addMetadata(List<IDecision<?>> decisions, DecisionFeatures features) {
        for (IDecision<?> decision : decisions) {
            features.findFeature(decision).ifPresent(feature -> addMetadata(feature, decision));
        }
    }

    private void addMetadata(Feature feature, IDecision<?> decision) {
        addAttribute(feature, DecisionProperty.VISIBILITY, decision.getVisibilityCondition().toString());
        addAttribute(feature, DecisionProperty.QUESTION, decision.getQuestion());
        addAttribute(feature, DecisionProperty.RANGE, createRange(decision));
        addAttribute(feature, DecisionProperty.CARDINALITY, createCardinality(decision));
        addAttribute(feature, DecisionProperty.RULES,
                decision.getRules().stream().map(Object::toString).collect(Collectors.joining()));
    }

    /** UVL has no empty strings, and no single quotes in strings. */
    private void addAttribute(Feature feature, DecisionProperty property, String value) {
        if (null != value && !value.isEmpty()) {
            String name = property.getAttributeName();
            String escapedValue = value.replace("&", "&amp;").replace("'", "&apos;");
            feature.getAttributes().put(name, new Attribute<>(name, escapedValue, feature));
        }
    }

    private String createRange(IDecision<?> decision) {
        return switch (decision) {
            case EnumerationDecision enumeration -> enumeration.getEnumeration().getEnumerationLiterals().stream()
                    .map(EnumerationLiteral::getValue).collect(Collectors.joining(" | "));
            case NumberDecision number -> createRange(number);
            default -> "";
        };
    }

    /** The library stores {@code 0 - 5 | 7 - 9} as one condition for each limit. */
    private String createRange(NumberDecision decision) {
        List<Double> limits = decision.getValidityConditions().stream()
                .filter(OR.class::isInstance).map(condition -> ((OR) condition).getRightExpression())
                .filter(Equals.class::isInstance).map(equals -> ((Equals) equals).getLeftExpression())
                .filter(DoubleLiteralExpression.class::isInstance)
                .map(limit -> ((DoubleLiteralExpression) limit).getLiteral()).toList();
        List<String> ranges = new ArrayList<>();
        for (int i = 0; i + 1 < limits.size(); i += 2) {
            ranges.add(limits.get(i) + " - " + limits.get(i + 1));
        }
        return String.join(" | ", ranges);
    }

    private String createCardinality(IDecision<?> decision) {
        return decision instanceof EnumerationDecision enumeration ?
                enumeration.getMinCardinality() + ":" + enumeration.getMaxCardinality() : "";
    }
}
