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
package edu.kit.travart.dopler.injection;

import edu.kit.travart.dopler.plugin.DoplerDeserializer;
import edu.kit.travart.dopler.plugin.DoplerPrettyPrinter;
import edu.kit.travart.dopler.plugin.DoplerSerializer;
import edu.kit.travart.dopler.transformation.Transformer;
import edu.kit.travart.dopler.transformation.decision.to.feature.AttributeCreator;
import edu.kit.travart.dopler.transformation.decision.to.feature.AttributeCreatorImpl;
import edu.kit.travart.dopler.transformation.decision.to.feature.DmToFmTransformer;
import edu.kit.travart.dopler.transformation.decision.to.feature.DmToFmTransformerImpl;
import edu.kit.travart.dopler.transformation.decision.to.feature.MetadataCreator;
import edu.kit.travart.dopler.transformation.decision.to.feature.MetadataCreatorImpl;
import edu.kit.travart.dopler.transformation.decision.to.feature.NameRestorer;
import edu.kit.travart.dopler.transformation.decision.to.feature.NameRestorerImpl;
import edu.kit.travart.dopler.transformation.decision.to.feature.ParentFinder;
import edu.kit.travart.dopler.transformation.decision.to.feature.ParentFinderImpl;
import edu.kit.travart.dopler.transformation.decision.to.feature.TreeBeautifier;
import edu.kit.travart.dopler.transformation.decision.to.feature.TreeBeautifierImpl;
import edu.kit.travart.dopler.transformation.decision.to.feature.TreeBuilder;
import edu.kit.travart.dopler.transformation.decision.to.feature.TreeBuilderImpl;
import edu.kit.travart.dopler.transformation.decision.to.feature.rules.ActionHandler;
import edu.kit.travart.dopler.transformation.decision.to.feature.rules.ActionHandlerImpl;
import edu.kit.travart.dopler.transformation.decision.to.feature.rules.ComparisonHandler;
import edu.kit.travart.dopler.transformation.decision.to.feature.rules.ComparisonHandlerImpl;
import edu.kit.travart.dopler.transformation.decision.to.feature.rules.ConditionHandler;
import edu.kit.travart.dopler.transformation.decision.to.feature.rules.ConditionHandlerImpl;
import edu.kit.travart.dopler.transformation.decision.to.feature.rules.RuleHandler;
import edu.kit.travart.dopler.transformation.decision.to.feature.rules.RuleHandlerImpl;
import edu.kit.travart.dopler.transformation.feature.to.decision.AttributeHandler;
import edu.kit.travart.dopler.transformation.feature.to.decision.AttributeHandlerImpl;
import edu.kit.travart.dopler.transformation.feature.to.decision.DecisionModelRestorer;
import edu.kit.travart.dopler.transformation.feature.to.decision.DecisionModelRestorerImpl;
import edu.kit.travart.dopler.transformation.feature.to.decision.FeatureAndGroupHandler;
import edu.kit.travart.dopler.transformation.feature.to.decision.FeatureAndGroupHandlerImpl;
import edu.kit.travart.dopler.transformation.feature.to.decision.FmToDmTransformer;
import edu.kit.travart.dopler.transformation.feature.to.decision.FmToDmTransformerImpl;
import edu.kit.travart.dopler.transformation.feature.to.decision.IdHandler;
import edu.kit.travart.dopler.transformation.feature.to.decision.IdHandlerImpl;
import edu.kit.travart.dopler.transformation.feature.to.decision.VisibilityHandler;
import edu.kit.travart.dopler.transformation.feature.to.decision.VisibilityHandlerImpl;
import edu.kit.travart.dopler.transformation.feature.to.decision.constraint.ActionCreator;
import edu.kit.travart.dopler.transformation.feature.to.decision.constraint.ActionCreatorImpl;
import edu.kit.travart.dopler.transformation.feature.to.decision.constraint.ConditionCreator;
import edu.kit.travart.dopler.transformation.feature.to.decision.constraint.ConditionCreatorImpl;
import edu.kit.travart.dopler.transformation.feature.to.decision.constraint.ConstraintHandler;
import edu.kit.travart.dopler.transformation.feature.to.decision.constraint.ConstraintHandlerImpl;
import edu.kit.travart.dopler.transformation.feature.to.decision.constraint.ConstraintSplitter;
import edu.kit.travart.dopler.transformation.feature.to.decision.constraint.ConstraintSplitterImpl;
import edu.kit.travart.dopler.transformation.feature.to.decision.constraint.dnf.DnfAlwaysTrueAndFalseRemover;
import edu.kit.travart.dopler.transformation.feature.to.decision.constraint.dnf.DnfAlwaysTrueAndFalseRemoverImpl;
import edu.kit.travart.dopler.transformation.feature.to.decision.constraint.dnf.DnfSimplifier;
import edu.kit.travart.dopler.transformation.feature.to.decision.constraint.dnf.DnfSimplifierImpl;
import edu.kit.travart.dopler.transformation.feature.to.decision.constraint.dnf.DnfToTreeConverter;
import edu.kit.travart.dopler.transformation.feature.to.decision.constraint.dnf.DnfToTreeConverterImpl;
import edu.kit.travart.dopler.transformation.feature.to.decision.constraint.dnf.TreeToDnfConverter;
import edu.kit.travart.dopler.transformation.feature.to.decision.constraint.dnf.TreeToDnfConverterImpl;
import edu.kit.travart.dopler.transformation.feature.to.decision.constraint.dnf.UnwantedConstraintsReplacer;
import edu.kit.travart.dopler.transformation.feature.to.decision.constraint.dnf.UnwantedConstraintsReplacerImpl;
import edu.kit.travart.dopler.transformation.feature.to.decision.constraint.dnf.rule.DistributiveLeftDnfRule;
import edu.kit.travart.dopler.transformation.feature.to.decision.constraint.dnf.rule.DistributiveRightDnfRule;
import edu.kit.travart.dopler.transformation.feature.to.decision.constraint.dnf.rule.MorgenAndDnfRule;
import edu.kit.travart.dopler.transformation.feature.to.decision.constraint.dnf.rule.MorgenOrDnfRule;
import edu.kit.travart.dopler.transformation.feature.to.decision.constraint.dnf.rule.NotNotDnfRule;
import edu.kit.travart.dopler.transformation.util.DecisionNameHandler;
import edu.kit.travart.dopler.transformation.util.DecisionNameHandlerImpl;
import edu.kit.travart.dopler.transformation.util.FeatureFinder;
import edu.kit.travart.dopler.transformation.util.FeatureFinderImpl;
import edu.kit.travart.dopler.transformation.util.FeatureModelComparator;
import edu.kit.travart.dopler.transformation.util.FeatureModelComparatorImpl;
import java.util.List;

