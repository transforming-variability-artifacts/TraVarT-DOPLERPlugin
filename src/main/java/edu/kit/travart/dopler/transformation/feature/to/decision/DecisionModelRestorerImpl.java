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
package edu.kit.travart.dopler.transformation.feature.to.decision;

import at.jku.cps.travart.core.common.IDeserializer;
import at.jku.cps.travart.core.common.IModelTransformer;
import at.jku.cps.travart.core.exception.NotSupportedVariabilityTypeException;
import de.vill.model.Attribute;
import de.vill.model.Feature;
import de.vill.model.FeatureModel;
import de.vill.model.Group;
import edu.kit.dopler.model.Dopler;
import edu.kit.travart.dopler.plugin.CsvFormat;
import edu.kit.travart.dopler.plugin.DoplerDeserializer;
import edu.kit.travart.dopler.transformation.decision.to.feature.DmToFmTransformer;
import edu.kit.travart.dopler.transformation.util.DecisionNameHandler;
import edu.kit.travart.dopler.transformation.util.DecisionProperty;
import edu.kit.travart.dopler.transformation.util.FeatureModelComparator;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Implementation of {@link DecisionModelRestorer}. The restored decision model is transformed again. If the result is
 * the given feature model, then nothing was changed.
 */
public class DecisionModelRestorerImpl implements DecisionModelRestorer {

    private static final Logger LOGGER = LogManager.getLogger(DecisionModelRestorerImpl.class);
    private static final String DELIMITER = ";";

    private final IDeserializer<Dopler> deserializer;
    private final DmToFmTransformer dmToFmTransformer;
    private final FeatureModelComparator comparator;
    private final DecisionNameHandler nameHandler;

    /**
     * Constructor of {@link DecisionModelRestorerImpl}.
     *
     * @param deserializer      {@link IDeserializer} that reads decision models
     * @param dmToFmTransformer {@link DmToFmTransformer}
     * @param comparator        {@link FeatureModelComparator}
     * @param nameHandler       {@link DecisionNameHandler}
     */
    public DecisionModelRestorerImpl(
            IDeserializer<Dopler> deserializer,
            DmToFmTransformer dmToFmTransformer,
            FeatureModelComparator comparator,
            DecisionNameHandler nameHandler) {
        this.deserializer = deserializer;
        this.dmToFmTransformer = dmToFmTransformer;
        this.comparator = comparator;
        this.nameHandler = nameHandler;
    }

    @Override
    public Optional<Dopler> restore(FeatureModel featureModel) {
        List<Feature> features = findFeatures(featureModel.getRootFeature());
        if (features.stream().noneMatch(this::isDecision)) {
            return Optional.empty();
        }

        Optional<Dopler> decisionModel = read(createRows(features)).filter(model -> isSame(model, featureModel));
        if (decisionModel.isEmpty()) {
            LOGGER.warn("The feature model was changed. It is transformed without the metadata, so the questions of "
                    + "the original decision model are lost");
        }
        return decisionModel;
    }

    private List<Feature> findFeatures(Feature root) {
        List<Feature> features = new ArrayList<>();
        Deque<Feature> open = new ArrayDeque<>(List.of(root));
        while (!open.isEmpty()) {
            Feature feature = open.poll();
            features.add(feature);
            for (Group group : feature.getChildren()) {
                open.addAll(group.getFeatures());
            }
        }
        return features;
    }

    private boolean isDecision(Feature feature) {
        return feature.getAttributes().containsKey(DecisionProperty.VISIBILITY.getAttributeName());
    }

    /** Decisions for attributes have no metadata. They are at the positions that no other decision has. */
    private List<String> createRows(List<Feature> features) {
        Map<Integer, String> rowsByPosition = new TreeMap<>();
        List<String> attributeRows = new ArrayList<>();
        for (Feature feature : features) {
            if (isDecision(feature) && get(feature, DecisionProperty.POSITION) instanceof Number position) {
                rowsByPosition.put(position.intValue(), createRow(feature));
            }
            feature.getAttributes().values().stream()
                    .filter(attribute -> !isMetadata(attribute))
                    .map(attribute -> createRow(feature, attribute))
                    .forEach(attributeRows::add);
        }

        List<String> rows = new ArrayList<>();
        Iterator<String> openRows = attributeRows.iterator();
        rowsByPosition.forEach((position, row) -> {
            while (rows.size() + 1 < position && openRows.hasNext()) {
                rows.add(openRows.next());
            }
            rows.add(row);
        });
        openRows.forEachRemaining(rows::add);
        return rows;
    }

