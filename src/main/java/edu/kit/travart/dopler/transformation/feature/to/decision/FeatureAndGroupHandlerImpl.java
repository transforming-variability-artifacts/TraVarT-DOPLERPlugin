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
import de.vill.model.Feature;
import de.vill.model.FeatureModel;
import de.vill.model.FeatureType;
import de.vill.model.Group;
import edu.kit.dopler.model.basic.Enumeration;
import edu.kit.dopler.model.basic.EnumerationLiteral;
import edu.kit.dopler.model.decisions.BooleanDecision;
import edu.kit.dopler.model.decisions.EnumerationDecision;
import edu.kit.dopler.model.decisions.NumberDecision;
import edu.kit.dopler.model.decisions.StringDecision;
import edu.kit.travart.dopler.transformation.exceptions.UnexpectedTypeException;
import edu.kit.travart.dopler.transformation.util.IndexedDecisionModel;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.stream.Collectors;

/** Implementation of {@link FeatureAndGroupHandler} */
public class FeatureAndGroupHandlerImpl implements FeatureAndGroupHandler {

    // The question are not private, because there are other locations in the code, where decisions are created.
    static final String BOOLEAN_QUESTION = "%s?";
    static final String STRING_QUESTION = "What %s?";
    static final String NUMBER_QUESTION = "How much %s?";
    private static final String ENUM_QUESTION = "Which %s?";
    private final VisibilityHandler visibilityHandler;
    private final IdHandler idHandler;

    /**
     * Constructor of {@link FeatureAndGroupHandlerImpl}
     *
     * @param visibilityHandler {@link VisibilityHandler}
     * @param idHandler         {@link IdHandler}
     */
    public FeatureAndGroupHandlerImpl(VisibilityHandler visibilityHandler, IdHandler idHandler) {
        this.visibilityHandler = visibilityHandler;
        this.idHandler = idHandler;
    }

    /** Checks all groups of the given feature. */
    @Override
    public void handleFeature(
            FeatureModel featureModel,
            IndexedDecisionModel decisionModel,
            Feature feature,
            IModelTransformer.STRATEGY level) {

        // Create decisions for types
        if (null != feature.getFeatureType()) {
            switch (feature.getFeatureType()) {
                case STRING -> createStringDecision(decisionModel, featureModel, feature, level);
                case INT, REAL -> createNumberDecision(decisionModel, featureModel, feature, level);
                case BOOL -> {
                    // Do nothing because BOOL is standard type
                }
                default -> throw new UnexpectedTypeException(feature.getFeatureType());
            }
        }

        // Go through all children
        for (Group group : feature.getChildren()) {
            handleGroup(featureModel, decisionModel, group, level);
        }
    }

    /** Create a decision from the given group. Also check all features inside the group for more groups. */
    public void handleGroup(
            FeatureModel featureModel,
            IndexedDecisionModel decisionModel,
            Group group,
            IModelTransformer.STRATEGY level) {
        switch (group.GROUPTYPE) {
            case OR -> handleOrGroup(featureModel, decisionModel, group, level);
            case ALTERNATIVE -> handleAlternativeGroup(group, decisionModel, featureModel, level);
            case MANDATORY -> handleMandatoryGroup(featureModel, group, decisionModel, level);
            case OPTIONAL -> handleOptionalGroup(group, decisionModel, featureModel, level);
            case GROUP_CARDINALITY -> handleCardinalityGroup(group, decisionModel, featureModel, level);
            default -> throw new UnexpectedTypeException(group.GROUPTYPE);
        }

        // Handle features of group
        for (Feature feature : group.getFeatures()) {
            handleFeature(featureModel, decisionModel, feature, level);
        }
    }

    /** Create a single decision for the or-group */
    private void handleOrGroup(
            FeatureModel featureModel,
            IndexedDecisionModel decisionModel,
            Group group,
            IModelTransformer.STRATEGY level) {
        createEnumDecision(
                decisionModel, group, featureModel, 1, group.getFeatures().size(), level);
    }

    /** Create a single decision for the alternative-group */
    private void handleAlternativeGroup(
            Group group,
            IndexedDecisionModel decisionModel,
            FeatureModel featureModel,
            IModelTransformer.STRATEGY level) {
        createEnumDecision(decisionModel, group, featureModel, 1, 1, level);
    }

    /** Create a single decision for a group with a cardinality such as {@code [0..2]} */
    private void handleCardinalityGroup(
            Group group,
            IndexedDecisionModel decisionModel,
            FeatureModel featureModel,
            IModelTransformer.STRATEGY level) {
        int minCardinality = group.getCardinality().lower;
        // The upper bound can be higher than the number of features, e.g., [1..5] with 3 features
        int maxCardinality = Math.max(
                minCardinality,
                Math.min(group.getCardinality().upper, group.getFeatures().size()));
        createEnumDecision(decisionModel, group, featureModel, minCardinality, maxCardinality, level);
    }

