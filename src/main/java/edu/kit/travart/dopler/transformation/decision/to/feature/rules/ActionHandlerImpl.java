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
package edu.kit.travart.dopler.transformation.decision.to.feature.rules;

import at.jku.cps.travart.core.helpers.TraVarTUtils;
import de.vill.model.Feature;
import de.vill.model.constraint.AndConstraint;
import de.vill.model.constraint.Constraint;
import de.vill.model.constraint.LiteralConstraint;
import de.vill.model.constraint.NotConstraint;
import edu.kit.dopler.model.actions.BooleanEnforce;
import edu.kit.dopler.model.actions.DisAllows;
import edu.kit.dopler.model.actions.EnumEnforce;
import edu.kit.dopler.model.actions.IAction;
import edu.kit.dopler.model.values.BooleanValue;
import edu.kit.travart.dopler.transformation.exceptions.FeatureNotPresentException;
import edu.kit.travart.dopler.transformation.exceptions.UnexpectedTypeException;
import edu.kit.travart.dopler.transformation.util.FeatureIndex;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/** Implementation of {@link ActionHandler}. */
public class ActionHandlerImpl implements ActionHandler {

    /** Create a constraint from the actions. */
    @Override
    public Constraint createRight(FeatureIndex features, Set<IAction> actions) {
        List<IAction> sortedActions = new ArrayList<>(actions);
        sortedActions.sort(Comparator.comparing(Object::toString));

        if (1 == sortedActions.size()) {
            return createRightLiteral(features, sortedActions.getFirst());
        }

        return new AndConstraint(
                sortedActions.stream().map(action -> createRightLiteral(features, action)).toArray(Constraint[]::new));
    }

    /** Create a single constraint from the given {@link IAction}. */
    private Constraint createRightLiteral(FeatureIndex features, IAction action) {
        //TODO: Probably some cases are missing here
        return switch (action) {
            case BooleanEnforce booleanEnforce -> handleBooleanEnforce(features, booleanEnforce);
            case EnumEnforce enumEnforce -> handleEnumEnforce(features, enumEnforce);
            case DisAllows disAllows -> handleDisAllows(features, disAllows);
            case null, default -> throw new UnexpectedTypeException(action);
        };
    }

    private NotConstraint handleDisAllows(FeatureIndex features, DisAllows disAllows) {
        String displayId = disAllows.getDisAllowValue().getValue().toString();
        Optional<Feature> feature = features.findFeatureByName(displayId);

        if (feature.isEmpty()) {
            throw new FeatureNotPresentException(displayId);
        }

        return new NotConstraint(TraVarTUtils.createLiteral(feature.get().getFeatureName()));
    }

    private LiteralConstraint handleEnumEnforce(FeatureIndex features, EnumEnforce enumEnforce) {
        String value = enumEnforce.getValue().toString();
        Optional<Feature> feature = features.findFeatureByName(value);

        if (feature.isEmpty()) {
            throw new FeatureNotPresentException(value);
        }

        return TraVarTUtils.createLiteral(feature.get().getFeatureName());
    }

    private Constraint handleBooleanEnforce(FeatureIndex features, BooleanEnforce booleanEnforce) {
        String displayId = booleanEnforce.getDecision().getDisplayId();
        Optional<Feature> feature = features.findFeatureByName(displayId);

        if (feature.isEmpty()) {
            throw new FeatureNotPresentException(displayId);
        }

        if (booleanEnforce.getValue() instanceof BooleanValue booleanValue && booleanValue.getValue()) {
            //decision = true
            return TraVarTUtils.createLiteral(feature.get().getFeatureName());
        } else {
            //decision = false
            return new NotConstraint(TraVarTUtils.createLiteral(feature.get().getFeatureName()));
        }
    }
}
