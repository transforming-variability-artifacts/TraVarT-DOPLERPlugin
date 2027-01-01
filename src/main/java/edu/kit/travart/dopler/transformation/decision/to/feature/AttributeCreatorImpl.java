/*******************************************************************************
 * SPDX-License-Identifier: MPL-2.0
 * <p>
 * This Source Code Form is subject to the terms of the Mozilla
 * Public License, v. 2.0. If a copy of the MPL was not distributed
 * with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 * <p>
 * Contributors:
 *    @author Yannick Kraml
 *    @author Kevin Feichtinger
 * <p>
 * Copyright 2024 Karlsruhe Institute of Technology (KIT)
 * KASTEL - Dependability of Software-intensive Systems
 *******************************************************************************/
package edu.kit.travart.dopler.transformation.decision.to.feature;

import at.jku.cps.travart.core.helpers.TraVarTUtils;
import de.vill.model.Attribute;
import de.vill.model.Feature;
import edu.kit.dopler.model.actions.Enforce;
import edu.kit.dopler.model.actions.IAction;
import edu.kit.dopler.model.decisions.IDecision;
import edu.kit.dopler.model.values.IValue;
import edu.kit.travart.dopler.transformation.exceptions.CanNotBeTranslatedException;
import edu.kit.travart.dopler.transformation.util.DecisionNameHandler;
import edu.kit.travart.dopler.transformation.util.FeatureFinder;
import edu.kit.travart.dopler.transformation.util.FeatureIndex;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Matcher;

/** Implementation of AttributeCreator. */
public class AttributeCreatorImpl implements AttributeCreator {

    private final FeatureFinder featureFinder;
    private final DecisionNameHandler nameHandler;

    /**
     * Constructor of {@link AttributeCreatorImpl}.
     *
     * @param featureFinder {@link FeatureFinder}
     * @param nameHandler   {@link DecisionNameHandler}
     */
    public AttributeCreatorImpl(FeatureFinder featureFinder, DecisionNameHandler nameHandler) {
        this.featureFinder = featureFinder;
        this.nameHandler = nameHandler;
    }

    @Override
    public void handleAttributeDecisions(
            List<IDecision<?>> attributeDecisions, Feature rootFeature, List<IAction> allActions) {

        FeatureIndex features = featureFinder.createIndex(rootFeature);
        // A value can have a name that is not possible in the id of the attribute decision
        Map<String, Feature> featuresById = new HashMap<>();
        if (!attributeDecisions.isEmpty()) {
            TraVarTUtils.getFeatureMapFromRoot(rootFeature)
                    .forEach((name, feature) -> featuresById.putIfAbsent(nameHandler.createId(name), feature));
        }

        // Create one attribute for each attribute decision.
        for (IDecision<?> attributeDecision : attributeDecisions) {
            // The name of the feature can also contain '#', so the last '#' before the attribute counts
            Matcher matcher = TreeBuilderImpl.ATTRIBUTE_PATTERN.matcher(attributeDecision.getDisplayId());
            if (!matcher.matches()) {
                throw new CanNotBeTranslatedException(attributeDecision);
            }
            String featureName = matcher.group(1);
            String attributeName = matcher.group(2);
            IValue<?> attributeValue =
                    findAttributeValue(allActions, featureName, attributeName).orElseThrow();

            Feature feature = features.findFeatureByName(featureName)
                    .or(() -> Optional.ofNullable(featuresById.get(featureName)))
                    .orElseThrow();
            String name = nameHandler
                    .findOriginalName(attributeName, attributeDecision.getQuestion())
                    .orElse(attributeName);
            feature.getAttributes().put(name, new Attribute<>(name, attributeValue.getValue(), feature));
        }
    }

    private Optional<IValue<?>> findAttributeValue(List<IAction> allActions, String featureName, String attributeName) {
        // Search in all actions for the attribute value
        for (IAction action : new ArrayList<>(allActions)) {

            // Action must be 'enforce'
            if (!(action instanceof Enforce enforce)) {
                continue;
            }

            // displayId of the decision of the 'enforce' must match the pattern
            String displayId = enforce.getDecision().getDisplayId();
            Matcher matcher = TreeBuilderImpl.ATTRIBUTE_PATTERN.matcher(displayId);
            if (!matcher.matches()) {
                continue;
            }

            // check if the action is really for the given feature and attribute
            if (Objects.equals(matcher.group(1), featureName) && Objects.equals(matcher.group(2), attributeName)) {
                allActions.remove(action);
                return Optional.ofNullable(enforce.getValue());
            }
        }

        return Optional.empty();
    }
}
