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

import de.vill.model.Feature;
import edu.kit.dopler.model.decisions.ValueDecision;
import edu.kit.dopler.model.expressions.BooleanLiteralExpression;
import edu.kit.dopler.model.expressions.DecisionValueCallExpression;
import edu.kit.dopler.model.expressions.EnumeratorLiteralExpression;
import edu.kit.dopler.model.expressions.Equals;
import edu.kit.dopler.model.expressions.IExpression;
import edu.kit.dopler.model.expressions.IsTaken;
import java.util.Optional;

/** Implementation of {@link ParentFinder}. */
public class ParentFinderImpl implements ParentFinder {

    @Override
    public Optional<Feature> getParentFromVisibility(DecisionFeatures features, IExpression visibility) {

        // covers 'someDecision', the short form of 'getValue(someDecision) = true'
        if (visibility instanceof DecisionValueCallExpression call) {
            return Optional.of(features.findFeature(call.getDecision()).orElseThrow());
        }

        // covers 'isTaken(someNumber)', the feature of a number or string is selected when it is taken
        if (isParent(visibility) && visibility instanceof IsTaken isTaken) {
            return Optional.of(features.findFeature(isTaken.getDecision()).orElseThrow());
        }

        // covers 'getValue(someDecision) = someValue'
        if (isParent(visibility)
                && visibility instanceof Equals equals
                && equals.getLeftExpression() instanceof DecisionValueCallExpression call) {
            if (equals.getRightExpression() instanceof EnumeratorLiteralExpression literal) {
                String value = literal.getEnumerationLiteral().getValue();
                return Optional.of(
                        features.findFeature(call.getDecision(), value).orElseThrow());
            }
            return Optional.of(features.findFeature(call.getDecision()).orElseThrow());
        }

        // The visibility is 'true', or it needs a constraint. The root is the parent.
        return Optional.empty();
    }

    @Override
    public boolean isParent(IExpression visibility) {
        return switch (visibility) {
            case BooleanLiteralExpression literal -> literal.getLiteral();
            case DecisionValueCallExpression call -> true;
            case IsTaken isTaken -> isTaken.getDecision() instanceof ValueDecision<?>;
            case Equals equals
            when equals.getLeftExpression() instanceof DecisionValueCallExpression ->
                equals.getRightExpression() instanceof EnumeratorLiteralExpression
                        || equals.getRightExpression() instanceof BooleanLiteralExpression literal
                                && literal.getLiteral();
            default -> false;
        };
    }
}
