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

import static de.vill.model.Group.GroupType.ALTERNATIVE;
import static de.vill.model.Group.GroupType.GROUP_CARDINALITY;
import static de.vill.model.Group.GroupType.MANDATORY;
import static de.vill.model.Group.GroupType.OPTIONAL;
import static de.vill.model.Group.GroupType.OR;

import at.jku.cps.travart.core.common.IModelTransformer;
import de.vill.model.Cardinality;
import de.vill.model.Feature;
import de.vill.model.FeatureType;
import de.vill.model.Group;
import edu.kit.dopler.model.actions.IAction;
import edu.kit.dopler.model.basic.EnumerationLiteral;
import edu.kit.dopler.model.decisions.BooleanDecision;
import edu.kit.dopler.model.decisions.EnumerationDecision;
import edu.kit.dopler.model.decisions.IDecision;
import edu.kit.dopler.model.decisions.NumberDecision;
import edu.kit.dopler.model.decisions.StringDecision;
import edu.kit.dopler.model.expressions.BooleanLiteralExpression;
import edu.kit.dopler.model.expressions.IExpression;
import edu.kit.travart.dopler.transformation.decision.to.feature.rules.ConditionHandler;
import edu.kit.travart.dopler.transformation.decision.to.feature.rules.ImpliedFeatures;
import edu.kit.travart.dopler.transformation.exceptions.UnexpectedTypeException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/** Implementation of {@link TreeBuilder} */
public class TreeBuilderImpl implements TreeBuilder {

    static final Pattern ATTRIBUTE_PATTERN = Pattern.compile("(.+)#(.+)#Attribute");
    private final ParentFinder parentFinder;
    private final AttributeCreator attributeHandler;
    private final ConditionHandler conditionHandler;

    /**
     * Constructor of {@link TreeBuilderImpl}
     *
     * @param parentFinder     {@link ParentFinderImpl}
     * @param attributeHandler {@link AttributeCreator}
     * @param conditionHandler {@link ConditionHandler}
     */
    public TreeBuilderImpl(
            ParentFinder parentFinder, AttributeCreator attributeHandler, ConditionHandler conditionHandler) {
        this.parentFinder = parentFinder;
        this.attributeHandler = attributeHandler;
        this.conditionHandler = conditionHandler;
    }

    @Override
    public FeatureTree buildTree(
            List<IDecision<?>> allDecisions, List<IAction> allActions, IModelTransformer.STRATEGY strategy) {
        Feature rootFeature = new Feature(TreeBeautifier.STANDARD_MODEL_NAME);

        List<IDecision<?>> attributeDecisions = filterAttributeDecisions(allDecisions);

        List<IDecision<?>> decisions = List.copyOf(allDecisions);
        DecisionFeatures features = new DecisionFeatures(allDecisions);
        ValueNames valueNames = new ValueNames(allDecisions, strategy, parentFinder, features);

        // Group the decisions by their type
        List<BooleanDecision> booleanDecisions = filterDecisions(allDecisions, BooleanDecision.class);
        List<EnumerationDecision> enumerationDecisions = filterDecisions(allDecisions, EnumerationDecision.class);
        List<NumberDecision> numberDecisions = filterDecisions(allDecisions, NumberDecision.class);
        List<StringDecision> stringDecisions = filterDecisions(allDecisions, StringDecision.class);

        // Create features from the decisions
        Map<Feature, IExpression> booleanFeatures = createBooleanFeatures(booleanDecisions, features);
        Map<Feature, IExpression> enumFeatures = createEnumFeatures(enumerationDecisions, valueNames, features);
        Map<Feature, IExpression> numberFeatures = createNumberFeatures(numberDecisions, features);
        Map<Feature, IExpression> stringFeatures = createStringFeatures(stringDecisions, features);

        // The allFeatures map has the visibility of each feature
        Map<Feature, IExpression> allFeatures = new LinkedHashMap<>();
        allFeatures.putAll(booleanFeatures);
        allFeatures.putAll(enumFeatures);
        allFeatures.putAll(numberFeatures);
        allFeatures.putAll(stringFeatures);

        // Decisions with a visibility such as '!A' are below the root and need a constraint
        Set<Feature> conditional = findConditionalFeatures(decisions, features);

        // Link the features together (only top to bottom)
        linkBooleanFeatures(features, allFeatures, booleanFeatures.keySet(), rootFeature);
        linkEnumFeatures(features, allFeatures, enumFeatures.keySet(), rootFeature, strategy, conditional);
        linkTypeFeatures(features, allFeatures, numberFeatures.keySet(), rootFeature, conditional);
        linkTypeFeatures(features, allFeatures, stringFeatures.keySet(), rootFeature, conditional);

        // set links from bottom to top
        setBottomToTopLinks(rootFeature);

        moveDecisions(decisions, features, rootFeature);

        attributeHandler.handleAttributeDecisions(attributeDecisions, rootFeature, allActions);

        return new FeatureTree(rootFeature, features);
    }

