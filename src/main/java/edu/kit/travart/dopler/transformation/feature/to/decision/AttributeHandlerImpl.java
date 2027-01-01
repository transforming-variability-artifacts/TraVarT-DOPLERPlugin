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
package edu.kit.travart.dopler.transformation.feature.to.decision;

import at.jku.cps.travart.core.common.IModelTransformer;
import at.jku.cps.travart.core.helpers.TraVarTUtils;
import de.vill.model.Attribute;
import de.vill.model.Feature;
import de.vill.model.Group;
import edu.kit.dopler.model.Dopler;
import edu.kit.dopler.model.actions.BooleanEnforce;
import edu.kit.dopler.model.actions.Enforce;
import edu.kit.dopler.model.actions.IAction;
import edu.kit.dopler.model.actions.NumberEnforce;
import edu.kit.dopler.model.actions.StringEnforce;
import edu.kit.dopler.model.basic.Rule;
import edu.kit.dopler.model.decisions.BooleanDecision;
import edu.kit.dopler.model.decisions.IDecision;
import edu.kit.dopler.model.decisions.NumberDecision;
import edu.kit.dopler.model.decisions.StringDecision;
import edu.kit.dopler.model.expressions.BooleanLiteralExpression;
import edu.kit.dopler.model.expressions.IExpression;
import edu.kit.dopler.model.values.BooleanValue;
import edu.kit.dopler.model.values.DoubleValue;
import edu.kit.dopler.model.values.StringValue;
import edu.kit.travart.dopler.transformation.exceptions.DecisionNotPresentException;
import edu.kit.travart.dopler.transformation.exceptions.UnexpectedTypeException;
import edu.kit.travart.dopler.transformation.feature.to.decision.constraint.ConditionCreator;
import edu.kit.travart.dopler.transformation.util.DecisionNameHandler;
import edu.kit.travart.dopler.transformation.util.DecisionProperty;
import edu.kit.travart.dopler.transformation.util.IndexedDecisionModel;
import edu.kit.travart.dopler.transformation.util.IndexedFeatureModel;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Implementation of {@link AttributeHandler} */
public class AttributeHandlerImpl implements AttributeHandler {

    static final String ATTRIBUTE_DECISION_IDENTIFIER = "%s#%s#Attribute";

    private final ConditionCreator conditionCreator;
    private final DecisionNameHandler nameHandler;

    /**
     * Constructor of {@link AttributeHandlerImpl}.
     *
     * @param conditionCreator {@link ConditionCreator}
     * @param nameHandler      {@link DecisionNameHandler}
     */
    public AttributeHandlerImpl(ConditionCreator conditionCreator, DecisionNameHandler nameHandler) {
        this.conditionCreator = conditionCreator;
        this.nameHandler = nameHandler;
    }

    @Override
    public void handleAttributes(
            IndexedDecisionModel decisionModel, IndexedFeatureModel featureModel, IModelTransformer.STRATEGY level) {
        // Attributes are only important for the round trip
        if (IModelTransformer.STRATEGY.ROUNDTRIP == level) {
            Feature root = featureModel.model().getRootFeature();
            checkFeatureRecursive(decisionModel, featureModel, root);
        }
    }

    /** Check the given {@link Feature} for attributes. */
    private void checkFeatureRecursive(
            IndexedDecisionModel decisionModel, IndexedFeatureModel featureModel, Feature feature) {
        if (!feature.getAttributes().isEmpty()) {
            handleFeatureWithAttribute(decisionModel, featureModel, feature);
        }

        for (Group child : feature.getChildren()) {
            checkGroupRecursive(decisionModel, featureModel, child);
        }
    }

    /** Check the given {@link Group} for features. */
    private void checkGroupRecursive(
            IndexedDecisionModel decisionModel, IndexedFeatureModel featureModel, Group group) {
        for (Feature feature : group.getFeatures()) {
            checkFeatureRecursive(decisionModel, featureModel, feature);
        }
    }