    /** Create a decision for each child in the optional-group */
    private void handleOptionalGroup(
            Group group, IndexedDecisionModel dopler, FeatureModel featureModel, IModelTransformer.STRATEGY level) {
        for (Feature feature : group.getFeatures()) {
            // Only create decision if it has not feature-type or the feature type is boolean
            if (null == feature.getFeatureType() || FeatureType.BOOL == feature.getFeatureType()) {
                createBooleanDecision(dopler, featureModel, feature, level);
            }
        }
    }

    /** Create a decision for each child in the mandatory-group */
    private void handleMandatoryGroup(
            FeatureModel featureModel, Group group, IndexedDecisionModel dopler, IModelTransformer.STRATEGY level) {
        if (IModelTransformer.STRATEGY.ROUNDTRIP != level) {
            return;
        }

        for (Feature feature : group.getFeatures()) {
            // Only create decision if it has no feature-type or the feature type is boolean
            if (null == feature.getFeatureType() || FeatureType.BOOL == feature.getFeatureType()) {
                createMandatoryDecision(dopler, featureModel, feature, level);
            }
        }
    }

    private void createMandatoryDecision(
            IndexedDecisionModel dopler, FeatureModel featureModel, Feature feature, IModelTransformer.STRATEGY level) {
        dopler.addDecision(new EnumerationDecision(
                "%s#".formatted(idHandler.resolveId(dopler, feature)),
                String.format(ENUM_QUESTION, idHandler.resolveName(dopler, feature)),
                "",
                visibilityHandler.resolveVisibility(featureModel, dopler, feature.getParentFeature(), level),
                new LinkedHashSet<>(),
                new Enumeration(Set.of(new EnumerationLiteral(idHandler.resolveName(dopler, feature)))),
                1,
                1));
    }

    private void createBooleanDecision(
            IndexedDecisionModel dopler, FeatureModel featureModel, Feature feature, IModelTransformer.STRATEGY level) {
        String id = idHandler.resolveId(dopler, feature);
        dopler.addDecision(new BooleanDecision(
                id,
                String.format(BOOLEAN_QUESTION, idHandler.resolveName(dopler, feature)),
                "",
                visibilityHandler.resolveVisibility(featureModel, dopler, feature.getParentFeature(), level),
                new LinkedHashSet<>()));
    }

    private void createNumberDecision(
            IndexedDecisionModel dopler, FeatureModel featureModel, Feature feature, IModelTransformer.STRATEGY level) {
        String id = idHandler.resolveId(dopler, feature);
        dopler.addValueDecision(
                feature.getFeatureName(),
                new NumberDecision(
                        id,
                        String.format(NUMBER_QUESTION, feature.getFeatureName()),
                        "",
                        visibilityHandler.resolveVisibilityForTypeDecisions(
                                dopler, featureModel, feature, id, idHandler.resolveName(dopler, feature), level),
                        new LinkedHashSet<>(),
                        new HashSet<>()));
    }

    private void createStringDecision(
            IndexedDecisionModel dopler, FeatureModel featureModel, Feature feature, IModelTransformer.STRATEGY level) {
        String id = idHandler.resolveId(dopler, feature);
        dopler.addValueDecision(
                feature.getFeatureName(),
                new StringDecision(
                        id,
                        String.format(STRING_QUESTION, feature.getFeatureName()),
                        "",
                        visibilityHandler.resolveVisibilityForTypeDecisions(
                                dopler, featureModel, feature, id, idHandler.resolveName(dopler, feature), level),
                        new LinkedHashSet<>(),
                        new HashSet<>()));
    }

    private void createEnumDecision(
            IndexedDecisionModel decisionModel,
            Group group,
            FeatureModel featureModel,
            int minCardinality,
            int maxCardinality,
            IModelTransformer.STRATEGY level) {
        decisionModel.addDecision(new EnumerationDecision(
                idHandler.resolveId(decisionModel, group.getParentFeature()),
                String.format(ENUM_QUESTION, idHandler.resolveName(decisionModel, group.getParentFeature())),
                "",
                visibilityHandler.resolveVisibility(featureModel, decisionModel, group.getParentFeature(), level),
                new LinkedHashSet<>(),
                new Enumeration(group.getFeatures().stream()
                        .map(Feature::getFeatureName)
                        .map(EnumerationLiteral::new)
                        .collect(Collectors.toCollection(LinkedHashSet::new))),
                minCardinality,
                maxCardinality));
    }
}
