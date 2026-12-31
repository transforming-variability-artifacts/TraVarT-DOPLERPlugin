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
import de.vill.model.Group;
import edu.kit.dopler.model.decisions.BooleanDecision;
import edu.kit.dopler.model.decisions.IDecision;
import edu.kit.dopler.model.expressions.BooleanLiteralExpression;
import edu.kit.dopler.model.expressions.IExpression;
import edu.kit.dopler.model.expressions.StringLiteralExpression;
import edu.kit.travart.dopler.transformation.util.FeatureFinder;
import edu.kit.travart.dopler.transformation.exceptions.DecisionNotPresentException;
import edu.kit.travart.dopler.transformation.exceptions.UnexpectedTypeException;
import edu.kit.travart.dopler.transformation.util.IndexedDecisionModel;

import java.util.LinkedHashSet;
import java.util.Optional;

/** Implementation of {@link VisibilityHandler} */
public class VisibilityHandlerImpl implements VisibilityHandler {

    private final FeatureFinder featureFinder;

    /**
     * Constructor of {@link VisibilityHandlerImpl}.
     *
     * @param featureFinder  {@link FeatureFinder}
     */
    public VisibilityHandlerImpl(FeatureFinder featureFinder) {
        this.featureFinder = featureFinder;
    }

    @Override
    public IExpression resolveVisibility(FeatureModel featureModel, IndexedDecisionModel decisionModel, Feature feature,
                                         IModelTransformer.STRATEGY level) {
        Optional<Feature> parent = switch (level) {
            case ONE_WAY -> featureFinder.findFirstNonMandatoryParent(featureModel, feature);
            case ROUNDTRIP -> Optional.ofNullable(feature);
        };

        //Parent has no parent group or is not present. Decision is always visible.
        if (parent.isEmpty() || null == parent.get().getParentGroup()) {
            return new BooleanLiteralExpression(true);
        }

        // If parent is present, then there is a non-mandatory parent.
        // -> Look at parent group of this non-mandatory parent
        return switch (parent.get().getParentGroup().GROUPTYPE) {
            case OPTIONAL -> handleOptionalFeature(decisionModel, parent.get());
            case ALTERNATIVE, OR, GROUP_CARDINALITY -> handleAlternativeAndOrFeature(decisionModel, parent.get());
            case MANDATORY -> handleMandatoryFeature(decisionModel, parent.get());
        };
    }

    @Override
    public IExpression resolveVisibilityForTypeDecisions(IndexedDecisionModel dopler, FeatureModel featureModel,
                                                         Feature feature,
                                                         String id, IModelTransformer.STRATEGY level) {
        IExpression visibility;
        Group parentGroup = feature.getParentGroup();
        Feature parentFeature = feature.getParentFeature();
        switch (parentGroup.GROUPTYPE) {
            case MANDATORY -> //visibility depends on first non-mandatory parent
                    visibility = resolveVisibility(featureModel, dopler, parentFeature, level);
            case OPTIONAL -> {
                //Insert a check decision. Visibility is this newly created check decision.
                BooleanDecision checkDecision = new BooleanDecision(id + "Check",
                        String.format(FeatureAndGroupHandlerImpl.BOOLEAN_QUESTION, id), "",
                        resolveVisibility(featureModel, dopler, parentFeature, level), new LinkedHashSet<>());
                dopler.addDecision(checkDecision);
                visibility = new StringLiteralExpression(checkDecision.getDisplayId());
            }
            case OR, ALTERNATIVE, GROUP_CARDINALITY -> {
                //visibility is 'decision.value', where the 'decision' is the decision of the parent group and
                // 'value' is one of the enum values of this decision
                String value = feature.getFeatureName();
                IDecision<?> decisionByValue = dopler.findDecisionByValue(value)
                        .orElseThrow(() -> new DecisionNotPresentException(value));
                visibility = new StringLiteralExpression(decisionByValue.getDisplayId() + "." + value);
            }
            case null, default -> throw new UnexpectedTypeException(parentGroup.GROUPTYPE);
        }

        return visibility;
    }

    /**
     * Returns a {@link StringLiteralExpression} containing {@code decision.value}, where {@code value} is the name of
     * the given feature and {@code decision} is the name of the parent of the given feature. If the parent is the root
     * of the model, then a {@link BooleanLiteralExpression} with the value {@code true} is returned.
     */
    private IExpression handleAlternativeAndOrFeature(IndexedDecisionModel decisionModel, Feature parent) {
        Optional<IDecision<?>> parentOfParentDecision =
                decisionModel.findDecisionByValue(parent.getFeatureName());
        if (parentOfParentDecision.isEmpty()) {
            return new BooleanLiteralExpression(true);
        }

        return new StringLiteralExpression(parentOfParentDecision.get().getDisplayId() + "." + parent.getFeatureName());
    }

    private IExpression handleMandatoryFeature(IndexedDecisionModel decisionModel, Feature feature) {
        Optional<IDecision<?>> decisionByValue =
                decisionModel.findDecisionByValue(feature.getFeatureName());
        if (decisionByValue.isPresent()) {
            return new StringLiteralExpression(decisionByValue.get().getDisplayId() + "." + feature.getFeatureName());
        }

        Optional<IDecision<?>> decisionById = decisionModel.findDecisionById(feature.getFeatureName());
        if (decisionById.isPresent()) {
            return new StringLiteralExpression(decisionById.get().getDisplayId());
        }

        throw new DecisionNotPresentException(feature.getFeatureName());
    }

    /** Returns a {@link StringLiteralExpression} only containing the name of the given feature. */
    private IExpression handleOptionalFeature(IndexedDecisionModel dopler, Feature parent) {
        Optional<IDecision<?>> decisionById = dopler.findDecisionById(parent.getFeatureName());
        if (decisionById.isEmpty()) {
            throw new DecisionNotPresentException(parent.getFeatureName());
        }

        return new StringLiteralExpression(decisionById.get().getDisplayId());
    }
}