    /**
     * If the given {@link Feature} has {@link Attribute}s, this method created for each {@link Attribute} a new
     * {@link IDecision} and a new {@link Rule} and adds them to the {@link Dopler} model.
     */
    private void handleFeatureWithAttribute(
            IndexedDecisionModel decisionModel, IndexedFeatureModel featureModel, Feature feature) {

        // This map saves the rules (as values) that are added to the decisions with the attributes (as keys)
        Map<IDecision<?>, List<IAction>> rulesMap = new HashMap<>();

        // Create new decisions and fill map
        Map<String, Attribute<?>> attributes = feature.getAttributes();
        for (Attribute<?> attribute : attributes.values()) {
            if (isMetadata(attribute)) {
                // Belongs to the original decision model, not to the feature
                continue;
            }
            IDecision<?> attributeDecision = createAttributeDecision(decisionModel, feature, attribute);
            decisionModel.addDecision(attributeDecision);

            IDecision<?> targetDecision = getTargetDecision(decisionModel, feature);
            rulesMap.putIfAbsent(targetDecision, new ArrayList<>());
            rulesMap.get(targetDecision).add(createAction(attribute, attributeDecision));
        }

        // Give decisions that contains the attributes new rules
        for (Map.Entry<IDecision<?>, List<IAction>> entry : rulesMap.entrySet()) {
            IExpression condition = conditionCreator.createCondition(
                    decisionModel, featureModel, TraVarTUtils.createLiteral(feature.getFeatureName()));
            LinkedHashSet<IAction> actions = new LinkedHashSet<>(entry.getValue());
            entry.getKey().addRule(new Rule(condition, actions));
        }
    }

    /** Checks if an attribute stores a property of the original decision, and does not belong to the feature itself. */
    private boolean isMetadata(Attribute<?> attribute) {
        return Arrays.stream(DecisionProperty.values()).anyMatch(property -> property.isStoredIn(attribute));
    }

    /** This method finds in the {@link Dopler} model the decision, that gets the newly created {@link Rule}. */
    private IDecision<?> getTargetDecision(IndexedDecisionModel decisionModel, Feature feature) {
        Optional<IDecision<?>> targetDecision = decisionModel
                .findDecisionByValue(feature.getFeatureName())
                .or(() -> decisionModel.findDecisionById(feature.getFeatureName()));
        if (targetDecision.isEmpty()) {
            throw new DecisionNotPresentException(feature.getFeatureName());
        }
        return targetDecision.get();
    }

    /** Creates a new {@link Enforce} rule for the given {@link Attribute} and target {@link IDecision}. */
    private IAction createAction(Attribute<?> attribute, IDecision<?> attributeDecision) {
        return switch (attributeDecision) {
            case StringDecision stringDecision ->
                new StringEnforce(
                        stringDecision, new StringValue(attribute.getValue().toString()));
            case NumberDecision numberDecision ->
                new NumberEnforce(
                        numberDecision,
                        new DoubleValue(Double.parseDouble(attribute.getValue().toString())));
            case BooleanDecision booleanDecision ->
                new BooleanEnforce(
                        booleanDecision,
                        new BooleanValue(Boolean.valueOf(attribute.getValue().toString())));
            default -> throw new UnexpectedTypeException(attributeDecision);
        };
    }

    /** Creates a new {@link IDecision} fot the given {@link Attribute}. */
    private IDecision<?> createAttributeDecision(
            IndexedDecisionModel decisionModel, Feature feature, Attribute<?> attribute) {
        String id = ATTRIBUTE_DECISION_IDENTIFIER.formatted(
                decisionModel.getFeatureIds().getId(feature.getFeatureName()),
                nameHandler.createId(attribute.getName()));
        return switch (attribute.getType()) {
            case "number" ->
                new NumberDecision(
                        id,
                        String.format(FeatureAndGroupHandlerImpl.NUMBER_QUESTION, attribute.getName()),
                        "",
                        new BooleanLiteralExpression(false),
                        new LinkedHashSet<>(),
                        new HashSet<>());
            case "string" ->
                new StringDecision(
                        id,
                        String.format(FeatureAndGroupHandlerImpl.STRING_QUESTION, attribute.getName()),
                        "",
                        new BooleanLiteralExpression(false),
                        new LinkedHashSet<>(),
                        new HashSet<>());
            case "boolean" ->
                new BooleanDecision(
                        id,
                        String.format(FeatureAndGroupHandlerImpl.BOOLEAN_QUESTION, attribute.getName()),
                        "",
                        new BooleanLiteralExpression(false),
                        new LinkedHashSet<>());
            default -> throw new UnexpectedTypeException(attribute);
        };
    }
}
