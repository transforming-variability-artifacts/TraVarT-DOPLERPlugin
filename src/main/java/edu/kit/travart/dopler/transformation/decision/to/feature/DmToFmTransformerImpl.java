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

import at.jku.cps.travart.core.common.IModelTransformer;
import at.jku.cps.travart.core.helpers.TraVarTUtils;
import de.vill.model.Feature;
import de.vill.model.FeatureModel;
import edu.kit.dopler.model.Dopler;
import edu.kit.dopler.model.actions.IAction;
import edu.kit.dopler.model.decisions.IDecision;
import edu.kit.travart.dopler.transformation.decision.to.feature.rules.ImpliedFeatures;
import edu.kit.travart.dopler.transformation.decision.to.feature.rules.RuleHandler;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.stream.Collectors;

/** Implementation of {@link DmToFmTransformer}. */
public class DmToFmTransformerImpl implements DmToFmTransformer {

    private final TreeBuilder treeBuilder;
    private final RuleHandler ruleHandler;
    private final TreeBeautifier treeBeautifier;
    private final NameRestorer nameRestorer;
    private final MetadataCreator metadataCreator;

    /**
     * Constructor of {@link DmToFmTransformerImpl}.
     *
     * @param treeBuilder     {@link TreeBuilder}
     * @param ruleHandler     {@link RuleHandler}
     * @param treeBeautifier  {@link TreeBeautifier}
     * @param nameRestorer    {@link NameRestorer}
     * @param metadataCreator {@link MetadataCreator}
     */
    public DmToFmTransformerImpl(
            TreeBuilder treeBuilder,
            RuleHandler ruleHandler,
            TreeBeautifier treeBeautifier,
            NameRestorer nameRestorer,
            MetadataCreator metadataCreator) {
        this.treeBuilder = treeBuilder;
        this.ruleHandler = ruleHandler;
        this.treeBeautifier = treeBeautifier;
        this.nameRestorer = nameRestorer;
        this.metadataCreator = metadataCreator;
    }

    @Override
    public FeatureModel transform(Dopler decisionModel, IModelTransformer.STRATEGY level) {
        // Create some list, so the original Dopler model is not edited, but the lists.
        // This is needed for attribute handling
        List<IDecision<?>> allDecisions = new ArrayList<>(decisionModel.getDecisions());
        List<OwnedRule> allRules = decisionModel.getDecisions().stream()
                .flatMap(decision -> decision.getRules().stream().map(rule -> new OwnedRule(decision, rule)))
                .toList();
        List<IAction> allActions = allRules.stream()
                .flatMap(rule -> rule.rule().getActions().stream())
                .collect(Collectors.toList());

        FeatureTree tree = treeBuilder.buildTree(allDecisions, allActions, level);
        Feature newRoot = treeBeautifier.beautify(tree.root(), tree.features(), level);

        FeatureModel featureModel = new FeatureModel();
        featureModel.setRootFeature(newRoot);
        featureModel.getFeatureMap().putAll(TraVarTUtils.getFeatureMapFromRoot(newRoot));

        // The rules become constraints with the names of the features, so the names must be final
        List<IDecision<?>> decisions = List.copyOf(decisionModel.getDecisions());
        if (IModelTransformer.STRATEGY.ROUNDTRIP == level) {
            nameRestorer.restoreNames(featureModel, decisions, tree.features());
        }
        tree.features().setImpliedFeatures(new ImpliedFeatures(newRoot));

        // Filter out rules, where actions were deleted. These are rules for attributes
        List<OwnedRule> filteredRules = allRules.stream()
                .filter(rule ->
                        new HashSet<>(allActions).containsAll(rule.rule().getActions()))
                .toList();

        ruleHandler.handleRules(featureModel, tree.features(), filteredRules);

        if (IModelTransformer.STRATEGY.ROUNDTRIP == level) {
            metadataCreator.addMetadata(decisions, tree.features());
        }

        return featureModel;
    }
}