    private String createRow(Feature feature) {
        boolean isEnumeration = null != get(feature, DecisionProperty.CARDINALITY);
        String type = isEnumeration
                ? "Enumeration"
                : switch (feature.getFeatureType()) {
                    case STRING -> "String";
                    case REAL, INT -> "Double";
                    case BOOL -> "Boolean";
                    case null -> "Boolean";
                };
        String rules = getString(feature, DecisionProperty.RULES);
        return String.join(
                DELIMITER,
                getId(feature, feature.getFeatureName()),
                getString(feature, DecisionProperty.QUESTION),
                type,
                "Boolean".equals(type) ? "false | true" : getString(feature, DecisionProperty.RANGE),
                getString(feature, DecisionProperty.CARDINALITY),
                rules.isEmpty() ? "" : "\"" + rules + "\"",
                getString(feature, DecisionProperty.VISIBILITY));
    }

    /** Creates the row like the {@link AttributeHandler}, which has written the decision. */
    private String createRow(Feature feature, Attribute<?> attribute) {
        String name = attribute.getName();
        String id = AttributeHandlerImpl.ATTRIBUTE_DECISION_IDENTIFIER.formatted(
                getId(feature, nameHandler.createId(feature.getFeatureName())), nameHandler.createId(name));
        return switch (attribute.getValue()) {
            case Boolean ignored ->
                String.join(
                        DELIMITER,
                        id,
                        FeatureAndGroupHandlerImpl.BOOLEAN_QUESTION.formatted(name),
                        "Boolean",
                        "false | true",
                        "",
                        "",
                        "false");
            case Number ignored ->
                String.join(
                        DELIMITER,
                        id,
                        FeatureAndGroupHandlerImpl.NUMBER_QUESTION.formatted(name),
                        "Double",
                        "",
                        "",
                        "",
                        "false");
            case null, default ->
                String.join(
                        DELIMITER,
                        id,
                        FeatureAndGroupHandlerImpl.STRING_QUESTION.formatted(name),
                        "String",
                        "",
                        "",
                        "",
                        "false");
        };
    }

    private String getId(Feature feature, String standard) {
        String id = getString(feature, DecisionProperty.ID);
        return id.isEmpty() ? standard : id;
    }

    private boolean isMetadata(Attribute<?> attribute) {
        return Arrays.stream(DecisionProperty.values()).anyMatch(property -> property.isStoredIn(attribute));
    }

    private Object get(Feature feature, DecisionProperty property) {
        Attribute<?> attribute = feature.getAttributes().get(property.getAttributeName());
        return null == attribute ? null : attribute.getValue();
    }

    private String getString(Feature feature, DecisionProperty property) {
        Object value = get(feature, property);
        return null == value ? "" : value.toString().replace("&apos;", "'").replace("&amp;", "&");
    }

    private Optional<Dopler> read(List<String> rows) {
        try {
            return Optional.of(deserializer.deserialize(
                    DoplerDeserializer.HEADER + "\n" + String.join("\n", rows), new CsvFormat()));
        } catch (NotSupportedVariabilityTypeException e) {
            LOGGER.debug("The metadata do not fit together", e);
            return Optional.empty();
        }
    }

    private boolean isSame(Dopler decisionModel, FeatureModel featureModel) {
        try {
            return comparator.isSame(
                    featureModel, dmToFmTransformer.transform(decisionModel, IModelTransformer.STRATEGY.ROUNDTRIP));
        } catch (RuntimeException e) {
            // For example, a new attribute has no rule that sets it
            LOGGER.debug("The metadata do not fit together", e);
            return false;
        }
    }
}