    /** Finds the features of all decisions that need a constraint for their visibility, and remembers the decisions. */
    private Set<Feature> findConditionalFeatures(List<IDecision<?>> decisions, DecisionFeatures features) {
        Set<Feature> conditional = Collections.newSetFromMap(new IdentityHashMap<>());
        for (IDecision<?> decision : decisions) {
            if (!parentFinder.isParent(decision.getVisibilityCondition())
                    && !conditionHandler
                            .handleReasons(features, decision, false)
                            .isTrue()) {
                features.addConditionalDecision(decision);
                conditional.add(features.findFeature(decision).orElseThrow());
            }
        }
        return conditional;
    }

    /**
     * Moves a decision below the root if the feature of its visibility can not be the parent. This is the case if a rule
     * can select it when it is not visible, or if its visibility depends on itself. At the beginning, the place of no
     * decision that is set by a rule is sure. A place that is sure can help to check the others, so it is repeated.
     */
    private void moveDecisions(List<IDecision<?>> decisions, DecisionFeatures features, Feature rootFeature) {
        ImpliedFeatures impliedFeatures = new ImpliedFeatures(rootFeature);
        features.setImpliedFeatures(impliedFeatures);

        List<IDecision<?>> open = new ArrayList<>();
        for (IDecision<?> decision : decisions) {
            if (!features.isConditional(decision)
                    && parentFinder.isParent(decision.getVisibilityCondition())
                    && !(decision.getVisibilityCondition() instanceof BooleanLiteralExpression)
                    && (!features.findEnforcingRules(decision).isEmpty()
                            || !impliedFeatures.contains(
                                    findFeaturesInTree(decision, features).getFirst()))) {
                open.add(decision);
                impliedFeatures.open(findFeaturesInTree(decision, features));
            }
        }

        boolean changed = true;
        while (changed) {
            changed = false;
            for (IDecision<?> decision : List.copyOf(open)) {
                List<Feature> featuresInTree = findFeaturesInTree(decision, features);
                if (impliedFeatures.contains(featuresInTree.getFirst())
                        && conditionHandler.isOnlySelectedIfVisible(features, decision)) {
                    impliedFeatures.close(featuresInTree);
                    open.remove(decision);
                    changed = true;
                }
            }
        }

        for (IDecision<?> decision : open) {
            moveToRoot(features.findFeature(decision).orElseThrow(), rootFeature);
            features.addConditionalDecision(decision);
        }
    }

    /** With one way, only the values of an enumeration decision are in the tree. */
    private List<Feature> findFeaturesInTree(IDecision<?> decision, DecisionFeatures features) {
        Feature feature = features.findFeature(decision).orElseThrow();
        return null == feature.getParentGroup() && !feature.getChildren().isEmpty()
                ? feature.getChildren().getFirst().getFeatures()
                : List.of(feature);
    }