/** Implementation of {@link AbstractInjector} */
public final class Injector extends AbstractInjector {

    protected void installInstances() {
        installPlugin();
        installTransformation();
    }

    private void installPlugin() {
        install(DoplerSerializer.class, new DoplerSerializer());
        install(DoplerDeserializer.class, new DoplerDeserializer());
        install(DoplerPrettyPrinter.class, new DoplerPrettyPrinter(getInstance(DoplerSerializer.class)));
    }

    private void installTransformation() {
        install(FeatureFinder.class, new FeatureFinderImpl());
        install(DecisionNameHandler.class, new DecisionNameHandlerImpl());

        installFmToDm();
        installDmToFm();

        install(FeatureModelComparator.class, new FeatureModelComparatorImpl());
        install(
                DecisionModelRestorer.class,
                new DecisionModelRestorerImpl(
                        getInstance(DoplerDeserializer.class),
                        getInstance(DmToFmTransformer.class),
                        getInstance(FeatureModelComparator.class),
                        getInstance(DecisionNameHandler.class)));
        install(
                Transformer.class,
                new Transformer(
                        getInstance(DmToFmTransformer.class),
                        getInstance(FmToDmTransformer.class),
                        getInstance(DecisionModelRestorer.class)));
    }

    private void installDmToFm() {
        install(ParentFinder.class, new ParentFinderImpl());
        install(ComparisonHandler.class, new ComparisonHandlerImpl());
        install(ConditionHandler.class, new ConditionHandlerImpl(getInstance(ComparisonHandler.class)));
        install(TreeBeautifier.class, new TreeBeautifierImpl(getInstance(FeatureFinder.class)));
        install(
                AttributeCreator.class,
                new AttributeCreatorImpl(getInstance(FeatureFinder.class), getInstance(DecisionNameHandler.class)));
        install(
                TreeBuilder.class,
                new TreeBuilderImpl(
                        getInstance(ParentFinder.class),
                        getInstance(AttributeCreator.class),
                        getInstance(ConditionHandler.class)));
        install(ActionHandler.class, new ActionHandlerImpl(getInstance(ComparisonHandler.class)));
        install(
                RuleHandler.class,
                new RuleHandlerImpl(
                        getInstance(ConditionHandler.class),
                        getInstance(ActionHandler.class),
                        getInstance(ComparisonHandler.class)));
        install(NameRestorer.class, new NameRestorerImpl(getInstance(DecisionNameHandler.class)));
        install(MetadataCreator.class, new MetadataCreatorImpl());
        install(
                DmToFmTransformer.class,
                new DmToFmTransformerImpl(
                        getInstance(TreeBuilder.class),
                        getInstance(RuleHandler.class),
                        getInstance(TreeBeautifier.class),
                        getInstance(NameRestorer.class),
                        getInstance(MetadataCreator.class)));
    }

