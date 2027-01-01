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

import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Implementation of {@link DecisionNameHandler}. The possible names are described in the parser of the library. */
public class DecisionNameHandlerImpl implements DecisionNameHandler {

    private static final String REPLACEMENT = "_";
    private static final Pattern IMPOSSIBLE_CHARACTER = Pattern.compile("[^\\p{L}\\p{N}_*#+ -]|^ | $");
    /** {@code 1-5} is a range, and not a name. */
    private static final Pattern IMPOSSIBLE_MINUS = Pattern.compile("(^| )(\\p{N}*)-");
    /** Words that have another meaning, numbers, and single special characters. */
    private static final Pattern RESERVED = Pattern.compile(
            "(if|true|false|TRUE|FALSE)( .*)?|[aA]llow|[dD]isAllow|" + "[iI]sTaken|[gG]etValue|\\p{N}+|[_*#+]");

    /** The general question is the last one, because it fits to all others. */
    private static final List<Pattern> QUESTIONS = List.of(
            Pattern.compile("Which (.+)\\?"),
            Pattern.compile("How much (.+)\\?"),
            Pattern.compile("What (.+)\\?"),
            Pattern.compile("(.+)\\?"));
    /** What the transformation adds to an id. */
    private static final Pattern ADDITION = Pattern.compile("\\**(Check|#)?");

    @Override
    public String createId(String name) {
        String id = IMPOSSIBLE_CHARACTER.matcher(name).replaceAll(REPLACEMENT);
        id = IMPOSSIBLE_MINUS.matcher(id).replaceAll("$1$2" + REPLACEMENT);
        return RESERVED.matcher(id).matches() ? REPLACEMENT + id : id;
    }

    @Override
    public Optional<String> findOriginalName(String id, String question) {
        for (Pattern pattern : QUESTIONS) {
            Matcher matcher = pattern.matcher(question);
            if (!matcher.matches()) {
                continue;
            }

            String name = matcher.group(1);
            String nameAsId = createId(name);
            if (!nameAsId.equals(name) && id.startsWith(nameAsId)) {
                Matcher addition = ADDITION.matcher(id.substring(nameAsId.length()));
                if (addition.matches()) {
                    return Optional.of(null == addition.group(1) ? name : name + addition.group(1));
                }
            }
        }
        return Optional.empty();
    }
}