    private void moveToRoot(Feature feature, Feature rootFeature) {
        boolean isInTree = null != feature.getParentGroup();
        Group group =
                isInTree ? feature.getParentGroup() : feature.getChildren().getFirst();
        if (null != group.getParentFeature()) {
            group.getParentFeature().getChildren().removeIf(child -> child == group);
        }
        if (!isInTree) {
            // With one way, only the group with the values was in the tree. Now it needs the feature of the decision.
            if (feature.getChildren().stream().noneMatch(child -> child == group)) {
                feature.getChildren().add(group);
            }
            group.setParentFeature(feature);
        }

        Group optional = new Group(OPTIONAL);
        optional.getFeatures().add(feature);
        feature.setParentGroup(optional);
        optional.setParentFeature(rootFeature);
        rootFeature.getChildren().add(optional);
    }

    /** Filter all attribute decisions out. */
    private List<IDecision<?>> filterAttributeDecisions(List<IDecision<?>> allDecisions) {
        List<IDecision<?>> attributeDecisions = new ArrayList<>();
        for (IDecision<?> decision : new ArrayList<>(allDecisions)) {
            if (ATTRIBUTE_PATTERN.matcher(decision.getDisplayId()).matches()
                    && decision.getVisibilityCondition() instanceof BooleanLiteralExpression booleanLiteralExpression
                    && !booleanLiteralExpression.getLiteral()) {
                allDecisions.remove(decision);
                attributeDecisions.add(decision);
            }
        }
        return attributeDecisions;
    }

    /** Filter all decisions with the given class out. */
    private <K extends IDecision<?>> List<K> filterDecisions(List<IDecision<?>> allDecisions, Class<K> clazz) {
        List<K> filteredOut =
                allDecisions.stream().filter(clazz::isInstance).map(clazz::cast).collect(Collectors.toList());
        allDecisions.removeAll(filteredOut);
        return filteredOut;
    }

    private void setBottomToTopLinks(Feature rootFeature) {
        for (Group child : rootFeature.getChildren()) {
            child.setParentFeature(rootFeature);
            for (Feature feature : child.getFeatures()) {
                feature.setParentGroup(child);
                setBottomToTopLinks(feature);
            }
        }
    }

    private void linkTypeFeatures(
            DecisionFeatures features,
            Map<Feature, IExpression> allFeatures,
            Set<Feature> typeFeatures,
            Feature rootFeature,
            Set<Feature> conditional) {
        for (Feature feature : typeFeatures) {
            Group child = new Group(conditional.contains(feature) ? OPTIONAL : MANDATORY);
            child.getFeatures().add(feature);
            Feature parent = parentFinder
                    .getParentFromVisibility(features, allFeatures.get(feature))
                    .orElse(rootFeature);
            parent.addChildren(child);
        }
    }

    private void linkEnumFeatures(
            DecisionFeatures features,
            Map<Feature, IExpression> allFeatures,
            Set<Feature> enumFeatures,
            Feature rootFeature,
            IModelTransformer.STRATEGY strategy,
            Set<Feature> conditional) {
        for (Feature feature : enumFeatures) {
            Feature parent = parentFinder
                    .getParentFromVisibility(features, allFeatures.get(feature))
                    .orElse(rootFeature);

            if (conditional.contains(feature)) {
                // The feature says if the decision is taken, so it stays with both strategies
                Group optional = new Group(OPTIONAL);
                optional.getFeatures().add(feature);
                parent.addChildren(optional);
                continue;
            }

            switch (strategy) {
                case ONE_WAY -> {
                    Group group = feature.getChildren().getFirst();
                    parent.addChildren(group);
                }
                case ROUNDTRIP -> {
                    // Insert a mandatory feature to keep the name of the enum decision
                    Group mandatory = new Group(MANDATORY);
                    mandatory.getFeatures().add(feature);
                    parent.addChildren(mandatory);
                }
                default -> throw new UnexpectedTypeException(strategy);
            }
        }
    }