    private void installFmToDm() {
        install(DnfSimplifier.class, new DnfSimplifierImpl());
        install(DnfToTreeConverter.class, new DnfToTreeConverterImpl());
        install(UnwantedConstraintsReplacer.class, new UnwantedConstraintsReplacerImpl());
        install(IdHandler.class, new IdHandlerImpl());
        install(ActionCreator.class, new ActionCreatorImpl());
        install(
                DnfAlwaysTrueAndFalseRemover.class,
                new DnfAlwaysTrueAndFalseRemoverImpl(getInstance(FeatureFinder.class)));
        install(ConditionCreator.class, new ConditionCreatorImpl(getInstance(FeatureFinder.class)));
        install(VisibilityHandler.class, new VisibilityHandlerImpl(getInstance(FeatureFinder.class)));
        install(
                AttributeHandler.class,
                new AttributeHandlerImpl(getInstance(ConditionCreator.class), getInstance(DecisionNameHandler.class)));
        install(
                FeatureAndGroupHandler.class,
                new FeatureAndGroupHandlerImpl(getInstance(VisibilityHandler.class), getInstance(IdHandler.class)));
        install(
                TreeToDnfConverter.class,
                new TreeToDnfConverterImpl(
                        getInstance(UnwantedConstraintsReplacer.class),
                        getInstance(DnfSimplifier.class),
                        List.of(
                                new DistributiveLeftDnfRule(),
                                new DistributiveRightDnfRule(),
                                new MorgenAndDnfRule(),
                                new MorgenOrDnfRule(),
                                new NotNotDnfRule())));
        install(ConstraintSplitter.class, new ConstraintSplitterImpl());
        install(
                ConstraintHandler.class,
                new ConstraintHandlerImpl(
                        getInstance(ConstraintSplitter.class),
                        getInstance(TreeToDnfConverter.class),
                        getInstance(DnfToTreeConverter.class),
                        getInstance(ActionCreator.class),
                        getInstance(ConditionCreator.class),
                        getInstance(DnfAlwaysTrueAndFalseRemover.class)));
        install(
                FmToDmTransformer.class,
                new FmToDmTransformerImpl(
                        getInstance(FeatureAndGroupHandler.class),
                        getInstance(ConstraintHandler.class),
                        getInstance(AttributeHandler.class),
                        getInstance(FeatureFinder.class),
                        getInstance(DecisionNameHandler.class)));
    }
}
