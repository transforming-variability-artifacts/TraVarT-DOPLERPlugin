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
package edu.kit.travart.dopler.transformation.feature.to.decision.constraint;

import at.jku.cps.travart.core.helpers.TraVarTUtils;
import de.vill.model.constraint.Constraint;
import de.vill.model.constraint.LiteralConstraint;
import de.vill.model.constraint.NotConstraint;
import edu.kit.dopler.model.Dopler;
import edu.kit.dopler.model.actions.BooleanEnforce;
import edu.kit.dopler.model.actions.DisAllows;
import edu.kit.dopler.model.actions.EnumEnforce;
import edu.kit.dopler.model.actions.IAction;
import edu.kit.dopler.model.decisions.BooleanDecision;
import edu.kit.dopler.model.decisions.EnumerationDecision;
import edu.kit.dopler.model.decisions.IDecision;
import edu.kit.dopler.model.values.BooleanValue;
import edu.kit.dopler.model.values.StringValue;
import edu.kit.travart.dopler.transformation.exceptions.DecisionNotPresentException;
import edu.kit.travart.dopler.transformation.exceptions.UnexpectedTypeException;
import edu.kit.travart.dopler.transformation.util.DecisionFinder;

import java.util.Optional;

/**
 * Implementation of {@link ActionCreator}
 */
public class ActionCreatorImpl implements ActionCreator {

    private final DecisionFinder decisionFinder;

    /**
     * Constructor of {@link ActionCreatorImpl}.
     *
     * @param decisionFinder {@link DecisionFinder}
     */
    public ActionCreatorImpl(DecisionFinder decisionFinder) {
        this.decisionFinder = decisionFinder;
    }

    @Override
    public IAction createAction(Dopler decisionModel, Constraint constraint) {
        return switch (constraint) {
            case LiteralConstraint literalConstraint -> handleLiteral(decisionModel, literalConstraint);
            case NotConstraint notConstraint -> handleNot(decisionModel, notConstraint);
            case null, default -> throw new UnexpectedTypeException(constraint);
        };
    }

    private IAction handleLiteral(Dopler decisionModel, LiteralConstraint literalConstraint) {
        String literal = TraVarTUtils.getLiteralName(literalConstraint);
        Optional<IDecision<?>> decisionById = decisionFinder.findDecisionById(decisionModel, literal);
        Optional<IDecision<?>> decisionByValue = decisionFinder.findDecisionByValue(decisionModel, literal);

        IAction action;
        if (decisionByValue.isPresent()) {
            action = new EnumEnforce((EnumerationDecision) decisionByValue.get(), new StringValue(literal));
        } else if (decisionById.isPresent()) {
            action = switch (decisionById.get().getDecisionType()) {
                case BOOLEAN ->
                        new BooleanEnforce((BooleanDecision) decisionById.get(), new BooleanValue(Boolean.TRUE));
                case ENUM -> new EnumEnforce((EnumerationDecision) decisionById.get(), new StringValue(literal));
                case null, default -> throw new UnexpectedTypeException(decisionById.get().getDecisionType());
            };
        } else {
            throw new DecisionNotPresentException(literal);
        }

        return action;
    }

    private IAction handleNot(Dopler decisionModel, NotConstraint notConstraint) {

        //NotConstraint should contain a literal (thanks to working on DNFs)
        if (!(notConstraint.getContent() instanceof LiteralConstraint literalConstraint)) {
            throw new UnexpectedTypeException(notConstraint.getContent());
        }

        String literal = TraVarTUtils.getLiteralName(literalConstraint);
        Optional<IDecision<?>> decisionById = decisionFinder.findDecisionById(decisionModel, literal);
        Optional<IDecision<?>> decisionByValue = decisionFinder.findDecisionByValue(decisionModel, literal);

        IAction action;
        if (decisionByValue.isPresent()) {
            action = new DisAllows((EnumerationDecision) decisionByValue.get(), new StringValue(literal));
        } else if (decisionById.isPresent()) {
            action = switch (decisionById.get().getDecisionType()) {
                case BOOLEAN -> new BooleanEnforce((BooleanDecision) decisionById.get(), BooleanValue.getFalse());
                case null, default -> throw new UnexpectedTypeException(decisionById.get().getDecisionType());
            };
        } else {
            throw new DecisionNotPresentException(literal);
        }
        return action;
    }
}