    private void linkBooleanFeatures(
            DecisionFeatures features,
            Map<Feature, IExpression> allFeatures,
            Set<Feature> booleanFeatures,
            Feature rootFeature) {
        for (Feature feature : booleanFeatures) {
            Group optionalGroup = new Group(OPTIONAL);
            optionalGroup.getFeatures().add(feature);
            Feature parent = parentFinder
                    .getParentFromVisibility(features, allFeatures.get(feature))
                    .orElse(rootFeature);
            parent.addChildren(optionalGroup);
        }
    }

    /**
     * For each {@link EnumerationDecision} a `ALTERNATIVE` or `OR` group is created, or a group with the cardinality of the
     * decision. The parent of the group has the name of the given decision. The children of the group are the enum
     * values of the decision.
     */
    private Map<Feature, IExpression> createEnumFeatures(
            List<EnumerationDecision> enumerationDecisions, ValueNames valueNames, DecisionFeatures features) {
        Map<Feature, IExpression> visibilities = new LinkedHashMap<>();
        for (EnumerationDecision decision : enumerationDecisions) {
            Feature feature = new Feature(decision.getDisplayId());
            Group group = createGroup(decision);

            for (EnumerationLiteral literal : decision.getEnumeration().getEnumerationLiterals()) {
                Feature valueFeature = new Feature(valueNames.createName(decision, literal.getValue()));
                group.getFeatures().add(valueFeature);
                features.addValue(decision, literal.getValue(), valueFeature);
            }

            feature.addChildren(group);
            features.addDecision(decision, feature);
            visibilities.put(feature, decision.getVisibilityCondition());
        }

        return visibilities;
    }

    /** {@code 1:1} is an alternative group and {@code 1:n} an or group. All others are a group with a cardinality. */
    private static Group createGroup(EnumerationDecision decision) {
        int min = decision.getMinCardinality();
        int max = decision.getMaxCardinality();
        if (1 == min && 1 == max) {
            return new Group(ALTERNATIVE);
        }

        int literalCount = decision.getEnumeration().getEnumerationLiterals().size();
        if (1 == min && max >= literalCount) {
            return new Group(OR);
        }

        Group group = new Group(GROUP_CARDINALITY);
        group.setCardinality(new Cardinality(min, Math.max(min, Math.min(max, literalCount))));
        return group;
    }

    /** For each {@link BooleanDecision} a single {@link Feature} is created. */
    private Map<Feature, IExpression> createBooleanFeatures(
            List<BooleanDecision> booleanDecisions, DecisionFeatures features) {
        Map<Feature, IExpression> visibilities = new LinkedHashMap<>();
        for (IDecision<?> decision : booleanDecisions) {
            Feature feature = new Feature(decision.getDisplayId());
            features.addDecision(decision, feature);
            visibilities.put(feature, decision.getVisibilityCondition());
        }
        return visibilities;
    }

    /** For each given number-decision a single real {@link Feature} is created. */
    private Map<Feature, IExpression> createNumberFeatures(
            List<NumberDecision> numberDecisions, DecisionFeatures features) {
        Map<Feature, IExpression> visibilities = new LinkedHashMap<>();
        for (IDecision<?> decision : numberDecisions) {
            Feature feature = new Feature(decision.getDisplayId());
            feature.setFeatureType(FeatureType.REAL);
            features.addDecision(decision, feature);
            visibilities.put(feature, decision.getVisibilityCondition());
        }
        return visibilities;
    }

    /** For each given string-decision a single string {@link Feature} is created. */
    private Map<Feature, IExpression> createStringFeatures(
            List<StringDecision> stringDecisions, DecisionFeatures features) {
        Map<Feature, IExpression> visibilities = new LinkedHashMap<>();
        for (IDecision<?> decision : stringDecisions) {
            Feature feature = new Feature(decision.getDisplayId());
            feature.setFeatureType(FeatureType.STRING);
            features.addDecision(decision, feature);
            visibilities.put(feature, decision.getVisibilityCondition());
        }
        return visibilities;
    }
}
