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

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Optional;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** Names that are not possible as the id of a decision get a new id, and the question keeps the original. */
class DecisionNameHandlerTest {

    private final DecisionNameHandler nameHandler = new DecisionNameHandlerImpl();

    @ParameterizedTest
    @ValueSource(strings = {"Radio", "Dark green", "A_b*c#d+e", "a-b", "4WD", "3D view", "Größe", "allowed", "iffy"})
    void possibleNamesStay(String name) {
        assertEquals(name, nameHandler.createId(name));
        assertEquals(Optional.empty(), nameHandler.findOriginalName(name, name + "?"));
    }

    @ParameterizedTest
    @CsvSource(
            delimiterString = " -> ",
            quoteCharacter = '"',
            value = {
                "LHS/RHS -> LHS_RHS",
                "F (x) -> F _x_",
                "a:b;c,d|e&f'g -> a_b_c_d_e_f_g",
                "1-a -> 1_a",
                "a -b -> a _b",
                "-a -> _a",
                "42 -> _42",
                "true -> _true",
                "if -> _if",
                "if x -> _if x",
                "allow -> _allow",
                "IsTaken -> _IsTaken",
                "* -> _*"
            })
    void impossibleCharactersAreReplaced(String name, String id) {
        assertEquals(id, nameHandler.createId(name));
    }

    @ParameterizedTest
    @CsvSource(
            delimiterString = " -> ",
            quoteCharacter = '"',
            value = {
                "LHS_RHS -> LHS/RHS? -> LHS/RHS",
                "LHS_RHS -> What LHS/RHS? -> LHS/RHS",
                "LHS_RHS* -> How much LHS/RHS? -> LHS/RHS",
                "LHS_RHS# -> Which LHS/RHS? -> LHS/RHS#",
                "LHS_RHSCheck -> LHS/RHS? -> LHS/RHSCheck",
                "What a_b -> What a/b? -> What a/b"
            })
    void theQuestionHasTheOriginalName(String id, String question, String name) {
        assertEquals(Optional.of(name), nameHandler.findOriginalName(id, question));
    }

    /** A question that was not created by the transformation is no name. */
    @ParameterizedTest
    @CsvSource(
            delimiterString = " -> ",
            quoteCharacter = '"',
            value = {
                "Color -> Which color (red/blue)?",
                "LHS_RHS -> LHS or RHS?",
                "LHS_RHS -> LHS/RHS",
                "LHS_RHS_2 -> LHS/RHS?"
            })
    void otherQuestions(String id, String question) {
        assertEquals(Optional.empty(), nameHandler.findOriginalName(id, question));
    }
}
