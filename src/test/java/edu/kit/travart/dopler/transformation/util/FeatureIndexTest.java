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
package edu.kit.travart.dopler.transformation.util;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.vill.model.Feature;
import de.vill.model.Group;
import java.util.List;
import org.junit.jupiter.api.Test;

class FeatureIndexTest {

    private final FeatureFinder finder = new FeatureFinderImpl();

    @Test
    void findsAllFeaturesOfATree() {
        Feature leaf = new Feature("Leaf");
        Feature middle = parent("Middle", leaf);
        Feature root = parent("Root", middle, new Feature("Other"));
        FeatureIndex index = finder.createIndex(root);

        assertSame(root, index.findFeatureByName("Root").orElseThrow());
        assertSame(middle, index.findFeatureByName("Middle").orElseThrow());
        assertSame(leaf, index.findFeatureByName("Leaf").orElseThrow());
        assertTrue(index.findFeatureByName("Unknown").isEmpty());
    }

    @Test
    void findsFeaturesBelowACollection() {
        Feature leaf = new Feature("Leaf");
        Feature first = parent("First", leaf);
        Feature second = new Feature("Second");
        FeatureIndex index = finder.createIndex(List.of(first, second));

        assertSame(first, index.findFeatureByName("First").orElseThrow());
        assertSame(second, index.findFeatureByName("Second").orElseThrow());
        assertSame(leaf, index.findFeatureByName("Leaf").orElseThrow());
    }

    /** The two searches go through the tree in a different order, and each index must find the same as its search. */
    @Test
    void aNameThatOccursTwiceIsFoundAtTheSamePlaceAsBefore() {
        Feature left = new Feature("Twice");
        Feature right = new Feature("Twice");
        Feature root = parent("Root", parent("A", left), parent("B", right));

        assertSame(left, finder.findFeatureByName(root, "Twice").orElseThrow());
        assertSame(left, finder.createIndex(root).findFeatureByName("Twice").orElseThrow());

        List<Feature> features = List.of(root);
        assertSame(right, finder.findFeatureByName(features, "Twice").orElseThrow());
        assertSame(
                right, finder.createIndex(features).findFeatureByName("Twice").orElseThrow());
    }

    @Test
    void featuresCanMoveInsideTheTree() {
        Feature leaf = new Feature("Leaf");
        Feature a = parent("A", leaf);
        Feature b = new Feature("B");
        FeatureIndex index = finder.createIndex(List.of(a, b));

        Group group = a.getChildren().getFirst();
        a.getChildren().remove(group);
        b.addChildren(group);

        assertSame(leaf, index.findFeatureByName("Leaf").orElseThrow());
        assertSame(b, leaf.getParentFeature());
    }

    private static Feature parent(String name, Feature... children) {
        Group group = new Group(Group.GroupType.OPTIONAL);
        for (Feature child : children) {
            group.getFeatures().add(child);
            child.setParentGroup(group);
        }
        Feature feature = new Feature(name);
        feature.addChildren(group);
        return feature;
    }
}
